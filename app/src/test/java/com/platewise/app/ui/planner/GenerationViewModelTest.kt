package com.platewise.app.ui.planner

import com.platewise.app.FakePlanGenerator
import com.platewise.app.FakePlanStore
import com.platewise.app.FakeSettingsStore
import com.platewise.app.data.remote.GeminiError
import com.platewise.app.data.remote.GeminiErrorKind
import com.platewise.app.data.remote.GeminiResult
import com.platewise.app.domain.selectedTotal
import com.platewise.app.generatedChunk
import com.platewise.app.testPlan
import com.platewise.app.ui.plan.GenerationPhase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class GenerationViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(
        generator: FakePlanGenerator = FakePlanGenerator(),
        store: FakePlanStore = FakePlanStore(),
    ) = PlateWiseViewModel(
        settingsStore = FakeSettingsStore(),
        planGenerator = generator,
        planStore = store,
        nowMillis = { 1_700_000_000_000L },
    )

    @Test
    fun `seven day plan runs one chunk saves and exposes the real id`() = runTest(dispatcher) {
        val generator = FakePlanGenerator { request ->
            GeminiResult.Success(
                generatedChunk(request.startDay, request.daysInChunk),
                usedFallback = true,
            )
        }
        val store = FakePlanStore()
        val viewModel = viewModel(generator, store)
        advanceUntilIdle()

        viewModel.onBudgetChanged("50000")
        viewModel.selectDays(7)
        viewModel.generatePlan()
        advanceUntilIdle()

        assertEquals(1, generator.requests.size)
        assertEquals(1, generator.requests.single().startDay)
        assertEquals(7, generator.requests.single().daysInChunk)

        val saved = store.saved.single()
        assertEquals(7, saved.days)
        assertEquals("7-day meal plan", saved.title)
        assertEquals((1..7).toList(), saved.dayPlans.map { it.day })
        assertTrue(saved.usedFallback)
        assertEquals(saved.id, viewModel.loading.value.planReadyId)
        assertEquals(saved.id, viewModel.plan.value.plan?.id)
        assertEquals(1, viewModel.plan.value.selectedDay)
        assertEquals(GenerationPhase.DONE, viewModel.loading.value.phase)
    }

    @Test
    fun `fourteen days runs two chunks in order`() = runTest(dispatcher) {
        val generator = FakePlanGenerator()
        val store = FakePlanStore()
        val viewModel = viewModel(generator, store)
        advanceUntilIdle()

        viewModel.onBudgetChanged("50000")
        viewModel.selectDays(14)
        viewModel.generatePlan()
        advanceUntilIdle()

        assertEquals(listOf(1, 8), generator.requests.map { it.startDay })
        assertEquals(listOf(7, 7), generator.requests.map { it.daysInChunk })
        assertEquals(listOf(25000, 25000), generator.requests.map { it.weekBudgetPhp })
        val saved = store.saved.single()
        assertEquals(14, saved.days)
        assertEquals((1..14).toList(), saved.dayPlans.map { it.day })
    }

    @Test
    fun `thirty days runs four weeks with contiguous day numbers`() = runTest(dispatcher) {
        val generator = FakePlanGenerator()
        val store = FakePlanStore()
        val viewModel = viewModel(generator, store)
        advanceUntilIdle()

        viewModel.onBudgetChanged("50000")
        viewModel.selectDays(30)
        viewModel.generatePlan()
        advanceUntilIdle()

        assertEquals(listOf(1, 8, 15, 23), generator.requests.map { it.startDay })
        assertEquals(listOf(7, 7, 8, 8), generator.requests.map { it.daysInChunk })
        assertEquals(
            listOf(11666, 11666, 13333, 13335),
            generator.requests.map { it.weekBudgetPhp },
        )

        val saved = store.saved.single()
        assertEquals(30, saved.days)
        assertEquals((1..30).toList(), saved.dayPlans.map { it.day })
        assertEquals(GenerationPhase.DONE, viewModel.loading.value.phase)
    }

    @Test
    fun `middle chunk failure keeps finished days and retries only that chunk`() =
        runTest(dispatcher) {
            var failedOnce = false
            val generator = FakePlanGenerator { request ->
                if (request.startDay == 8 && !failedOnce) {
                    failedOnce = true
                    GeminiResult.Failure(GeminiError(GeminiErrorKind.OFFLINE))
                } else {
                    GeminiResult.Success(generatedChunk(request.startDay, request.daysInChunk))
                }
            }
            val store = FakePlanStore()
            val viewModel = viewModel(generator, store)
            advanceUntilIdle()

            viewModel.onBudgetChanged("50000")
            viewModel.selectDays(14)
            viewModel.generatePlan()
            advanceUntilIdle()

            val waiting = viewModel.loading.value
            assertEquals(GenerationPhase.WAITING_RETRY, waiting.phase)
            assertEquals(7, waiting.completedDays)
            assertEquals("Week 2 of 2", waiting.failedChunkLabel)
            assertEquals(GeminiErrorKind.OFFLINE, waiting.error?.kind)
            assertEquals("Week 2 of 2", waiting.progressLabel)

            viewModel.retryChunk()
            advanceUntilIdle()

            assertEquals(1, generator.requests.count { it.startDay == 1 })
            assertEquals(2, generator.requests.count { it.startDay == 8 })
            val saved = store.saved.single()
            assertEquals(14, saved.dayPlans.size)
            assertEquals(GenerationPhase.DONE, viewModel.loading.value.phase)
        }

    @Test
    fun `over budget week retries once with the stricter reminder`() = runTest(dispatcher) {
        val generator = FakePlanGenerator { request ->
            val cost = if (request.stricterBudget) 10 else 30
            GeminiResult.Success(
                generatedChunk(request.startDay, request.daysInChunk, costPerMeal = cost),
            )
        }
        val store = FakePlanStore()
        val viewModel = viewModel(generator, store)
        advanceUntilIdle()

        viewModel.onBudgetChanged("500")
        viewModel.selectDays(7)
        viewModel.generatePlan()
        advanceUntilIdle()

        assertEquals(2, generator.requests.size)
        assertFalse(generator.requests.first().stricterBudget)
        assertTrue(generator.requests.last().stricterBudget)

        val saved = store.saved.single()
        assertEquals(210, selectedTotal(saved.dayPlans))
        assertNull(saved.warning)
        assertEquals(GenerationPhase.DONE, viewModel.loading.value.phase)
    }

    @Test
    fun `week still over budget after the retry is kept with a warning`() = runTest(dispatcher) {
        val generator = FakePlanGenerator { request ->
            GeminiResult.Success(
                generatedChunk(request.startDay, request.daysInChunk, costPerMeal = 30),
            )
        }
        val store = FakePlanStore()
        val viewModel = viewModel(generator, store)
        advanceUntilIdle()

        viewModel.onBudgetChanged("500")
        viewModel.selectDays(7)
        viewModel.generatePlan()
        advanceUntilIdle()

        // Primary call plus exactly one stricter retry.
        assertEquals(2, generator.requests.size)
        val saved = store.saved.single()
        assertEquals(630, selectedTotal(saved.dayPlans))
        assertNotNull(saved.warning)
        assertTrue(saved.warning!!.contains("over budget"))
    }

    @Test
    fun `warning only response becomes a typed retry and keeps the first week`() =
        runTest(dispatcher) {
            var failedOnce = false
            val generator = FakePlanGenerator { request ->
                if (request.startDay == 8 && !failedOnce) {
                    failedOnce = true
                    GeminiResult.Failure(
                        GeminiError(GeminiErrorKind.WARNING_ONLY, "No meals fit this budget."),
                    )
                } else {
                    GeminiResult.Success(generatedChunk(request.startDay, request.daysInChunk))
                }
            }
            val store = FakePlanStore()
            val viewModel = viewModel(generator, store)
            advanceUntilIdle()

            viewModel.onBudgetChanged("50000")
            viewModel.selectDays(14)
            viewModel.generatePlan()
            advanceUntilIdle()

            assertEquals(GeminiErrorKind.WARNING_ONLY, viewModel.loading.value.error?.kind)
            assertEquals("No meals fit this budget.", viewModel.loading.value.error?.message)
            assertEquals(7, viewModel.loading.value.completedDays)

            viewModel.retryChunk()
            advanceUntilIdle()

            assertEquals(1, store.saved.size)
            assertEquals(14, store.saved.single().dayPlans.size)
        }

    @Test
    fun `generation warning is saved on the plan`() = runTest(dispatcher) {
        val generator = FakePlanGenerator { request ->
            GeminiResult.Success(
                generatedChunk(request.startDay, request.daysInChunk, warning = "Simple meals."),
            )
        }
        val store = FakePlanStore()
        val viewModel = viewModel(generator, store)
        advanceUntilIdle()

        viewModel.onBudgetChanged("50000")
        viewModel.generatePlan()
        advanceUntilIdle()

        assertEquals("Simple meals.", store.saved.single().warning)
    }

    @Test
    fun `double tapping generate starts only one run`() = runTest(dispatcher) {
        val generator = FakePlanGenerator { awaitCancellation() }
        val store = FakePlanStore()
        val viewModel = viewModel(generator, store)
        advanceUntilIdle()

        viewModel.onBudgetChanged("50000")
        viewModel.generatePlan()
        // A fast second tap while the first call is still waiting must be ignored.
        viewModel.generatePlan()
        runCurrent()

        assertEquals(1, generator.requests.size)
        assertEquals(GenerationPhase.GENERATING, viewModel.loading.value.phase)

        viewModel.cancelGeneration()
        advanceUntilIdle()
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun `missing key fails immediately without a retry gate`() = runTest(dispatcher) {
        val generator = FakePlanGenerator {
            GeminiResult.Failure(
                GeminiError(
                    GeminiErrorKind.MISSING_KEY,
                    "No API key found. Add GEMINI_API_KEY to local.properties and rebuild the app.",
                ),
            )
        }
        val store = FakePlanStore()
        val viewModel = viewModel(generator, store)
        advanceUntilIdle()

        viewModel.onBudgetChanged("50000")
        viewModel.generatePlan()
        advanceUntilIdle()

        assertEquals(1, generator.requests.size)
        assertEquals(GenerationPhase.FAILED, viewModel.loading.value.phase)
        assertEquals(GeminiErrorKind.MISSING_KEY, viewModel.loading.value.error?.kind)
        assertFalse(viewModel.loading.value.canCancel)
        assertNull(viewModel.loading.value.planReadyId)
        assertTrue(store.saved.isEmpty())

        // Retry does nothing because there is no failed chunk waiting.
        viewModel.retryChunk()
        advanceUntilIdle()
        assertEquals(GenerationPhase.FAILED, viewModel.loading.value.phase)
    }

    @Test
    fun `offline first launch waits on a retryable error`() = runTest(dispatcher) {
        val generator = FakePlanGenerator {
            GeminiResult.Failure(
                GeminiError(GeminiErrorKind.OFFLINE, "You appear to be offline."),
            )
        }
        val store = FakePlanStore()
        val viewModel = viewModel(generator, store)
        advanceUntilIdle()

        viewModel.onBudgetChanged("50000")
        viewModel.generatePlan()
        advanceUntilIdle()

        val waiting = viewModel.loading.value
        assertEquals(GenerationPhase.WAITING_RETRY, waiting.phase)
        assertEquals(GeminiErrorKind.OFFLINE, waiting.error?.kind)
        assertTrue(waiting.canCancel)
        assertEquals("Week 1 of 1", waiting.failedChunkLabel)
        assertTrue(store.saved.isEmpty())

        viewModel.cancelGeneration()
        advanceUntilIdle()
        assertEquals(GenerationPhase.IDLE, viewModel.loading.value.phase)
    }

    @Test
    fun `cancel during an in flight call returns to idle without saving`() = runTest(dispatcher) {
        val generator = FakePlanGenerator { awaitCancellation() }
        val store = FakePlanStore()
        val viewModel = viewModel(generator, store)
        advanceUntilIdle()

        viewModel.onBudgetChanged("50000")
        viewModel.generatePlan()
        runCurrent()

        assertEquals(GenerationPhase.GENERATING, viewModel.loading.value.phase)
        assertTrue(viewModel.loading.value.canCancel)

        viewModel.cancelGeneration()
        advanceUntilIdle()

        assertEquals(GenerationPhase.IDLE, viewModel.loading.value.phase)
        assertNull(viewModel.loading.value.planReadyId)
        assertTrue(store.saved.isEmpty())
        assertNull(viewModel.plan.value.plan)
    }

    @Test
    fun `swap updates selected index totals and the same saved row`() = runTest(dispatcher) {
        val store = FakePlanStore()
        val viewModel = viewModel(store = store)
        advanceUntilIdle()

        store.savePlan(testPlan())
        viewModel.openPlan(1)
        advanceUntilIdle()

        assertEquals(370, viewModel.plan.value.budgetSummary?.spentPhp)

        viewModel.openSwap(day = 1, mealType = "lunch")
        assertEquals("lunch", viewModel.plan.value.swapTarget?.mealType)

        // Option 1 is Pork Sinigang at ₱90 instead of Chicken Adobo at ₱85.
        viewModel.selectSwapOption(1)
        advanceUntilIdle()

        assertNull(viewModel.plan.value.swapTarget)
        val lunch = viewModel.plan.value.plan
            ?.dayPlans
            ?.first { it.day == 1 }
            ?.meals
            ?.first { it.type == "lunch" }
        assertEquals(1, lunch?.selectedIndex)
        assertEquals(375, viewModel.plan.value.budgetSummary?.spentPhp)
        assertFalse(viewModel.plan.value.budgetSummary!!.isOverBudget)

        val persisted = store.saved.single()
        assertEquals(
            1,
            persisted.dayPlans.first { it.day == 1 }
                .meals.first { it.type == "lunch" }
                .selectedIndex,
        )
    }

    @Test
    fun `double tap generate does not start a second run while active`() = runTest(dispatcher) {
        val generator = FakePlanGenerator()
        generator.respondWith { request ->
            if (generator.requests.size == 1) awaitCancellation()
            GeminiResult.Success(generatedChunk(request.startDay, request.daysInChunk))
        }
        val viewModel = viewModel(generator)
        advanceUntilIdle()

        viewModel.onBudgetChanged("500")
        viewModel.selectDays(7)
        viewModel.generatePlan()
        runCurrent() // start generation but keep the first chunk suspended
        viewModel.generatePlan() // second tap should be ignored

        assertEquals(1, generator.requests.size)
    }
}

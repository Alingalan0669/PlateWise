package com.platewise.app.ui.planner

import com.platewise.app.FakePlanGenerator
import com.platewise.app.FakePlanStore
import com.platewise.app.FakeSettingsStore
import com.platewise.app.testPlan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Step 7 cold-start behaviour. Room summaries are the only source: the ViewModel
 * must make the newest saved plan current without the user opening Saved, and
 * fall back to the labelled demo (represented here by a null active id) only
 * when no plan exists.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ColdStartViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(store: FakePlanStore) = PlateWiseViewModel(
        settingsStore = FakeSettingsStore(),
        planGenerator = FakePlanGenerator(),
        planStore = store,
        nowMillis = { 1_700_000_000_000L },
    )

    private fun plan(id: Long, title: String, createdAt: Long) =
        testPlan().copy(id = id, title = title, createdAt = createdAt)

    @Test
    fun `cold start makes the newest saved plan current`() = runTest(dispatcher) {
        val store = FakePlanStore()
        store.savePlan(plan(1L, "Older plan", createdAt = 1_000L))
        store.savePlan(plan(2L, "Newest plan", createdAt = 2_000L))

        val viewModel = viewModel(store)
        advanceUntilIdle()

        assertEquals(2L, viewModel.plan.value.plan?.id)
        assertEquals("Newest plan", viewModel.plan.value.plan?.title)
        assertEquals(2L, viewModel.activePlanId.value)
        assertTrue(viewModel.grocery.value.hasPlan)
        assertEquals(listOf(2L, 1L), viewModel.savedPlans.value.map { it.id })
    }

    @Test
    fun `cold start without saved plans keeps the demo fallback`() = runTest(dispatcher) {
        val viewModel = viewModel(FakePlanStore())
        advanceUntilIdle()

        assertNull(viewModel.plan.value.plan)
        assertNull(viewModel.activePlanId.value)
        assertFalse(viewModel.grocery.value.hasPlan)
        assertTrue(viewModel.savedPlans.value.isEmpty())
    }

    @Test
    fun `deleting the open plan clears it and active id falls back`() = runTest(dispatcher) {
        val store = FakePlanStore()
        store.savePlan(plan(1L, "Older plan", createdAt = 1_000L))
        store.savePlan(plan(2L, "Newest plan", createdAt = 2_000L))

        val viewModel = viewModel(store)
        advanceUntilIdle()
        assertEquals(2L, viewModel.plan.value.plan?.id)

        viewModel.deletePlan(2L)
        advanceUntilIdle()

        assertNull(viewModel.plan.value.plan)
        assertFalse(viewModel.grocery.value.hasPlan)
        assertEquals(listOf(1L), viewModel.savedPlans.value.map { it.id })
        assertEquals(1L, viewModel.activePlanId.value)
    }
}

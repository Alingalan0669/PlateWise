package com.platewise.app.ui.planner

import com.platewise.app.FakePlanGenerator
import com.platewise.app.FakePlanStore
import com.platewise.app.FakeSettingsStore
import com.platewise.app.data.remote.GeminiError
import com.platewise.app.data.remote.GeminiErrorKind
import com.platewise.app.data.remote.GeminiResult
import com.platewise.app.domain.model.RecipeSteps
import com.platewise.app.fakeSteps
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Step 6 ViewModel behaviour: recipe cache, one STEPS call, typed error + Retry,
 * favourite persistence, grocery checks across a swap, and Saved deletion.
 * Everything runs on the JVM through the fake generator and store, so no test
 * ever calls Gemini or touches Room.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RecipeGrocerySavedViewModelTest {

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
    fun `cached recipe skips the Gemini steps call`() = runTest(dispatcher) {
        val store = FakePlanStore()
        store.savePlan(testPlan())
        store.cacheRecipe(
            RecipeSteps(
                dish = "Chicken Adobo",
                cookTimeMinutes = 40,
                steps = listOf("Marinate.", "Simmer.", "Serve."),
            ),
        )
        val generator = FakePlanGenerator()
        val viewModel = viewModel(generator, store)
        advanceUntilIdle()

        viewModel.openRecipe(planId = 1L, day = 1, mealType = "lunch")
        advanceUntilIdle()

        assertEquals(0, generator.stepsRequests.size)
        val state = viewModel.recipe.value
        assertEquals("Chicken Adobo", state.dish)
        assertFalse(state.isLoading)
        assertEquals(40, state.cookTimeMinutes)
        assertEquals(listOf("Marinate.", "Simmer.", "Serve."), state.steps)
        assertEquals(2, state.servings)
    }

    @Test
    fun `missing recipe calls steps once and caches the result`() = runTest(dispatcher) {
        val store = FakePlanStore()
        store.savePlan(testPlan())
        val generator = FakePlanGenerator()
        val viewModel = viewModel(generator, store)
        advanceUntilIdle()

        viewModel.openRecipe(planId = 1L, day = 1, mealType = "lunch")
        advanceUntilIdle()

        assertEquals(1, generator.stepsRequests.size)
        assertEquals("Chicken Adobo", generator.stepsRequests.single().dish)
        assertEquals(2, generator.stepsRequests.single().servings)

        val state = viewModel.recipe.value
        assertEquals(fakeSteps("Chicken Adobo").steps, state.steps)
        assertNull(state.error)
        assertNotNull(store.cachedRecipe("Chicken Adobo"))
    }

    @Test
    fun `steps error is typed and Retry loads the recipe`() = runTest(dispatcher) {
        val store = FakePlanStore()
        store.savePlan(testPlan())
        var attempts = 0
        val generator = FakePlanGenerator()
        generator.respondWithSteps {
            attempts++
            if (attempts == 1) {
                GeminiResult.Failure(
                    GeminiError(GeminiErrorKind.OFFLINE, "You appear to be offline."),
                )
            } else {
                GeminiResult.Success(fakeSteps("Chicken Adobo"))
            }
        }
        val viewModel = viewModel(generator, store)
        advanceUntilIdle()

        viewModel.openRecipe(planId = 1L, day = 1, mealType = "lunch")
        advanceUntilIdle()

        val failed = viewModel.recipe.value
        assertEquals(GeminiErrorKind.OFFLINE, failed.error?.kind)
        assertTrue(failed.steps.isEmpty())
        assertFalse(failed.isLoading)

        viewModel.retrySteps()
        advanceUntilIdle()

        assertEquals(2, generator.stepsRequests.size)
        val retried = viewModel.recipe.value
        assertNull(retried.error)
        assertEquals(fakeSteps("Chicken Adobo").steps, retried.steps)
        assertFalse(retried.isLoading)
    }

    @Test
    fun `favourite toggle persists and can be removed`() = runTest(dispatcher) {
        val store = FakePlanStore()
        store.savePlan(testPlan())
        store.cacheRecipe(
            RecipeSteps(
                dish = "Chicken Adobo",
                cookTimeMinutes = 40,
                steps = listOf("Marinate.", "Simmer.", "Serve."),
            ),
        )
        val viewModel = viewModel(FakePlanGenerator(), store)
        advanceUntilIdle()

        viewModel.openRecipe(planId = 1L, day = 1, mealType = "lunch")
        advanceUntilIdle()
        assertFalse(viewModel.recipe.value.isFavorite)

        viewModel.toggleFavorite()
        advanceUntilIdle()

        assertTrue(viewModel.recipe.value.isFavorite)
        assertTrue(store.isFavorite("Chicken Adobo"))
        assertEquals(listOf("Chicken Adobo"), store.favoriteList.value.map { it.recipe.dish })
        assertEquals(1L, store.favoriteList.value.single().planId)

        viewModel.toggleFavorite()
        advanceUntilIdle()

        assertFalse(viewModel.recipe.value.isFavorite)
        assertFalse(store.isFavorite("Chicken Adobo"))
        assertTrue(store.favoriteList.value.isEmpty())
    }

    @Test
    fun `grocery checks and counter survive a swap`() = runTest(dispatcher) {
        val store = FakePlanStore()
        store.savePlan(testPlan())
        val viewModel = viewModel(FakePlanGenerator(), store)
        advanceUntilIdle()

        viewModel.openPlan(1L)
        advanceUntilIdle()

        val before = viewModel.grocery.value.list
        assertNotNull(before)
        assertEquals(12, before!!.totalItems)

        viewModel.toggleGroceryItem("egg")
        advanceUntilIdle()
        assertEquals(1, viewModel.grocery.value.list!!.checkedItems)
        assertEquals("1 of 12 items", viewModel.grocery.value.list!!.counterLabel)

        // Swap day 1 lunch from Adobo to Pork Sinigang: Rice and Chicken remain
        // elsewhere in the plan, so the ticked Egg is untouched.
        viewModel.openSwap(day = 1, mealType = "lunch")
        viewModel.selectSwapOption(1)
        advanceUntilIdle()

        val after = viewModel.grocery.value.list!!
        assertEquals(13, after.totalItems)
        assertEquals(1, after.checkedItems)
        assertTrue(after.allItems.any { it.key == "egg" && it.isChecked })
        assertFalse(after.allItems.any { it.key == "soy sauce" })
    }

    @Test
    fun `saved delete removes the plan and clears the open grocery list`() = runTest(dispatcher) {
        val store = FakePlanStore()
        store.savePlan(testPlan())
        val viewModel = viewModel(FakePlanGenerator(), store)
        advanceUntilIdle()

        viewModel.openPlan(1L)
        advanceUntilIdle()
        assertEquals(1, viewModel.savedPlans.value.size)
        assertTrue(viewModel.grocery.value.hasPlan)

        viewModel.deletePlan(1L)
        advanceUntilIdle()

        assertTrue(store.saved.isEmpty())
        assertTrue(viewModel.savedPlans.value.isEmpty())
        assertFalse(viewModel.grocery.value.hasPlan)
    }
}

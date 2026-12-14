package com.platewise.app.ui.planner

import com.platewise.app.FakePlanGenerator
import com.platewise.app.FakePlanStore
import com.platewise.app.FakeSettingsStore
import com.platewise.app.data.local.UserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlannerViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun viewModel(settings: FakeSettingsStore) =
        PlateWiseViewModel(settings, FakePlanGenerator(), FakePlanStore())

    @Test
    fun `defaults are empty and generate is disabled`() = runTest(dispatcher) {
        val viewModel = viewModel(FakeSettingsStore())
        advanceUntilIdle()

        val state = viewModel.planner.value
        assertTrue(state.settingsLoaded)
        assertEquals("", state.budgetDigits)
        assertEquals(7, state.days)
        assertEquals(1, state.people)
        assertEquals("", state.avoidFoods)
        assertFalse(state.canGenerate)
        assertNull(state.helperText)
    }

    @Test
    fun `last settings are loaded from storage`() = runTest(dispatcher) {
        val store = FakeSettingsStore(
            UserSettings(lastBudgetPhp = 2_500, days = 14, people = 3, avoidFoods = "pork"),
        )
        val viewModel = viewModel(store)
        advanceUntilIdle()

        val state = viewModel.planner.value
        assertEquals("2500", state.budgetDigits)
        assertEquals(2_500, state.budgetPhp)
        assertEquals(14, state.days)
        assertEquals(3, state.people)
        assertEquals("pork", state.avoidFoods)
        assertTrue(state.canGenerate)
    }

    @Test
    fun `preset fills the budget and custom typing deselects it`() = runTest(dispatcher) {
        val viewModel = viewModel(FakeSettingsStore())
        advanceUntilIdle()

        viewModel.selectPreset(1_000)
        assertEquals("1000", viewModel.planner.value.budgetDigits)
        assertEquals(1_000, viewModel.planner.value.selectedPresetPhp)

        viewModel.onBudgetChanged("1,250")
        val custom = viewModel.planner.value
        assertEquals("1250", custom.budgetDigits)
        assertEquals(1_250, custom.budgetPhp)
        assertNull(custom.selectedPresetPhp)
    }

    @Test
    fun `budget input strips separators and leading zeros`() = runTest(dispatcher) {
        val viewModel = viewModel(FakeSettingsStore())
        advanceUntilIdle()

        viewModel.onBudgetChanged("₱00,1,250")
        assertEquals("1250", viewModel.planner.value.budgetDigits)

        viewModel.onBudgetChanged("0")
        assertEquals("0", viewModel.planner.value.budgetDigits)

        viewModel.onBudgetChanged("")
        assertEquals("", viewModel.planner.value.budgetDigits)
    }

    @Test
    fun `budget steppers move by one hundred and stop at zero`() = runTest(dispatcher) {
        val viewModel = viewModel(FakeSettingsStore())
        advanceUntilIdle()

        viewModel.adjustBudget(100)
        assertEquals("100", viewModel.planner.value.budgetDigits)

        viewModel.adjustBudget(-100)
        assertEquals("0", viewModel.planner.value.budgetDigits)

        viewModel.adjustBudget(-100)
        assertEquals("0", viewModel.planner.value.budgetDigits)

        viewModel.adjustBudget(350)
        assertEquals("350", viewModel.planner.value.budgetDigits)
    }

    @Test
    fun `days only accept seven fourteen or thirty`() = runTest(dispatcher) {
        val viewModel = viewModel(FakeSettingsStore())
        advanceUntilIdle()

        viewModel.selectDays(30)
        assertEquals(30, viewModel.planner.value.days)

        viewModel.selectDays(21)
        assertEquals(30, viewModel.planner.value.days)
    }

    @Test
    fun `people stay between one and ten`() = runTest(dispatcher) {
        val viewModel = viewModel(FakeSettingsStore())
        advanceUntilIdle()

        viewModel.adjustPeople(9)
        assertEquals(10, viewModel.planner.value.people)
        assertFalse(viewModel.planner.value.canIncreasePeople)

        viewModel.adjustPeople(1)
        assertEquals(10, viewModel.planner.value.people)

        viewModel.adjustPeople(-20)
        assertEquals(1, viewModel.planner.value.people)
        assertFalse(viewModel.planner.value.canDecreasePeople)
    }

    @Test
    fun `helper text uses per person per day math`() = runTest(dispatcher) {
        val viewModel = viewModel(FakeSettingsStore())
        advanceUntilIdle()

        viewModel.onBudgetChanged("1000")
        viewModel.selectDays(7)
        viewModel.adjustPeople(1) // 2 people

        val state = viewModel.planner.value
        assertEquals(71, state.perPersonPerDayPhp)
        assertEquals("≈ ₱71 per day for 7 days", state.helperText)
        assertFalse(state.showLowBudgetNote)
    }

    @Test
    fun `low budget note appears below twenty per person per day`() = runTest(dispatcher) {
        val viewModel = viewModel(FakeSettingsStore())
        advanceUntilIdle()

        viewModel.onBudgetChanged("500")
        viewModel.selectDays(30)

        val state = viewModel.planner.value
        assertEquals(16, state.perPersonPerDayPhp)
        assertTrue(state.showLowBudgetNote)

        viewModel.onBudgetChanged("1000")
        viewModel.selectDays(7)
        assertFalse(viewModel.planner.value.showLowBudgetNote)
    }

    @Test
    fun `budget has no product maximum but never overflows Int`() = runTest(dispatcher) {
        val viewModel = viewModel(FakeSettingsStore())
        advanceUntilIdle()

        viewModel.onBudgetChanged("500")
        viewModel.onBudgetChanged("2147483648") // One over Int.MAX_VALUE
        assertEquals("500", viewModel.planner.value.budgetDigits)

        viewModel.onBudgetChanged("2147483647")
        assertEquals(Int.MAX_VALUE, viewModel.planner.value.budgetPhp)

        // Adding to the largest value stays at the largest value instead of wrapping.
        viewModel.adjustBudget(100)
        assertEquals(Int.MAX_VALUE, viewModel.planner.value.budgetPhp)
    }

    @Test
    fun `generate is enabled only for a real amount`() = runTest(dispatcher) {
        val viewModel = viewModel(FakeSettingsStore())
        advanceUntilIdle()

        assertFalse(viewModel.planner.value.canGenerate)

        viewModel.onBudgetChanged("0")
        assertFalse(viewModel.planner.value.canGenerate)

        viewModel.onBudgetChanged("550")
        assertTrue(viewModel.planner.value.canGenerate)
        assertNull(viewModel.planner.value.selectedPresetPhp)

        viewModel.clearBudget()
        assertFalse(viewModel.planner.value.canGenerate)
        assertEquals("", viewModel.planner.value.budgetDigits)
    }

    @Test
    fun `edits are saved after the debounce`() = runTest(dispatcher) {
        val store = FakeSettingsStore()
        val viewModel = viewModel(store)
        advanceUntilIdle()

        viewModel.onBudgetChanged("800")
        viewModel.selectDays(14)
        viewModel.adjustPeople(1)
        viewModel.onAvoidChanged("shrimp")

        // The debounce collapses the four edits into one write.
        advanceTimeBy(300)
        runCurrent()

        val saved = store.saves.single()
        assertEquals(800, saved.lastBudgetPhp)
        assertEquals(14, saved.days)
        assertEquals(2, saved.people)
        assertEquals("shrimp", saved.avoidFoods)
    }

    @Test
    fun `typing before the first read wins and is saved`() = runTest(dispatcher) {
        val store = FakeSettingsStore(
            UserSettings(lastBudgetPhp = 2_500, days = 14, people = 3, avoidFoods = "pork"),
        )
        val viewModel = viewModel(store)

        // The disk read has not run yet.
        viewModel.onBudgetChanged("750")
        advanceUntilIdle()

        val state = viewModel.planner.value
        assertTrue(state.settingsLoaded)
        assertEquals("750", state.budgetDigits)
        assertEquals(7, state.days)
        assertEquals(1, state.people)

        // The typed value is written back instead of being lost.
        assertEquals(750, store.saves.single().lastBudgetPhp)
    }
}

package com.platewise.app.ui.plan

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.platewise.app.domain.calculateBudgetSummary
import com.platewise.app.domain.model.Plan
import com.platewise.app.testPlan
import com.platewise.app.ui.theme.PlateGreen
import com.platewise.app.ui.theme.PlateRed
import com.platewise.app.ui.theme.PlateWiseTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Compose-level checks for the Result screen. Totals and persistence are already
 * covered by [com.platewise.app.ui.planner.GenerationViewModelTest]; here we check
 * what the user actually sees and taps.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ResultScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private fun show(
        plan: Plan?,
        isDemo: Boolean = false,
        onSelectDay: (Int) -> Unit = {},
    ) {
        compose.setContent {
            PlateWiseTheme {
                ResultScreen(
                    plan = plan,
                    selectedDay = plan?.dayPlans?.firstOrNull()?.day,
                    isLoading = false,
                    isDemo = isDemo,
                    onSelectDay = onSelectDay,
                    onOpenSwap = { _, _ -> },
                    onOpenRecipe = { _, _ -> },
                    onOpenDemo = {},
                )
            }
        }
    }

    @Test
    fun `budget meter shows spent of budget used`() {
        show(testPlan(budgetPhp = 1_000))

        compose.onNodeWithText("₱370 of ₱1,000 used").assertIsDisplayed()
        compose.onNodeWithText("₱630 left").assertIsDisplayed()
    }

    @Test
    fun `meter turns red only after the plan goes over budget`() {
        val over = testPlan(budgetPhp = 300)
        val under = testPlan(budgetPhp = 1_000)

        assertEquals(PlateRed, budgetMeterColor(calculateBudgetSummary(over)))
        assertEquals(PlateGreen, budgetMeterColor(calculateBudgetSummary(under)))

        show(over)
        compose.onNodeWithText("₱370 of ₱300 used").assertIsDisplayed()
        compose.onNodeWithText("Over by ₱70").assertIsDisplayed()
        compose.onNodeWithText(
            "This plan is ₱70 over budget. Swap a meal to bring it down.",
        ).assertIsDisplayed()
    }

    @Test
    fun `backup model note is shown only when the flag is set`() {
        show(testPlan().copy(usedFallback = true))
        compose.onNodeWithTag(BackupNoteTag).assertIsDisplayed()
        compose.onNodeWithText("Used backup model").assertIsDisplayed()
    }

    @Test
    fun `backup model note is absent for a normal plan`() {
        show(testPlan())
        compose.onNodeWithTag(BackupNoteTag).assertDoesNotExist()
        compose.onNodeWithText("Used backup model").assertDoesNotExist()
    }

    @Test
    fun `warning text from the plan is shown in the banner`() {
        show(testPlan().copy(warning = "Some meals repeat this week."))

        compose.onNodeWithText("Some meals repeat this week.").assertIsDisplayed()
    }

    @Test
    fun `tapping a day chip changes the meals shown`() {
        val plan = testPlan()
        compose.setContent {
            var selectedDay by remember { mutableIntStateOf(1) }
            PlateWiseTheme {
                ResultScreen(
                    plan = plan,
                    selectedDay = selectedDay,
                    isLoading = false,
                    isDemo = false,
                    onSelectDay = { selectedDay = it },
                    onOpenSwap = { _, _ -> },
                    onOpenRecipe = { _, _ -> },
                    onOpenDemo = {},
                )
            }
        }

        compose.onNodeWithTag(mealCardTag(1, "breakfast")).assertIsDisplayed()
        compose.onNodeWithText("Tapsilog").assertIsDisplayed()

        compose.onNodeWithTag(dayChipTag(2)).performClick()

        compose.onNodeWithTag(mealCardTag(2, "breakfast")).assertIsDisplayed()
        compose.onNodeWithText("Pandesal with Egg").assertIsDisplayed()
        compose.onNodeWithTag(mealCardTag(1, "breakfast")).assertDoesNotExist()
    }

    @Test
    fun `demo badge appears only for the demo plan`() {
        show(testPlan(), isDemo = true)
        compose.onNodeWithTag(DemoBadgeTag).assertIsDisplayed()
        compose.onNodeWithText("DEMO").assertIsDisplayed()
        compose.onNodeWithText("Sample plan").assertIsDisplayed()
    }

    @Test
    fun `normal plan has no demo badge`() {
        show(testPlan())
        compose.onNodeWithTag(DemoBadgeTag).assertDoesNotExist()
        compose.onNodeWithText("DEMO").assertDoesNotExist()
    }
}

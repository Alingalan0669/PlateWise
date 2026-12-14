package com.platewise.app.ui.saved

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.platewise.app.data.FavoriteRecipe
import com.platewise.app.data.PlanSummary
import com.platewise.app.domain.model.RecipeSteps
import com.platewise.app.ui.theme.PlateWiseTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class SavedScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private val plan = PlanSummary(
        id = 7L,
        title = "7-day meal plan",
        budgetPhp = 1_500,
        days = 7,
        people = 2,
        createdAt = 1_700_000_000_000L,
    )

    private val favorite = FavoriteRecipe(
        recipe = RecipeSteps(
            dish = "Chicken Adobo",
            cookTimeMinutes = 35,
            steps = listOf("Marinate.", "Simmer.", "Serve."),
        ),
        planId = 7L,
    )

    private fun show(
        plans: List<PlanSummary> = listOf(plan),
        favorites: List<FavoriteRecipe> = listOf(favorite),
        onOpenPlan: (Long) -> Unit = {},
        onDeletePlan: (Long) -> Unit = {},
        onOpenFavorite: (String) -> Unit = {},
    ) {
        compose.setContent {
            PlateWiseTheme {
                SavedScreen(
                    plans = plans,
                    favorites = favorites,
                    onOpenPlan = onOpenPlan,
                    onDeletePlan = onDeletePlan,
                    onOpenFavorite = onOpenFavorite,
                    onOpenPlanner = {},
                )
            }
        }
    }

    @Test
    fun `saved plan shows its budget and opens the real id`() {
        var opened: Long? = null
        show(onOpenPlan = { opened = it })

        compose.onNodeWithText("7-day meal plan").assertIsDisplayed()
        compose.onNodeWithText("₱1,500").assertIsDisplayed()
        compose.onNodeWithTag(savedPlanTag(7L)).performClick()

        compose.runOnIdle { assertEquals(7L, opened) }
    }

    @Test
    fun `delete needs the in-UI confirmation`() {
        var deleted: Long? = null
        show(onDeletePlan = { deleted = it })

        compose.onNodeWithTag(savedDeleteTag(7L)).performClick()
        compose.onNodeWithText("Delete this plan?").assertExists()
        compose.runOnIdle { assertTrue(deleted == null) }

        compose.onNodeWithTag(savedConfirmDeleteTag(7L)).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(7L, deleted) }
    }

    @Test
    fun `keep closes the confirmation without deleting`() {
        var deleted: Long? = null
        show(onDeletePlan = { deleted = it })

        compose.onNodeWithTag(savedDeleteTag(7L)).performClick()
        compose.onNodeWithTag(savedCancelDeleteTag(7L)).performScrollTo().performClick()

        compose.runOnIdle { assertTrue(deleted == null) }
        compose.onNodeWithText("Delete this plan?").assertDoesNotExist()
    }

    @Test
    fun `favourite recipe opens the cached recipe`() {
        var opened: String? = null
        show(onOpenFavorite = { opened = it })

        compose.onNodeWithTag(savedFavoriteTag("Chicken Adobo")).performScrollTo().performClick()

        compose.runOnIdle { assertEquals("Chicken Adobo", opened) }
    }

    @Test
    fun `both sections show an empty state`() {
        show(plans = emptyList(), favorites = emptyList())

        compose.onNodeWithTag(SavedPlansEmptyTag).assertIsDisplayed()
        compose.onNodeWithText("No saved plans yet").assertIsDisplayed()
        compose.onNodeWithTag(SavedFavoritesEmptyTag).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("No saved recipes yet").assertIsDisplayed()
    }
}

package com.platewise.app.ui.recipe

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.platewise.app.data.remote.GeminiError
import com.platewise.app.data.remote.GeminiErrorKind
import com.platewise.app.domain.model.Ingredient
import com.platewise.app.ui.theme.PlateWiseTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class RecipeScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private fun show(
        state: RecipeUiState,
        onRetry: () -> Unit = {},
        onToggleStep: (Int) -> Unit = {},
        onToggleFavorite: () -> Unit = {},
    ) {
        compose.setContent {
            PlateWiseTheme {
                RecipeScreen(
                    state = state,
                    onBack = {},
                    onRetry = onRetry,
                    onToggleStep = onToggleStep,
                    onToggleFavorite = onToggleFavorite,
                )
            }
        }
    }

    private fun recipe(steps: List<String> = emptyList()): RecipeUiState = RecipeUiState(
        planId = 1L,
        day = 1,
        mealType = "lunch",
        dish = "Chicken Adobo",
        costPhp = 85,
        servings = 2,
        ingredients = listOf(
            Ingredient("Chicken", "500g", "Protein", 60),
            Ingredient("Soy sauce", "3 tbsp", "Pantry", 8),
        ),
        steps = steps,
        cookTimeMinutes = 35,
        isLoading = false,
    )

    @Test
    fun `typed steps error shows the Retry action`() {
        var retries = 0
        show(
            recipe().copy(
                error = GeminiError(GeminiErrorKind.OFFLINE, "You appear to be offline."),
            ),
            onRetry = { retries++ },
        )

        compose.onNodeWithTag(RecipeErrorTag).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("You appear to be offline.").assertIsDisplayed()
        compose.onNodeWithTag(RecipeRetryTag).performScrollTo().performClick()

        compose.runOnIdle { assertEquals(1, retries) }
    }

    @Test
    fun `tapping a step asks the ViewModel to toggle it`() {
        var toggled: Int? = null
        show(recipe(steps = listOf("Marinate.", "Simmer.", "Serve.")), onToggleStep = { toggled = it })

        compose.onNodeWithTag(recipeStepTag(1)).performScrollTo().performClick()

        compose.runOnIdle { assertEquals(1, toggled) }
    }

    @Test
    fun `done steps show a check mark`() {
        show(
            recipe(steps = listOf("Marinate.", "Simmer."))
                .copy(doneSteps = setOf(0)),
        )

        compose.onNodeWithTag(recipeStepTag(0)).performScrollTo()
        compose.onNodeWithContentDescription("Done").assertIsDisplayed()
    }

    @Test
    fun `save recipe button toggles the heart`() {
        var toggles = 0
        show(
            recipe(steps = listOf("Marinate.", "Simmer.")),
            onToggleFavorite = { toggles++ },
        )

        compose.onNodeWithText("Save Recipe").assertIsDisplayed()
        compose.onNodeWithTag(RecipeFavoriteTag).performClick()

        compose.runOnIdle { assertEquals(1, toggles) }
    }

    @Test
    fun `empty recipe state explains that the dish is missing`() {
        show(RecipeUiState(isLoading = false))

        compose.onNodeWithText("Recipe not found").performScrollTo().assertIsDisplayed()
    }
}

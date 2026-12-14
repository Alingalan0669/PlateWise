package com.platewise.app.ui.recipe

import com.platewise.app.data.remote.GeminiError
import com.platewise.app.domain.model.Ingredient

/**
 * Everything the Recipe screen shows. The plan and its selected option give the
 * dish, cost, servings and ingredients; the STEPS result adds cooking time and
 * numbered steps. [doneSteps] is not persisted, so ticking a step lasts only for
 * the current visit.
 */
data class RecipeUiState(
    val planId: Long? = null,
    val day: Int? = null,
    val mealType: String = "",
    val dish: String = "",
    val costPhp: Int = 0,
    val servings: Int = 1,
    val ingredients: List<Ingredient> = emptyList(),
    val steps: List<String> = emptyList(),
    val cookTimeMinutes: Int = 0,
    val doneSteps: Set<Int> = emptySet(),
    val isFavorite: Boolean = false,
    val isLoading: Boolean = false,
    val error: GeminiError? = null,
    /** Demo recipes are read-only and never call Gemini or save a favourite. */
    val isDemo: Boolean = false,
) {
    /** The plan or the selected dish could not be found. */
    val isMissing: Boolean get() = dish.isBlank() && !isLoading && error == null

    val hasSteps: Boolean get() = steps.isNotEmpty()
}

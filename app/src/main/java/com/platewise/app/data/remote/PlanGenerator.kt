package com.platewise.app.data.remote

import com.platewise.app.domain.model.GeneratedPlan
import com.platewise.app.domain.model.RecipeSteps

/**
 * The two Gemini calls the app needs. [GeminiClient] is the real
 * implementation; ViewModel tests use a fake so no test ever touches the network.
 */
interface PlanGenerator {
    suspend fun generatePlan(
        weekBudgetPhp: Int,
        startDay: Int,
        daysInChunk: Int,
        people: Int,
        avoid: String,
        stricterBudget: Boolean = false,
    ): GeminiResult<GeneratedPlan>

    suspend fun generateSteps(
        dish: String,
        servings: Int,
        ingredients: String,
    ): GeminiResult<RecipeSteps>
}

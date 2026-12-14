package com.platewise.app.data.remote

import com.platewise.app.domain.model.DayPlan
import com.platewise.app.domain.model.DishOption
import com.platewise.app.domain.model.GeneratedPlan
import com.platewise.app.domain.model.Ingredient
import com.platewise.app.domain.model.Meal
import com.platewise.app.domain.model.RecipeSteps
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

/**
 * Pure JSON parsing, separated from networking so it can be unit tested
 * without calling the real Gemini API.
 */
object GeminiJsonParser {

    private val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    /** Joins every text part of the first candidate. */
    fun extractText(response: GeminiResponse): String =
        response.candidates
            ?.firstOrNull()
            ?.content
            ?.parts
            ?.mapNotNull { it.text }
            ?.joinToString("")
            .orEmpty()

    fun parsePlan(rawText: String, finishReason: String? = null): GeminiResult<GeneratedPlan> {
        if (finishReason == "MAX_TOKENS") {
            return GeminiResult.Failure(GeminiError(GeminiErrorKind.TRUNCATED))
        }

        val payload = decode(rawText)
            ?: return GeminiResult.Failure(GeminiError(GeminiErrorKind.INVALID_JSON))

        val days = payload.days.orEmpty()
            .filter { day -> day.meals.any { meal -> meal.options.any { it.dish.isNotBlank() } } }
            .map { day ->
                DayPlan(
                    day = day.day,
                    meals = day.meals
                        .filter { meal -> meal.options.any { it.dish.isNotBlank() } }
                        .map { meal ->
                            Meal(
                                type = meal.type.trim().lowercase(),
                                options = meal.options
                                    .filter { it.dish.isNotBlank() }
                                    .map { option ->
                                        DishOption(
                                            dish = option.dish.trim(),
                                            estCostPhp = option.estCostPhp.coerceAtLeast(0),
                                            ingredients = option.ingredients
                                                .filter { it.item.isNotBlank() }
                                                .take(5)
                                                .map { ingredient ->
                                                    Ingredient(
                                                        item = ingredient.item.trim(),
                                                        qty = ingredient.qty.trim(),
                                                        category = ingredient.category.trim()
                                                            .ifBlank { "Other" },
                                                        estPricePhp = ingredient.estPricePhp
                                                            .coerceAtLeast(0),
                                                    )
                                                },
                                        )
                                    },
                            )
                        },
                )
            }

        if (days.isEmpty()) {
            val warning = payload.warning?.trim()?.takeIf { it.isNotEmpty() }
            return if (warning != null) {
                GeminiResult.Failure(
                    GeminiError(GeminiErrorKind.WARNING_ONLY, warning),
                )
            } else {
                GeminiResult.Failure(GeminiError(GeminiErrorKind.INVALID_JSON))
            }
        }

        return GeminiResult.Success(
            GeneratedPlan(
                warning = payload.warning?.trim()?.takeIf { it.isNotEmpty() },
                dayPlans = days,
            ),
        )
    }

    fun parseSteps(
        rawText: String,
        dish: String,
        finishReason: String? = null,
    ): GeminiResult<RecipeSteps> {
        if (finishReason == "MAX_TOKENS") {
            return GeminiResult.Failure(GeminiError(GeminiErrorKind.TRUNCATED))
        }

        val payload = decode(rawText)
            ?: return GeminiResult.Failure(GeminiError(GeminiErrorKind.INVALID_JSON))

        val steps = payload.steps.orEmpty()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(6)

        if (steps.isEmpty()) {
            val warning = payload.warning?.trim()?.takeIf { it.isNotEmpty() }
            return if (warning != null) {
                GeminiResult.Failure(
                    GeminiError(GeminiErrorKind.WARNING_ONLY, warning),
                )
            } else {
                GeminiResult.Failure(GeminiError(GeminiErrorKind.INVALID_JSON))
            }
        }

        return GeminiResult.Success(
            RecipeSteps(
                dish = dish,
                cookTimeMinutes = (payload.cookTimeMinutes ?: 0).coerceAtLeast(1),
                steps = steps,
            ),
        )
    }

    private fun decode(rawText: String): PlateWiseJson? {
        val cleaned = stripCodeFence(rawText)
        if (cleaned.isBlank()) return null
        return runCatching { json.decodeFromString<PlateWiseJson>(cleaned) }.getOrNull()
    }

    /** The instruction forbids markdown fences, but this makes parsing forgiving. */
    private fun stripCodeFence(rawText: String): String {
        var text = rawText.trim()
        if (!text.startsWith("```")) return text
        text = text.removePrefix("```json").removePrefix("```")
        text = text.removeSuffix("```")
        return text.trim()
    }
}

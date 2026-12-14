package com.platewise.app.data.remote

import kotlinx.serialization.Serializable

@Serializable
data class GeminiRequest(
    val contents: List<GeminiContent>,
    val systemInstruction: GeminiContent? = null,
    val generationConfig: GeminiGenerationConfig,
)

@Serializable
data class GeminiContent(
    val parts: List<GeminiPart>,
    val role: String? = null,
)

@Serializable
data class GeminiPart(
    val text: String,
)

/**
 * Only the fields PlateWise uses. There is deliberately no response schema:
 * the system instruction already describes the JSON shape.
 */
@Serializable
data class GeminiGenerationConfig(
    val maxOutputTokens: Int,
    val responseMimeType: String = "application/json",
)

@Serializable
data class GeminiResponse(
    val candidates: List<GeminiCandidate>? = null,
    val promptFeedback: GeminiPromptFeedback? = null,
)

@Serializable
data class GeminiCandidate(
    val content: GeminiContent? = null,
    val finishReason: String? = null,
)

@Serializable
data class GeminiPromptFeedback(
    val blockReason: String? = null,
)

// JSON shape produced by the model. Every field is nullable because a
// warning-only answer has no days, and a PLAN answer has no steps.
@Serializable
data class PlateWiseJson(
    val warning: String? = null,
    val days: List<JsonDay>? = null,
    @kotlinx.serialization.SerialName("cook_time_minutes")
    val cookTimeMinutes: Int? = null,
    val steps: List<String>? = null,
)

@Serializable
data class JsonDay(
    val day: Int,
    val meals: List<JsonMeal> = emptyList(),
)

@Serializable
data class JsonMeal(
    val type: String = "",
    val options: List<JsonDishOption> = emptyList(),
)

@Serializable
data class JsonDishOption(
    val dish: String = "",
    @kotlinx.serialization.SerialName("est_cost_php")
    val estCostPhp: Int = 0,
    val ingredients: List<JsonIngredient> = emptyList(),
)

@Serializable
data class JsonIngredient(
    val item: String = "",
    val qty: String = "",
    val category: String = "Other",
    @kotlinx.serialization.SerialName("est_price_php")
    val estPricePhp: Int = 0,
)

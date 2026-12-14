package com.platewise.app.data.remote

/** User-facing reason a Gemini call failed. */
enum class GeminiErrorKind {
    MISSING_KEY,
    OFFLINE,
    TIMEOUT,
    BUSY,
    INVALID_JSON,
    TRUNCATED,
    WARNING_ONLY,
    BLOCKED,
    UNKNOWN,
}

fun GeminiErrorKind.defaultMessage(): String = when (this) {
    GeminiErrorKind.MISSING_KEY ->
        "No API key found. Add GEMINI_API_KEY to local.properties and rebuild the app."
    GeminiErrorKind.OFFLINE ->
        "You appear to be offline. Check your internet connection and try again."
    GeminiErrorKind.TIMEOUT ->
        "The request took too long. Please try again."
    GeminiErrorKind.BUSY ->
        "Gemini is busy right now. Please try again in a moment."
    GeminiErrorKind.INVALID_JSON ->
        "PlateWise could not read the response. Please try again."
    GeminiErrorKind.TRUNCATED ->
        "The response was cut off before it finished. Please try again."
    GeminiErrorKind.WARNING_ONLY ->
        "PlateWise could not build a plan from those details."
    GeminiErrorKind.BLOCKED ->
        "PlateWise could not help with that request. Try different details."
    GeminiErrorKind.UNKNOWN ->
        "Something went wrong. Please try again."
}

data class GeminiError(
    val kind: GeminiErrorKind,
    val message: String = kind.defaultMessage(),
)

sealed interface GeminiResult<out T> {
    /**
     * [usedFallback] is true when the primary model stayed busy or timed out and
     * the request succeeded with [GEMINI_FALLBACK_MODEL_ID] instead. The UI can show
     * a small "Used backup model" note when this is true.
     */
    data class Success<T>(
        val value: T,
        val usedFallback: Boolean = false,
    ) : GeminiResult<T>

    data class Failure(val error: GeminiError) : GeminiResult<Nothing>
}

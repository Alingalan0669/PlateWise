package com.platewise.app.data.remote

import com.platewise.app.BuildConfig
import com.platewise.app.domain.model.GeneratedPlan
import com.platewise.app.domain.model.RecipeSteps
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import retrofit2.HttpException
import java.io.IOException
import java.net.SocketTimeoutException

/**
 * REST client for the two Gemini calls.
 *
 * The API key comes from BuildConfig (build time, from local.properties) and is
 * only sent in the x-goog-api-key header. It is never logged.
 */
class GeminiClient(
    private val api: GeminiApi = GeminiApiFactory.create(),
    private val apiKey: String = BuildConfig.GEMINI_API_KEY,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : PlanGenerator {

    override suspend fun generatePlan(
        weekBudgetPhp: Int,
        startDay: Int,
        daysInChunk: Int,
        people: Int,
        avoid: String,
        stricterBudget: Boolean,
    ): GeminiResult<GeneratedPlan> {
        if (apiKey.isBlank()) {
            return GeminiResult.Failure(GeminiError(GeminiErrorKind.MISSING_KEY))
        }

        val prompt = buildPlanPrompt(
            weekBudgetPhp = weekBudgetPhp,
            startDay = startDay,
            daysInChunk = daysInChunk,
            people = people,
            avoid = avoid,
            stricterBudget = stricterBudget,
        )

        return withContext(ioDispatcher) {
            callWithRetries(prompt, GEMINI_PLAN_MAX_OUTPUT_TOKENS) { text, finishReason ->
                GeminiJsonParser.parsePlan(text, finishReason)
            }
        }
    }

    override suspend fun generateSteps(
        dish: String,
        servings: Int,
        ingredients: String,
    ): GeminiResult<RecipeSteps> {
        if (apiKey.isBlank()) {
            return GeminiResult.Failure(GeminiError(GeminiErrorKind.MISSING_KEY))
        }

        val prompt = buildStepsPrompt(dish, servings, ingredients)
        return withContext(ioDispatcher) {
            callWithRetries(prompt, GEMINI_STEPS_MAX_OUTPUT_TOKENS) { text, finishReason ->
                GeminiJsonParser.parseSteps(text, dish, finishReason)
            }
        }
    }

    private suspend fun <T> callWithRetries(
        prompt: String,
        maxOutputTokens: Int,
        parse: (String, String?) -> GeminiResult<T>,
    ): GeminiResult<T> {
        val request = GeminiRequest(
            contents = listOf(
                GeminiContent(
                    parts = listOf(GeminiPart(prompt)),
                    role = "user",
                ),
            ),
            systemInstruction = GeminiContent(
                parts = listOf(GeminiPart(PLATEWISE_SYSTEM_INSTRUCTION)),
            ),
            generationConfig = GeminiGenerationConfig(maxOutputTokens = maxOutputTokens),
        )

        var result = execute(GEMINI_MODEL_ID, request)

        // 429 / 503: wait a moment and retry the same model once.
        if (result is GeminiResult.Failure && result.error.kind == GeminiErrorKind.BUSY) {
            delay(GEMINI_BUSY_RETRY_DELAY_MS)
            result = execute(GEMINI_MODEL_ID, request)
        }

        // If the main model is still busy or timed out, try the fallback model.
        var usedFallback = false
        if (result is GeminiResult.Failure &&
            (result.error.kind == GeminiErrorKind.BUSY ||
                result.error.kind == GeminiErrorKind.TIMEOUT)
        ) {
            usedFallback = true
            result = execute(GEMINI_FALLBACK_MODEL_ID, request)
        }

        return when (result) {
            is GeminiResult.Success -> when (val parsed = parseResponse(result.value, parse)) {
                is GeminiResult.Success -> parsed.copy(usedFallback = usedFallback)
                is GeminiResult.Failure -> parsed
            }
            is GeminiResult.Failure -> result
        }
    }

    private fun <T> parseResponse(
        response: GeminiResponse,
        parse: (String, String?) -> GeminiResult<T>,
    ): GeminiResult<T> {
        val candidate = response.candidates?.firstOrNull()
            ?: return if (response.promptFeedback?.blockReason != null) {
                GeminiResult.Failure(GeminiError(GeminiErrorKind.BLOCKED))
            } else {
                GeminiResult.Failure(GeminiError(GeminiErrorKind.INVALID_JSON))
            }

        if (candidate.finishReason in BLOCKED_FINISH_REASONS) {
            return GeminiResult.Failure(GeminiError(GeminiErrorKind.BLOCKED))
        }

        val text = GeminiJsonParser.extractText(response)
        if (text.isBlank()) {
            return GeminiResult.Failure(GeminiError(GeminiErrorKind.INVALID_JSON))
        }

        return parse(text, candidate.finishReason)
    }

    private suspend fun execute(
        modelId: String,
        request: GeminiRequest,
    ): GeminiResult<GeminiResponse> = try {
        val response = withTimeout(GEMINI_TIMEOUT_MS) {
            api.generateContent(GeminiApiFactory.endpoint(modelId), apiKey, request)
        }
        GeminiResult.Success(response)
    } catch (e: TimeoutCancellationException) {
        GeminiResult.Failure(GeminiError(GeminiErrorKind.TIMEOUT))
    } catch (e: HttpException) {
        when (e.code()) {
            429, 503 -> GeminiResult.Failure(GeminiError(GeminiErrorKind.BUSY))
            else -> GeminiResult.Failure(
                GeminiError(GeminiErrorKind.UNKNOWN, "Gemini returned HTTP ${e.code()}."),
            )
        }
    } catch (e: SocketTimeoutException) {
        GeminiResult.Failure(GeminiError(GeminiErrorKind.TIMEOUT))
    } catch (e: IOException) {
        GeminiResult.Failure(GeminiError(GeminiErrorKind.OFFLINE))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        GeminiResult.Failure(GeminiError(GeminiErrorKind.UNKNOWN))
    }

    private companion object {
        val BLOCKED_FINISH_REASONS = setOf(
            "SAFETY",
            "RECITATION",
            "BLOCKLIST",
            "PROHIBITED_CONTENT",
            "SPII",
        )
    }
}

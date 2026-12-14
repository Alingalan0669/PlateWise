package com.platewise.app.data.remote

import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Url
import java.util.concurrent.TimeUnit

// Model IDs live here only. Change these two lines to switch models.
const val GEMINI_MODEL_ID = "gemini-4-hydrogen"
const val GEMINI_FALLBACK_MODEL_ID = "gemini-3.5-flash"

const val GEMINI_PLAN_MAX_OUTPUT_TOKENS = 16_384
const val GEMINI_STEPS_MAX_OUTPUT_TOKENS = 4_096
const val GEMINI_TIMEOUT_MS = 60_000L
const val GEMINI_BUSY_RETRY_DELAY_MS = 1_200L

private const val GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/"
private const val GEMINI_RELATIVE_PATH = "v1beta/models/"

interface GeminiApi {
    @POST
    suspend fun generateContent(
        @Url url: String,
        @Header("x-goog-api-key") apiKey: String,
        @Body request: GeminiRequest,
    ): GeminiResponse
}

object GeminiApiFactory {

    fun endpoint(modelId: String = GEMINI_MODEL_ID): String =
        "$GEMINI_RELATIVE_PATH$modelId:generateContent"

    fun create(): GeminiApi {
        val json = Json {
            ignoreUnknownKeys = true
            explicitNulls = false
            // Keep responseMimeType in the body even though it has a default value.
            encodeDefaults = true
        }

        // No logging interceptor: request headers contain the API key.
        val client = OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(GEMINI_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .callTimeout(GEMINI_TIMEOUT_MS, TimeUnit.MILLISECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(GEMINI_BASE_URL)
            .client(client)
            .addConverterFactory(
                json.asConverterFactory("application/json".toMediaType()),
            )
            .build()
            .create(GeminiApi::class.java)
    }
}

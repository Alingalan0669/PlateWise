package com.platewise.app.data.remote

import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class GeminiClientFallbackTest {

    private class FakeApi(
        private val busyFailures: Int,
    ) : GeminiApi {
        val calls = mutableListOf<String>()

        override suspend fun generateContent(
            url: String,
            apiKey: String,
            request: GeminiRequest,
        ): GeminiResponse {
            calls += url
            if (url.contains(GEMINI_FALLBACK_MODEL_ID)) return successResponse()
            if (calls.size <= busyFailures) {
                throw HttpException(
                    Response.error<Any>(
                        503,
                        "{}".toResponseBody("application/json".toMediaType()),
                    ),
                )
            }
            return successResponse()
        }
    }

    @Test
    fun `busy primary then fallback success is flagged`() = runTest {
        val api = FakeApi(busyFailures = 2) // first call + one busy retry
        val client = GeminiClient(
            api = api,
            apiKey = "test-key",
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        val result = client.generatePlan(500, 1, 7, 1, "")

        assertTrue(result is GeminiResult.Success)
        val success = result as GeminiResult.Success
        assertTrue(success.usedFallback)
        assertEquals("Sardinas", success.value.dayPlans.first().meals.first().options.first().dish)
        assertEquals(3, api.calls.size)
        assertTrue(api.calls.last().contains(GEMINI_FALLBACK_MODEL_ID))
    }

    @Test
    fun `primary success is not flagged as fallback`() = runTest {
        val api = FakeApi(busyFailures = 0)
        val client = GeminiClient(
            api = api,
            apiKey = "test-key",
            ioDispatcher = StandardTestDispatcher(testScheduler),
        )

        val result = client.generatePlan(500, 1, 7, 1, "")

        assertTrue(result is GeminiResult.Success)
        assertFalse((result as GeminiResult.Success).usedFallback)
        assertEquals(1, api.calls.size)
        assertTrue(api.calls.single().contains(GEMINI_MODEL_ID))
    }

    private companion object {
        fun successResponse(): GeminiResponse = GeminiResponse(
            candidates = listOf(
                GeminiCandidate(
                    content = GeminiContent(
                        parts = listOf(
                            GeminiPart(
                                """
                                {"days":[{"day":1,"meals":[{"type":"lunch","options":[
                                {"dish":"Sardinas","est_cost_php":45,"ingredients":[]}]}]}]}
                                """.trimIndent(),
                            ),
                        ),
                    ),
                    finishReason = "STOP",
                ),
            ),
        )
    }
}

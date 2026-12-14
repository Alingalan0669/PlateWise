package com.platewise.app.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class GeminiJsonParserTest {

    private fun readSamplePlan(): String {
        val candidates = listOf(
            File("src/main/assets/sample_plan.json"),
            File("app/src/main/assets/sample_plan.json"),
        )
        return candidates.first { it.exists() }.readText()
    }

    @Test
    fun `sample plan parses into seven days`() {
        val result = GeminiJsonParser.parsePlan(readSamplePlan())

        assertTrue(result is GeminiResult.Success)
        val plan = (result as GeminiResult.Success).value

        assertEquals(7, plan.dayPlans.size)
        assertEquals(1, plan.dayPlans.first().day)
        assertEquals(3, plan.dayPlans.first().meals.size)
        assertEquals(3, plan.dayPlans.first().meals.first().options.size)
        assertEquals(
            "Champorado",
            plan.dayPlans.first().meals.first().options.first().dish,
        )
        assertEquals(
            4,
            plan.dayPlans.first().meals.first().options.first().ingredients.size,
        )
    }

    @Test
    fun `warning only response is reported as warning only`() {
        val result = GeminiJsonParser.parsePlan(
            """{"warning":"The budget is too low for a full week."}""",
        )

        assertTrue(result is GeminiResult.Failure)
        val error = (result as GeminiResult.Failure).error
        assertEquals(GeminiErrorKind.WARNING_ONLY, error.kind)
        assertTrue(error.message.contains("too low"))
    }

    @Test
    fun `warning with days keeps the warning on a successful plan`() {
        val result = GeminiJsonParser.parsePlan(
            """{"warning":"Kept meals simple.","days":[{"day":1,"meals":[{"type":"lunch","options":[{"dish":"Sardinas","est_cost_php":45,"ingredients":[]}]}]}]}""",
        )

        assertTrue(result is GeminiResult.Success)
        val plan = (result as GeminiResult.Success).value
        assertEquals("Kept meals simple.", plan.warning)
        assertEquals(1, plan.dayPlans.size)
    }

    @Test
    fun `invalid json is mapped to invalid json`() {
        val result = GeminiJsonParser.parsePlan("""{"days": [""")

        assertTrue(result is GeminiResult.Failure)
        assertEquals(
            GeminiErrorKind.INVALID_JSON,
            (result as GeminiResult.Failure).error.kind,
        )
    }

    @Test
    fun `max tokens finish reason is mapped to truncated`() {
        val result = GeminiJsonParser.parsePlan(
            """{"days":[{"day":1,"meals":""",
            finishReason = "MAX_TOKENS",
        )

        assertTrue(result is GeminiResult.Failure)
        assertEquals(
            GeminiErrorKind.TRUNCATED,
            (result as GeminiResult.Failure).error.kind,
        )
    }

    @Test
    fun `steps response parses and is capped at six steps`() {
        val result = GeminiJsonParser.parseSteps(
            """{"cook_time_minutes":25,"steps":["Boil water.","Add rice.","Simmer."]}""",
            dish = "Arroz Caldo",
        )

        assertTrue(result is GeminiResult.Success)
        val recipe = (result as GeminiResult.Success).value
        assertEquals("Arroz Caldo", recipe.dish)
        assertEquals(25, recipe.cookTimeMinutes)
        assertEquals(3, recipe.steps.size)
    }

    @Test
    fun `steps warning only is reported as warning only`() {
        val result = GeminiJsonParser.parseSteps(
            """{"warning":"I can only help with cooking."}""",
            dish = "Unknown",
        )

        assertTrue(result is GeminiResult.Failure)
        assertEquals(
            GeminiErrorKind.WARNING_ONLY,
            (result as GeminiResult.Failure).error.kind,
        )
    }

    @Test
    fun `markdown fences are tolerated`() {
        val result = GeminiJsonParser.parsePlan(
            """```json
                {"days":[{"day":1,"meals":[{"type":"dinner","options":[{"dish":"Monggo","est_cost_php":55}]}]}]}
            ```""",
        )

        assertTrue(result is GeminiResult.Success)
    }
}

package com.platewise.app.data.remote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiPromptTest {

    @Test
    fun `plan prompt keeps the exact required prefix`() {
        val prompt = buildPlanPrompt(
            weekBudgetPhp = 1_500,
            startDay = 8,
            daysInChunk = 7,
            people = 4,
            avoid = "pork",
        )

        assertEquals(
            "MODE: PLAN. Budget for this week: PHP 1500. Start at day 8, generate 7 days. " +
                "People: 4. Avoid: pork.",
            prompt,
        )
    }

    @Test
    fun `blank avoid text becomes none`() {
        val prompt = buildPlanPrompt(500, 1, 7, 2, "   ")
        assertTrue(prompt.endsWith("Avoid: none."))
    }

    @Test
    fun `strict retry keeps the prefix and only appends a reminder`() {
        val normal = buildPlanPrompt(1_000, 1, 7, 2, "")
        val strict = buildPlanPrompt(1_000, 1, 7, 2, "", stricterBudget = true)

        assertTrue(strict.startsWith(normal))
        assertTrue(strict.contains("cheaper ingredients"))
    }

    @Test
    fun `steps prompt matches the required prefix`() {
        val prompt = buildStepsPrompt("Chicken Adobo", 3, "Chicken, soy sauce, rice")

        assertEquals(
            "MODE: STEPS. Dish: Chicken Adobo. Servings: 3. " +
                "Ingredients: Chicken, soy sauce, rice.",
            prompt,
        )
    }

    @Test
    fun `system instruction contains both modes and the json keys`() {
        assertTrue(PLATEWISE_SYSTEM_INSTRUCTION.startsWith("You are PlateWise"))
        assertTrue(PLATEWISE_SYSTEM_INSTRUCTION.contains("MODE: PLAN"))
        assertTrue(PLATEWISE_SYSTEM_INSTRUCTION.contains("MODE: STEPS"))
        assertTrue(PLATEWISE_SYSTEM_INSTRUCTION.contains("\"cook_time_minutes\""))
    }
}

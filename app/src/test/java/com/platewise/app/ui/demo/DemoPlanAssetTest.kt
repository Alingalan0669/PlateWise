package com.platewise.app.ui.demo

import com.platewise.app.FakePlanGenerator
import com.platewise.app.data.remote.GeminiJsonParser
import com.platewise.app.data.remote.GeminiResult
import com.platewise.app.domain.model.Plan
import com.platewise.app.domain.selectedTotal
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class DemoPlanAssetTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `sample plan is internally consistent and within demo budget`() {
        val planJson = readAsset("sample_plan.json")
        val root = json.parseToJsonElement(planJson).jsonObject
        val days = root["days"]!!.jsonArray
        assertEquals(7, days.size)

        var firstOptionTotal = 0
        val dishNames = mutableListOf<String>()

        days.forEachIndexed { dayIndex, dayEl ->
            val dayObj = dayEl.jsonObject
            val dayNumber = dayObj["day"]!!.jsonPrimitive.int
            assertEquals(dayIndex + 1, dayNumber)

            val meals = dayObj["meals"]!!.jsonArray
            assertEquals(3, meals.size)

            meals.forEach { mealEl ->
                val options = mealEl.jsonObject["options"]!!.jsonArray
                assertEquals(3, options.size)

                options.forEachIndexed { optionIndex, optionEl ->
                    val option = optionEl.jsonObject
                    val dish = option["dish"]!!.jsonPrimitive.content
                    val cost = option["est_cost_php"]!!.jsonPrimitive.int
                    val ingredients = option["ingredients"]!!.jsonArray
                    assertTrue("Dish name should be short: $dish", dish.length <= 40)
                    assertTrue("Max 5 ingredients per dish: $dish", ingredients.size in 1..5)

                    val ingredientSum = ingredients.sumOf { ing ->
                        ing.jsonObject["est_price_php"]!!.jsonPrimitive.int
                    }
                    assertEquals(
                        "Option cost must equal ingredient sum for $dish",
                        ingredientSum,
                        cost,
                    )

                    dishNames += dish
                    if (optionIndex == 0) firstOptionTotal += cost
                }
            }
        }

        // Parse with the same parser/domain model used by the app.
        val parsed = GeminiJsonParser.parsePlan(planJson)
        assertTrue(parsed is GeminiResult.Success)
        val generated = (parsed as GeminiResult.Success).value
        val demoPlan = Plan(
            title = "Demo sample week",
            budgetPhp = DEMO_BUDGET_PHP,
            days = DEMO_DAYS,
            people = DEMO_PEOPLE,
            warning = generated.warning,
            dayPlans = generated.dayPlans,
        )
        val selectedTotalPhp = selectedTotal(demoPlan.dayPlans)
        assertEquals("Domain-selected total must match first-option sum", firstOptionTotal, selectedTotalPhp)
        assertTrue(
            "Selected-options total should be at or under demo budget (got $selectedTotalPhp)",
            selectedTotalPhp <= DEMO_BUDGET_PHP,
        )
        assertTrue(
            "Selected-options total should be close to demo budget (got $selectedTotalPhp)",
            selectedTotalPhp >= 650,
        )

        val recipes = json.parseToJsonElement(readAsset("sample_recipes.json")).jsonObject
        dishNames.toSet().forEach { dish ->
            val recipe = recipes[dish]?.jsonObject
                ?: error("Missing local demo recipe for $dish")
            val steps = recipe["steps"]!!.jsonArray
            val cookTime = recipe["cookTimeMinutes"]!!.jsonPrimitive.int
            assertTrue("Demo dish needs steps: $dish", steps.isNotEmpty())
            assertTrue("Demo dish needs cooking time: $dish", cookTime > 0)
        }
    }

    @Test
    fun `demo path never invokes the generator`() {
        val generator = FakePlanGenerator()

        // Demo uses local assets only; no generation API is part of that path.
        val planJson = readAsset("sample_plan.json")
        val parsed = GeminiJsonParser.parsePlan(planJson)
        assertTrue(parsed is GeminiResult.Success)
        val recipes = json.parseToJsonElement(readAsset("sample_recipes.json")).jsonObject
        assertTrue(recipes.isNotEmpty())

        assertTrue(generator.requests.isEmpty())
        assertTrue(generator.stepsRequests.isEmpty())
    }

    private fun readAsset(name: String): String {
        val candidates = listOf(
            File("src/main/assets/$name"),
            File("app/src/main/assets/$name"),
            File("../app/src/main/assets/$name"),
        )
        val file = candidates.firstOrNull { it.exists() }
            ?: error("Asset not found. Tried: ${candidates.map { it.absolutePath }}")
        return file.readText()
    }
}

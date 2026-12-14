package com.platewise.app.ui.demo

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.platewise.app.data.remote.GeminiJsonParser
import com.platewise.app.data.remote.GeminiResult
import com.platewise.app.domain.model.Plan
import com.platewise.app.domain.model.RecipeSteps
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Demo-only plan loaded from local assets. It is never used for a real result
 * and never calls Gemini; every screen that reads it must show a "DEMO" label.
 */
@Composable
fun rememberDemoPlan(): Plan? {
    val context = LocalContext.current
    return remember(context) { loadDemoPlan(context) }
}

fun loadDemoPlan(context: Context): Plan? = runCatching {
    val json = context.assets.open(DEMO_ASSET).bufferedReader().use { it.readText() }
    val generated = (GeminiJsonParser.parsePlan(json) as? GeminiResult.Success)?.value
    generated?.let {
        Plan(
            title = "Demo sample week",
            budgetPhp = DEMO_BUDGET_PHP,
            days = DEMO_DAYS,
            people = DEMO_PEOPLE,
            warning = it.warning,
            dayPlans = it.dayPlans,
        )
    }
}.getOrNull()

/** Local demo recipe steps. Offline only; no Gemini call and no cache write. */
fun loadDemoRecipe(context: Context, dish: String): RecipeSteps? = runCatching {
    val json = context.assets.open(DEMO_RECIPES_ASSET).bufferedReader().use { it.readText() }
    val root = Json.parseToJsonElement(json).jsonObject
    val entry = root[dish]?.jsonObject ?: return@runCatching null
    val steps = entry["steps"]?.jsonArray?.map { it.jsonPrimitive.content }.orEmpty()
    val cookTime = entry["cookTimeMinutes"]?.jsonPrimitive?.int ?: 0
    if (steps.isEmpty()) return@runCatching null
    RecipeSteps(dish = dish, cookTimeMinutes = cookTime, steps = steps)
}.getOrNull()

private const val DEMO_ASSET = "sample_plan.json"
private const val DEMO_RECIPES_ASSET = "sample_recipes.json"
const val DEMO_BUDGET_PHP = 700
const val DEMO_DAYS = 7
const val DEMO_PEOPLE = 1

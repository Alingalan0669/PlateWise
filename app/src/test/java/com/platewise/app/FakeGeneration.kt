package com.platewise.app

import com.platewise.app.data.FavoriteRecipe
import com.platewise.app.data.PlanStore
import com.platewise.app.data.PlanSummary
import com.platewise.app.data.local.SettingsStore
import com.platewise.app.data.local.UserSettings
import com.platewise.app.data.remote.GeminiResult
import com.platewise.app.data.remote.PlanGenerator
import com.platewise.app.domain.model.DayPlan
import com.platewise.app.domain.model.GeneratedPlan
import com.platewise.app.domain.model.Meal
import com.platewise.app.domain.model.Plan
import com.platewise.app.domain.model.RecipeSteps
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** One call to the fake Gemini boundary. */
internal data class GenerationRequest(
    val weekBudgetPhp: Int,
    val startDay: Int,
    val daysInChunk: Int,
    val people: Int,
    val avoid: String,
    val stricterBudget: Boolean,
)

/** One STEPS call to the fake Gemini boundary. */
internal data class StepsRequest(
    val dish: String,
    val servings: Int,
    val ingredients: String,
)

/**
 * Test double for [PlanGenerator]. Tests record every request and decide the
 * response, so the ViewModel never touches the network.
 */
internal class FakePlanGenerator(
    private var stepsHandler: suspend (StepsRequest) -> GeminiResult<RecipeSteps> = { request ->
        GeminiResult.Success(fakeSteps(request.dish))
    },
    private var handler: suspend (GenerationRequest) -> GeminiResult<GeneratedPlan> = { request ->
        GeminiResult.Success(generatedChunk(request.startDay, request.daysInChunk))
    },
) : PlanGenerator {

    val requests = mutableListOf<GenerationRequest>()
    val stepsRequests = mutableListOf<StepsRequest>()

    fun respondWith(block: suspend (GenerationRequest) -> GeminiResult<GeneratedPlan>) {
        handler = block
    }

    fun respondWithSteps(block: suspend (StepsRequest) -> GeminiResult<RecipeSteps>) {
        stepsHandler = block
    }

    override suspend fun generatePlan(
        weekBudgetPhp: Int,
        startDay: Int,
        daysInChunk: Int,
        people: Int,
        avoid: String,
        stricterBudget: Boolean,
    ): GeminiResult<GeneratedPlan> {
        val request = GenerationRequest(
            weekBudgetPhp = weekBudgetPhp,
            startDay = startDay,
            daysInChunk = daysInChunk,
            people = people,
            avoid = avoid,
            stricterBudget = stricterBudget,
        )
        requests += request
        return handler(request)
    }

    override suspend fun generateSteps(
        dish: String,
        servings: Int,
        ingredients: String,
    ): GeminiResult<RecipeSteps> {
        val request = StepsRequest(dish = dish, servings = servings, ingredients = ingredients)
        stepsRequests += request
        return stepsHandler(request)
    }
}

internal fun fakeSteps(dish: String): RecipeSteps = RecipeSteps(
    dish = dish,
    cookTimeMinutes = 25,
    steps = listOf("Prep the ingredients.", "Cook until tender.", "Serve warm."),
)

/** Every chunk gets three meals with three options; option 0 is selected. */
internal fun generatedChunk(
    startDay: Int,
    days: Int,
    costPerMeal: Int = 20,
    warning: String? = null,
): GeneratedPlan = GeneratedPlan(
    warning = warning,
    dayPlans = (0 until days).map { offset ->
        val day = startDay + offset
        DayPlan(
            day = day,
            meals = listOf(
                fakeMeal("breakfast", "Day $day breakfast", costPerMeal),
                fakeMeal("lunch", "Day $day lunch", costPerMeal),
                fakeMeal("dinner", "Day $day dinner", costPerMeal),
            ),
        )
    },
)

private fun fakeMeal(type: String, dish: String, costPerMeal: Int): Meal = Meal(
    type = type,
    options = listOf(
        com.platewise.app.domain.model.DishOption("$dish classic", costPerMeal),
        com.platewise.app.domain.model.DishOption("$dish special", costPerMeal + 10),
        com.platewise.app.domain.model.DishOption("$dish simple", costPerMeal - 5),
    ),
    selectedIndex = 0,
)

/** In-memory [PlanStore] that mimics the Room insert/update behaviour. */
internal class FakePlanStore : PlanStore {

    val saved = mutableListOf<Plan>()
    private val summaries = MutableStateFlow<List<PlanSummary>>(emptyList())
    private val cached = mutableMapOf<String, RecipeSteps>()
    private val favoriteRows = linkedMapOf<String, FavoriteRecipe>()
    val favoriteList = MutableStateFlow<List<FavoriteRecipe>>(emptyList())
    private var nextId = 1L

    override fun observePlanSummaries(): Flow<List<PlanSummary>> = summaries

    override suspend fun savePlan(plan: Plan): Plan {
        val ready = if (plan.id == 0L) plan.copy(id = nextId++) else plan
        saved.removeAll { it.id == ready.id }
        saved += ready
        publishSummaries()
        return ready
    }

    override suspend fun loadPlan(id: Long): Plan? = saved.lastOrNull { it.id == id }

    override suspend fun deletePlan(id: Long) {
        saved.removeAll { it.id == id }
        publishSummaries()
    }

    override fun observeFavorites(): Flow<List<FavoriteRecipe>> = favoriteList

    override suspend fun favoriteRecipe(dish: String): FavoriteRecipe? = favoriteRows[dish]

    override suspend fun cachedRecipe(dish: String): RecipeSteps? = cached[dish]

    override suspend fun cacheRecipe(recipe: RecipeSteps) {
        cached[recipe.dish] = recipe
    }

    override suspend fun setFavorite(recipe: RecipeSteps, planId: Long?, favorite: Boolean) {
        if (favorite) {
            favoriteRows[recipe.dish] = FavoriteRecipe(recipe = recipe, planId = planId)
        } else {
            favoriteRows.remove(recipe.dish)
        }
        favoriteList.value = favoriteRows.values.toList()
    }

    override suspend fun isFavorite(dish: String): Boolean = dish in favoriteRows

    private fun publishSummaries() {
        summaries.value = saved
            .sortedByDescending { it.createdAt }
            .map { row ->
                PlanSummary(
                    id = row.id,
                    title = row.title,
                    budgetPhp = row.budgetPhp,
                    days = row.days,
                    people = row.people,
                    createdAt = row.createdAt,
                )
            }
    }
}

internal class FakeSettingsStore(
    initial: UserSettings = UserSettings(),
) : SettingsStore {
    val state = MutableStateFlow(initial)
    val saves = mutableListOf<UserSettings>()

    override val settings: Flow<UserSettings> = state

    override suspend fun save(settings: UserSettings) {
        saves += settings
        state.value = settings
    }
}

package com.platewise.app.data

import com.platewise.app.data.local.FavoriteRecipeEntity
import com.platewise.app.data.local.PlanDao
import com.platewise.app.data.local.RecipeCacheEntity
import com.platewise.app.data.local.RecipeDao
import com.platewise.app.data.local.SavedPlanEntity
import com.platewise.app.domain.model.Plan
import com.platewise.app.domain.model.RecipeSteps
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Small row used by the Saved screen; the full plan stays in Room as JSON. */
data class PlanSummary(
    val id: Long,
    val title: String,
    val budgetPhp: Int,
    val days: Int,
    val people: Int,
    val createdAt: Long,
)

/** A favourite recipe plus the plan it came from, when that plan still exists. */
data class FavoriteRecipe(
    val recipe: RecipeSteps,
    val planId: Long? = null,
)

/**
 * Storage boundary used by the ViewModel. Keeping it an interface lets the
 * generation, swap, recipe and Saved tests run on the JVM without Room.
 */
interface PlanStore {
    fun observePlanSummaries(): Flow<List<PlanSummary>>

    suspend fun savePlan(plan: Plan): Plan

    suspend fun loadPlan(id: Long): Plan?

    suspend fun deletePlan(id: Long)

    fun observeFavorites(): Flow<List<FavoriteRecipe>>

    suspend fun favoriteRecipe(dish: String): FavoriteRecipe?

    suspend fun cachedRecipe(dish: String): RecipeSteps?

    suspend fun cacheRecipe(recipe: RecipeSteps)

    suspend fun setFavorite(recipe: RecipeSteps, planId: Long?, favorite: Boolean)

    suspend fun isFavorite(dish: String): Boolean
}

/**
 * One place for plan/favourite/recipe storage. Swaps call [savePlan] on the same
 * id, so Result and Saved always read the same record.
 */
class PlanRepository(
    private val planDao: PlanDao,
    private val recipeDao: RecipeDao,
) : PlanStore {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override fun observePlanSummaries(): Flow<List<PlanSummary>> =
        planDao.observeAll().map { rows ->
            rows.map { row ->
                PlanSummary(
                    id = row.id,
                    title = row.title,
                    budgetPhp = row.budget,
                    days = row.days,
                    people = row.people,
                    createdAt = row.createdAt,
                )
            }
        }

    override suspend fun savePlan(plan: Plan): Plan {
        val createdAt = if (plan.createdAt == 0L) System.currentTimeMillis() else plan.createdAt
        val title = plan.title.ifBlank { "Plan for ${plan.days} days" }
        val ready = plan.copy(createdAt = createdAt, title = title)

        return if (ready.id == 0L) {
            val id = planDao.insert(ready.toEntity())
            ready.copy(id = id)
        } else {
            planDao.update(ready.toEntity())
            ready
        }
    }

    override suspend fun loadPlan(id: Long): Plan? {
        val row = planDao.getById(id) ?: return null
        return runCatching {
            val decoded = json.decodeFromString<Plan>(row.planJson)
            decoded.copy(
                id = row.id,
                usedFallback = row.usedFallback || decoded.usedFallback,
            )
        }.getOrNull()
    }

    override suspend fun deletePlan(id: Long) = planDao.deleteById(id)

    override fun observeFavorites(): Flow<List<FavoriteRecipe>> =
        recipeDao.observeFavorites().map { rows ->
            rows.mapNotNull { row -> row.toFavoriteRecipe() }
        }

    override suspend fun favoriteRecipe(dish: String): FavoriteRecipe? =
        recipeDao.favorite(dish)?.toFavoriteRecipe()

    override suspend fun cachedRecipe(dish: String): RecipeSteps? =
        recipeDao.cachedSteps(dish)?.toRecipeSteps()

    override suspend fun cacheRecipe(recipe: RecipeSteps) {
        if (recipe.steps.isEmpty()) return
        recipeDao.upsertCache(
            RecipeCacheEntity(
                dish = recipe.dish,
                cookTimeMinutes = recipe.cookTimeMinutes,
                stepsJson = json.encodeToString(recipe.steps),
                updatedAt = System.currentTimeMillis(),
            ),
        )
    }

    override suspend fun setFavorite(recipe: RecipeSteps, planId: Long?, favorite: Boolean) {
        if (!favorite) {
            recipeDao.deleteFavorite(recipe.dish)
            return
        }
        recipeDao.upsertFavorite(
            FavoriteRecipeEntity(
                dish = recipe.dish,
                planId = planId,
                cookTimeMinutes = recipe.cookTimeMinutes,
                stepsJson = json.encodeToString(recipe.steps),
                createdAt = System.currentTimeMillis(),
            ),
        )
    }

    override suspend fun isFavorite(dish: String): Boolean = recipeDao.isFavorite(dish)

    private fun Plan.toEntity() = SavedPlanEntity(
        id = id,
        planJson = json.encodeToString(this),
        title = title,
        budget = budgetPhp,
        days = days,
        people = people,
        createdAt = createdAt,
        usedFallback = usedFallback,
    )

    private fun FavoriteRecipeEntity.toFavoriteRecipe(): FavoriteRecipe? = runCatching {
        FavoriteRecipe(
            recipe = RecipeSteps(
                dish = dish,
                cookTimeMinutes = cookTimeMinutes,
                steps = json.decodeFromString<List<String>>(stepsJson),
            ),
            planId = planId,
        )
    }.getOrNull()

    private fun RecipeCacheEntity.toRecipeSteps(): RecipeSteps? = runCatching {
        RecipeSteps(
            dish = dish,
            cookTimeMinutes = cookTimeMinutes,
            steps = json.decodeFromString<List<String>>(stepsJson),
        )
    }.getOrNull()
}

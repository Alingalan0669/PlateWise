package com.platewise.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/** A generated plan. The full plan is stored as JSON text in [planJson]. */
@Entity(tableName = "saved_plans")
data class SavedPlanEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    @ColumnInfo(name = "plan_json")
    val planJson: String,
    val title: String,
    val budget: Int,
    val days: Int,
    val people: Int,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "used_fallback")
    val usedFallback: Boolean = false,
)

/** A recipe the user saved with the heart button. */
@Entity(tableName = "favorite_recipes")
data class FavoriteRecipeEntity(
    @PrimaryKey
    val dish: String,
    @ColumnInfo(name = "plan_id")
    val planId: Long? = null,
    @ColumnInfo(name = "cook_time_minutes")
    val cookTimeMinutes: Int,
    @ColumnInfo(name = "steps_json")
    val stepsJson: String,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
)

/** STEPS results are cached so reopening a recipe does not call Gemini again. */
@Entity(tableName = "recipe_cache")
data class RecipeCacheEntity(
    @PrimaryKey
    val dish: String,
    @ColumnInfo(name = "cook_time_minutes")
    val cookTimeMinutes: Int,
    @ColumnInfo(name = "steps_json")
    val stepsJson: String,
    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,
)

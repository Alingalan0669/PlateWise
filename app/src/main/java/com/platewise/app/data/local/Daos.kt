package com.platewise.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PlanDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(plan: SavedPlanEntity): Long

    @Update
    suspend fun update(plan: SavedPlanEntity)

    @Query("SELECT * FROM saved_plans ORDER BY created_at DESC")
    fun observeAll(): Flow<List<SavedPlanEntity>>

    @Query("SELECT * FROM saved_plans WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): SavedPlanEntity?

    @Query("DELETE FROM saved_plans WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface RecipeDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCache(cache: RecipeCacheEntity)

    @Query("SELECT * FROM recipe_cache WHERE dish = :dish LIMIT 1")
    suspend fun cachedSteps(dish: String): RecipeCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorite(favorite: FavoriteRecipeEntity)

    @Query("DELETE FROM favorite_recipes WHERE dish = :dish")
    suspend fun deleteFavorite(dish: String)

    @Query("SELECT * FROM favorite_recipes ORDER BY created_at DESC")
    fun observeFavorites(): Flow<List<FavoriteRecipeEntity>>

    @Query("SELECT * FROM favorite_recipes WHERE dish = :dish LIMIT 1")
    suspend fun favorite(dish: String): FavoriteRecipeEntity?

    @Query("SELECT EXISTS(SELECT 1 FROM favorite_recipes WHERE dish = :dish)")
    suspend fun isFavorite(dish: String): Boolean
}

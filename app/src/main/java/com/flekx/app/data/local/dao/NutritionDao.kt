package com.flekx.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.flekx.app.data.local.entity.FoodItemEntity
import com.flekx.app.data.local.entity.FoodLogEntryEntity
import com.flekx.app.data.local.entity.NutritionTargetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NutritionDao {
    @Query(
        """
        SELECT food_items.* FROM food_items
        JOIN food_items_fts ON food_items.id = food_items_fts.rowid
        WHERE food_items_fts MATCH :ftsQuery
        ORDER BY food_items.useCount DESC, food_items.name ASC
        LIMIT 40
        """,
    )
    suspend fun searchFoods(ftsQuery: String): List<FoodItemEntity>

    @Query(
        """
        SELECT * FROM food_items
        ORDER BY useCount DESC, lastUsedAt DESC, name ASC
        LIMIT 40
        """,
    )
    fun observeFrequentFoods(): Flow<List<FoodItemEntity>>

    @Query("SELECT * FROM food_items ORDER BY name ASC")
    suspend fun getAllFoods(): List<FoodItemEntity>

    @Query("SELECT COUNT(*) FROM food_items")
    suspend fun foodCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoods(foods: List<FoodItemEntity>): List<Long>

    @Query("UPDATE food_items SET useCount = useCount + 1, lastUsedAt = :timestamp WHERE id = :foodId")
    suspend fun incrementFoodUse(foodId: Long, timestamp: Long)

    @Query("SELECT * FROM food_log_entries WHERE date = :date ORDER BY timestamp ASC")
    fun observeLogsForDate(date: String): Flow<List<FoodLogEntryEntity>>

    @Query("SELECT * FROM food_log_entries WHERE date >= :startDate AND date <= :endDate ORDER BY date ASC, timestamp ASC")
    fun observeLogsInRange(startDate: String, endDate: String): Flow<List<FoodLogEntryEntity>>

    @Query("SELECT * FROM food_log_entries ORDER BY date DESC, timestamp DESC")
    suspend fun getAllFoodLogs(): List<FoodLogEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFoodLog(entry: FoodLogEntryEntity): Long

    @Query("DELETE FROM food_log_entries WHERE id = :entryId")
    suspend fun deleteFoodLog(entryId: Long)

    @Query("SELECT * FROM nutrition_targets ORDER BY effectiveFromDate DESC, id DESC LIMIT 1")
    fun observeLatestTarget(): Flow<NutritionTargetEntity?>

    @Query("SELECT * FROM nutrition_targets ORDER BY effectiveFromDate DESC, id DESC")
    suspend fun getAllTargets(): List<NutritionTargetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTarget(target: NutritionTargetEntity): Long
}

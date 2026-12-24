package com.flekx.app.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.flekx.app.data.local.entity.DailyMetricsEntity
import com.flekx.app.data.local.entity.HabitLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BiometricsDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDailyMetrics(metrics: DailyMetricsEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAllDailyMetrics(list: List<DailyMetricsEntity>)

    @Query("SELECT * FROM daily_metrics ORDER BY date DESC LIMIT 1")
    fun observeLatestMetrics(): Flow<DailyMetricsEntity?>

    @Query("SELECT * FROM daily_metrics ORDER BY date DESC LIMIT :limit")
    fun observeRecentMetrics(limit: Int = 30): Flow<List<DailyMetricsEntity>>

    @Query("SELECT * FROM daily_metrics WHERE date >= :startDate AND date <= :endDate ORDER BY date ASC")
    fun observeMetricsInRange(startDate: String, endDate: String): Flow<List<DailyMetricsEntity>>

    @Query("SELECT * FROM daily_metrics ORDER BY date DESC")
    suspend fun getAllDailyMetrics(): List<DailyMetricsEntity>

    @Query("SELECT * FROM daily_metrics WHERE scaleWeightKg IS NOT NULL ORDER BY date ASC")
    suspend fun getAllScaleWeights(): List<DailyMetricsEntity>

    @Query("SELECT * FROM daily_metrics WHERE date = :date LIMIT 1")
    suspend fun getDailyMetricsByDate(date: String): DailyMetricsEntity?

    @Query("SELECT * FROM daily_metrics WHERE date LIKE :yearPrefix || '%' ORDER BY date ASC")
    fun observeMetricsForYear(yearPrefix: String): Flow<List<DailyMetricsEntity>>

    @Query("SELECT * FROM habit_logs WHERE date >= :startDate AND date <= :endDate ORDER BY date ASC")
    fun observeHabitLogsInRange(startDate: String, endDate: String): Flow<List<HabitLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHabitLog(entry: HabitLogEntity)
}

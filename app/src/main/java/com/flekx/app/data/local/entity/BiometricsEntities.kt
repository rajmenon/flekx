package com.flekx.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(tableName = "daily_metrics")
data class DailyMetricsEntity(
    @PrimaryKey val date: String, // YYYY-MM-DD
    val scaleWeightKg: Double? = null,
    val trendWeightKg: Double? = null,
    val estimatedTdeeKcal: Double? = null,
    val steps: Int? = null,
    val sleepMinutes: Int? = null,
    val restingHr: Int? = null,
    val hrvMs: Double? = null,
    val energyScore: Int? = null,
    val sorenessScore: Int? = null,
    val hungerScore: Int? = null,
)

@Serializable
@Entity(tableName = "body_measurements")
data class BodyMeasurementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, // YYYY-MM-DD
    val waistCm: Double? = null,
    val chestCm: Double? = null,
    val armsCm: Double? = null,
    val thighsCm: Double? = null,
    val notes: String? = null,
)

@Serializable
@Entity(tableName = "habit_logs", primaryKeys = ["date", "habitId"])
data class HabitLogEntity(
    val date: String, // YYYY-MM-DD
    val habitId: String,
    val completed: Boolean,
    val updatedAt: Long = System.currentTimeMillis(),
)

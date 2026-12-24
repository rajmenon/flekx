package com.flekx.app.data.ai

import kotlinx.serialization.Serializable

@Serializable
data class AiParsedFoodItem(
    val name: String,
    val servingDescription: String,
    val grams: Double,
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val fiberG: Double = 0.0,
    val confidence: String = "medium",
)

@Serializable
data class AiParsedMeal(
    val mealSummary: String,
    val items: List<AiParsedFoodItem> = emptyList(),
)

@Serializable
data class MacroProposalPayload(
    val kcalTarget: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val goalType: String = "MAINTAIN",
)

@Serializable
data class WorkoutLogSetPayload(
    val exerciseName: String,
    val weightLb: Double,
    val reps: Int,
    val rir: Double? = null,
)

@Serializable
data class WorkoutDraftPayload(
    val title: String,
    val notes: String? = null,
    val sets: List<WorkoutLogSetPayload> = emptyList(),
)

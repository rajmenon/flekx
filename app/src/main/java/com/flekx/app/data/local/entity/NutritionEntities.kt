package com.flekx.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey
import com.flekx.app.data.local.model.DayType
import com.flekx.app.data.local.model.FoodSource
import com.flekx.app.data.local.model.GoalType
import com.flekx.app.data.local.model.TargetSource
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "food_items",
    indices = [
        Index(value = ["barcode"]),
        Index(value = ["useCount", "lastUsedAt"]),
    ],
)
data class FoodItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val brand: String? = null,
    val barcode: String? = null,
    val source: FoodSource = FoodSource.CUSTOM,
    val servingLabel: String = "100 g",
    val servingSizeG: Double = 100.0,
    val kcalPer100g: Double,
    val proteinPer100g: Double,
    val carbsPer100g: Double,
    val fatPer100g: Double,
    val fiberPer100g: Double = 0.0,
    val sodiumMgPer100g: Double = 0.0,
    val microsJson: String? = null,
    val lastUsedAt: Long = 0L,
    val useCount: Int = 0,
)

@Fts4(contentEntity = FoodItemEntity::class)
@Entity(tableName = "food_items_fts")
data class FoodItemFtsEntity(
    @PrimaryKey
    @ColumnInfo(name = "rowid")
    val rowId: Int = 0,
    val name: String,
    val brand: String? = null,
)

@Serializable
@Entity(tableName = "recipes")
data class RecipeEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val servingsCount: Double = 1.0,
    val cookedYieldG: Double? = null,
    val notes: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)

@Serializable
@Entity(
    tableName = "recipe_ingredients",
    foreignKeys = [
        ForeignKey(
            entity = RecipeEntity::class,
            parentColumns = ["id"],
            childColumns = ["recipeId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = FoodItemEntity::class,
            parentColumns = ["id"],
            childColumns = ["foodId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("recipeId"), Index("foodId")],
)
data class RecipeIngredientEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val recipeId: Long,
    val foodId: Long,
    val grams: Double,
)

@Serializable
@Entity(
    tableName = "food_log_entries",
    indices = [Index(value = ["date", "timestamp"])],
)
data class FoodLogEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String, // YYYY-MM-DD
    val timestamp: Long,
    val foodId: Long? = null,
    val recipeId: Long? = null,
    val displayName: String,
    val servingDescription: String,
    val grams: Double,
    val kcal: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val fiberG: Double = 0.0,
    val mealTag: String = "Meal",
    val isQuickAdd: Boolean = false,
    val isPartialDayMarker: Boolean = false,
)

@Serializable
@Entity(
    tableName = "nutrition_targets",
    indices = [Index(value = ["effectiveFromDate"])],
)
data class NutritionTargetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val effectiveFromDate: String, // YYYY-MM-DD
    val goalType: GoalType,
    val targetRatePctPerWeek: Double,
    val dayType: DayType = DayType.DEFAULT,
    val kcalTarget: Double,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
    val fiberG: Double = 30.0,
    val source: TargetSource = TargetSource.ALGORITHM,
)

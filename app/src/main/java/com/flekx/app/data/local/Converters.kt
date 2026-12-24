package com.flekx.app.data.local

import androidx.room.TypeConverter
import com.flekx.app.data.local.model.CoachMemoryCategory
import com.flekx.app.data.local.model.DayType
import com.flekx.app.data.local.model.Equipment
import com.flekx.app.data.local.model.FoodSource
import com.flekx.app.data.local.model.GoalType
import com.flekx.app.data.local.model.LoadBasis
import com.flekx.app.data.local.model.MovementPattern
import com.flekx.app.data.local.model.MuscleGroup
import com.flekx.app.data.local.model.ProposalStatus
import com.flekx.app.data.local.model.ProposalType
import com.flekx.app.data.local.model.SetType
import com.flekx.app.data.local.model.TargetSource

class Converters {
    @TypeConverter
    fun fromFoodSource(value: FoodSource): String = value.name

    @TypeConverter
    fun toFoodSource(value: String): FoodSource = FoodSource.valueOf(value)

    @TypeConverter
    fun fromGoalType(value: GoalType): String = value.name

    @TypeConverter
    fun toGoalType(value: String): GoalType = GoalType.valueOf(value)

    @TypeConverter
    fun fromDayType(value: DayType): String = value.name

    @TypeConverter
    fun toDayType(value: String): DayType = DayType.valueOf(value)

    @TypeConverter
    fun fromTargetSource(value: TargetSource): String = value.name

    @TypeConverter
    fun toTargetSource(value: String): TargetSource = TargetSource.valueOf(value)

    @TypeConverter
    fun fromMuscleGroup(value: MuscleGroup): String = value.name

    @TypeConverter
    fun toMuscleGroup(value: String): MuscleGroup = MuscleGroup.valueOf(value)

    @TypeConverter
    fun fromMuscleGroupList(list: List<MuscleGroup>): String =
        list.joinToString(",") { it.name }

    @TypeConverter
    fun toMuscleGroupList(value: String): List<MuscleGroup> =
        if (value.isBlank()) emptyList()
        else value.split(",").map { MuscleGroup.valueOf(it.trim()) }

    @TypeConverter
    fun fromEquipment(value: Equipment): String = value.name

    @TypeConverter
    fun toEquipment(value: String): Equipment = Equipment.valueOf(value)

    @TypeConverter
    fun fromMovementPattern(value: MovementPattern): String = value.name

    @TypeConverter
    fun toMovementPattern(value: String): MovementPattern = MovementPattern.valueOf(value)

    @TypeConverter
    fun fromSetType(value: SetType): String = value.name

    @TypeConverter
    fun toSetType(value: String): SetType = SetType.valueOf(value)

    @TypeConverter
    fun fromLoadBasis(value: LoadBasis): String = value.name

    @TypeConverter
    fun toLoadBasis(value: String): LoadBasis = LoadBasis.valueOf(value)

    @TypeConverter
    fun fromCoachMemoryCategory(value: CoachMemoryCategory): String = value.name

    @TypeConverter
    fun toCoachMemoryCategory(value: String): CoachMemoryCategory =
        CoachMemoryCategory.valueOf(value)

    @TypeConverter
    fun fromProposalType(value: ProposalType): String = value.name

    @TypeConverter
    fun toProposalType(value: String): ProposalType = ProposalType.valueOf(value)

    @TypeConverter
    fun fromProposalStatus(value: ProposalStatus): String = value.name

    @TypeConverter
    fun toProposalStatus(value: String): ProposalStatus = ProposalStatus.valueOf(value)
}

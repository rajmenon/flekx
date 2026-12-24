package com.flekx.app.data.local

import com.flekx.app.data.local.dao.CoachDao
import com.flekx.app.data.local.dao.NutritionDao
import com.flekx.app.data.local.dao.WorkoutDao
import com.flekx.app.data.local.entity.CoachMemoryEntity
import com.flekx.app.data.local.entity.ExerciseEntity
import com.flekx.app.data.local.entity.FoodItemEntity
import com.flekx.app.data.local.entity.NutritionTargetEntity
import com.flekx.app.data.local.entity.ProgramEntity
import com.flekx.app.data.local.entity.TemplateExerciseEntity
import com.flekx.app.data.local.entity.WorkoutTemplateEntity
import com.flekx.app.data.local.model.CoachMemoryCategory
import com.flekx.app.data.local.model.DayType
import com.flekx.app.data.local.model.Equipment
import com.flekx.app.data.local.model.FoodSource
import com.flekx.app.data.local.model.GoalType
import com.flekx.app.data.local.model.LoadBasis
import com.flekx.app.data.local.model.MovementPattern
import com.flekx.app.data.local.model.MuscleGroup
import com.flekx.app.data.local.model.TargetSource
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

@Singleton
class FlekxDatabaseSeeder @Inject constructor(
    private val nutritionDao: NutritionDao,
    private val workoutDao: WorkoutDao,
    private val coachDao: CoachDao,
) {
    private val seedMutex = Mutex()

    suspend fun seedIfEmpty() = seedMutex.withLock {
        if (workoutDao.exerciseCount() > 0 && nutritionDao.foodCount() > 0) return@withLock

        val todayStr = LocalDate.now().toString()

        if (workoutDao.exerciseCount() == 0) {
            val exercises = buildCoreExercises()
            val insertedIds = workoutDao.insertExercises(exercises)
            val idByName = exercises.mapIndexed { index, ex -> ex.name to insertedIds[index] }.toMap()

            val programId = workoutDao.insertProgram(
                ProgramEntity(
                    name = "4-Day Hypertrophy Split",
                    startDate = todayStr,
                    weeksCount = 8,
                    deloadWeekIndex = 8,
                    goalFocus = "Hypertrophy · Double Progression 3×8–12",
                    isActive = true,
                ),
            )

            seedHouseOfGainzTemplates(programId, idByName)
        }

        if (nutritionDao.foodCount() == 0) {
            nutritionDao.insertFoods(buildStapleFoods())
        }

        if (nutritionDao.getAllTargets().isEmpty()) {
            nutritionDao.insertTarget(
                NutritionTargetEntity(
                    effectiveFromDate = todayStr,
                    goalType = GoalType.MAINTAIN,
                    targetRatePctPerWeek = 0.0,
                    dayType = DayType.DEFAULT,
                    kcalTarget = 2400.0,
                    proteinG = 185.0,
                    carbsG = 255.0,
                    fatG = 71.0,
                    fiberG = 34.0,
                    source = TargetSource.ALGORITHM,
                ),
            )
        }

        if (coachDao.getAllMemories().isEmpty()) {
            coachDao.insertMemories(
                listOf(
                    CoachMemoryEntity(
                        category = CoachMemoryCategory.EQUIPMENT,
                        content = "Primary gym: Commercial gym (incline chest press, chest fly, shoulder press, pendulum squat, lying T-bar row, Smith machine, cables). Keep machines/stations consistent.",
                    ),
                    CoachMemoryEntity(
                        category = CoachMemoryCategory.SCHEDULE,
                        content = "4-day split: Mon Pull, Tue Push (Trainer), Wed Off, Thu Legs (Trainer), Fri Shoulders & Arms. Double progression: 3×8–12, bump load once all 3 sets hit 12.",
                    ),
                    CoachMemoryEntity(
                        category = CoachMemoryCategory.GOAL,
                        content = "Track every session, log RIR on every working set, keep load basis consistent across machines, and balance weekly volume across all muscle groups (including calves, abs, hamstrings, and side delts).",
                    ),
                    CoachMemoryEntity(
                        category = CoachMemoryCategory.PREFERENCE,
                        content = "Default units: Imperial (lb). Always specify load basis (per-hand, per-side, plates-only, or stack).",
                    ),
                ),
            )
        }
    }

    private suspend fun seedHouseOfGainzTemplates(programId: Long, idByName: Map<String, Long>) {
        fun exId(name: String): Long = idByName[name]
            ?: error("Missing seeded exercise: $name")

        val pullId = workoutDao.insertTemplate(
            WorkoutTemplateEntity(
                programId = programId,
                name = "Pull",
                dayOrder = 1,
                dayOfWeekLabel = "Mon",
                isTrainerDay = false,
                notes = "Strongest climbing lifts · Keep Station B Face Pull baseline",
            ),
        )
        workoutDao.insertTemplateExercises(
            listOf(
                TemplateExerciseEntity(0, pullId, exId("Lying T-Bar Row"), 1, 3, 8, 12, 1.5, 150),
                TemplateExerciseEntity(0, pullId, exId("Machine Neutral-Grip Row"), 2, 3, 8, 12, 1.5, 120),
                TemplateExerciseEntity(0, pullId, exId("Parallel-Grip Lat Pulldown"), 3, 3, 8, 12, 1.5, 120),
                TemplateExerciseEntity(0, pullId, exId("DB Bent-Over Row"), 4, 3, 8, 12, 1.5, 120),
                TemplateExerciseEntity(0, pullId, exId("Cable Straight-Arm Pulldown"), 5, 3, 8, 12, 1.0, 90),
                TemplateExerciseEntity(0, pullId, exId("Cable Rope Face Pull"), 6, 3, 10, 15, 1.0, 75),
                TemplateExerciseEntity(0, pullId, exId("Cable Biceps Curl"), 7, 3, 8, 12, 1.0, 75),
                TemplateExerciseEntity(0, pullId, exId("Assisted Pull-Up"), 8, 3, 6, 10, 1.5, 120),
            ),
        )

        val pushId = workoutDao.insertTemplate(
            WorkoutTemplateEntity(
                programId = programId,
                name = "Push (Trainer)",
                dayOrder = 2,
                dayOfWeekLabel = "Tue",
                isTrainerDay = true,
                notes = "Incline & fly machines · Side delts 3 sets",
            ),
        )
        workoutDao.insertTemplateExercises(
            listOf(
                TemplateExerciseEntity(0, pushId, exId("Machine Incline Chest Press"), 1, 3, 8, 12, 1.5, 150),
                TemplateExerciseEntity(0, pushId, exId("Machine Seated Chest Press"), 2, 3, 8, 12, 1.5, 120),
                TemplateExerciseEntity(0, pushId, exId("DB Bench Press"), 3, 3, 8, 12, 1.5, 120),
                TemplateExerciseEntity(0, pushId, exId("Machine Chest Fly"), 4, 3, 10, 14, 1.0, 90),
                TemplateExerciseEntity(0, pushId, exId("Machine Seated Shoulder Press"), 5, 3, 8, 12, 1.5, 120),
                TemplateExerciseEntity(0, pushId, exId("Machine Lateral Raise"), 6, 3, 10, 15, 1.0, 75),
                TemplateExerciseEntity(0, pushId, exId("Cable Straight-Bar Pushdown"), 7, 3, 8, 12, 1.0, 75),
            ),
        )

        val legsId = workoutDao.insertTemplate(
            WorkoutTemplateEntity(
                programId = programId,
                name = "Legs (Trainer)",
                dayOrder = 3,
                dayOfWeekLabel = "Thu",
                isTrainerDay = true,
                notes = "Includes January RDL, Calves, and Hanging Leg Raise additions",
            ),
        )
        workoutDao.insertTemplateExercises(
            listOf(
                TemplateExerciseEntity(0, legsId, exId("Angled Leg Press"), 1, 3, 8, 12, 2.0, 180),
                TemplateExerciseEntity(0, legsId, exId("Pendulum Squat"), 2, 3, 8, 12, 2.0, 150),
                TemplateExerciseEntity(0, legsId, exId("Seated Leg Extension"), 3, 3, 10, 14, 1.0, 90),
                TemplateExerciseEntity(0, legsId, exId("Lying Leg Curl"), 4, 3, 8, 12, 1.0, 90),
                TemplateExerciseEntity(0, legsId, exId("Barbell RDL"), 5, 3, 8, 12, 2.0, 150),
                TemplateExerciseEntity(0, legsId, exId("Hip Adduction"), 6, 3, 10, 15, 1.0, 75),
                TemplateExerciseEntity(0, legsId, exId("Hip Abduction"), 7, 3, 10, 15, 1.0, 75),
                TemplateExerciseEntity(0, legsId, exId("Standing Calf Raise"), 8, 4, 12, 16, 1.0, 60),
                TemplateExerciseEntity(0, legsId, exId("Hanging Leg Raise"), 9, 3, 10, 15, 1.0, 60),
            ),
        )

        val shouldersArmsId = workoutDao.insertTemplate(
            WorkoutTemplateEntity(
                programId = programId,
                name = "Shoulders & Arms",
                dayOrder = 4,
                dayOfWeekLabel = "Fri",
                isTrainerDay = false,
                notes = "Smith Plates-Only + Cable Arms + Jan Cable Crunch",
            ),
        )
        workoutDao.insertTemplateExercises(
            listOf(
                TemplateExerciseEntity(0, shouldersArmsId, exId("Smith Seated Shoulder Press"), 1, 3, 8, 12, 1.5, 150),
                TemplateExerciseEntity(0, shouldersArmsId, exId("Machine Lateral Raise"), 2, 3, 10, 15, 1.0, 75),
                TemplateExerciseEntity(0, shouldersArmsId, exId("Machine Reverse Fly"), 3, 3, 10, 14, 1.0, 75),
                TemplateExerciseEntity(0, shouldersArmsId, exId("DB Front Raise"), 4, 3, 10, 12, 1.0, 75),
                TemplateExerciseEntity(0, shouldersArmsId, exId("Smith Shrug"), 5, 3, 10, 12, 1.5, 90),
                TemplateExerciseEntity(0, shouldersArmsId, exId("Cable Rope Triceps Extension"), 6, 3, 8, 12, 1.0, 75),
                TemplateExerciseEntity(0, shouldersArmsId, exId("Cable Reverse-Grip Pushdown"), 7, 3, 8, 12, 1.0, 75),
                TemplateExerciseEntity(0, shouldersArmsId, exId("DB Curl"), 8, 3, 8, 12, 1.0, 75),
                TemplateExerciseEntity(0, shouldersArmsId, exId("Machine Preacher Curl"), 9, 3, 8, 12, 1.0, 75),
                TemplateExerciseEntity(0, shouldersArmsId, exId("Cable Crunch"), 10, 3, 12, 16, 1.0, 60),
            ),
        )
    }

    private fun buildCoreExercises(): List<ExerciseEntity> = listOf(
        // Pull Day
        ExerciseEntity(0, "Lying T-Bar Row", MuscleGroup.UPPER_BACK, listOf(MuscleGroup.LATS, MuscleGroup.REAR_DELTS, MuscleGroup.BICEPS), Equipment.MACHINE, MovementPattern.HORIZONTAL_PULL, loadBasis = LoadBasis.PLATES_ADDED, machineStation = "Main Gym", baselineWeightLb = 80.0),
        ExerciseEntity(0, "Machine Neutral-Grip Row", MuscleGroup.UPPER_BACK, listOf(MuscleGroup.LATS, MuscleGroup.BICEPS), Equipment.MACHINE, MovementPattern.HORIZONTAL_PULL, loadBasis = LoadBasis.TOTAL_STACK, machineStation = "Main Gym", baselineWeightLb = 145.0),
        ExerciseEntity(0, "Parallel-Grip Lat Pulldown", MuscleGroup.LATS, listOf(MuscleGroup.BICEPS, MuscleGroup.UPPER_BACK), Equipment.CABLE, MovementPattern.VERTICAL_PULL, loadBasis = LoadBasis.TOTAL_STACK, machineStation = "Main Gym", baselineWeightLb = 120.0),
        ExerciseEntity(0, "DB Bent-Over Row", MuscleGroup.LATS, listOf(MuscleGroup.UPPER_BACK, MuscleGroup.BICEPS), Equipment.DUMBBELL, MovementPattern.HORIZONTAL_PULL, loadBasis = LoadBasis.PER_HAND_DUMBBELL, machineStation = null, baselineWeightLb = 50.0),
        ExerciseEntity(0, "Cable Straight-Arm Pulldown", MuscleGroup.LATS, emptyList(), Equipment.CABLE, MovementPattern.ISOLATION, loadBasis = LoadBasis.TOTAL_STACK, machineStation = "Cable Station", baselineWeightLb = 90.0),
        ExerciseEntity(0, "Cable Rope Face Pull", MuscleGroup.REAR_DELTS, listOf(MuscleGroup.UPPER_BACK), Equipment.CABLE, MovementPattern.HORIZONTAL_PULL, loadBasis = LoadBasis.TOTAL_STACK, machineStation = "Station B (New Baseline)", baselineWeightLb = 55.0),
        ExerciseEntity(0, "Cable Biceps Curl", MuscleGroup.BICEPS, listOf(MuscleGroup.FOREARMS), Equipment.CABLE, MovementPattern.ISOLATION, loadBasis = LoadBasis.TOTAL_STACK, machineStation = "Cable Station", baselineWeightLb = 80.0),
        ExerciseEntity(0, "Assisted Pull-Up", MuscleGroup.LATS, listOf(MuscleGroup.BICEPS, MuscleGroup.UPPER_BACK), Equipment.MACHINE, MovementPattern.VERTICAL_PULL, loadBasis = LoadBasis.ASSISTED_COUNTERWEIGHT, machineStation = "Main Gym", baselineWeightLb = 45.0),

        // Push Day
        ExerciseEntity(0, "Machine Incline Chest Press", MuscleGroup.CHEST, listOf(MuscleGroup.FRONT_DELTS, MuscleGroup.TRICEPS), Equipment.MACHINE, MovementPattern.HORIZONTAL_PUSH, loadBasis = LoadBasis.TOTAL_STACK, machineStation = "Machine Station", baselineWeightLb = 90.0),
        ExerciseEntity(0, "Machine Seated Chest Press", MuscleGroup.CHEST, listOf(MuscleGroup.FRONT_DELTS, MuscleGroup.TRICEPS), Equipment.MACHINE, MovementPattern.HORIZONTAL_PUSH, loadBasis = LoadBasis.TOTAL_STACK, machineStation = "Main Gym", baselineWeightLb = 55.0),
        ExerciseEntity(0, "DB Bench Press", MuscleGroup.CHEST, listOf(MuscleGroup.FRONT_DELTS, MuscleGroup.TRICEPS), Equipment.DUMBBELL, MovementPattern.HORIZONTAL_PUSH, loadBasis = LoadBasis.PER_HAND_DUMBBELL, machineStation = null, baselineWeightLb = 30.0),
        ExerciseEntity(0, "Machine Chest Fly", MuscleGroup.CHEST, listOf(MuscleGroup.FRONT_DELTS), Equipment.MACHINE, MovementPattern.ISOLATION, loadBasis = LoadBasis.PER_SIDE_PLATES, machineStation = "Machine Station", baselineWeightLb = 5.0),
        ExerciseEntity(0, "Machine Seated Shoulder Press", MuscleGroup.FRONT_DELTS, listOf(MuscleGroup.TRICEPS, MuscleGroup.SIDE_DELTS), Equipment.MACHINE, MovementPattern.VERTICAL_PUSH, loadBasis = LoadBasis.TOTAL_STACK, machineStation = "Machine Station", baselineWeightLb = 25.0),
        ExerciseEntity(0, "Machine Lateral Raise", MuscleGroup.SIDE_DELTS, emptyList(), Equipment.MACHINE, MovementPattern.ISOLATION, loadBasis = LoadBasis.TOTAL_STACK, machineStation = "Main Gym", baselineWeightLb = 65.0),
        ExerciseEntity(0, "Cable Straight-Bar Pushdown", MuscleGroup.TRICEPS, emptyList(), Equipment.CABLE, MovementPattern.ISOLATION, loadBasis = LoadBasis.TOTAL_STACK, machineStation = "Cable Station", baselineWeightLb = 65.0),

        // Leg Day
        ExerciseEntity(0, "Angled Leg Press", MuscleGroup.QUADS, listOf(MuscleGroup.GLUTES), Equipment.MACHINE, MovementPattern.SQUAT, loadBasis = LoadBasis.PLATES_ADDED, machineStation = "Main Gym", baselineWeightLb = 180.0),
        ExerciseEntity(0, "Pendulum Squat", MuscleGroup.QUADS, listOf(MuscleGroup.GLUTES), Equipment.MACHINE, MovementPattern.SQUAT, loadBasis = LoadBasis.PLATES_ADDED, machineStation = "Main Gym", baselineWeightLb = 20.0),
        ExerciseEntity(0, "Seated Leg Extension", MuscleGroup.QUADS, emptyList(), Equipment.MACHINE, MovementPattern.ISOLATION, loadBasis = LoadBasis.TOTAL_STACK, machineStation = "Main Gym", baselineWeightLb = 110.0),
        ExerciseEntity(0, "Lying Leg Curl", MuscleGroup.HAMSTRINGS, emptyList(), Equipment.MACHINE, MovementPattern.ISOLATION, loadBasis = LoadBasis.TOTAL_STACK, machineStation = "Main Gym", baselineWeightLb = 75.0),
        ExerciseEntity(0, "Barbell RDL", MuscleGroup.HAMSTRINGS, listOf(MuscleGroup.GLUTES), Equipment.BARBELL, MovementPattern.HINGE, loadBasis = LoadBasis.BAR_PLUS_PLATES, machineStation = "Jan Hamstring Addition", baselineWeightLb = 55.0),
        ExerciseEntity(0, "Hip Adduction", MuscleGroup.GLUTES, emptyList(), Equipment.MACHINE, MovementPattern.ISOLATION, loadBasis = LoadBasis.TOTAL_STACK, machineStation = "Main Gym", baselineWeightLb = 88.0),
        ExerciseEntity(0, "Hip Abduction", MuscleGroup.GLUTES, emptyList(), Equipment.MACHINE, MovementPattern.ISOLATION, loadBasis = LoadBasis.TOTAL_STACK, machineStation = "Main Gym", baselineWeightLb = 77.0),
        ExerciseEntity(0, "Standing Calf Raise", MuscleGroup.CALVES, emptyList(), Equipment.MACHINE, MovementPattern.ISOLATION, loadBasis = LoadBasis.TOTAL_STACK, machineStation = "Jan Calf Addition", baselineWeightLb = 90.0),
        ExerciseEntity(0, "Hanging Leg Raise", MuscleGroup.ABS, emptyList(), Equipment.BODYWEIGHT, MovementPattern.CORE, loadBasis = LoadBasis.BODYWEIGHT, machineStation = "Jan Core Addition", baselineWeightLb = 0.0),

        // Shoulders & Arms
        ExerciseEntity(0, "Smith Seated Shoulder Press", MuscleGroup.FRONT_DELTS, listOf(MuscleGroup.TRICEPS, MuscleGroup.SIDE_DELTS), Equipment.MACHINE, MovementPattern.VERTICAL_PUSH, loadBasis = LoadBasis.PLATES_ADDED, machineStation = "Smith (Plates Only)", baselineWeightLb = 30.0),
        ExerciseEntity(0, "Machine Reverse Fly", MuscleGroup.REAR_DELTS, listOf(MuscleGroup.UPPER_BACK), Equipment.MACHINE, MovementPattern.ISOLATION, loadBasis = LoadBasis.TOTAL_STACK, machineStation = "Main Gym", baselineWeightLb = 70.0),
        ExerciseEntity(0, "DB Front Raise", MuscleGroup.FRONT_DELTS, emptyList(), Equipment.DUMBBELL, MovementPattern.ISOLATION, loadBasis = LoadBasis.PER_HAND_DUMBBELL, machineStation = null, baselineWeightLb = 20.0),
        ExerciseEntity(0, "Smith Shrug", MuscleGroup.UPPER_BACK, emptyList(), Equipment.MACHINE, MovementPattern.ISOLATION, loadBasis = LoadBasis.PLATES_ADDED, machineStation = "Smith (Plates Only)", baselineWeightLb = 160.0),
        ExerciseEntity(0, "Cable Rope Triceps Extension", MuscleGroup.TRICEPS, emptyList(), Equipment.CABLE, MovementPattern.ISOLATION, loadBasis = LoadBasis.TOTAL_STACK, machineStation = "Cable Station", baselineWeightLb = 75.0),
        ExerciseEntity(0, "Cable Reverse-Grip Pushdown", MuscleGroup.TRICEPS, emptyList(), Equipment.CABLE, MovementPattern.ISOLATION, loadBasis = LoadBasis.TOTAL_STACK, machineStation = "Cable Station", baselineWeightLb = 95.0),
        ExerciseEntity(0, "DB Curl", MuscleGroup.BICEPS, listOf(MuscleGroup.FOREARMS), Equipment.DUMBBELL, MovementPattern.ISOLATION, loadBasis = LoadBasis.PER_HAND_DUMBBELL, machineStation = "Per-Hand Baseline", baselineWeightLb = 30.0),
        ExerciseEntity(0, "Machine Preacher Curl", MuscleGroup.BICEPS, emptyList(), Equipment.MACHINE, MovementPattern.ISOLATION, loadBasis = LoadBasis.PLATES_ADDED, machineStation = "Main Gym", baselineWeightLb = 25.0),
        ExerciseEntity(0, "Cable Crunch", MuscleGroup.ABS, emptyList(), Equipment.CABLE, MovementPattern.CORE, loadBasis = LoadBasis.TOTAL_STACK, machineStation = "Jan Core Addition", baselineWeightLb = 70.0),

        // Additional Staple Library Exercises
        ExerciseEntity(0, "Barbell Bench Press", MuscleGroup.CHEST, listOf(MuscleGroup.FRONT_DELTS, MuscleGroup.TRICEPS), Equipment.BARBELL, MovementPattern.HORIZONTAL_PUSH, loadBasis = LoadBasis.BAR_PLUS_PLATES),
        ExerciseEntity(0, "Incline Dumbbell Press", MuscleGroup.CHEST, listOf(MuscleGroup.FRONT_DELTS, MuscleGroup.TRICEPS), Equipment.DUMBBELL, MovementPattern.HORIZONTAL_PUSH, loadBasis = LoadBasis.PER_HAND_DUMBBELL),
        ExerciseEntity(0, "Barbell Back Squat", MuscleGroup.QUADS, listOf(MuscleGroup.GLUTES), Equipment.BARBELL, MovementPattern.SQUAT, loadBasis = LoadBasis.BAR_PLUS_PLATES),
        ExerciseEntity(0, "Hack Squat", MuscleGroup.QUADS, listOf(MuscleGroup.GLUTES), Equipment.MACHINE, MovementPattern.SQUAT, loadBasis = LoadBasis.PLATES_ADDED),
        ExerciseEntity(0, "Bulgarian Split Squat", MuscleGroup.QUADS, listOf(MuscleGroup.GLUTES), Equipment.DUMBBELL, MovementPattern.LUNGE, loadBasis = LoadBasis.PER_HAND_DUMBBELL),
        ExerciseEntity(0, "Seated Leg Curl", MuscleGroup.HAMSTRINGS, emptyList(), Equipment.MACHINE, MovementPattern.ISOLATION, loadBasis = LoadBasis.TOTAL_STACK),
        ExerciseEntity(0, "Seated Calf Raise", MuscleGroup.CALVES, emptyList(), Equipment.MACHINE, MovementPattern.ISOLATION, loadBasis = LoadBasis.PLATES_ADDED),
        ExerciseEntity(0, "Cable Lateral Raise", MuscleGroup.SIDE_DELTS, emptyList(), Equipment.CABLE, MovementPattern.ISOLATION, loadBasis = LoadBasis.TOTAL_STACK),
        ExerciseEntity(0, "Dumbbell Lateral Raise", MuscleGroup.SIDE_DELTS, emptyList(), Equipment.DUMBBELL, MovementPattern.ISOLATION, loadBasis = LoadBasis.PER_HAND_DUMBBELL),
        ExerciseEntity(0, "Incline Dumbbell Curl", MuscleGroup.BICEPS, emptyList(), Equipment.DUMBBELL, MovementPattern.ISOLATION, loadBasis = LoadBasis.PER_HAND_DUMBBELL),
        ExerciseEntity(0, "Overhead Cable Tricep Extension", MuscleGroup.TRICEPS, emptyList(), Equipment.CABLE, MovementPattern.ISOLATION, loadBasis = LoadBasis.TOTAL_STACK),
        ExerciseEntity(0, "Barbell Hip Thrust", MuscleGroup.GLUTES, listOf(MuscleGroup.HAMSTRINGS), Equipment.BARBELL, MovementPattern.HINGE, loadBasis = LoadBasis.BAR_PLUS_PLATES),
    )

    private fun buildStapleFoods(): List<FoodItemEntity> = listOf(
        FoodItemEntity(0, "Chicken Breast (Cooked, Skinless)", "USDA", null, FoodSource.USDA, "4 oz cooked", 113.4, 165.0, 31.0, 0.0, 3.6, 0.0, 74.0),
        FoodItemEntity(0, "Chicken Thigh (Cooked, Boneless Skinless)", "USDA", null, FoodSource.USDA, "4 oz cooked", 113.4, 179.0, 24.8, 0.0, 8.2, 0.0, 95.0),
        FoodItemEntity(0, "Lean Ground Beef 93/7 (Cooked)", "USDA", null, FoodSource.USDA, "4 oz cooked", 113.4, 193.0, 26.2, 0.0, 9.2, 0.0, 72.0),
        FoodItemEntity(0, "Ground Turkey 93/7 (Cooked)", "USDA", null, FoodSource.USDA, "4 oz cooked", 113.4, 188.0, 26.5, 0.0, 8.5, 0.0, 90.0),
        FoodItemEntity(0, "Atlantic Salmon (Cooked)", "USDA", null, FoodSource.USDA, "5 oz fillet", 142.0, 206.0, 22.1, 0.0, 12.4, 0.0, 61.0),
        FoodItemEntity(0, "Large Whole Egg", "USDA", null, FoodSource.USDA, "1 large egg", 50.0, 143.0, 12.6, 0.7, 9.5, 0.0, 142.0),
        FoodItemEntity(0, "Liquid Egg Whites", "USDA", null, FoodSource.USDA, "1/2 cup (122g)", 122.0, 52.0, 10.9, 0.7, 0.2, 0.0, 166.0),
        FoodItemEntity(0, "Nonfat Greek Yogurt (Plain)", "USDA", null, FoodSource.USDA, "3/4 cup (170g)", 170.0, 59.0, 10.2, 3.6, 0.4, 0.0, 36.0),
        FoodItemEntity(0, "Low-Fat Cottage Cheese (2%)", "USDA", null, FoodSource.USDA, "1/2 cup (113g)", 113.0, 81.0, 10.5, 4.8, 2.3, 0.0, 330.0),
        FoodItemEntity(0, "Whey Protein Isolate", "Standard", null, FoodSource.CUSTOM, "1 scoop (32g)", 32.0, 375.0, 84.4, 3.1, 1.6, 0.0, 220.0),
        FoodItemEntity(0, "Extra Firm Tofu", "USDA", null, FoodSource.USDA, "4 oz (113g)", 113.0, 83.0, 10.0, 1.2, 5.0, 1.0, 14.0),
        FoodItemEntity(0, "Yellowfin Tuna (Canned in Water)", "USDA", null, FoodSource.USDA, "1 can drained (113g)", 113.0, 116.0, 25.5, 0.0, 0.8, 0.0, 247.0),
        FoodItemEntity(0, "Jasmine White Rice (Cooked)", "USDA", null, FoodSource.USDA, "1 cup cooked", 158.0, 130.0, 2.7, 28.2, 0.3, 0.4, 1.0),
        FoodItemEntity(0, "Brown Rice (Cooked)", "USDA", null, FoodSource.USDA, "1 cup cooked", 195.0, 112.0, 2.3, 23.5, 0.8, 1.6, 4.0),
        FoodItemEntity(0, "Rolled Oats (Dry)", "USDA", null, FoodSource.USDA, "1/2 cup dry (40g)", 40.0, 379.0, 13.2, 67.7, 6.5, 10.1, 6.0),
        FoodItemEntity(0, "Sourdough Bread", "USDA", null, FoodSource.USDA, "1 slice (50g)", 50.0, 272.0, 10.8, 51.9, 1.8, 2.2, 602.0),
        FoodItemEntity(0, "Russet Potato (Baked)", "USDA", null, FoodSource.USDA, "1 medium (173g)", 173.0, 97.0, 2.6, 21.4, 0.1, 2.3, 14.0),
        FoodItemEntity(0, "Sweet Potato (Baked)", "USDA", null, FoodSource.USDA, "1 medium (150g)", 150.0, 90.0, 2.0, 20.7, 0.1, 3.3, 36.0),
        FoodItemEntity(0, "Pasta (Cooked)", "USDA", null, FoodSource.USDA, "1 cup cooked (140g)", 140.0, 131.0, 5.0, 25.0, 1.1, 1.8, 6.0),
        FoodItemEntity(0, "Black Beans (Cooked)", "USDA", null, FoodSource.USDA, "1/2 cup (86g)", 86.0, 132.0, 8.9, 23.7, 0.5, 8.7, 1.0),
        FoodItemEntity(0, "Banana", "USDA", null, FoodSource.USDA, "1 medium (118g)", 118.0, 89.0, 1.1, 22.8, 0.3, 2.6, 1.0),
        FoodItemEntity(0, "Blueberries (Fresh)", "USDA", null, FoodSource.USDA, "1 cup (148g)", 148.0, 57.0, 0.7, 14.5, 0.3, 2.4, 1.0),
        FoodItemEntity(0, "Strawberries (Fresh)", "USDA", null, FoodSource.USDA, "1 cup (152g)", 152.0, 32.0, 0.7, 7.7, 0.3, 2.0, 1.0),
        FoodItemEntity(0, "Honeycrisp Apple", "USDA", null, FoodSource.USDA, "1 medium (182g)", 182.0, 52.0, 0.3, 13.8, 0.2, 2.4, 1.0),
        FoodItemEntity(0, "Broccoli (Steamed)", "USDA", null, FoodSource.USDA, "1 cup (156g)", 156.0, 35.0, 2.4, 7.2, 0.4, 3.3, 41.0),
        FoodItemEntity(0, "Baby Spinach (Raw)", "USDA", null, FoodSource.USDA, "2 cups (60g)", 60.0, 23.0, 2.9, 3.6, 0.4, 2.2, 79.0),
        FoodItemEntity(0, "Extra Virgin Olive Oil", "USDA", null, FoodSource.USDA, "1 tbsp (13.5g)", 13.5, 884.0, 0.0, 0.0, 100.0, 0.0, 2.0),
        FoodItemEntity(0, "Avocado", "USDA", null, FoodSource.USDA, "1/2 medium (75g)", 75.0, 160.0, 2.0, 8.5, 14.7, 6.7, 7.0),
        FoodItemEntity(0, "Natural Peanut Butter", "USDA", null, FoodSource.USDA, "2 tbsp (32g)", 32.0, 588.0, 25.0, 20.0, 50.0, 6.0, 17.0),
        FoodItemEntity(0, "Raw Almonds", "USDA", null, FoodSource.USDA, "1 oz (28.4g)", 28.4, 579.0, 21.2, 21.6, 49.9, 12.5, 1.0),
        FoodItemEntity(0, "Whole Milk", "USDA", null, FoodSource.USDA, "1 cup (244g)", 244.0, 61.0, 3.2, 4.8, 3.3, 0.0, 43.0),
        FoodItemEntity(0, "2% Reduced-Fat Milk", "USDA", null, FoodSource.USDA, "1 cup (244g)", 244.0, 50.0, 3.3, 4.8, 2.0, 0.0, 47.0),
        FoodItemEntity(0, "Shredded Mozzarella (Part-Skim)", "USDA", null, FoodSource.USDA, "1 oz (28.4g)", 28.4, 254.0, 24.3, 2.8, 15.9, 0.0, 619.0),
        FoodItemEntity(0, "Grass-Fed Butter", "USDA", null, FoodSource.USDA, "1 tbsp (14g)", 14.0, 717.0, 0.9, 0.1, 81.1, 0.0, 11.0),
        FoodItemEntity(0, "Honey", "USDA", null, FoodSource.USDA, "1 tbsp (21g)", 21.0, 304.0, 0.3, 82.4, 0.0, 0.2, 4.0),
        FoodItemEntity(0, "Fairlife Core Power 26g", "Fairlife", "081162002013", FoodSource.OFF, "1 bottle (414g)", 414.0, 41.1, 6.3, 1.9, 1.1, 0.2, 63.0),
    )
}

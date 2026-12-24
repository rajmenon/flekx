package com.flekx.app.data.local.model

enum class FoodSource {
    USDA,
    OFF,
    CUSTOM,
    AI_EST,
}

enum class GoalType(val label: String) {
    CUT("Fat Loss"),
    LEAN_BULK("Lean Bulk"),
    MAINTAIN("Maintenance"),
    RECOMP("Recomp"),
}

enum class DayType {
    DEFAULT,
    TRAINING,
    REST,
}

enum class TargetSource {
    ALGORITHM,
    COACH_APPROVED,
    MANUAL,
}

enum class MuscleGroup(val displayName: String) {
    CHEST("Chest"),
    UPPER_BACK("Upper Back"),
    LATS("Lats"),
    FRONT_DELTS("Front Delts"),
    SIDE_DELTS("Side Delts"),
    REAR_DELTS("Rear Delts"),
    QUADS("Quads"),
    HAMSTRINGS("Hamstrings"),
    GLUTES("Glutes"),
    CALVES("Calves"),
    BICEPS("Biceps"),
    TRICEPS("Triceps"),
    FOREARMS("Forearms"),
    ABS("Abs"),
}

enum class Equipment(val displayName: String) {
    BARBELL("Barbell"),
    DUMBBELL("Dumbbell"),
    CABLE("Cable"),
    MACHINE("Machine"),
    BODYWEIGHT("Bodyweight"),
    EZ_BAR("EZ Bar"),
    KETTLEBELL("Kettlebell"),
}

enum class MovementPattern(val displayName: String) {
    HORIZONTAL_PUSH("Horizontal Push"),
    VERTICAL_PUSH("Vertical Push"),
    HORIZONTAL_PULL("Horizontal Pull"),
    VERTICAL_PULL("Vertical Pull"),
    SQUAT("Squat"),
    HINGE("Hinge"),
    LUNGE("Lunge"),
    ISOLATION("Isolation"),
    CORE("Core"),
}

enum class SetType {
    WARMUP,
    WORKING,
    DROP,
    FAILURE,
    MYOREP,
}

enum class LoadBasis(val shortLabel: String) {
    TOTAL_STACK("Stack"),
    PER_SIDE_PLATES("Per Side"),
    PER_HAND_DUMBBELL("Per Hand"),
    BAR_PLUS_PLATES("Bar + Plates"),
    PLATES_ADDED("Plates Only"),
    ASSISTED_COUNTERWEIGHT("Assist lb"),
    BODYWEIGHT("Bodyweight"),
}

enum class CoachMemoryCategory(val label: String) {
    GOAL("Goal"),
    INJURY("Injury / Limitation"),
    EQUIPMENT("Equipment"),
    PREFERENCE("Preference"),
    CONSTRAINT("Dietary Constraint"),
    SCHEDULE("Schedule"),
}

enum class ProposalType {
    UPDATE_MACROS,
    UPDATE_TEMPLATE,
    SCHEDULE_DELOAD,
    SWAP_EXERCISE,
    LOG_FOOD_DRAFT,
    LOG_WORKOUT_DRAFT,
}

enum class ProposalStatus {
    PENDING,
    APPROVED,
    REJECTED,
}

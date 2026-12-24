package com.flekx.app.data.ai

import com.flekx.app.data.local.dao.BiometricsDao
import com.flekx.app.data.local.dao.CoachDao
import com.flekx.app.data.local.dao.NutritionDao
import com.flekx.app.data.local.dao.WorkoutDao
import com.flekx.app.data.local.entity.CoachMemoryEntity
import com.flekx.app.data.local.entity.CoachProposalEntity
import com.flekx.app.data.local.model.CoachMemoryCategory
import com.flekx.app.data.local.model.ProposalStatus
import com.flekx.app.data.local.model.ProposalType
import com.flekx.app.data.local.model.SetType
import com.flekx.app.domain.engine.DailyEnergyPoint
import com.flekx.app.domain.engine.NutritionMath
import com.flekx.app.domain.engine.TrainingMath
import com.flekx.app.domain.engine.VolumeSetInput
import com.flekx.app.domain.model.UnitConverter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

@Singleton
class FlekxCoachToolRouter @Inject constructor(
    private val nutritionDao: NutritionDao,
    private val workoutDao: WorkoutDao,
    private val biometricsDao: BiometricsDao,
    private val coachDao: CoachDao,
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun toolDeclarations(): JsonArray = buildJsonArray {
        add(
            functionDecl(
                name = "get_nutrition_summary",
                description = "Get daily nutrition intake (kcal, protein, carbs, fat, fiber) and active macro targets for the last N days.",
                properties = buildJsonObject {
                    putJsonObject("days") {
                        put("type", "integer")
                        put("description", "Number of recent days to summarize (e.g. 7 or 14).")
                    }
                },
                required = listOf("days"),
            ),
        )
        add(
            functionDecl(
                name = "get_weight_and_tdee_trend",
                description = "Get recorded scale weights (lb), EWMA trend weights (lb), and dynamic TDEE estimate over recent days.",
                properties = buildJsonObject {
                    putJsonObject("days") {
                        put("type", "integer")
                        put("description", "Number of recent days of weight/TDEE metrics to retrieve.")
                    }
                },
                required = listOf("days"),
            ),
        )
        add(
            functionDecl(
                name = "get_training_and_baselines",
                description = "Get active program templates, exercise baselines with load basis/machine station, and recent logged sessions.",
                properties = buildJsonObject {
                    putJsonObject("days") {
                        put("type", "integer")
                        put("description", "Lookback window in days for logged sessions.")
                    }
                },
                required = listOf("days"),
            ),
        )
        add(
            functionDecl(
                name = "get_weekly_muscle_volume",
                description = "Get planned weekly hard sets per muscle group from active split templates (1.0 primary, 0.5 secondary).",
                properties = buildJsonObject {},
                required = emptyList(),
            ),
        )
        add(
            functionDecl(
                name = "get_coach_memory",
                description = "Get all active persistent coach memory facts (gym equipment, schedule, goals, preferences).",
                properties = buildJsonObject {},
                required = emptyList(),
            ),
        )
        add(
            functionDecl(
                name = "propose_macro_update",
                description = "Create a pending macro target proposal card for the user to approve before changing targets.",
                properties = buildJsonObject {
                    putJsonObject("title") { put("type", "string") }
                    putJsonObject("rationale") { put("type", "string") }
                    putJsonObject("kcal_target") { put("type", "number") }
                    putJsonObject("protein_g") { put("type", "number") }
                    putJsonObject("carbs_g") { put("type", "number") }
                    putJsonObject("fat_g") { put("type", "number") }
                    putJsonObject("goal_type") {
                        put("type", "string")
                        put("description", "CUT, LEAN_BULK, MAINTAIN, or RECOMP")
                    }
                },
                required = listOf("title", "rationale", "kcal_target", "protein_g", "carbs_g", "fat_g"),
            ),
        )
        add(
            functionDecl(
                name = "propose_workout_log",
                description = "Create a pending workout session log card when the user dictates or describes a completed workout (especially trainer sessions).",
                properties = buildJsonObject {
                    putJsonObject("title") { put("type", "string") }
                    putJsonObject("rationale") { put("type", "string") }
                    putJsonObject("notes") { put("type", "string") }
                    putJsonObject("sets") {
                        put("type", "array")
                        putJsonObject("items") {
                            put("type", "object")
                            putJsonObject("properties") {
                                putJsonObject("exercise_name") { put("type", "string") }
                                putJsonObject("weight_lb") { put("type", "number") }
                                putJsonObject("reps") { put("type", "integer") }
                                putJsonObject("rir") { put("type", "number") }
                            }
                            putJsonArray("required") {
                                add("exercise_name")
                                add("weight_lb")
                                add("reps")
                            }
                        }
                    }
                },
                required = listOf("title", "rationale", "sets"),
            ),
        )
        add(
            functionDecl(
                name = "save_coach_memory",
                description = "Save a durable coaching fact to persistent memory (GOAL, INJURY, EQUIPMENT, PREFERENCE, CONSTRAINT, SCHEDULE).",
                properties = buildJsonObject {
                    putJsonObject("category") { put("type", "string") }
                    putJsonObject("fact") { put("type", "string") }
                },
                required = listOf("category", "fact"),
            ),
        )
    }

    suspend fun executeTool(call: GeminiFunctionCall): JsonObject = when (call.name) {
        "get_nutrition_summary" -> handleNutritionSummary(call.arguments["days"]?.jsonPrimitive?.intOrNull ?: 7)
        "get_weight_and_tdee_trend" -> handleWeightAndTdee(call.arguments["days"]?.jsonPrimitive?.intOrNull ?: 14)
        "get_training_and_baselines" -> handleTrainingAndBaselines(call.arguments["days"]?.jsonPrimitive?.intOrNull ?: 14)
        "get_weekly_muscle_volume" -> handleWeeklyMuscleVolume()
        "get_coach_memory" -> handleCoachMemory()
        "propose_macro_update" -> handleProposeMacroUpdate(call.arguments)
        "propose_workout_log" -> handleProposeWorkoutLog(call.arguments)
        "save_coach_memory" -> handleSaveMemory(call.arguments)
        else -> buildJsonObject { put("error", "Unknown tool: ${call.name}") }
    }

    private suspend fun handleNutritionSummary(days: Int): JsonObject {
        val cutoff = LocalDate.now().minusDays(days.toLong().coerceAtLeast(1) - 1).toString()
        val logs = nutritionDao.getAllFoodLogs().filter { it.date >= cutoff }
        val target = nutritionDao.observeLatestTarget().first()

        val byDate = logs.groupBy { it.date }.toSortedMap()
        return buildJsonObject {
            put("today", LocalDate.now().toString())
            if (target != null) {
                putJsonObject("active_target") {
                    put("goal_type", target.goalType.name)
                    put("kcal", target.kcalTarget)
                    put("protein_g", target.proteinG)
                    put("carbs_g", target.carbsG)
                    put("fat_g", target.fatG)
                }
            }
            putJsonArray("daily_totals") {
                for ((date, items) in byDate) {
                    add(
                        buildJsonObject {
                            put("date", date)
                            put("kcal", items.sumOf { it.kcal })
                            put("protein_g", items.sumOf { it.proteinG })
                            put("carbs_g", items.sumOf { it.carbsG })
                            put("fat_g", items.sumOf { it.fatG })
                            put("entries_count", items.size)
                        },
                    )
                }
            }
        }
    }

    private suspend fun handleWeightAndTdee(days: Int): JsonObject {
        val metrics = biometricsDao.getAllDailyMetrics().sortedBy { it.date }.takeLast(days.coerceAtLeast(1))
        val logsByDate = nutritionDao.getAllFoodLogs().groupBy { it.date }
        val energyPoints = metrics.map { m ->
            val dayLogs = logsByDate[m.date].orEmpty()
            DailyEnergyPoint(
                date = m.date,
                intakeKcal = if (dayLogs.isEmpty()) null else dayLogs.sumOf { it.kcal },
                trendWeightKg = m.trendWeightKg,
                isPartialOrUntracked = dayLogs.any { it.isPartialDayMarker },
            )
        }
        val latestWeightKg = metrics.lastOrNull { it.scaleWeightKg != null }?.scaleWeightKg
        val priorTdee = metrics.lastOrNull { it.estimatedTdeeKcal != null }?.estimatedTdeeKcal
            ?: latestWeightKg?.let { NutritionMath.initialPriorTdeeKcal(it) }
            ?: 2400.0
        val estimatedTdee = NutritionMath.estimateDynamicTdee(energyPoints, priorTdee)

        return buildJsonObject {
            put("estimated_tdee_kcal", estimatedTdee)
            putJsonArray("weigh_ins") {
                for (m in metrics) {
                    add(
                        buildJsonObject {
                            put("date", m.date)
                            m.scaleWeightKg?.let { put("scale_lb", UnitConverter.kgToLb(it)) }
                            m.trendWeightKg?.let { put("trend_lb", UnitConverter.kgToLb(it)) }
                        },
                    )
                }
            }
        }
    }

    private suspend fun handleTrainingAndBaselines(days: Int): JsonObject {
        val program = workoutDao.observeActiveProgram().first()
        val templates = if (program != null) {
            workoutDao.observeTemplatesWithExercises(program.id).first()
        } else {
            emptyList()
        }
        val cutoffMillis = Instant.now().minusSeconds(days.toLong().coerceAtLeast(1) * 86400L).toEpochMilli()
        val sessionsWithSets = workoutDao.getRecentSessions(15)
            .filter { it.startedAt >= cutoffMillis }
            .map { s -> s to workoutDao.getSetsForSession(s.id) }

        return buildJsonObject {
            put("active_program", program?.name ?: "None")
            putJsonArray("templates") {
                for (t in templates) {
                    add(
                        buildJsonObject {
                            put("name", t.template.name)
                            t.template.dayOfWeekLabel?.let { put("day", it) }
                            put("trainer_day", t.template.isTrainerDay)
                            putJsonArray("exercises") {
                                for (te in t.exercises.sortedBy { it.templateExercise.sortOrder }) {
                                    add(
                                        buildJsonObject {
                                            put("name", te.exercise.name)
                                            put("load_basis", te.exercise.loadBasis.shortLabel)
                                            te.exercise.machineStation?.let { put("station", it) }
                                            te.exercise.baselineWeightLb?.let { put("baseline_lb", it) }
                                            put("target_sets", te.templateExercise.targetSets)
                                            put("rep_range", "${te.templateExercise.repMin}-${te.templateExercise.repMax}")
                                        },
                                    )
                                }
                            }
                        },
                    )
                }
            }
            putJsonArray("recent_sessions") {
                for ((s, sets) in sessionsWithSets) {
                    val date = Instant.ofEpochMilli(s.startedAt).atZone(ZoneId.systemDefault()).toLocalDate().toString()
                    add(
                        buildJsonObject {
                            put("date", date)
                            put("title", s.title)
                            put("completed_sets", sets.count { it.isCompleted })
                            s.notes?.let { put("notes", it) }
                        },
                    )
                }
            }
        }
    }

    private suspend fun handleWeeklyMuscleVolume(): JsonObject {
        val program = workoutDao.observeActiveProgram().first()
        val templates = if (program != null) {
            workoutDao.observeTemplatesWithExercises(program.id).first()
        } else {
            emptyList()
        }
        val inputs = templates.flatMap { t ->
            t.exercises.flatMap { te ->
                List(te.templateExercise.targetSets) {
                    VolumeSetInput(
                        primaryMuscle = te.exercise.primaryMuscle,
                        secondaryMuscles = te.exercise.secondaryMuscles,
                        setType = SetType.WORKING,
                    )
                }
            }
        }
        val volume = TrainingMath.calculateMuscleVolume(inputs)
        return buildJsonObject {
            for ((muscle, sets) in volume.entries.sortedByDescending { it.value }) {
                put(muscle.displayName, sets)
            }
        }
    }

    private suspend fun handleCoachMemory(): JsonObject {
        val memories = coachDao.getAllMemories().filter { it.isActive }
        return buildJsonObject {
            putJsonArray("memories") {
                for (m in memories) {
                    add(
                        buildJsonObject {
                            put("category", m.category.name)
                            put("content", m.content)
                        },
                    )
                }
            }
        }
    }

    private suspend fun handleProposeMacroUpdate(args: JsonObject): JsonObject {
        val title = args["title"]?.jsonPrimitive?.content ?: "Macro Target Update"
        val rationale = args["rationale"]?.jsonPrimitive?.content ?: ""
        val payload = MacroProposalPayload(
            kcalTarget = args["kcal_target"]?.jsonPrimitive?.doubleOrNull ?: 2400.0,
            proteinG = args["protein_g"]?.jsonPrimitive?.doubleOrNull ?: 185.0,
            carbsG = args["carbs_g"]?.jsonPrimitive?.doubleOrNull ?: 255.0,
            fatG = args["fat_g"]?.jsonPrimitive?.doubleOrNull ?: 71.0,
            goalType = args["goal_type"]?.jsonPrimitive?.content ?: "MAINTAIN",
        )
        val id = coachDao.insertProposal(
            CoachProposalEntity(
                type = ProposalType.UPDATE_MACROS,
                title = title,
                rationale = rationale,
                payloadJson = json.encodeToString(payload),
                status = ProposalStatus.PENDING,
            ),
        )
        return buildJsonObject {
            put("status", "proposal_created")
            put("proposal_id", id)
            put("requires_user_approval", true)
        }
    }

    private suspend fun handleProposeWorkoutLog(args: JsonObject): JsonObject {
        val title = args["title"]?.jsonPrimitive?.content ?: "Workout Log Draft"
        val rationale = args["rationale"]?.jsonPrimitive?.content ?: ""
        val notes = args["notes"]?.jsonPrimitive?.content
        val setsArr = args["sets"]?.jsonArray ?: JsonArray(emptyList())
        val sets = setsArr.mapNotNull { el ->
            val obj = el.jsonObject
            val exName = obj["exercise_name"]?.jsonPrimitive?.content ?: return@mapNotNull null
            val weightLb = obj["weight_lb"]?.jsonPrimitive?.doubleOrNull ?: 0.0
            val reps = obj["reps"]?.jsonPrimitive?.intOrNull ?: 0
            val rir = obj["rir"]?.jsonPrimitive?.doubleOrNull
            WorkoutLogSetPayload(exName, weightLb, reps, rir)
        }
        val payload = WorkoutDraftPayload(title = title, notes = notes, sets = sets)
        val id = coachDao.insertProposal(
            CoachProposalEntity(
                type = ProposalType.LOG_WORKOUT_DRAFT,
                title = title,
                rationale = rationale,
                payloadJson = json.encodeToString(payload),
                status = ProposalStatus.PENDING,
            ),
        )
        return buildJsonObject {
            put("status", "proposal_created")
            put("proposal_id", id)
            put("sets_count", sets.size)
            put("requires_user_approval", true)
        }
    }

    private suspend fun handleSaveMemory(args: JsonObject): JsonObject {
        val categoryName = args["category"]?.jsonPrimitive?.content ?: "PREFERENCE"
        val fact = args["fact"]?.jsonPrimitive?.content.orEmpty().trim()
        if (fact.isEmpty()) return buildJsonObject { put("error", "Empty fact") }
        val category = runCatching { CoachMemoryCategory.valueOf(categoryName.uppercase()) }
            .getOrDefault(CoachMemoryCategory.PREFERENCE)
        val id = coachDao.insertMemory(CoachMemoryEntity(category = category, content = fact))
        return buildJsonObject {
            put("status", "saved")
            put("memory_id", id)
        }
    }
}

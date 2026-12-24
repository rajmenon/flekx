package com.flekx.app.data.ai

import com.flekx.app.data.local.dao.CoachDao
import com.flekx.app.data.local.dao.NutritionDao
import com.flekx.app.data.local.dao.WorkoutDao
import com.flekx.app.data.local.entity.CoachMessageEntity
import com.flekx.app.data.local.entity.CoachProposalEntity
import com.flekx.app.data.local.entity.LoggedSetEntity
import com.flekx.app.data.local.entity.NutritionTargetEntity
import com.flekx.app.data.local.entity.WorkoutSessionEntity
import com.flekx.app.data.local.model.GoalType
import com.flekx.app.data.local.model.ProposalStatus
import com.flekx.app.data.local.model.ProposalType
import com.flekx.app.data.local.model.SetType
import com.flekx.app.data.local.model.TargetSource
import com.flekx.app.data.preferences.UserPreferencesRepository
import com.flekx.app.domain.engine.TrainingMath
import com.flekx.app.domain.model.UnitConverter
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

@Singleton
class FlekxAiService @Inject constructor(
    private val client: GeminiInteractionsClient,
    private val toolRouter: FlekxCoachToolRouter,
    private val prefsRepo: UserPreferencesRepository,
    private val coachDao: CoachDao,
    private val nutritionDao: NutritionDao,
    private val workoutDao: WorkoutDao,
) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun sendCoachMessage(userMessage: String): Result<String> {
        val trimmed = userMessage.trim()
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("Empty message"))

        val apiKey = prefsRepo.getGeminiApiKeyOnce()
        if (apiKey.isBlank()) {
            return Result.failure(IllegalStateException("Add your Gemini API key in Coach Settings to chat with Gemini 4 Neon."))
        }

        coachDao.insertMessage(CoachMessageEntity(role = "USER", content = trimmed))
        return runCoachTurn(apiKey = apiKey, prompt = trimmed)
    }

    suspend fun runWeeklyCheckIn(): Result<String> {
        val apiKey = prefsRepo.getGeminiApiKeyOnce()
        if (apiKey.isBlank()) {
            return Result.failure(IllegalStateException("Add your Gemini API key in Coach Settings to run a Gemini 4 Neon check-in."))
        }

        val checkInPrompt = "Run my integrated weekly fitness check-in. Call my nutrition summary, weight/TDEE trend, training baselines/sessions, weekly muscle volume, and coach memory tools. Summarize: (1) weight & TDEE trajectory, (2) macro adherence, (3) lift progression & any missed sessions, and (4) muscle volume gaps. If macro targets should shift, call propose_macro_update."
        coachDao.insertMessage(CoachMessageEntity(role = "USER", content = "Run Weekly Integrated Check-In"))
        return runCoachTurn(apiKey = apiKey, prompt = checkInPrompt)
    }

    private suspend fun runCoachTurn(apiKey: String, prompt: String): Result<String> = runCatching {
        val model = prefsRepo.getGeminiModelOnce()
        val coachStyle = "Evidence-Based & Direct"
        val systemInstruction = """
            You are Flekx Coach, an expert personal hypertrophy & nutrition coach powered by Gemini 4 Neon.
            Style: $coachStyle. Today is ${LocalDate.now()}.
            Rules:
            - ALWAYS call the local DB tools to inspect real nutrition, weight/TDEE, exercise baselines, muscle volume, and coach memory before quoting numbers.
            - Never invent logged weights, calories, or dates. Use imperial units (lb) and call out load basis (Stack, Per Side, Per Hand, Plates Only) when relevant.
            - To change macro targets, call propose_macro_update (never claim you changed them directly).
            - When the user describes a completed workout (e.g., trainer Push/Legs day), call propose_workout_log so they can review and approve with 1 tap.
            - Keep responses sharp, actionable, and concise (bulleted).
        """.trimIndent()

        val tools = toolRouter.toolDeclarations()
        var response = client.createInteraction(
            apiKey = apiKey,
            requestJson = GeminiInteractionsClient.buildCreateInteractionRequest(
                model = model,
                inputElement = JsonPrimitive(prompt),
                systemInstruction = systemInstruction,
                tools = tools,
            ),
        )

        var turns = 0
        while (response.functionCalls.isNotEmpty() && turns < 5) {
            turns++
            val resultSteps = buildJsonArray {
                for (call in response.functionCalls) {
                    val resultObj = toolRouter.executeTool(call)
                    add(
                        buildJsonObject {
                            put("type", "function_result")
                            put("name", call.name)
                            put("call_id", call.id)
                            put("result", resultObj)
                        },
                    )
                }
            }
            response = client.createInteraction(
                apiKey = apiKey,
                requestJson = GeminiInteractionsClient.buildCreateInteractionRequest(
                    model = model,
                    inputElement = resultSteps,
                    systemInstruction = systemInstruction,
                    tools = tools,
                    previousInteractionId = response.id,
                ),
            )
        }

        val reply = response.text.ifBlank {
            "Checked your data and posted any proposed updates above."
        }
        coachDao.insertMessage(CoachMessageEntity(role = "ASSISTANT", content = reply))
        reply
    }

    suspend fun parseMeal(
        description: String?,
        jpegBase64: String?,
    ): Result<AiParsedMeal> = runCatching {
        val apiKey = prefsRepo.getGeminiApiKeyOnce()
        if (apiKey.isBlank()) {
            error("Add your Gemini API key first to analyze food photos or meal descriptions.")
        }
        if (description.isNullOrBlank() && jpegBase64.isNullOrBlank()) {
            error("Enter a meal description or attach a photo first.")
        }

        val model = prefsRepo.getGeminiModelOnce()
        val promptText = buildString {
            append("Analyze the provided meal ")
            if (!jpegBase64.isNullOrBlank()) append("photo ")
            if (!description.isNullOrBlank()) append("and description: \"$description\" ")
            append("and break it into individual food items with realistic gram weights and accurate kcal, proteinG, carbsG, fatG, and fiberG. ")
            append("If a nutrition label is shown, read the exact label values.")
        }

        val inputArr = buildJsonArray {
            add(
                buildJsonObject {
                    put("type", "text")
                    put("text", promptText)
                },
            )
            if (!jpegBase64.isNullOrBlank()) {
                add(
                    buildJsonObject {
                        put("type", "image")
                        put("mime_type", "image/jpeg")
                        put("data", jpegBase64)
                    },
                )
            }
        }

        val response = client.createInteraction(
            apiKey = apiKey,
            requestJson = GeminiInteractionsClient.buildCreateInteractionRequest(
                model = model,
                inputElement = inputArr,
                systemInstruction = "You are a precise MacroFactor-style nutrition estimator. Output only valid JSON matching the schema.",
                responseFormat = mealResponseFormatSchema(),
            ),
        )

        json.decodeFromString<AiParsedMeal>(response.text)
    }

    suspend fun approveProposal(proposal: CoachProposalEntity) {
        when (proposal.type) {
            ProposalType.UPDATE_MACROS -> {
                val payload = json.decodeFromString<MacroProposalPayload>(proposal.payloadJson)
                val goal = runCatching { GoalType.valueOf(payload.goalType.uppercase()) }
                    .getOrDefault(GoalType.MAINTAIN)
                nutritionDao.insertTarget(
                    NutritionTargetEntity(
                        effectiveFromDate = LocalDate.now().toString(),
                        goalType = goal,
                        targetRatePctPerWeek = 0.0,
                        kcalTarget = payload.kcalTarget,
                        proteinG = payload.proteinG,
                        carbsG = payload.carbsG,
                        fatG = payload.fatG,
                        source = TargetSource.COACH_APPROVED,
                    ),
                )
            }
            ProposalType.LOG_WORKOUT_DRAFT -> {
                val payload = json.decodeFromString<WorkoutDraftPayload>(proposal.payloadJson)
                val now = System.currentTimeMillis()
                val sessionId = workoutDao.insertSession(
                    WorkoutSessionEntity(
                        title = payload.title,
                        startedAt = now,
                        endedAt = now,
                        notes = payload.notes,
                    ),
                )
                val allExercises = workoutDao.getAllExercises()
                val setsToInsert = mutableListOf<LoggedSetEntity>()
                payload.sets.forEachIndexed { idx, s ->
                    val matched = allExercises.firstOrNull {
                        it.name.equals(s.exerciseName, ignoreCase = true)
                    } ?: allExercises.firstOrNull {
                        it.name.contains(s.exerciseName, ignoreCase = true) ||
                            s.exerciseName.contains(it.name, ignoreCase = true)
                    }
                    if (matched != null) {
                        val weightKg = UnitConverter.lbToKg(s.weightLb)
                        setsToInsert.add(
                            LoggedSetEntity(
                                sessionId = sessionId,
                                exerciseId = matched.id,
                                setIndex = idx + 1,
                                setType = SetType.WORKING,
                                weightKg = weightKg,
                                reps = s.reps,
                                rir = s.rir,
                                isCompleted = true,
                                e1rmKg = TrainingMath.estimateE1rm(weightKg, s.reps),
                                isPr = false,
                            ),
                        )
                    }
                }
                if (setsToInsert.isNotEmpty()) {
                    workoutDao.insertLoggedSets(setsToInsert)
                }
            }
            else -> Unit
        }
        coachDao.updateProposalStatus(proposal.id, ProposalStatus.APPROVED)
    }

    suspend fun rejectProposal(proposalId: Long) {
        coachDao.updateProposalStatus(proposalId, ProposalStatus.REJECTED)
    }

    private fun mealResponseFormatSchema(): JsonObject = buildJsonObject {
        put("type", "text")
        put("mime_type", "application/json")
        putJsonObject("schema") {
            put("type", "object")
            putJsonObject("properties") {
                putJsonObject("mealSummary") { put("type", "string") }
                putJsonObject("items") {
                    put("type", "array")
                    putJsonObject("items") {
                        put("type", "object")
                        putJsonObject("properties") {
                            putJsonObject("name") { put("type", "string") }
                            putJsonObject("servingDescription") { put("type", "string") }
                            putJsonObject("grams") { put("type", "number") }
                            putJsonObject("kcal") { put("type", "number") }
                            putJsonObject("proteinG") { put("type", "number") }
                            putJsonObject("carbsG") { put("type", "number") }
                            putJsonObject("fatG") { put("type", "number") }
                            putJsonObject("fiberG") { put("type", "number") }
                            putJsonObject("confidence") { put("type", "string") }
                        }
                        putJsonArray("required") {
                            add("name")
                            add("servingDescription")
                            add("grams")
                            add("kcal")
                            add("proteinG")
                            add("carbsG")
                            add("fatG")
                        }
                    }
                }
            }
            putJsonArray("required") {
                add("mealSummary")
                add("items")
            }
        }
    }
}

internal fun functionDecl(
    name: String,
    description: String,
    properties: JsonObject,
    required: List<String>,
): JsonObject = buildJsonObject {
    put("type", "function")
    put("name", name)
    put("description", description)
    putJsonObject("parameters") {
        put("type", "object")
        put("properties", properties)
        putJsonArray("required") {
            required.forEach { add(it) }
        }
    }
}

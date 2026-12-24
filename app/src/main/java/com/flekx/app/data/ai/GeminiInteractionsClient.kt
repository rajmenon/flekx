package com.flekx.app.data.ai

import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

data class GeminiFunctionCall(
    val id: String,
    val name: String,
    val arguments: JsonObject,
)

data class GeminiInteractionResponse(
    val id: String,
    val status: String,
    val text: String,
    val functionCalls: List<GeminiFunctionCall>,
)

class GeminiApiException(
    val statusCode: Int,
    override val message: String,
) : Exception(message)

@Singleton
class GeminiInteractionsClient @Inject constructor(
    private val httpClient: OkHttpClient,
) {
    companion object {
        const val INTERACTIONS_URL = "https://generativelanguage.googleapis.com/v1/interactions"
        const val DEFAULT_MODEL = "gemini-4-neon"
        private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
        private val json = Json { ignoreUnknownKeys = true }

        fun buildCreateInteractionRequest(
            model: String,
            inputElement: JsonElement,
            systemInstruction: String? = null,
            tools: JsonArray? = null,
            previousInteractionId: String? = null,
            responseFormat: JsonObject? = null,
        ): String {
            val obj = buildJsonObject {
                put("model", JsonPrimitive(model))
                put("input", inputElement)
                if (!systemInstruction.isNullOrBlank()) {
                    put("system_instruction", JsonPrimitive(systemInstruction))
                }
                if (tools != null && tools.isNotEmpty()) {
                    put("tools", tools)
                }
                if (!previousInteractionId.isNullOrBlank()) {
                    put("previous_interaction_id", JsonPrimitive(previousInteractionId))
                }
                if (responseFormat != null) {
                    put("response_format", responseFormat)
                }
            }
            return obj.toString()
        }

        fun parseInteractionResponse(rawJson: String): GeminiInteractionResponse {
            val root = json.parseToJsonElement(rawJson).jsonObject
            val id = root["id"]?.jsonPrimitive?.content.orEmpty()
            val status = root["status"]?.jsonPrimitive?.content.orEmpty()
            val steps = root["steps"]?.jsonArray ?: JsonArray(emptyList())

            val executedCallIds = mutableSetOf<String>()
            for (stepEl in steps) {
                val step = stepEl.jsonObject
                if (step["type"]?.jsonPrimitive?.content == "function_result") {
                    step["call_id"]?.jsonPrimitive?.content?.let { executedCallIds.add(it) }
                }
            }

            val textParts = mutableListOf<String>()
            val pendingCalls = mutableListOf<GeminiFunctionCall>()

            for (stepEl in steps) {
                val step = stepEl.jsonObject
                when (step["type"]?.jsonPrimitive?.content) {
                    "model_output" -> {
                        val contentArr = step["content"]?.jsonArray ?: continue
                        for (itemEl in contentArr) {
                            val item = itemEl.jsonObject
                            if (item["type"]?.jsonPrimitive?.content == "text") {
                                item["text"]?.jsonPrimitive?.content?.let { textParts.add(it) }
                            }
                        }
                    }
                    "function_call" -> {
                        val callId = step["id"]?.jsonPrimitive?.content.orEmpty()
                        val name = step["name"]?.jsonPrimitive?.content.orEmpty()
                        if (callId.isNotEmpty() && name.isNotEmpty() && callId !in executedCallIds) {
                            val args = step["arguments"]?.jsonObject ?: JsonObject(emptyMap())
                            pendingCalls.add(GeminiFunctionCall(id = callId, name = name, arguments = args))
                        }
                    }
                }
            }

            return GeminiInteractionResponse(
                id = id,
                status = status,
                text = textParts.joinToString("\n").trim(),
                functionCalls = pendingCalls,
            )
        }
    }

    suspend fun createInteraction(
        apiKey: String,
        requestJson: String,
    ): GeminiInteractionResponse = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(INTERACTIONS_URL)
            .addHeader("x-goog-api-key", apiKey.trim())
            .addHeader("Content-Type", "application/json")
            .post(requestJson.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        httpClient.newCall(request).execute().use { response ->
            val bodyStr = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw GeminiApiException(
                    statusCode = response.code,
                    message = "Gemini API error (${response.code}): ${bodyStr.take(400)}",
                )
            }
            if (bodyStr.isBlank()) {
                throw IOException("Empty response body from Gemini Interactions API")
            }
            parseInteractionResponse(bodyStr)
        }
    }
}

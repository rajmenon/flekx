package com.flekx.app

import com.flekx.app.data.ai.AiParsedMeal
import com.flekx.app.data.ai.GeminiInteractionsClient
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiClientParsingTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `buildCreateInteractionRequest serializes gemini-4-neon, tools, and response_format`() {
        val tools = buildJsonArray {
            add(
                buildJsonObject {
                    put("type", "function")
                    put("name", "get_nutrition_summary")
                },
            )
        }
        val responseFormat = buildJsonObject {
            put("type", "text")
            put("mime_type", "application/json")
            putJsonObject("schema") { put("type", "object") }
        }

        val reqJson = GeminiInteractionsClient.buildCreateInteractionRequest(
            model = GeminiInteractionsClient.DEFAULT_MODEL,
            inputElement = JsonPrimitive("Check my macros"),
            systemInstruction = "Be concise",
            tools = tools,
            responseFormat = responseFormat,
        )

        val parsed = json.parseToJsonElement(reqJson).jsonObject
        assertEquals("gemini-4-neon", parsed["model"]?.jsonPrimitive?.content)
        assertEquals("Be concise", parsed["system_instruction"]?.jsonPrimitive?.content)
        assertTrue(parsed.containsKey("tools"))
        assertTrue(parsed.containsKey("response_format"))
    }

    @Test
    fun `parseInteractionResponse extracts model_output text and pending function calls`() {
        val raw = """
            {
              "id": "int_abc123",
              "status": "requires_action",
              "steps": [
                {
                  "type": "thought",
                  "signature": "sig_1"
                },
                {
                  "type": "function_call",
                  "id": "fc_done",
                  "name": "get_coach_memory",
                  "arguments": {}
                },
                {
                  "type": "function_result",
                  "call_id": "fc_done",
                  "name": "get_coach_memory",
                  "result": {"memories": []}
                },
                {
                  "type": "function_call",
                  "id": "fc_pending",
                  "name": "get_nutrition_summary",
                  "arguments": {"days": 7}
                },
                {
                  "type": "model_output",
                  "content": [
                    {"type": "text", "text": "Checking your last 7 days."}
                  ]
                }
              ]
            }
        """.trimIndent()

        val resp = GeminiInteractionsClient.parseInteractionResponse(raw)
        assertEquals("int_abc123", resp.id)
        assertEquals("requires_action", resp.status)
        assertEquals("Checking your last 7 days.", resp.text)
        assertEquals(1, resp.functionCalls.size)
        assertEquals("fc_pending", resp.functionCalls[0].id)
        assertEquals("get_nutrition_summary", resp.functionCalls[0].name)
        assertEquals("7", resp.functionCalls[0].arguments["days"]?.jsonPrimitive?.content)
    }

    @Test
    fun `AiParsedMeal deserializes structured meal scan JSON`() {
        val mealJson = """
            {
              "mealSummary": "Chicken & Rice Bowl",
              "items": [
                {
                  "name": "Grilled Chicken Breast",
                  "servingDescription": "6 oz cooked",
                  "grams": 170.0,
                  "kcal": 280.0,
                  "proteinG": 52.0,
                  "carbsG": 0.0,
                  "fatG": 6.0,
                  "fiberG": 0.0,
                  "confidence": "high"
                }
              ]
            }
        """.trimIndent()

        val meal = json.decodeFromString<AiParsedMeal>(mealJson)
        assertEquals("Chicken & Rice Bowl", meal.mealSummary)
        assertEquals(1, meal.items.size)
        assertEquals(52.0, meal.items[0].proteinG, 0.01)
    }
}

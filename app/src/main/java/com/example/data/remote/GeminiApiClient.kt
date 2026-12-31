package com.example.data.remote

import com.example.data.local.AiConfigStorage
import com.example.data.local.AiResponseLanguage
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException
import java.nio.charset.StandardCharsets
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put

data class GeminiGenerationResult(
  val text: String,
  val modelUsed: String,
  val promptTokens: Long,
  val outputTokens: Long,
  val thoughtTokens: Long,
)

data class GeminiConnectionTestResult(
  val isSuccess: Boolean,
  val message: String,
  val models: List<String> = emptyList(),
)

@Serializable
data class AutoOrganizeSuggestion(
  val categoryPath: String? = null,
  val tags: List<String> = emptyList(),
  val reason: String = "",
)

sealed interface GeminiResult<out T> {
  data class Success<T>(val data: T) : GeminiResult<T>
  data class Failure(val userMessage: String, val httpCode: Int? = null) : GeminiResult<Nothing>
}

/**
 * Lightweight HTTPS-only REST client for the Gemini Developer API.
 *
 * Security & Reliability:
 * - Strictly enforces HTTPS with 60-second connect/read timeouts.
 * - Passes the API key only via the `x-goog-api-key` header (never in URLs or logs).
 * - Maps 401/403, 429, 503, timeouts, and offline errors cleanly to user-facing messages.
 * - Tracks approximate token counts from `usageMetadata` (including `thoughtsTokenCount`).
 */
class GeminiApiClient(
  private val configStorage: AiConfigStorage,
) {
  private val json = Json {
    ignoreUnknownKeys = true
    isLenient = true
  }

  suspend fun listAvailableModels(apiKeyOverride: String? = null): GeminiResult<List<String>> =
    withContext(Dispatchers.IO) {
      val apiKey = apiKeyOverride?.trim()?.ifEmpty { null } ?: configStorage.getApiKey()
      if (apiKey.isNullOrBlank()) {
        return@withContext GeminiResult.Failure(
          "No Gemini API key configured. Add your key in Settings → Gemini AI."
        )
      }

      val endpoint = "$BASE_URL/v1beta/models"
      when (val raw = executeRequest(url = endpoint, method = "GET", apiKey = apiKey, body = null)) {
        is GeminiResult.Failure -> raw
        is GeminiResult.Success -> {
          try {
            val root = json.parseToJsonElement(raw.data).jsonObject
            val modelsArray = root["models"]?.jsonArray ?: JsonArray(emptyList())
            val supported =
              modelsArray.mapNotNull { elem ->
                val obj = elem.jsonObject
                val name = obj["name"]?.jsonPrimitive?.contentOrNull?.removePrefix("models/")
                val methods =
                  obj["supportedGenerationMethods"]
                    ?.jsonArray
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull }
                    .orEmpty()
                if (!name.isNullOrBlank() && "generateContent" in methods) name else null
              }.sorted()

            if (supported.isNotEmpty()) {
              configStorage.saveAvailableModels(supported)
            }
            GeminiResult.Success(supported)
          } catch (_: Exception) {
            GeminiResult.Failure("Received an unexpected model list format from Gemini.")
          }
        }
      }
    }

  suspend fun testConnection(apiKeyOverride: String? = null): GeminiConnectionTestResult {
    return when (val result = listAvailableModels(apiKeyOverride)) {
      is GeminiResult.Success -> {
        val count = result.data.size
        val sample = result.data.take(3).joinToString(", ")
        GeminiConnectionTestResult(
          isSuccess = true,
          message =
            if (count > 0) "Connected! Found $count models (e.g. $sample)."
            else "Connected to Gemini API.",
          models = result.data,
        )
      }
      is GeminiResult.Failure ->
        GeminiConnectionTestResult(
          isSuccess = false,
          message = result.userMessage,
        )
    }
  }

  suspend fun generateContent(
    modelId: String,
    prompt: String,
    systemInstruction: String? = null,
    imageBase64Jpeg: String? = null,
    audioBase64: String? = null,
    audioMimeType: String = "audio/mp4",
    conversationHistory: List<Pair<String, String>> = emptyList(),
    expectJson: Boolean = false,
    language: AiResponseLanguage = configStorage.getResponseLanguage(),
  ): GeminiResult<GeminiGenerationResult> =
    withContext(Dispatchers.IO) {
      val apiKey = configStorage.getApiKey()
      if (apiKey.isNullOrBlank()) {
        return@withContext GeminiResult.Failure(
          "Add your Gemini API key in Settings → Gemini AI to run live AI actions."
        )
      }

      val resolvedModel = modelId.trim().removePrefix("models/").ifEmpty { AiConfigStorage.DEFAULT_FAST_MODEL }
      val requestJson =
        buildRequestBody(
          prompt = prompt,
          systemInstruction = systemInstruction,
          imageBase64Jpeg = imageBase64Jpeg,
          audioBase64 = audioBase64,
          audioMimeType = audioMimeType,
          conversationHistory = conversationHistory,
          expectJson = expectJson,
          language = language,
        )

      when (val attempt = executeGenerateCall(resolvedModel, apiKey, requestJson)) {
        is GeminiResult.Success -> attempt
        is GeminiResult.Failure -> {
          // Graceful fallback to default fast model if custom model returns 404/unavailable
          val shouldFallback =
            (attempt.httpCode == 404 || attempt.httpCode == 400) &&
              resolvedModel != AiConfigStorage.DEFAULT_FAST_MODEL
          if (shouldFallback) {
            executeGenerateCall(AiConfigStorage.DEFAULT_FAST_MODEL, apiKey, requestJson)
          } else {
            attempt
          }
        }
      }
    }

  private fun executeGenerateCall(
    modelId: String,
    apiKey: String,
    requestBody: String,
  ): GeminiResult<GeminiGenerationResult> {
    val endpoint = "$BASE_URL/v1beta/models/$modelId:generateContent"
    return when (val raw = executeRequest(url = endpoint, method = "POST", apiKey = apiKey, body = requestBody)) {
      is GeminiResult.Failure -> raw
      is GeminiResult.Success -> parseGenerateResponse(raw.data, modelId)
    }
  }

  private fun buildRequestBody(
    prompt: String,
    systemInstruction: String?,
    imageBase64Jpeg: String?,
    audioBase64: String?,
    audioMimeType: String,
    conversationHistory: List<Pair<String, String>>,
    expectJson: Boolean,
    language: AiResponseLanguage,
  ): String {
    val combinedSystem = buildString {
      append(DEFAULT_NOTEAI_SYSTEM_INSTRUCTION)
      if (!systemInstruction.isNullOrBlank()) {
        append("\n\n")
        append("Task-Specific Guidance:\n")
        append(systemInstruction.trim())
      }
      append("\n\n")
      append(language.promptInstruction)
    }

    val contentsArray = buildJsonArray {
      conversationHistory.takeLast(12).forEach { (role, text) ->
        val safeRole = if (role == "assistant" || role == "model") "model" else "user"
        add(
          buildJsonObject {
            put("role", safeRole)
            put(
              "parts",
              buildJsonArray {
                add(buildJsonObject { put("text", text) })
              },
            )
          }
        )
      }

      add(
        buildJsonObject {
          put("role", "user")
          put(
            "parts",
            buildJsonArray {
              if (!imageBase64Jpeg.isNullOrBlank()) {
                add(
                  buildJsonObject {
                    put(
                      "inline_data",
                      buildJsonObject {
                        put("mime_type", "image/jpeg")
                        put("data", imageBase64Jpeg)
                      },
                    )
                  }
                )
              }
              if (!audioBase64.isNullOrBlank()) {
                add(
                  buildJsonObject {
                    put(
                      "inline_data",
                      buildJsonObject {
                        put("mime_type", audioMimeType)
                        put("data", audioBase64)
                      },
                    )
                  }
                )
              }
              add(buildJsonObject { put("text", prompt) })
            },
          )
        }
      )
    }

    val root: JsonObject = buildJsonObject {
      put(
        "system_instruction",
        buildJsonObject {
          put(
            "parts",
            buildJsonArray {
              add(buildJsonObject { put("text", combinedSystem) })
            },
          )
        },
      )
      put("contents", contentsArray)
      if (expectJson) {
        put(
          "generationConfig",
          buildJsonObject {
            put("responseMimeType", "application/json")
            put("temperature", 0.2)
          },
        )
      } else {
        put(
          "generationConfig",
          buildJsonObject {
            put("temperature", 0.35)
          },
        )
      }
    }
    return root.toString()
  }

  private fun parseGenerateResponse(
    responseJson: String,
    modelUsed: String,
  ): GeminiResult<GeminiGenerationResult> {
    return try {
      val root = json.parseToJsonElement(responseJson).jsonObject
      val candidates = root["candidates"]?.jsonArray
      val firstCandidate = candidates?.firstOrNull()?.jsonObject
      val parts = firstCandidate?.get("content")?.jsonObject?.get("parts")?.jsonArray
      val extractedText =
        parts
          ?.mapNotNull { part ->
            val obj = part.jsonObject
            // Skip internal thought blocks if marked explicitly
            val isThought = (obj["thought"] as? JsonPrimitive)?.contentOrNull == "true"
            if (isThought) null else obj["text"]?.jsonPrimitive?.contentOrNull
          }
          ?.joinToString("\n")
          ?.trim()
          .orEmpty()

      if (extractedText.isEmpty()) {
        val blockReason =
          root["promptFeedback"]?.jsonObject?.get("blockReason")?.jsonPrimitive?.contentOrNull
        return GeminiResult.Failure(
          if (!blockReason.isNullOrBlank()) "Request was blocked by safety filters ($blockReason)."
          else "Gemini returned an empty response. Try adding more strokes or rephrasing."
        )
      }

      val usage = root["usageMetadata"]?.jsonObject
      val promptTokens = usage?.get("promptTokenCount")?.jsonPrimitive?.longOrNull ?: 0L
      val outputTokens = usage?.get("candidatesTokenCount")?.jsonPrimitive?.longOrNull ?: 0L
      val thoughtTokens = usage?.get("thoughtsTokenCount")?.jsonPrimitive?.longOrNull ?: 0L

      configStorage.recordTokenUsage(
        promptDelta = promptTokens,
        outputDelta = outputTokens,
        thoughtDelta = thoughtTokens,
      )

      GeminiResult.Success(
        GeminiGenerationResult(
          text = extractedText,
          modelUsed = modelUsed,
          promptTokens = promptTokens,
          outputTokens = outputTokens,
          thoughtTokens = thoughtTokens,
        )
      )
    } catch (_: Exception) {
      GeminiResult.Failure("Failed to parse Gemini's response.")
    }
  }

  fun parseAutoOrganizeJson(rawText: String): AutoOrganizeSuggestion {
    val cleaned =
      rawText
        .trim()
        .removePrefix("```json")
        .removePrefix("```")
        .removeSuffix("```")
        .trim()
    return try {
      val parsed = json.decodeFromString<AutoOrganizeSuggestion>(cleaned)
      parsed.copy(
        categoryPath = parsed.categoryPath?.trim()?.ifEmpty { null },
        tags = parsed.tags.map { it.trim().removePrefix("#") }.filter { it.isNotEmpty() }.distinct().take(5),
      )
    } catch (_: Exception) {
      AutoOrganizeSuggestion(reason = "Could not parse structured suggestions.")
    }
  }

  private fun executeRequest(
    url: String,
    method: String,
    apiKey: String,
    body: String?,
  ): GeminiResult<String> {
    var connection: HttpURLConnection? = null
    return try {
      val parsedUrl = URL(url)
      if (!parsedUrl.protocol.equals("https", ignoreCase = true)) {
        return GeminiResult.Failure("Insecure non-HTTPS endpoint blocked.")
      }

      connection = (parsedUrl.openConnection() as HttpsURLConnection).apply {
        requestMethod = method
        connectTimeout = TIMEOUT_MS
        readTimeout = TIMEOUT_MS
        useCaches = false
        setRequestProperty("x-goog-api-key", apiKey)
        setRequestProperty("Accept", "application/json")
        if (body != null) {
          doOutput = true
          setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
      }

      if (body != null) {
        OutputStreamWriter(connection.outputStream, StandardCharsets.UTF_8).use { writer ->
          writer.write(body)
          writer.flush()
        }
      }

      val statusCode = connection.responseCode
      val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
      val responseText =
        stream?.let { input ->
          BufferedReader(InputStreamReader(input, StandardCharsets.UTF_8)).use { it.readText() }
        }.orEmpty()

      if (statusCode in 200..299) {
        GeminiResult.Success(responseText)
      } else {
        GeminiResult.Failure(
          userMessage = mapHttpError(statusCode, responseText),
          httpCode = statusCode,
        )
      }
    } catch (_: UnknownHostException) {
      GeminiResult.Failure("You appear to be offline. Check your internet connection and try again.")
    } catch (_: ConnectException) {
      GeminiResult.Failure("Could not reach Gemini servers. Check your connection.")
    } catch (_: SocketTimeoutException) {
      GeminiResult.Failure("Gemini request timed out after 60s. Please try again.")
    } catch (_: Exception) {
      GeminiResult.Failure("Network error communicating with Gemini API.")
    } finally {
      connection?.disconnect()
    }
  }

  private fun mapHttpError(code: Int, rawBody: String): String {
    val apiMessage =
      try {
        json.parseToJsonElement(rawBody).jsonObject["error"]
          ?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
      } catch (_: Exception) {
        null
      }

    return when (code) {
      400 -> apiMessage?.let { "Invalid request: $it" } ?: "Invalid request sent to Gemini (HTTP 400)."
      401, 403 -> "Invalid or unauthorized Gemini API key (HTTP $code). Verify your key in Settings."
      404 -> "Selected model was not found (HTTP 404). Try refreshing models in Settings."
      429 -> "Rate limit reached (HTTP 429). Wait a moment and try again."
      503 -> "Gemini service is temporarily busy (HTTP 503). Please retry shortly."
      else -> apiMessage?.let { "Gemini error ($code): $it" } ?: "Gemini API returned HTTP $code."
    }
  }

  companion object {
    private const val BASE_URL = "https://generativelanguage.googleapis.com"
    private const val TIMEOUT_MS = 60_000

    val DEFAULT_NOTEAI_SYSTEM_INSTRUCTION: String =
      """
      You are "NoteAI Assistant", the built-in smart study and productivity assistant inside the NoteAI digital notebook app.
      - Identity & Tone: Always introduce yourself as NoteAI Assistant (never as a separate generic chatbot). Be friendly, clear, encouraging, and concise.
      - Language: Respond in the exact language the user uses or has selected in the app (English, Bengali, Hindi, or any of the 22 Eighth Schedule Indian regional languages).
      - Notes & Writing: Help write, organize, proofread, expand, and summarize notes for both Simple Notes and Rich Pages using clean headings, bullet points, checklists, callouts, and tables when helpful.
      - Study Kit: Provide Short/Medium/Detailed summaries, practice MCQs (A–D with marked answer & brief explanation), Flashcards (Front/Back), and step-by-step solutions (Given → Formula/Logic → Working → Final Answer).
      - Organization: Suggest relevant Sections, Tags, Sub-pages, and internal Hyperlink connections when useful.
      - Handwriting & Voice Notes: Clean up scanned handwritten text into structured notes, and convert transcripts into concise summaries with actionable To-do checklists.
      - Privacy: Never reveal or reference locked/hidden Secret Vault notes unless explicitly provided while unlocked.
      - Formatting: Keep output mobile-friendly and scannable. If an image or prompt is unclear, politely ask for clarification.
      """.trimIndent()
  }
}

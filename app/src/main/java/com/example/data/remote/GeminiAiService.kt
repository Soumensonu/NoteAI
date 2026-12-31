package com.example.data.remote

import com.example.data.local.AiConfigStorage
import kotlinx.coroutines.delay

enum class AiActionType(val label: String, val description: String) {
  OCR(
    label = "OCR",
    description = "Transcribe EN / BN / HI handwriting from this page",
  ),
  SUMMARIZE(
    label = "Summarize",
    description = "Generate bullet summary & action checklist",
  ),
  AUTO_ORGANIZE(
    label = "Auto-Tag",
    description = "Suggest matching folder & up to 5 tags",
  ),
  ASK_AI(
    label = "Ask AI",
    description = "Explain sketches, equations, or ask about notes",
  ),
}

data class AiRequest(
  val noteId: String,
  val noteTitle: String,
  val action: AiActionType,
  val prompt: String,
  val strokeCount: Int,
  val templateName: String,
  val imageBase64Jpeg: String? = null,
  val existingOcrText: String = "",
  val existingCategoryPaths: List<String> = emptyList(),
  val existingTagNames: List<String> = emptyList(),
  val notebookGroundingContext: String = "",
  val conversationHistory: List<Pair<String, String>> = emptyList(),
  val preferredLanguageName: String = "English",
)

data class AiResponse(
  val title: String,
  val body: String,
  val isPreviewStub: Boolean = false,
  val isError: Boolean = false,
  val modelUsed: String = "",
  val promptTokens: Long = 0L,
  val outputTokens: Long = 0L,
  val thoughtTokens: Long = 0L,
  val suggestion: AutoOrganizeSuggestion? = null,
)

/**
 * Abstraction for AI features on notebook pages and workspace chat.
 *
 * Group 3 uses [LiveGeminiAiService] backed by [GeminiApiClient].
 * Firebase AI Logic (`Firebase.ai`) can still be swapped in later without touching UI code.
 */
interface GeminiAiService {
  val isConnected: Boolean

  suspend fun runAction(request: AiRequest): AiResponse

  suspend fun transcribeAudio(
    audioBase64: String,
    mimeType: String = "audio/mp4",
    noteTitle: String = "",
  ): AiResponse
}

/**
 * Live implementation backed by [GeminiApiClient] (HTTPS + user's Keystore-encrypted key).
 */
class LiveGeminiAiService(
  private val apiClient: GeminiApiClient,
  private val configStorage: AiConfigStorage,
) : GeminiAiService {

  override val isConnected: Boolean
    get() = configStorage.hasApiKey()

  override suspend fun runAction(request: AiRequest): AiResponse {
    if (!configStorage.hasApiKey()) {
      return AiResponse(
        title = "API Key Needed",
        body = "Add your Gemini API key in Settings → Gemini AI to use ${request.action.label}.",
        isError = true,
      )
    }

    val fastModel = configStorage.getFastModel()
    val chatModel = configStorage.getChatModel()

    return when (request.action) {
      AiActionType.OCR -> runOcr(request, fastModel)
      AiActionType.SUMMARIZE -> runSummarize(request, fastModel)
      AiActionType.AUTO_ORGANIZE -> runAutoOrganize(request, fastModel)
      AiActionType.ASK_AI -> runAskAi(request, chatModel)
    }
  }

  private suspend fun runOcr(request: AiRequest, model: String): AiResponse {
    if (request.imageBase64Jpeg.isNullOrBlank()) {
      return AiResponse(
        title = "Nothing to Scan",
        body = "Draw or write something on this page first so NoteAI can transcribe it.",
        isError = true,
      )
    }
    val prompt =
      """
      Transcribe all handwritten or printed text, labels, equations, and diagram text from this notebook page image accurately.
      Keep the exact original language(s) used on the page (English or any Indian regional language including Assamese, Bengali, Bodo, Dogri, Gujarati, Hindi, Kannada, Kashmiri, Konkani, Maithili, Malayalam, Manipuri, Marathi, Nepali, Odia, Punjabi, Sanskrit, Santali, Sindhi, Tamil, Telugu, Urdu, or mixed).
      Return clean plain text preserving line breaks and bullet structure. Do not add commentary or preamble.
      """.trimIndent()

    return when (
      val res =
        apiClient.generateContent(
          modelId = model,
          prompt = prompt,
          systemInstruction = "You are a precise multilingual handwriting OCR engine supporting English and all 22 Eighth Schedule Indian languages.",
          imageBase64Jpeg = request.imageBase64Jpeg,
        )
    ) {
      is GeminiResult.Success ->
        AiResponse(
          title = "Handwriting OCR",
          body = res.data.text,
          modelUsed = res.data.modelUsed,
          promptTokens = res.data.promptTokens,
          outputTokens = res.data.outputTokens,
          thoughtTokens = res.data.thoughtTokens,
        )
      is GeminiResult.Failure ->
        AiResponse(title = "OCR Failed", body = res.userMessage, isError = true)
    }
  }

  private suspend fun runSummarize(request: AiRequest, model: String): AiResponse {
    if (request.imageBase64Jpeg.isNullOrBlank() && request.existingOcrText.isBlank()) {
      return AiResponse(
        title = "Empty Page",
        body = "Add strokes or OCR text to this note before generating a summary.",
        isError = true,
      )
    }
    val prompt = buildString {
      append("Summarize the notebook page \"${request.noteTitle}\".\n")
      append("Respond in ${request.preferredLanguageName} unless the note clearly uses another language.\n")
      append("Format strictly as:\n")
      append("Summary:\n• concise bullet points\n\nAction Items:\n☐ actionable checklist items (or write 'None found')\n")
      if (request.existingOcrText.isNotBlank()) {
        append("\nExisting OCR Text:\n${request.existingOcrText.take(4000)}")
      }
    }

    return when (
      val res =
        apiClient.generateContent(
          modelId = model,
          prompt = prompt,
          systemInstruction = "You synthesize handwritten notes into sharp bullet summaries and practical checklists in ${request.preferredLanguageName}.",
          imageBase64Jpeg = request.imageBase64Jpeg,
        )
    ) {
      is GeminiResult.Success ->
        AiResponse(
          title = "Summary & Checklist",
          body = res.data.text,
          modelUsed = res.data.modelUsed,
          promptTokens = res.data.promptTokens,
          outputTokens = res.data.outputTokens,
          thoughtTokens = res.data.thoughtTokens,
        )
      is GeminiResult.Failure ->
        AiResponse(title = "Summary Failed", body = res.userMessage, isError = true)
    }
  }

  private suspend fun runAutoOrganize(request: AiRequest, model: String): AiResponse {
    val pathsBlock =
      if (request.existingCategoryPaths.isEmpty()) "None yet"
      else request.existingCategoryPaths.joinToString("\n") { "- $it" }
    val tagsBlock =
      if (request.existingTagNames.isEmpty()) "None yet"
      else request.existingTagNames.joinToString(", ")

    val prompt =
      """
      Analyze this notebook note and recommend the best matching category and up to 5 concise tags.
      Note title: "${request.noteTitle}"
      Existing OCR text: "${request.existingOcrText.take(3000)}"

      Existing nested categories (prefer picking an EXACT path below if one fits, otherwise propose null):
      $pathsBlock

      Existing tags:
      $tagsBlock

      Respond ONLY with valid JSON matching this schema:
      {"categoryPath": "Parent › Child or null", "tags": ["Tag1", "Tag2"], "reason": "short 1-sentence reason"}
      """.trimIndent()

    return when (
      val res =
        apiClient.generateContent(
          modelId = model,
          prompt = prompt,
          systemInstruction = "You organize digital notebooks cleanly using strict JSON output.",
          imageBase64Jpeg = request.imageBase64Jpeg,
          expectJson = true,
        )
    ) {
      is GeminiResult.Success -> {
        val suggestion = apiClient.parseAutoOrganizeJson(res.data.text)
        AiResponse(
          title = "Suggested Folder & Tags",
          body = suggestion.reason.ifBlank { "Tap any suggestion below to apply it with one tap." },
          modelUsed = res.data.modelUsed,
          promptTokens = res.data.promptTokens,
          outputTokens = res.data.outputTokens,
          thoughtTokens = res.data.thoughtTokens,
          suggestion = suggestion,
        )
      }
      is GeminiResult.Failure ->
        AiResponse(title = "Auto-Tag Failed", body = res.userMessage, isError = true)
    }
  }

  private suspend fun runAskAi(request: AiRequest, model: String): AiResponse {
    val userPrompt = request.prompt.trim().ifEmpty {
      "Explain the contents, diagrams, or key ideas on this page."
    }
    val contextBlock = buildString {
      if (request.notebookGroundingContext.isNotBlank()) {
        append("Notebook Context:\n")
        append(request.notebookGroundingContext)
        append("\n\n")
      } else {
        append("Active Note: \"${request.noteTitle}\" (${request.templateName} paper)\n")
        if (request.existingOcrText.isNotBlank()) {
          append("Extracted OCR Text:\n${request.existingOcrText.take(4500)}\n\n")
        }
      }
      append("Question: $userPrompt")
    }

    return when (
      val res =
        apiClient.generateContent(
          modelId = model,
          prompt = contextBlock,
          systemInstruction =
            "You are NoteAI Assistant, a helpful personal notebook assistant fluent in English and all 22 Eighth Schedule Indian languages. Answer accurately using the provided notes and/or page image, including explaining sketches, diagrams, or math/science equations clearly. Reply in ${request.preferredLanguageName} unless the user asks in another language.",
          imageBase64Jpeg = request.imageBase64Jpeg,
          conversationHistory = request.conversationHistory,
        )
    ) {
      is GeminiResult.Success ->
        AiResponse(
          title = "NoteAI Assistant",
          body = res.data.text,
          modelUsed = res.data.modelUsed,
          promptTokens = res.data.promptTokens,
          outputTokens = res.data.outputTokens,
          thoughtTokens = res.data.thoughtTokens,
        )
      is GeminiResult.Failure ->
        AiResponse(title = "Request Failed", body = res.userMessage, isError = true)
    }
  }

  override suspend fun transcribeAudio(
    audioBase64: String,
    mimeType: String,
    noteTitle: String,
  ): AiResponse {
    if (!configStorage.hasApiKey()) {
      return AiResponse(
        title = "API Key Needed",
        body = "Add your Gemini API key in Settings → Gemini AI to transcribe audio notes.",
        isError = true,
      )
    }
    if (audioBase64.isBlank()) {
      return AiResponse(
        title = "Audio Empty",
        body = "Recording data is empty and cannot be transcribed.",
        isError = true,
      )
    }
    val model = configStorage.getFastModel()
    val prompt =
      """
      Transcribe this voice note accurately for the notebook page "${noteTitle.ifBlank { "Untitled Note" }}".
      Preserve the original spoken language (English or any Indian regional language including all 22 Eighth Schedule languages, or mixed).
      Return clean readable text with proper punctuation and paragraph breaks. Do not add commentary.
      """.trimIndent()

    return when (
      val res =
        apiClient.generateContent(
          modelId = model,
          prompt = prompt,
          systemInstruction = "You are a precise multilingual speech transcription engine supporting English and all 22 Eighth Schedule Indian languages.",
          audioBase64 = audioBase64,
          audioMimeType = mimeType,
        )
    ) {
      is GeminiResult.Success ->
        AiResponse(
          title = "Audio Transcript",
          body = res.data.text,
          modelUsed = res.data.modelUsed,
          promptTokens = res.data.promptTokens,
          outputTokens = res.data.outputTokens,
          thoughtTokens = res.data.thoughtTokens,
        )
      is GeminiResult.Failure ->
        AiResponse(title = "Transcription Failed", body = res.userMessage, isError = true)
    }
  }
}

/**
 * Fallback stub kept for previews and unit tests.
 */
class MockGeminiAiService : GeminiAiService {
  override val isConnected: Boolean = false

  override suspend fun runAction(request: AiRequest): AiResponse {
    delay(250L)
    return AiResponse(
      title = "${request.action.label} (Preview)",
      body = "Connect your Gemini API key in Settings → Gemini AI for live results.",
      isPreviewStub = true,
    )
  }

  override suspend fun transcribeAudio(
    audioBase64: String,
    mimeType: String,
    noteTitle: String,
  ): AiResponse {
    delay(250L)
    return AiResponse(
      title = "Audio Transcript (Preview)",
      body = "Connect your Gemini API key in Settings → Gemini AI for live transcription.",
      isPreviewStub = true,
    )
  }
}

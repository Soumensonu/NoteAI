package com.example.ui.study

import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Flip
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.local.AiConfigStorage
import com.example.data.media.NoteImageHelper
import com.example.data.media.ShareableContent
import com.example.data.model.AppLanguage
import com.example.data.model.NoteType
import com.example.data.model.PaperTemplate
import com.example.data.model.RichBlock
import com.example.data.model.RichBlockType
import com.example.data.model.RichMcqData
import com.example.data.model.RichPageDocument
import com.example.data.model.RichPageJsonHelper
import com.example.data.remote.GeminiApiClient
import com.example.data.remote.GeminiResult
import com.example.data.repository.NoteRepository
import com.example.ui.components.ShareExportSheet
import com.example.ui.theme.LocalNoteAiVisuals
import java.io.File
import java.util.UUID
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

enum class StudyToolKind {
  HUB,
  HANDWRITTEN_SCAN,
  SMART_SUMMARY,
  AUTO_QUIZ,
  FLASHCARDS,
  PHOTO_SOLVER,
}

enum class SummaryLength(val label: String, val instruction: String) {
  SHORT("Short", "Write 3-5 ultra-concise bullet points covering only core facts."),
  MEDIUM("Medium", "Write a clear balanced summary with short section bullets and key terms."),
  DETAILED("Detailed", "Write a comprehensive study summary with headings, key definitions, examples, and takeaways."),
}

@Serializable
private data class StudyMcqItem(
  val question: String = "",
  val options: List<String> = emptyList(),
  val correctIndex: Int = 0,
  val explanation: String = "",
)

@Serializable
private data class StudyFlashcardItem(
  val front: String = "",
  val back: String = "",
)

private val studyJson = Json {
  ignoreUnknownKeys = true
  isLenient = true
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyKitSheet(
  noteTitle: String,
  noteContextText: String,
  appLanguageCode: String,
  aiConfigStorage: AiConfigStorage,
  geminiApiClient: GeminiApiClient,
  noteRepository: NoteRepository,
  initialTool: StudyToolKind = StudyToolKind.HUB,
  isLockedContext: Boolean = false,
  sourceNoteId: String = "",
  onSaveTextToCurrentNote: ((String) -> Unit)? = null,
  onOpenCreatedNote: (String) -> Unit = {},
  onShowMessage: (String) -> Unit = {},
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val visuals = LocalNoteAiVisuals.current
  val context = LocalContext.current
  val clipboard = LocalClipboardManager.current
  val scope = rememberCoroutineScope()

  val isAiConfigured = remember { aiConfigStorage.hasApiKey() }
  val languageLabel = remember(appLanguageCode) { AppLanguage.fromCode(appLanguageCode).aiLanguageLabel }
  val hasNoteContext = noteContextText.isNotBlank()

  var activeTool by remember { mutableStateOf(initialTool) }
  var isRunning by remember { mutableStateOf(false) }
  var errorText by remember { mutableStateOf<String?>(null) }

  // Tool results
  var scannedMarkdown by remember { mutableStateOf("") }
  var summaryLength by remember { mutableStateOf(SummaryLength.MEDIUM) }
  var summaryResult by remember { mutableStateOf("") }
  var quizItems by remember { mutableStateOf<List<StudyMcqItem>>(emptyList()) }
  val selectedQuizAnswers = remember { mutableStateMapOf<Int, Int>() }
  var flashcards by remember { mutableStateOf<List<StudyFlashcardItem>>(emptyList()) }
  var flashcardIndex by remember { mutableIntStateOf(0) }
  var isFlashcardFlipped by remember { mutableStateOf(false) }
  var solverResult by remember { mutableStateOf("") }
  var showShareSheet by remember { mutableStateOf(false) }

  // Camera capture target
  var pendingPhotoTarget by remember { mutableStateOf<StudyToolKind?>(null) }
  var pendingCameraFile by remember { mutableStateOf<File?>(null) }

  fun processImageForTool(uriOrPath: String, isFilePath: Boolean, target: StudyToolKind) {
    if (!isAiConfigured) {
      errorText = "Add your Gemini API key in Settings → Gemini AI first."
      return
    }
    isRunning = true
    errorText = null
    activeTool = target
    scope.launch {
      val savedPath =
        if (isFilePath) {
          uriOrPath
        } else {
          NoteImageHelper.importImageFromUri(context, Uri.parse(uriOrPath))?.absolutePath
        }
      val bytes = savedPath?.let { NoteImageHelper.loadJpegBytesForOcr(it) }
      if (bytes == null) {
        isRunning = false
        errorText = "Could not load image. Please try another photo."
        return@launch
      }
      val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
      val prompt =
        if (target == StudyToolKind.HANDWRITTEN_SCAN) {
          """
          Convert these handwritten or printed notes into clean, well-structured Markdown notes.
          Preserve the original language(s) (or clarify cleanly if mixed).
          Use:
          - `# Title` for the main topic (first line)
          - `## Heading` for sections
          - `- bullet point` for lists
          - `- [ ] item` for any tasks or action items
          Do not add preamble or commentary.
          """.trimIndent()
        } else {
          """
          Solve this question, equation, diagram, or problem shown in the photo step by step.
          Respond in $languageLabel.
          Format cleanly with:
          - Problem Summary
          - Step-by-Step Solution
          - Final Answer
          """.trimIndent()
        }
      val model =
        if (target == StudyToolKind.PHOTO_SOLVER) aiConfigStorage.getChatModel()
        else aiConfigStorage.getFastModel()

      when (
        val res =
          geminiApiClient.generateContent(
            modelId = model,
            prompt = prompt,
            systemInstruction =
              if (target == StudyToolKind.HANDWRITTEN_SCAN)
                "You are an expert multilingual handwriting-to-structured-notes converter supporting English and all 22 Indian languages."
              else
                "You are a clear, patient math and science tutor. Explain steps concisely in $languageLabel.",
            imageBase64Jpeg = base64,
          )
      ) {
        is GeminiResult.Success -> {
          if (target == StudyToolKind.HANDWRITTEN_SCAN) {
            scannedMarkdown = res.data.text.trim()
          } else {
            solverResult = res.data.text.trim()
          }
          isRunning = false
        }
        is GeminiResult.Failure -> {
          isRunning = false
          errorText = res.userMessage
        }
      }
    }
  }

  val galleryLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      val target = pendingPhotoTarget ?: StudyToolKind.HANDWRITTEN_SCAN
      if (uri != null) {
        processImageForTool(uri.toString(), isFilePath = false, target = target)
      }
    }

  val cameraLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
      val file = pendingCameraFile
      val target = pendingPhotoTarget ?: StudyToolKind.HANDWRITTEN_SCAN
      pendingCameraFile = null
      if (ok && file != null && file.exists()) {
        processImageForTool(file.absolutePath, isFilePath = true, target = target)
      } else {
        file?.delete()
      }
    }

  fun launchGallery(target: StudyToolKind) {
    pendingPhotoTarget = target
    galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
  }

  fun launchCamera(target: StudyToolKind) {
    pendingPhotoTarget = target
    runCatching {
      val dir = NoteImageHelper.getNoteImagesDir(context)
      val file = File(dir, "study_cam_${UUID.randomUUID()}.jpg")
      pendingCameraFile = file
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      cameraLauncher.launch(uri)
    }.onFailure {
      pendingCameraFile?.delete()
      pendingCameraFile = null
      errorText = "Camera is unavailable on this device."
    }
  }

  fun runSmartSummary(length: SummaryLength) {
    if (!isAiConfigured) {
      errorText = "Add your Gemini API key in Settings → Gemini AI first."
      return
    }
    if (!hasNoteContext) {
      errorText = "Open a note with text or OCR content to summarize, or use Handwritten Scan."
      return
    }
    summaryLength = length
    isRunning = true
    errorText = null
    scope.launch {
      val prompt =
        """
        Summarize the following note titled "${noteTitle.ifBlank { "Study Note" }}".
        ${length.instruction}
        Respond in $languageLabel.

        Content:
        ${noteContextText.take(6500)}
        """.trimIndent()
      when (
        val res =
          geminiApiClient.generateContent(
            modelId = aiConfigStorage.getFastModel(),
            prompt = prompt,
            systemInstruction = "You create crisp, accurate study summaries in $languageLabel.",
          )
      ) {
        is GeminiResult.Success -> {
          summaryResult = res.data.text.trim()
          isRunning = false
        }
        is GeminiResult.Failure -> {
          isRunning = false
          errorText = res.userMessage
        }
      }
    }
  }

  fun runAutoQuiz() {
    if (!isAiConfigured) {
      errorText = "Add your Gemini API key in Settings → Gemini AI first."
      return
    }
    if (!hasNoteContext) {
      errorText = "Open a note with text or OCR content first to generate a quiz."
      return
    }
    isRunning = true
    errorText = null
    selectedQuizAnswers.clear()
    scope.launch {
      val prompt =
        """
        Create 5 multiple-choice practice questions from the study note below.
        Respond in $languageLabel.
        Output ONLY a valid JSON array matching:
        [{"question":"...","options":["A","B","C","D"],"correctIndex":0,"explanation":"short reason"}]

        Content:
        ${noteContextText.take(6500)}
        """.trimIndent()
      when (
        val res =
          geminiApiClient.generateContent(
            modelId = aiConfigStorage.getFastModel(),
            prompt = prompt,
            systemInstruction = "Return ONLY a valid JSON array of MCQs with no markdown fences.",
            expectJson = true,
          )
      ) {
        is GeminiResult.Success -> {
          val parsed = parseQuizJson(res.data.text)
          if (parsed.isEmpty()) {
            errorText = "Could not parse quiz questions. Please try again."
          } else {
            quizItems = parsed
          }
          isRunning = false
        }
        is GeminiResult.Failure -> {
          isRunning = false
          errorText = res.userMessage
        }
      }
    }
  }

  fun runFlashcards() {
    if (!isAiConfigured) {
      errorText = "Add your Gemini API key in Settings → Gemini AI first."
      return
    }
    if (!hasNoteContext) {
      errorText = "Open a note with text or OCR content first to generate flashcards."
      return
    }
    isRunning = true
    errorText = null
    flashcardIndex = 0
    isFlashcardFlipped = false
    scope.launch {
      val prompt =
        """
        Create 6 concise active-recall flashcards from the study note below.
        Respond in $languageLabel.
        Output ONLY a valid JSON array matching:
        [{"front":"question or term","back":"short crisp answer"}]

        Content:
        ${noteContextText.take(6500)}
        """.trimIndent()
      when (
        val res =
          geminiApiClient.generateContent(
            modelId = aiConfigStorage.getFastModel(),
            prompt = prompt,
            systemInstruction = "Return ONLY a valid JSON array of flashcards with no markdown fences.",
            expectJson = true,
          )
      ) {
        is GeminiResult.Success -> {
          val parsed = parseFlashcardJson(res.data.text)
          if (parsed.isEmpty()) {
            errorText = "Could not parse flashcards. Please try again."
          } else {
            flashcards = parsed
            if (!isLockedContext) {
              val isAllowedForWidget =
                if (sourceNoteId.isBlank()) {
                  true
                } else {
                  kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    val db = com.example.data.local.AppDatabase.getInstance(context)
                    val cats = runCatching { db.categoryDao().getAllCategories() }.getOrDefault(emptyList())
                    val note = runCatching { db.noteDao().getNoteById(sourceNoteId) }.getOrNull()
                    com.example.ui.widgets.WidgetPrivacyFilter.isNoteVisible(note, cats)
                  }
                }
              if (isAllowedForWidget) {
                com.example.ui.widgets.WidgetPrefsStore.saveFlashcards(
                  context = context,
                  cards = parsed.map {
                    com.example.ui.widgets.WidgetFlashcard(
                      front = it.front,
                      back = it.back,
                      sourceTitle = noteTitle,
                      sourceNoteId = sourceNoteId,
                    )
                  },
                )
              }
            }
          }
          isRunning = false
        }
        is GeminiResult.Failure -> {
          isRunning = false
          errorText = res.userMessage
        }
      }
    }
  }

  fun saveScanAsSimpleNote() {
    val clean = scannedMarkdown.trim()
    if (clean.isEmpty()) return
    val title = extractScanTitle(clean)
    scope.launch {
      val note =
        noteRepository.createNote(
          title = title,
          template = PaperTemplate.BLANK,
          initialBodyText = clean,
          noteType = NoteType.STANDARD,
        )
      onShowMessage("Saved as Simple Note")
      onDismiss()
      onOpenCreatedNote(note.id)
    }
  }

  fun saveScanAsRichPage() {
    val clean = scannedMarkdown.trim()
    if (clean.isEmpty()) return
    val title = extractScanTitle(clean)
    val doc = markdownToRichPageDocument(clean)
    val json = RichPageJsonHelper.encode(doc)
    scope.launch {
      val note =
        noteRepository.createNote(
          title = title,
          template = PaperTemplate.BLANK,
          initialBodyText = clean,
          noteType = NoteType.RICH_PAGE,
          initialRichPageJson = json,
        )
      onShowMessage("Saved as Rich Page")
      onDismiss()
      onOpenCreatedNote(note.id)
    }
  }

  val sheetBg = if (visuals.isDark) Color(0xFF0A1120) else MaterialTheme.colorScheme.surface
  val cyan = Color(0xFF22D3EE)
  val violet = Color(0xFF8B5CF6)
  val accentBrush = Brush.horizontalGradient(listOf(cyan, violet))

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = sheetBg,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(max = 680.dp)
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (activeTool != StudyToolKind.HUB) {
          IconButton(
            onClick = {
              activeTool = StudyToolKind.HUB
              errorText = null
            },
            modifier = Modifier.testTag("study_kit_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = "Back to Study Kit",
              tint = MaterialTheme.colorScheme.onSurface,
            )
          }
        } else {
          Box(
            modifier =
              Modifier
                .size(42.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(cyan.copy(alpha = 0.28f), violet.copy(alpha = 0.30f)))),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Outlined.School,
              contentDescription = null,
              tint = if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(22.dp),
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text =
              when (activeTool) {
                StudyToolKind.HUB -> "Study Kit"
                StudyToolKind.HANDWRITTEN_SCAN -> "Handwritten Scan"
                StudyToolKind.SMART_SUMMARY -> "Smart Summary"
                StudyToolKind.AUTO_QUIZ -> "Auto Quiz / MCQ"
                StudyToolKind.FLASHCARDS -> "Flashcards"
                StudyToolKind.PHOTO_SOLVER -> "Photo Solver"
              },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text =
              if (!isAiConfigured) "Add Gemini API key in Settings → Gemini AI"
              else if (noteTitle.isNotBlank()) "NoteAI Assistant • $noteTitle • $languageLabel"
              else "NoteAI Assistant • $languageLabel",
            style = MaterialTheme.typography.bodySmall,
            color = if (!isAiConfigured) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        val canShareCurrentTool = when (activeTool) {
          StudyToolKind.AUTO_QUIZ -> quizItems.isNotEmpty()
          StudyToolKind.SMART_SUMMARY -> summaryResult.isNotBlank()
          StudyToolKind.HANDWRITTEN_SCAN -> scannedMarkdown.isNotBlank()
          StudyToolKind.FLASHCARDS -> flashcards.isNotEmpty()
          StudyToolKind.PHOTO_SOLVER -> solverResult.isNotBlank()
          StudyToolKind.HUB -> false
        }
        if (canShareCurrentTool) {
          IconButton(
            onClick = { showShareSheet = true },
            modifier = Modifier.testTag("study_kit_share_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Share,
              contentDescription = "Share & Export",
              tint = if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.primary,
            )
          }
        }
        IconButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("study_kit_close_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Close Study Kit",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      errorText?.let { err ->
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = err,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp),
          )
        }
      }

      AnimatedContent(
        targetState = activeTool,
        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
        label = "study_kit_content",
      ) { tool ->
        when (tool) {
          StudyToolKind.HUB -> {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              // Prominent Handwritten Scan to Note card
              Surface(
                shape = RoundedCornerShape(20.dp),
                color = if (visuals.isDark) Color(0xFF101B33) else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                border = BorderStroke(1.2.dp, accentBrush),
                modifier = Modifier.fillMaxWidth().testTag("study_scan_card"),
              ) {
                Column(
                  modifier = Modifier.padding(16.dp),
                  verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                  ) {
                    Box(
                      modifier =
                        Modifier
                          .size(44.dp)
                          .clip(RoundedCornerShape(14.dp))
                          .background(Brush.linearGradient(listOf(cyan.copy(alpha = 0.25f), violet.copy(alpha = 0.28f)))),
                      contentAlignment = Alignment.Center,
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.DocumentScanner,
                        contentDescription = null,
                        tint = if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.primary,
                      )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                      Text(
                        text = "Handwritten Scan to Note",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                      )
                      Text(
                        text = "Convert notebook photos into clean headings, bullets & text",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Button(
                      onClick = { launchCamera(StudyToolKind.HANDWRITTEN_SCAN) },
                      shape = RoundedCornerShape(14.dp),
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("study_scan_camera_btn"),
                    ) {
                      Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(Modifier.width(6.dp))
                      Text("Camera")
                    }
                    OutlinedButton(
                      onClick = { launchGallery(StudyToolKind.HANDWRITTEN_SCAN) },
                      shape = RoundedCornerShape(14.dp),
                      border = BorderStroke(1.dp, cyan.copy(alpha = 0.55f)),
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("study_scan_gallery_btn"),
                    ) {
                      Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                      Spacer(Modifier.width(6.dp))
                      Text("Gallery")
                    }
                  }
                }
              }

              // Flat 2x2 Study Grid
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                StudyGridCard(
                  title = "Smart Summary",
                  subtitle = "Short, Medium, Detailed",
                  icon = Icons.Outlined.Summarize,
                  accent = cyan,
                  onClick = {
                    activeTool = StudyToolKind.SMART_SUMMARY
                    if (summaryResult.isBlank() && hasNoteContext && isAiConfigured) {
                      runSmartSummary(summaryLength)
                    }
                  },
                  modifier = Modifier.weight(1f).testTag("study_grid_summary"),
                )
                StudyGridCard(
                  title = "Auto Quiz / MCQ",
                  subtitle = "Practice & explanations",
                  icon = Icons.Outlined.Quiz,
                  accent = violet,
                  onClick = {
                    activeTool = StudyToolKind.AUTO_QUIZ
                    if (quizItems.isEmpty() && hasNoteContext && isAiConfigured) {
                      runAutoQuiz()
                    }
                  },
                  modifier = Modifier.weight(1f).testTag("study_grid_quiz"),
                )
              }
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                StudyGridCard(
                  title = "Flashcards",
                  subtitle = "Flip-to-reveal deck",
                  icon = Icons.Outlined.Style,
                  accent = Color(0xFF34D399),
                  onClick = {
                    activeTool = StudyToolKind.FLASHCARDS
                    if (flashcards.isEmpty() && hasNoteContext && isAiConfigured) {
                      runFlashcards()
                    }
                  },
                  modifier = Modifier.weight(1f).testTag("study_grid_flashcards"),
                )
                StudyGridCard(
                  title = "Photo Solver",
                  subtitle = "Step-by-step solutions",
                  icon = Icons.Rounded.AutoAwesome,
                  accent = Color(0xFFF59E0B),
                  onClick = { activeTool = StudyToolKind.PHOTO_SOLVER },
                  modifier = Modifier.weight(1f).testTag("study_grid_solver"),
                )
              }
            }
          }

          StudyToolKind.HANDWRITTEN_SCAN -> {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                OutlinedButton(
                  onClick = { launchCamera(StudyToolKind.HANDWRITTEN_SCAN) },
                  enabled = !isRunning,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                  Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Retake")
                }
                OutlinedButton(
                  onClick = { launchGallery(StudyToolKind.HANDWRITTEN_SCAN) },
                  enabled = !isRunning,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                  Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Pick Photo")
                }
              }

              if (isRunning) {
                StudyLoadingCard("Converting handwriting into structured notes…")
              } else if (scannedMarkdown.isNotBlank()) {
                ResultGlassCard(scannedMarkdown)
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Button(
                    onClick = { saveScanAsSimpleNote() },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("save_scan_simple_note_btn"),
                  ) {
                    Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Simple Note", maxLines = 1, overflow = TextOverflow.Ellipsis)
                  }
                  Button(
                    onClick = { saveScanAsRichPage() },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = violet, contentColor = Color.White),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("save_scan_rich_page_btn"),
                  ) {
                    Icon(Icons.Rounded.NoteAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save Rich Page", maxLines = 1, overflow = TextOverflow.Ellipsis)
                  }
                }
                OutlinedButton(
                  onClick = {
                    clipboard.setText(AnnotatedString(scannedMarkdown))
                    onShowMessage("Copied to clipboard")
                  },
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                  Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Copy Text")
                }
              }
            }
          }

          StudyToolKind.SMART_SUMMARY -> {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                SummaryLength.entries.forEach { len ->
                  FilterChip(
                    selected = summaryLength == len,
                    onClick = { runSmartSummary(len) },
                    label = { Text(len.label) },
                    enabled = !isRunning,
                    colors =
                      FilterChipDefaults.filterChipColors(
                        selectedContainerColor = cyan.copy(alpha = 0.22f),
                        selectedLabelColor = if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.primary,
                      ),
                    modifier = Modifier.weight(1f).testTag("summary_length_${len.name.lowercase()}"),
                  )
                }
              }
              if (isRunning) {
                StudyLoadingCard("Generating ${summaryLength.label.lowercase()} summary…")
              } else if (summaryResult.isNotBlank()) {
                ResultGlassCard(summaryResult)
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  OutlinedButton(
                    onClick = {
                      clipboard.setText(AnnotatedString(summaryResult))
                      onShowMessage("Summary copied")
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                  ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy")
                  }
                  if (onSaveTextToCurrentNote != null) {
                    Button(
                      onClick = {
                        onSaveTextToCurrentNote("✨ ${summaryLength.label} Summary:\n$summaryResult")
                        onShowMessage("Added summary to note")
                      },
                      shape = RoundedCornerShape(14.dp),
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                      Text("Save to Note")
                    }
                  }
                }
              } else {
                Button(
                  onClick = { runSmartSummary(summaryLength) },
                  enabled = hasNoteContext && isAiConfigured,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                  Text("Generate Summary")
                }
              }
            }
          }

          StudyToolKind.AUTO_QUIZ -> {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              if (isRunning) {
                StudyLoadingCard("Building practice MCQs from your note…")
              } else if (quizItems.isNotEmpty()) {
                quizItems.forEachIndexed { qIdx, item ->
                  val picked = selectedQuizAnswers[qIdx]
                  Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (visuals.isDark) Color(0xFF121D36) else MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, visuals.glassBorderTop),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Column(
                      modifier = Modifier.padding(14.dp),
                      verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                      Text(
                        text = "${qIdx + 1}. ${item.question}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                      )
                      item.options.forEachIndexed { oIdx, opt ->
                        val isPicked = picked == oIdx
                        val isCorrect = oIdx == item.correctIndex
                        val rowBg =
                          when {
                            picked == null -> Color.Transparent
                            isCorrect -> Color(0xFF10B981).copy(alpha = 0.20f)
                            isPicked -> Color(0xFFEF4444).copy(alpha = 0.20f)
                            else -> Color.Transparent
                          }
                        val rowBorder =
                          when {
                            picked == null -> visuals.glassBorderTop
                            isCorrect -> Color(0xFF10B981).copy(alpha = 0.65f)
                            isPicked -> Color(0xFFEF4444).copy(alpha = 0.65f)
                            else -> visuals.glassBorderTop
                          }
                        Surface(
                          shape = RoundedCornerShape(12.dp),
                          color = rowBg,
                          border = BorderStroke(1.dp, rowBorder),
                          modifier =
                            Modifier
                              .fillMaxWidth()
                              .minimumInteractiveComponentSize()
                              .clip(RoundedCornerShape(12.dp))
                              .clickable { selectedQuizAnswers[qIdx] = oIdx },
                        ) {
                          Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                          ) {
                            Text(
                              text = "${('A' + oIdx)}.",
                              style = MaterialTheme.typography.labelMedium,
                              fontWeight = FontWeight.Bold,
                              color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                              text = opt,
                              style = MaterialTheme.typography.bodySmall,
                              color = MaterialTheme.colorScheme.onSurface,
                              modifier = Modifier.weight(1f),
                            )
                            if (picked != null && isCorrect) {
                              Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = "Correct",
                                tint = Color(0xFF10B981),
                                modifier = Modifier.size(18.dp),
                              )
                            }
                          }
                        }
                      }
                      if (picked != null && item.explanation.isNotBlank()) {
                        Text(
                          text = item.explanation,
                          style = MaterialTheme.typography.bodySmall,
                          color = if (visuals.isDark) Color(0xFF93C5FD) else MaterialTheme.colorScheme.primary,
                        )
                      }
                    }
                  }
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  OutlinedButton(
                    onClick = { runAutoQuiz() },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                  ) {
                    Text("Regenerate")
                  }
                  Button(
                    onClick = { showShareSheet = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("quiz_share_export_button"),
                  ) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share / Export")
                  }
                }
              } else {
                Button(
                  onClick = { runAutoQuiz() },
                  enabled = hasNoteContext && isAiConfigured,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                  Text("Generate MCQ Quiz")
                }
              }
            }
          }

          StudyToolKind.FLASHCARDS -> {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              if (isRunning) {
                StudyLoadingCard("Creating active-recall flashcards…")
              } else if (flashcards.isNotEmpty()) {
                val safeIdx = flashcardIndex.coerceIn(0, flashcards.lastIndex)
                val card = flashcards[safeIdx]
                Text(
                  text = "Card ${safeIdx + 1} of ${flashcards.size} • Tap to flip",
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center,
                  modifier = Modifier.fillMaxWidth(),
                )
                Surface(
                  shape = RoundedCornerShape(22.dp),
                  color =
                    if (isFlashcardFlipped) violet.copy(alpha = if (visuals.isDark) 0.24f else 0.14f)
                    else if (visuals.isDark) Color(0xFF121D36) else MaterialTheme.colorScheme.surfaceContainerLow,
                  border = BorderStroke(1.2.dp, if (isFlashcardFlipped) violet else cyan.copy(alpha = 0.6f)),
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .heightIn(min = 190.dp)
                      .clip(RoundedCornerShape(22.dp))
                      .clickable { isFlashcardFlipped = !isFlashcardFlipped }
                      .testTag("study_flashcard_surface"),
                ) {
                  Column(
                    modifier = Modifier.fillMaxWidth().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                  ) {
                    Text(
                      text = if (isFlashcardFlipped) "ANSWER" else "QUESTION",
                      style = MaterialTheme.typography.labelSmall,
                      fontWeight = FontWeight.Bold,
                      color = if (isFlashcardFlipped) violet else cyan,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                      text = if (isFlashcardFlipped) card.back else card.front,
                      style = MaterialTheme.typography.titleMedium,
                      color = MaterialTheme.colorScheme.onSurface,
                      textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(14.dp))
                    Icon(
                      imageVector = Icons.Outlined.Flip,
                      contentDescription = "Flip flashcard",
                      tint = MaterialTheme.colorScheme.onSurfaceVariant,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                }
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  OutlinedButton(
                    onClick = {
                      if (safeIdx > 0) {
                        flashcardIndex = safeIdx - 1
                        isFlashcardFlipped = false
                      }
                    },
                    enabled = safeIdx > 0,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                  ) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = null)
                    Text("Prev")
                  }
                  OutlinedButton(
                    onClick = { runFlashcards() },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                  ) {
                    Text("Refresh")
                  }
                  Button(
                    onClick = {
                      if (safeIdx < flashcards.lastIndex) {
                        flashcardIndex = safeIdx + 1
                        isFlashcardFlipped = false
                      }
                    },
                    enabled = safeIdx < flashcards.lastIndex,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                  ) {
                    Text("Next")
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                  }
                }
              } else {
                Button(
                  onClick = { runFlashcards() },
                  enabled = hasNoteContext && isAiConfigured,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) {
                  Text("Generate Flashcards")
                }
              }
            }
          }

          StudyToolKind.PHOTO_SOLVER -> {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Text(
                text = "Snap or pick a photo of any math, physics, or chemistry problem for a step-by-step solution.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Button(
                  onClick = { launchCamera(StudyToolKind.PHOTO_SOLVER) },
                  enabled = !isRunning,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("photo_solver_camera_btn"),
                ) {
                  Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Take Photo")
                }
                OutlinedButton(
                  onClick = { launchGallery(StudyToolKind.PHOTO_SOLVER) },
                  enabled = !isRunning,
                  shape = RoundedCornerShape(14.dp),
                  modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("photo_solver_gallery_btn"),
                ) {
                  Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Gallery")
                }
              }
              if (isRunning) {
                StudyLoadingCard("Solving step by step…")
              } else if (solverResult.isNotBlank()) {
                ResultGlassCard(solverResult)
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  OutlinedButton(
                    onClick = {
                      clipboard.setText(AnnotatedString(solverResult))
                      onShowMessage("Solution copied")
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                  ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy")
                  }
                  if (onSaveTextToCurrentNote != null) {
                    Button(
                      onClick = {
                        onSaveTextToCurrentNote("✨ Photo Solver:\n$solverResult")
                        onShowMessage("Saved solution to note")
                      },
                      shape = RoundedCornerShape(14.dp),
                      modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                      Text("Save to Note")
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showShareSheet) {
    val shareContent = when (activeTool) {
      StudyToolKind.AUTO_QUIZ -> ShareableContent.StudyKitQuizContent(
        displayTitle = if (noteTitle.isNotBlank()) "$noteTitle — Quiz" else "Study Kit Quiz",
        subtitle = "NoteAI Assistant • ${quizItems.size} MCQs",
        mcqs = quizItems.map { q ->
          RichMcqData(
            question = q.question,
            options = q.options,
            correctIndex = q.correctIndex,
            explanation = q.explanation,
          )
        },
        isLocked = isLockedContext,
      )
      StudyToolKind.SMART_SUMMARY -> ShareableContent.StudyKitQuizContent(
        displayTitle = if (noteTitle.isNotBlank()) "$noteTitle — Summary" else "Smart Summary",
        subtitle = "NoteAI Assistant • ${summaryLength.label} Summary",
        markdownContent = summaryResult,
        isLocked = isLockedContext,
      )
      StudyToolKind.HANDWRITTEN_SCAN -> ShareableContent.StudyKitQuizContent(
        displayTitle = if (noteTitle.isNotBlank()) "$noteTitle — Scan" else "Handwritten Scan",
        subtitle = "NoteAI Assistant • OCR Notes",
        markdownContent = scannedMarkdown,
        isLocked = isLockedContext,
      )
      StudyToolKind.FLASHCARDS -> ShareableContent.StudyKitQuizContent(
        displayTitle = if (noteTitle.isNotBlank()) "$noteTitle — Flashcards" else "Flashcards",
        subtitle = "NoteAI Assistant • ${flashcards.size} cards",
        markdownContent = flashcards.mapIndexed { idx, fc ->
          "${idx + 1}. Q: ${fc.front}\n   A: ${fc.back}"
        }.joinToString("\n\n"),
        isLocked = isLockedContext,
      )
      StudyToolKind.PHOTO_SOLVER -> ShareableContent.StudyKitQuizContent(
        displayTitle = if (noteTitle.isNotBlank()) "$noteTitle — Solution" else "Photo Solver Solution",
        subtitle = "NoteAI Assistant • Step-by-Step",
        markdownContent = solverResult,
        isLocked = isLockedContext,
      )
      StudyToolKind.HUB -> null
    }
    if (shareContent != null) {
      ShareExportSheet(
        content = shareContent,
        onDismiss = { showShareSheet = false },
        onShowMessage = onShowMessage,
      )
    } else {
      showShareSheet = false
    }
  }
}

@Composable
private fun StudyGridCard(
  title: String,
  subtitle: String,
  icon: ImageVector,
  accent: Color,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val visuals = LocalNoteAiVisuals.current
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = if (visuals.isDark) Color(0xFF101A30) else MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, accent.copy(alpha = if (visuals.isDark) 0.42f else 0.35f)),
    modifier =
      modifier
        .heightIn(min = 112.dp)
        .clip(RoundedCornerShape(18.dp))
        .clickable(onClick = onClick),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(accent.copy(alpha = 0.18f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(20.dp),
        )
      }
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun StudyLoadingCard(message: String) {
  val visuals = LocalNoteAiVisuals.current
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = if (visuals.isDark) Color(0xFF101A30) else MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, Color(0xFF22D3EE).copy(alpha = 0.35f)),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier.padding(18.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      CircularProgressIndicator(
        modifier = Modifier.size(22.dp),
        strokeWidth = 2.5.dp,
        color = Color(0xFF22D3EE),
      )
      Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
private fun ResultGlassCard(text: String) {
  val visuals = LocalNoteAiVisuals.current
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = if (visuals.isDark) Color(0xFF101A30) else MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, visuals.glassBorderTop),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.bodyMedium,
      color = MaterialTheme.colorScheme.onSurface,
      modifier = Modifier.padding(16.dp),
    )
  }
}

private fun extractJsonArraySlice(raw: String): String {
  val trimmed = raw.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
  val start = trimmed.indexOf('[')
  val end = trimmed.lastIndexOf(']')
  return if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed
}

private fun parseQuizJson(raw: String): List<StudyMcqItem> =
  runCatching {
    val slice = extractJsonArraySlice(raw)
    studyJson.decodeFromString<List<StudyMcqItem>>(slice).filter {
      it.question.isNotBlank() && it.options.size >= 2
    }
  }.getOrDefault(emptyList())

private fun parseFlashcardJson(raw: String): List<StudyFlashcardItem> =
  runCatching {
    val slice = extractJsonArraySlice(raw)
    studyJson.decodeFromString<List<StudyFlashcardItem>>(slice).filter {
      it.front.isNotBlank() && it.back.isNotBlank()
    }
  }.getOrDefault(emptyList())

private fun extractScanTitle(markdown: String): String {
  val firstNonBlank =
    markdown.lines().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: "Scanned Note"
  return firstNonBlank.trimStart('#', '-', '*', ' ').take(48).ifBlank { "Scanned Note" }
}

private fun markdownToRichPageDocument(markdown: String): RichPageDocument {
  val blocks = mutableListOf<RichBlock>()
  markdown.lines().forEach { line ->
    val trimmed = line.trim()
    if (trimmed.isEmpty()) return@forEach
    when {
      trimmed.startsWith("### ") ->
        blocks.add(RichBlock(type = RichBlockType.H3, text = trimmed.removePrefix("### ").trim()))
      trimmed.startsWith("## ") ->
        blocks.add(RichBlock(type = RichBlockType.H2, text = trimmed.removePrefix("## ").trim()))
      trimmed.startsWith("# ") ->
        blocks.add(RichBlock(type = RichBlockType.H1, text = trimmed.removePrefix("# ").trim()))
      trimmed.startsWith("- [ ] ") ->
        blocks.add(RichBlock(type = RichBlockType.TODO, text = trimmed.removePrefix("- [ ] ").trim(), isChecked = false))
      trimmed.startsWith("- [x] ", ignoreCase = true) ->
        blocks.add(RichBlock(type = RichBlockType.TODO, text = trimmed.substring(6).trim(), isChecked = true))
      trimmed.startsWith("- ") || trimmed.startsWith("• ") || trimmed.startsWith("* ") ->
        blocks.add(RichBlock(type = RichBlockType.BULLET, text = trimmed.substring(2).trim()))
      else -> blocks.add(RichBlock(type = RichBlockType.TEXT, text = trimmed))
    }
  }
  return RichPageDocument(
    iconEmoji = "📝",
    coverType = "GRADIENT",
    coverValue = "aurora_cyan",
    blocks = if (blocks.isNotEmpty()) blocks else listOf(RichBlock(type = RichBlockType.TEXT, text = markdown)),
  )
}

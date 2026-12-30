package com.example.ui.canvas

import androidx.compose.ui.graphics.Color
import androidx.ink.brush.Brush
import androidx.ink.geometry.AffineTransform
import androidx.ink.geometry.Intersection.intersects
import androidx.ink.geometry.MutableParallelogram
import androidx.ink.geometry.MutableSegment
import androidx.ink.geometry.MutableVec
import androidx.ink.strokes.Stroke
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import android.graphics.Bitmap
import com.example.data.local.AiChatMessageEntity
import com.example.data.local.InkStorageSerializer
import com.example.data.local.NoteAudioEntity
import com.example.data.local.NoteTapeEntity
import com.example.data.local.PreferencesRepository
import com.example.data.media.AudioRecorderHelper
import com.example.data.media.ExportPageData
import com.example.data.media.PdfDocumentHelper
import com.example.data.media.RecordedAudioResult
import com.example.data.media.NoteImageHelper
import com.example.data.model.ChecklistItem
import com.example.data.model.NoteContentJsonHelper
import com.example.data.model.CategoryHierarchyHelper
import com.example.data.model.CategoryItem
import com.example.data.model.InkTool
import com.example.data.model.NoteItem
import com.example.data.model.NoteLinkItem
import com.example.data.model.PaperTemplate
import com.example.data.model.SyncStatus
import com.example.data.model.TagItem
import com.example.data.remote.AiActionType
import com.example.data.remote.AiRequest
import com.example.data.remote.AiResponse
import com.example.data.remote.GeminiAiService
import com.example.data.repository.NoteRepository
import com.example.ui.theme.InkPresetColors
import java.io.OutputStream
import java.util.IdentityHashMap
import java.util.UUID
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DrawingUiState(
  val noteId: String = "",
  val title: String = "Untitled Note",
  val template: PaperTemplate = PaperTemplate.DOT_GRID,
  val syncStatus: SyncStatus = SyncStatus.LOCAL,
  val strokes: List<Stroke> = emptyList(),
  val isLoading: Boolean = true,
  val isSaving: Boolean = false,
  val selectedTool: InkTool = InkTool.PRESSURE_PEN,
  val selectedColor: Color = InkPresetColors.first(),
  val brushSize: Float = InkTool.PRESSURE_PEN.defaultSize,
  val isEraserMode: Boolean = false,
  val isTapeMode: Boolean = false,
  val selectedTapeColorHex: String = TapeColorPresets.first().hex,
  val currentPageIndex: Int = 0,
  val totalPageCount: Int = 1,
  val pdfFilePath: String? = null,
  val pdfPageBitmap: Bitmap? = null,
  val canUndo: Boolean = false,
  val canRedo: Boolean = false,
  val isAiSheetOpen: Boolean = false,
  val selectedAiAction: AiActionType = AiActionType.OCR,
  val aiPrompt: String = "",
  val aiIsRunning: Boolean = false,
  val aiResponse: AiResponse? = null,
  val savedAiSummary: String = "",
  val isMetadataSheetOpen: Boolean = false,
  val isAudioSheetOpen: Boolean = false,
  val transcribingAudioId: String? = null,
  val audioError: String? = null,
  val isExportingPdf: Boolean = false,
  val isTextMode: Boolean = false,
  val bodyText: String = "",
  val checklist: List<ChecklistItem> = emptyList(),
  val autoMoveCompleted: Boolean = true,
  val imagePaths: List<String> = emptyList(),
  val isExtractingOcr: Boolean = false,
  val canUndoText: Boolean = false,
  val canRedoText: Boolean = false,
  val reminderAt: Long? = null,
  val isLocked: Boolean = false,
  val isEditing: Boolean = false,
)

data class NoteMetadataBundle(
  val note: NoteItem? = null,
  val allNotes: List<NoteItem> = emptyList(),
  val allCategories: List<CategoryItem> = emptyList(),
  val allTags: List<TagItem> = emptyList(),
  val outgoingLinks: List<NoteLinkItem> = emptyList(),
  val backlinks: List<NoteLinkItem> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
class DrawingViewModel(
  private val noteId: String,
  private val noteRepository: NoteRepository,
  private val preferencesRepository: PreferencesRepository,
  private val geminiAiService: GeminiAiService,
  private val textureBitmapStore: AppTextureBitmapStore = AppTextureBitmapStore(),
  private val startInEditMode: Boolean = false,
) : ViewModel() {

  val isAiConfigured: Boolean
    get() = geminiAiService.isConnected

  val noteAiMessages: StateFlow<List<AiChatMessageEntity>> =
    noteRepository.observeNoteAiMessages(noteId).stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  private val activePageIndexFlow = MutableStateFlow(0)

  val pageTapes: StateFlow<List<NoteTapeEntity>> =
    activePageIndexFlow
      .flatMapLatest { pageIdx -> noteRepository.observePageTapes(noteId, pageIdx) }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
      )

  val noteAudioClips: StateFlow<List<NoteAudioEntity>> =
    noteRepository.observeNoteAudio(noteId).stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  val audioPlaybackSpeed: StateFlow<Float> =
    preferencesRepository.audioPlaybackSpeed.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = 1.0f,
    )

  val appLanguageCode: StateFlow<String> =
    preferencesRepository.appLanguageCode.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = "en",
    )

  val dictationLanguageCode: StateFlow<String?> =
    preferencesRepository.dictationLanguageCode.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = null,
    )

  val audioClipLabels: StateFlow<Map<String, String>> =
    preferencesRepository.audioClipLabels.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyMap(),
    )

  val customTags: StateFlow<List<String>> =
    preferencesRepository.customTags.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  private var lastCanvasWidthPx: Float = 1080f
  private var lastCanvasHeightPx: Float = 1920f

  private val _uiState = MutableStateFlow(DrawingUiState(noteId = noteId, isEditing = startInEditMode))
  val uiState: StateFlow<DrawingUiState> = _uiState.asStateFlow()

  private val _currentBrush =
    MutableStateFlow(
      InkStorageSerializer.buildBrush(
        tool = InkTool.PRESSURE_PEN,
        baseColor = InkPresetColors.first(),
        size = InkTool.PRESSURE_PEN.defaultSize,
      )
    )
  val currentBrush: StateFlow<Brush> = _currentBrush.asStateFlow()

  val customFavoriteColors: StateFlow<List<Color>> =
    preferencesRepository.customFavoriteColors.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = emptyList(),
    )

  val metadataBundle: StateFlow<NoteMetadataBundle> =
    combine(
      combine(
        noteRepository.observeNoteById(noteId),
        noteRepository.observeNotes(),
        noteRepository.observeCategories(),
      ) { note, notes, categories ->
        Triple(note, notes, categories)
      },
      combine(
        noteRepository.observeTags(),
        noteRepository.observeOutgoingLinks(noteId),
        noteRepository.observeBacklinks(noteId),
      ) { tags, outgoing, back ->
        Triple(tags, outgoing, back)
      },
    ) { left, right ->
      NoteMetadataBundle(
        note = left.first,
        allNotes = left.second,
        allCategories = left.third,
        allTags = right.first,
        outgoingLinks = right.second,
        backlinks = right.third,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = NoteMetadataBundle(),
    )

  // Remembers per-tool sizes so switching between Pen, Highlighter, and Pencil feels natural
  private val toolSizes: MutableMap<InkTool, Float> =
    InkTool.entries.associateWith { it.defaultSize }.toMutableMap()

  // Tracks exact InkTool identity per Stroke instance (so Pencil vs PressurePen round-trips cleanly)
  private val strokeTools = IdentityHashMap<Stroke, InkTool>()

  // Linear Undo / Redo history stacks of lightweight immutable Stroke references (never Bitmaps)
  private val history = mutableListOf<List<Stroke>>()
  private var historyIndex = -1
  private val maxHistorySize = 60

  private var previousErasePoint: MutableVec? = null
  val eraserPaddingPx: Float = 48f
  private var erasedDuringGesture = false

  private val textHistory = mutableListOf<String>()
  private var textHistoryIndex = -1

  init {
    loadInitialNote()
  }

  private fun loadInitialNote() {
    viewModelScope.launch {
      val note = noteRepository.getNoteById(noteId)
      val pdfPath = note?.pdfUriPath
      val pdfPages = PdfDocumentHelper.getPdfPageCount(pdfPath)
      val storedPages = noteRepository.getNotePageCount(noteId)
      val totalPages = maxOf(1, storedPages, pdfPages)
      val loadedBody = note?.bodyText.orEmpty()
      val loadedChecklist = NoteContentJsonHelper.parseChecklist(note?.checklistJson)
      val loadedImages = NoteContentJsonHelper.parseImagePaths(note?.imagePathsJson)

      textHistory.clear()
      textHistory.add(loadedBody)
      textHistoryIndex = 0

      _uiState.update {
        it.copy(
          bodyText = loadedBody,
          checklist = loadedChecklist,
          imagePaths = loadedImages,
          reminderAt = note?.reminderAt,
          isLocked = note?.isLocked ?: false,
          canUndoText = false,
          canRedoText = false,
        )
      }

      loadPageContent(
        pageIndex = 0,
        title = note?.title ?: "Untitled Note",
        template = note?.template ?: PaperTemplate.DOT_GRID,
        syncStatus = note?.syncStatus ?: SyncStatus.LOCAL,
        pdfPath = pdfPath,
        totalPages = totalPages,
      )
    }
  }

  private suspend fun loadPageContent(
    pageIndex: Int,
    title: String = _uiState.value.title,
    template: PaperTemplate = _uiState.value.template,
    syncStatus: SyncStatus = _uiState.value.syncStatus,
    pdfPath: String? = _uiState.value.pdfFilePath,
    totalPages: Int = _uiState.value.totalPageCount,
  ) {
    val safeIndex = pageIndex.coerceIn(0, (totalPages - 1).coerceAtLeast(0))
    val decodedStrokes = noteRepository.loadPageStrokes(noteId, pageIndex = safeIndex)
    val savedSummary = noteRepository.getPageAiSummary(noteId, pageIndex = safeIndex)
    val pdfBitmap =
      if (!pdfPath.isNullOrBlank()) {
        PdfDocumentHelper.renderPdfPageToBitmap(pdfPath, safeIndex)
      } else {
        null
      }

    strokeTools.clear()
    val loadedList =
      decodedStrokes.map { decoded ->
        strokeTools[decoded.stroke] = decoded.tool
        decoded.stroke
      }

    history.clear()
    history.add(loadedList)
    historyIndex = 0
    activePageIndexFlow.value = safeIndex

    _uiState.update { state ->
      state.copy(
        title = title,
        template = template,
        syncStatus = syncStatus,
        strokes = loadedList,
        savedAiSummary = savedSummary,
        currentPageIndex = safeIndex,
        totalPageCount = totalPages,
        pdfFilePath = pdfPath,
        pdfPageBitmap = pdfBitmap,
        isLoading = false,
        canUndo = false,
        canRedo = false,
      )
    }
  }

  fun onCanvasSizeMeasured(widthPx: Float, heightPx: Float) {
    if (widthPx > 0f && heightPx > 0f) {
      lastCanvasWidthPx = widthPx
      lastCanvasHeightPx = heightPx
    }
  }

  fun getCurrentBrush(): Brush = _currentBrush.value

  fun selectTool(tool: InkTool) {
    val sizeForTool = toolSizes[tool] ?: tool.defaultSize
    val nextBrush =
      InkStorageSerializer.buildBrush(
        tool = tool,
        baseColor = _uiState.value.selectedColor,
        size = sizeForTool,
        preferredEpsilon = tool.defaultEpsilon,
      )
    _currentBrush.value = nextBrush
    _uiState.update { state ->
      state.copy(
        selectedTool = tool,
        brushSize = nextBrush.size,
        isEraserMode = false,
        isTapeMode = false,
      )
    }
  }

  fun selectColor(color: Color) {
    val opaqueColor = color.copy(alpha = 1f)
    val tool = _uiState.value.selectedTool
    val size = _uiState.value.brushSize
    val nextBrush =
      InkStorageSerializer.buildBrush(
        tool = tool,
        baseColor = opaqueColor,
        size = size,
        preferredEpsilon = tool.defaultEpsilon,
      )
    _currentBrush.value = nextBrush
    _uiState.update { state ->
      state.copy(
        selectedColor = opaqueColor,
        isEraserMode = false,
        isTapeMode = false,
      )
    }
  }

  fun saveCustomFavoriteColor(color: Color) {
    val opaque = color.copy(alpha = 1f)
    selectColor(opaque)
    viewModelScope.launch { preferencesRepository.saveFavoriteColor(opaque) }
  }

  fun removeCustomFavoriteColor(color: Color) {
    viewModelScope.launch { preferencesRepository.removeFavoriteColor(color) }
  }

  fun updateBrushSize(size: Float) {
    val tool = _uiState.value.selectedTool
    val clamped = size.coerceIn(tool.minSize, tool.maxSize)
    toolSizes[tool] = clamped
    val nextBrush =
      InkStorageSerializer.buildBrush(
        tool = tool,
        baseColor = _uiState.value.selectedColor,
        size = clamped,
        preferredEpsilon = tool.defaultEpsilon,
      )
    _currentBrush.value = nextBrush
    _uiState.update { state -> state.copy(brushSize = clamped) }
  }

  fun toggleEraserMode() {
    _uiState.update { state ->
      val next = !state.isEraserMode
      state.copy(isEraserMode = next, isTapeMode = if (next) false else state.isTapeMode)
    }
  }

  fun setEraserMode(enabled: Boolean) {
    _uiState.update { state ->
      state.copy(isEraserMode = enabled, isTapeMode = if (enabled) false else state.isTapeMode)
    }
  }

  // Group 4: Active Recall Tape Mode
  fun toggleTapeMode() {
    _uiState.update { state ->
      val next = !state.isTapeMode
      state.copy(isTapeMode = next, isEraserMode = if (next) false else state.isEraserMode)
    }
  }

  fun selectTapeColor(colorHex: String) {
    _uiState.update { it.copy(selectedTapeColorHex = colorHex) }
  }

  fun addTape(left: Float, top: Float, right: Float, bottom: Float) {
    val state = _uiState.value
    val tape =
      NoteTapeEntity(
        id = UUID.randomUUID().toString(),
        noteId = noteId,
        pageIndex = state.currentPageIndex,
        left = left,
        top = top,
        right = right,
        bottom = bottom,
        colorHex = state.selectedTapeColorHex,
        isRevealed = false,
        createdAt = System.currentTimeMillis(),
      )
    viewModelScope.launch { noteRepository.saveTape(tape) }
  }

  fun toggleTapeReveal(tape: NoteTapeEntity) {
    viewModelScope.launch { noteRepository.setTapeRevealed(tape.id, !tape.isRevealed) }
  }

  fun deleteTape(tapeId: String) {
    viewModelScope.launch { noteRepository.deleteTape(tapeId) }
  }

  fun setAllTapesRevealed(revealed: Boolean) {
    val pageIdx = _uiState.value.currentPageIndex
    viewModelScope.launch { noteRepository.setAllTapesRevealed(noteId, pageIdx, revealed) }
  }

  // Group 4: Multi-page & PDF navigation/import/export
  fun goToPage(targetPageIndex: Int) {
    val state = _uiState.value
    val clamped = targetPageIndex.coerceIn(0, (state.totalPageCount - 1).coerceAtLeast(0))
    if (clamped == state.currentPageIndex) return
    _uiState.update { it.copy(isLoading = true) }
    viewModelScope.launch {
      persistCurrentStrokesSync()
      loadPageContent(pageIndex = clamped)
    }
  }

  fun addBlankPage() {
    val state = _uiState.value
    val nextTotal = state.totalPageCount + 1
    val nextIdx = nextTotal - 1
    _uiState.update { it.copy(isLoading = true) }
    viewModelScope.launch {
      persistCurrentStrokesSync()
      noteRepository.savePageStrokes(
        noteId = noteId,
        strokes = emptyList(),
        toolResolver = { InkTool.PRESSURE_PEN },
        pageIndex = nextIdx,
      )
      loadPageContent(pageIndex = nextIdx, totalPages = nextTotal)
    }
  }

  fun attachImportedPdf(pdfAbsolutePath: String) {
    val pdfCount = PdfDocumentHelper.getPdfPageCount(pdfAbsolutePath)
    if (pdfCount <= 0) return
    _uiState.update { it.copy(isLoading = true) }
    viewModelScope.launch {
      persistCurrentStrokesSync()
      noteRepository.updateNotePdfPath(noteId, pdfAbsolutePath)
      val total = maxOf(pdfCount, _uiState.value.totalPageCount)
      loadPageContent(pageIndex = 0, pdfPath = pdfAbsolutePath, totalPages = total)
    }
  }

  suspend fun exportToPdfStream(
    outputStream: OutputStream,
    allPages: Boolean,
    includeUnrevealedTapes: Boolean,
    includeRevealedTapes: Boolean,
  ): Boolean {
    _uiState.update { it.copy(isExportingPdf = true) }
    return try {
      persistCurrentStrokesSync()
      val state = _uiState.value
      val indices =
        if (allPages) (0 until state.totalPageCount).toList()
        else listOf(state.currentPageIndex)

      val pagesData =
        indices.map { idx ->
          val strokesForPage =
            if (idx == state.currentPageIndex) state.strokes
            else noteRepository.loadPageStrokes(noteId, idx).map { it.stroke }
          val tapesForPage = noteRepository.getTapesForPage(noteId, idx)
          ExportPageData(pageIndex = idx, strokes = strokesForPage, tapes = tapesForPage)
        }

      PdfDocumentHelper.exportNoteToPdfStream(
        template = state.template,
        pdfFilePath = state.pdfFilePath,
        pages = pagesData,
        referenceCanvasWidth = lastCanvasWidthPx,
        referenceCanvasHeight = lastCanvasHeightPx,
        includeUnrevealedTapes = includeUnrevealedTapes,
        includeRevealedTapes = includeRevealedTapes,
        textureStore = textureBitmapStore,
        outputStream = outputStream,
      )
    } finally {
      _uiState.update { it.copy(isExportingPdf = false) }
    }
  }

  // Group 4: Audio Notes & Gemini Transcription
  fun openAudioSheet() {
    _uiState.update { it.copy(isAudioSheetOpen = true, audioError = null) }
  }

  fun closeAudioSheet() {
    _uiState.update { it.copy(isAudioSheetOpen = false, audioError = null) }
  }

  fun clearAudioError() {
    _uiState.update { it.copy(audioError = null) }
  }

  fun saveRecordedAudio(result: RecordedAudioResult) {
    val entity =
      NoteAudioEntity(
        id = UUID.randomUUID().toString(),
        noteId = noteId,
        filePath = result.file.absolutePath,
        durationMs = result.durationMs,
        transcript = "",
        createdAt = System.currentTimeMillis(),
      )
    viewModelScope.launch { noteRepository.saveAudioAttachment(entity) }
  }

  fun transcribeAudioClip(clip: NoteAudioEntity) {
    if (_uiState.value.transcribingAudioId != null) return
    _uiState.update { it.copy(transcribingAudioId = clip.id, audioError = null) }
    viewModelScope.launch {
      val (base64, encodeErr) = AudioRecorderHelper.encodeAudioFileBase64(clip.filePath)
      if (base64 == null) {
        _uiState.update { it.copy(transcribingAudioId = null, audioError = encodeErr) }
        return@launch
      }
      val response =
        geminiAiService.transcribeAudio(
          audioBase64 = base64,
          mimeType = "audio/mp4",
          noteTitle = _uiState.value.title,
        )
      if (response.isError) {
        _uiState.update { it.copy(transcribingAudioId = null, audioError = response.body) }
      } else {
        noteRepository.updateAudioTranscript(clip.id, response.body)
        _uiState.update { it.copy(transcribingAudioId = null, audioError = null) }
      }
    }
  }

  fun appendTranscriptToOcr(transcript: String) {
    viewModelScope.launch { noteRepository.appendNoteOcrText(noteId, transcript) }
  }

  fun appendTranscriptToBodyAndOcr(transcript: String) {
    val clean = transcript.trim()
    if (clean.isEmpty()) return
    val currentBody = _uiState.value.bodyText
    val merged = if (currentBody.isBlank()) clean else "${currentBody.trimEnd()}\n\n$clean"
    updateBodyText(merged)
    viewModelScope.launch { noteRepository.appendNoteOcrText(noteId, clean) }
  }

  fun setAudioPlaybackSpeed(speed: Float) {
    viewModelScope.launch { preferencesRepository.setAudioPlaybackSpeed(speed) }
  }

  fun setDictationLanguageCode(code: String) {
    viewModelScope.launch { preferencesRepository.setDictationLanguageCode(code) }
  }

  fun renameAudioClip(clipId: String, newTitle: String) {
    viewModelScope.launch { preferencesRepository.setAudioClipLabel(clipId, newTitle) }
  }

  fun deleteAudioClip(clip: NoteAudioEntity) {
    viewModelScope.launch {
      noteRepository.deleteAudioAttachment(clip.id)
      preferencesRepository.removeAudioClipLabel(clip.id)
    }
  }

  fun onStrokesFinished(finishedStrokes: List<Stroke>) {
    if (finishedStrokes.isEmpty()) return
    val activeTool = _uiState.value.selectedTool
    finishedStrokes.forEach { stroke -> strokeTools[stroke] = activeTool }
    val current = history.getOrElse(historyIndex) { emptyList() }
    pushHistory(current + finishedStrokes)
    persistCurrentStrokes()
  }

  fun undo() {
    if (historyIndex <= 0) return
    historyIndex--
    val restored = history[historyIndex]
    _uiState.update { state ->
      state.copy(
        strokes = restored,
        canUndo = historyIndex > 0,
        canRedo = historyIndex < history.size - 1,
      )
    }
    persistCurrentStrokes()
  }

  fun redo() {
    if (historyIndex >= history.size - 1) return
    historyIndex++
    val restored = history[historyIndex]
    _uiState.update { state ->
      state.copy(
        strokes = restored,
        canUndo = historyIndex > 0,
        canRedo = historyIndex < history.size - 1,
      )
    }
    persistCurrentStrokes()
  }

  fun clearPage() {
    if (_uiState.value.strokes.isEmpty()) return
    pushHistory(emptyList())
    persistCurrentStrokes()
  }

  fun changePaperTemplate(template: PaperTemplate) {
    _uiState.update { it.copy(template = template) }
    viewModelScope.launch { noteRepository.updateNoteTemplate(noteId, template) }
  }

  fun startErase(x: Float, y: Float) {
    erasedDuringGesture = false
    previousErasePoint = MutableVec(x, y)
    eraseSegment(prev = MutableVec(x, y), current = MutableVec(x + 0.5f, y + 0.5f))
  }

  fun erase(x: Float, y: Float) {
    val prev = previousErasePoint
    val current = MutableVec(x, y)
    previousErasePoint = current
    if (prev == null) return
    eraseSegment(prev = prev, current = current)
  }

  fun endErase() {
    previousErasePoint = null
    if (erasedDuringGesture) {
      erasedDuringGesture = false
      persistCurrentStrokes()
    }
  }

  private fun eraseSegment(prev: MutableVec, current: MutableVec) {
    val currentStrokes = history.getOrElse(historyIndex) { emptyList() }
    if (currentStrokes.isEmpty()) return

    val segment = MutableSegment(prev, current)
    val parallelogram =
      MutableParallelogram().populateFromSegmentAndPadding(segment, eraserPaddingPx)

    val remaining =
      currentStrokes.filterNot { stroke ->
        stroke.shape.intersects(parallelogram, AffineTransform.IDENTITY)
      }

    if (remaining.size != currentStrokes.size) {
      if (!erasedDuringGesture) {
        // Push one clean undo snapshot per erase gesture instead of dozens
        pushHistory(remaining)
        erasedDuringGesture = true
      } else {
        history[historyIndex] = remaining
        _uiState.update { it.copy(strokes = remaining) }
      }
    }
  }

  private fun pushHistory(newStrokes: List<Stroke>) {
    if (historyIndex < history.size - 1) {
      history.subList(historyIndex + 1, history.size).clear()
    }
    history.add(newStrokes)
    historyIndex++
    while (history.size > maxHistorySize) {
      history.removeAt(0)
      historyIndex--
    }
    _uiState.update { state ->
      state.copy(
        strokes = newStrokes,
        canUndo = historyIndex > 0,
        canRedo = historyIndex < history.size - 1,
      )
    }
  }

  private fun persistCurrentStrokes() {
    val strokesSnapshot = history.getOrElse(historyIndex) { emptyList() }
    val pageIdx = _uiState.value.currentPageIndex
    val toolSnapshot = IdentityHashMap(strokeTools)
    _uiState.update { it.copy(isSaving = true) }
    viewModelScope.launch {
      val syncStatus =
        noteRepository.savePageStrokes(
          noteId = noteId,
          strokes = strokesSnapshot,
          toolResolver = { stroke -> toolSnapshot[stroke] ?: InkStorageSerializer.inferTool(stroke) },
          pageIndex = pageIdx,
        )
      _uiState.update { it.copy(isSaving = false, syncStatus = syncStatus) }
    }
  }

  private suspend fun persistCurrentStrokesSync() {
    val strokesSnapshot = history.getOrElse(historyIndex) { emptyList() }
    val pageIdx = _uiState.value.currentPageIndex
    val toolSnapshot = IdentityHashMap(strokeTools)
    noteRepository.savePageStrokes(
      noteId = noteId,
      strokes = strokesSnapshot,
      toolResolver = { stroke -> toolSnapshot[stroke] ?: InkStorageSerializer.inferTool(stroke) },
      pageIndex = pageIdx,
    )
  }

  // AI Assistant Sheet Controls (Group 1 stub wired to GeminiAiService)
  fun openAiSheet() {
    _uiState.update { it.copy(isAiSheetOpen = true) }
  }

  fun closeAiSheet() {
    _uiState.update { it.copy(isAiSheetOpen = false) }
  }

  fun selectAiAction(action: AiActionType) {
    _uiState.update { it.copy(selectedAiAction = action, aiResponse = null) }
  }

  fun updateAiPrompt(prompt: String) {
    _uiState.update { it.copy(aiPrompt = prompt) }
  }

  fun runAiAction(action: AiActionType = _uiState.value.selectedAiAction) {
    val state = _uiState.value
    if (state.aiIsRunning) return
    val currentPrompt = state.aiPrompt.trim()
    if (action == AiActionType.ASK_AI && currentPrompt.isEmpty()) return

    _uiState.update {
      it.copy(
        selectedAiAction = action,
        aiIsRunning = true,
        aiResponse = null,
        aiPrompt = if (action == AiActionType.ASK_AI) "" else it.aiPrompt,
      )
    }

    viewModelScope.launch {
      val snapshotBase64 =
        CanvasSnapshotHelper.renderToJpegBase64(
          strokes = state.strokes,
          textureStore = textureBitmapStore,
        )
      val bundle = metadataBundle.value
      val existingOcr = bundle.note?.ocrText.orEmpty()
      val categoryPaths =
        bundle.allCategories.map { cat ->
          CategoryHierarchyHelper.breadcrumbPath(cat.id, bundle.allCategories)
            .joinToString(" › ") { it.name }
        }
      val existingTags = bundle.allTags.map { it.name }

      val historyPairs =
        if (action == AiActionType.ASK_AI) {
          noteAiMessages.value.map { it.role to it.content }
        } else {
          emptyList()
        }

      if (action == AiActionType.ASK_AI) {
        noteRepository.saveAiMessage(
          noteId = noteId,
          role = "user",
          content = currentPrompt,
          modelUsed = "user",
        )
      }

      val response =
        geminiAiService.runAction(
          AiRequest(
            noteId = state.noteId,
            noteTitle = state.title,
            action = action,
            prompt = currentPrompt,
            strokeCount = state.strokes.size,
            templateName = state.template.displayName,
            imageBase64Jpeg = snapshotBase64,
            existingOcrText = existingOcr,
            existingCategoryPaths = categoryPaths,
            existingTagNames = existingTags,
            conversationHistory = historyPairs,
            preferredLanguageName = com.example.data.model.AppLanguage.fromCode(appLanguageCode.value).aiLanguageLabel,
          )
        )

      if (!response.isError) {
        when (action) {
          AiActionType.OCR -> noteRepository.updateNoteOcrText(noteId, response.body)
          AiActionType.SUMMARIZE -> {
            noteRepository.updatePageAiSummary(noteId, response.body, pageIndex = state.currentPageIndex)
            _uiState.update { it.copy(savedAiSummary = response.body) }
          }
          AiActionType.ASK_AI ->
            noteRepository.saveAiMessage(
              noteId = noteId,
              role = "assistant",
              content = response.body,
              modelUsed = response.modelUsed.ifBlank { "gemini" },
            )
          AiActionType.AUTO_ORGANIZE -> Unit
        }
      }

      _uiState.update { it.copy(aiIsRunning = false, aiResponse = response) }
    }
  }

  fun saveOcrText(text: String) {
    viewModelScope.launch { noteRepository.updateNoteOcrText(noteId, text.trim()) }
  }

  fun applySuggestedCategoryPath(path: String) {
    val allCats = metadataBundle.value.allCategories
    val matched =
      allCats.firstOrNull { cat ->
        val fullPath =
          CategoryHierarchyHelper.breadcrumbPath(cat.id, allCats).joinToString(" › ") { it.name }
        fullPath.equals(path, ignoreCase = true) || cat.name.equals(path, ignoreCase = true)
      }
    if (matched != null) {
      updateNoteCategory(matched.id)
    }
  }

  fun clearNoteAiChat() {
    viewModelScope.launch { noteRepository.clearNoteAiMessages(noteId) }
  }

  // Note Details / Metadata Sheet Controls (Group 2)
  fun openMetadataSheet() {
    _uiState.update { it.copy(isMetadataSheetOpen = true) }
  }

  fun closeMetadataSheet() {
    _uiState.update { it.copy(isMetadataSheetOpen = false) }
  }

  fun renameNote(newTitle: String) {
    val trimmed = newTitle.trim().ifEmpty { return }
    _uiState.update { it.copy(title = trimmed) }
    viewModelScope.launch { noteRepository.renameNote(noteId, trimmed) }
  }

  fun updateNoteCategory(categoryId: Long?) {
    viewModelScope.launch { noteRepository.updateNoteCategory(noteId, categoryId) }
  }

  fun updateNoteCoverColor(colorHex: String) {
    viewModelScope.launch { noteRepository.updateNoteCoverColor(noteId, colorHex) }
  }

  fun toggleNotePin(pinned: Boolean) {
    viewModelScope.launch { noteRepository.togglePin(noteId, pinned) }
  }

  fun attachTag(tagName: String) {
    viewModelScope.launch { noteRepository.attachTagToNote(noteId, tagName) }
  }

  fun detachTag(tagId: Long) {
    viewModelScope.launch { noteRepository.detachTagFromNote(noteId, tagId) }
  }

  fun addCustomTag(tagName: String) {
    viewModelScope.launch { preferencesRepository.addCustomTag(tagName) }
  }

  fun removeCustomTag(tagName: String) {
    viewModelScope.launch { preferencesRepository.removeCustomTag(tagName) }
  }

  fun addOutgoingLink(targetNoteId: String) {
    viewModelScope.launch { noteRepository.addNoteLink(noteId, targetNoteId) }
  }

  fun removeOutgoingLink(targetNoteId: String) {
    viewModelScope.launch { noteRepository.removeNoteLink(noteId, targetNoteId) }
  }

  // View Mode (Read-Only) vs Edit Mode toggle
  fun enterEditMode() {
    _uiState.update { it.copy(isEditing = true) }
  }

  fun finishEditing() {
    _uiState.update {
      it.copy(
        isEditing = false,
        isEraserMode = false,
        isTapeMode = false,
      )
    }
    viewModelScope.launch {
      persistCurrentStrokesSync()
      noteRepository.updateNoteBodyText(noteId, _uiState.value.bodyText)
      noteRepository.syncWikiLinks(noteId, _uiState.value.bodyText)
    }
  }

  fun saveAllBeforeExit() {
    viewModelScope.launch {
      persistCurrentStrokesSync()
      noteRepository.updateNoteBodyText(noteId, _uiState.value.bodyText)
      noteRepository.syncWikiLinks(noteId, _uiState.value.bodyText)
    }
  }

  // Rich Text, Checklist, Images, Reminders & Locks
  fun setTextMode(enabled: Boolean) {
    _uiState.update { it.copy(isTextMode = enabled, isEraserMode = false, isTapeMode = false) }
  }

  fun updateBodyText(newText: String) {
    if (textHistoryIndex < textHistory.lastIndex) {
      textHistory.subList(textHistoryIndex + 1, textHistory.size).clear()
    }
    textHistory.add(newText)
    if (textHistory.size > 40) textHistory.removeAt(0)
    textHistoryIndex = textHistory.lastIndex
    _uiState.update {
      it.copy(
        bodyText = newText,
        canUndoText = textHistoryIndex > 0,
        canRedoText = false,
      )
    }
    viewModelScope.launch {
      noteRepository.updateNoteBodyText(noteId, newText)
      noteRepository.syncWikiLinks(noteId, newText)
    }
  }

  fun undoText() {
    if (textHistoryIndex <= 0) return
    textHistoryIndex--
    val prev = textHistory[textHistoryIndex]
    _uiState.update {
      it.copy(
        bodyText = prev,
        canUndoText = textHistoryIndex > 0,
        canRedoText = textHistoryIndex < textHistory.lastIndex,
      )
    }
    viewModelScope.launch { noteRepository.updateNoteBodyText(noteId, prev) }
  }

  fun redoText() {
    if (textHistoryIndex >= textHistory.lastIndex) return
    textHistoryIndex++
    val next = textHistory[textHistoryIndex]
    _uiState.update {
      it.copy(
        bodyText = next,
        canUndoText = textHistoryIndex > 0,
        canRedoText = textHistoryIndex < textHistory.lastIndex,
      )
    }
    viewModelScope.launch { noteRepository.updateNoteBodyText(noteId, next) }
  }

  fun addChecklistItem(text: String) {
    val clean = text.trim().ifEmpty { return }
    val updated = _uiState.value.checklist + ChecklistItem(text = clean)
    persistChecklist(updated)
  }

  fun toggleChecklistItem(itemId: String, checked: Boolean) {
    val updated = _uiState.value.checklist.map {
      if (it.id == itemId) it.copy(isChecked = checked) else it
    }
    persistChecklist(updated)
  }

  fun removeChecklistItem(itemId: String) {
    val updated = _uiState.value.checklist.filterNot { it.id == itemId }
    persistChecklist(updated)
  }

  fun toggleAutoMoveCompleted(enabled: Boolean) {
    _uiState.update { it.copy(autoMoveCompleted = enabled) }
  }

  private fun persistChecklist(items: List<ChecklistItem>) {
    _uiState.update { it.copy(checklist = items) }
    val json = NoteContentJsonHelper.encodeChecklist(items)
    viewModelScope.launch { noteRepository.updateNoteChecklist(noteId, json) }
  }

  fun addImagePath(path: String) {
    val updated = (_uiState.value.imagePaths + path).distinct()
    _uiState.update { it.copy(imagePaths = updated) }
    val json = NoteContentJsonHelper.encodeImagePaths(updated)
    viewModelScope.launch { noteRepository.updateNoteImagePaths(noteId, json) }
  }

  fun removeImagePath(path: String) {
    val updated = _uiState.value.imagePaths.filterNot { it == path }
    _uiState.update { it.copy(imagePaths = updated) }
    val json = NoteContentJsonHelper.encodeImagePaths(updated)
    viewModelScope.launch {
      noteRepository.updateNoteImagePaths(noteId, json)
      NoteImageHelper.deleteImageFile(path)
    }
  }

  fun extractOcrFromImage(path: String, onDone: (String) -> Unit) {
    if (_uiState.value.isExtractingOcr) return
    if (!geminiAiService.isConnected) {
      onDone("Add your Gemini API key in Settings to extract text from photos.")
      return
    }
    viewModelScope.launch {
      _uiState.update { it.copy(isExtractingOcr = true) }
      val bytes = NoteImageHelper.loadJpegBytesForOcr(path)
      if (bytes == null) {
        _uiState.update { it.copy(isExtractingOcr = false) }
        onDone("Could not read photo.")
        return@launch
      }
      val b64 = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
      val response = geminiAiService.runAction(
        AiRequest(
          noteId = noteId,
          noteTitle = _uiState.value.title,
          action = AiActionType.OCR,
          prompt = "Transcribe all visible text cleanly from this image.",
          strokeCount = 0,
          templateName = _uiState.value.template.displayName,
          imageBase64Jpeg = b64,
        )
      )
      _uiState.update { it.copy(isExtractingOcr = false) }
      if (!response.isError && response.body.isNotBlank()) {
        val merged = if (_uiState.value.bodyText.isBlank()) response.body.trim()
          else "${_uiState.value.bodyText.trim()}\n\n${response.body.trim()}"
        updateBodyText(merged)
        noteRepository.appendNoteOcrText(noteId, response.body.trim())
        onDone("Text extracted into note!")
      } else {
        onDone(response.body.ifBlank { "OCR failed." })
      }
    }
  }

  fun updateNoteReminder(reminderAt: Long?) {
    _uiState.update { it.copy(reminderAt = reminderAt) }
    viewModelScope.launch { noteRepository.updateNoteReminder(noteId, reminderAt) }
  }

  fun updateNoteLocked(locked: Boolean) {
    _uiState.update { it.copy(isLocked = locked) }
    viewModelScope.launch { noteRepository.updateNoteLocked(noteId, locked) }
  }

  class Factory(
    private val noteId: String,
    private val noteRepository: NoteRepository,
    private val preferencesRepository: PreferencesRepository,
    private val geminiAiService: GeminiAiService,
    private val textureBitmapStore: AppTextureBitmapStore = AppTextureBitmapStore(),
    private val startInEditMode: Boolean = false,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return DrawingViewModel(
        noteId = noteId,
        noteRepository = noteRepository,
        preferencesRepository = preferencesRepository,
        geminiAiService = geminiAiService,
        textureBitmapStore = textureBitmapStore,
        startInEditMode = startInEditMode,
      ) as T
    }
  }
}

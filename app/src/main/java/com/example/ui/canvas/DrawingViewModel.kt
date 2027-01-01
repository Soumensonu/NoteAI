package com.example.ui.canvas

import android.graphics.Bitmap
import android.graphics.RectF
import android.util.Base64
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.ink.brush.Brush
import androidx.ink.geometry.AffineTransform
import androidx.ink.geometry.Intersection.intersects
import androidx.ink.geometry.MutableParallelogram
import androidx.ink.geometry.MutableSegment
import androidx.ink.geometry.MutableVec
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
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
import com.example.data.media.NoteVideoHelper
import com.example.data.model.ChecklistItem
import com.example.data.model.NoteContentJsonHelper
import com.example.data.model.CanvasImageItem
import com.example.data.model.CanvasLayerKind
import com.example.data.model.CanvasLayerMeta
import com.example.data.model.CanvasMetaJsonHelper
import com.example.data.model.CanvasPageMeta
import com.example.data.model.CanvasShapeItem
import com.example.data.model.CanvasShapeKind
import com.example.data.model.CanvasTableItem
import com.example.data.model.CanvasTextBoxItem
import com.example.data.model.CanvasVideoItem
import com.example.data.model.CategoryHierarchyHelper
import com.example.data.model.CategoryItem
import com.example.data.model.AppLanguage
import com.example.data.model.RichPageJsonHelper
import com.example.data.model.RichSpanEngine
import com.example.data.model.RichSpanStyle
import com.example.data.model.RichTextAlign
import com.example.data.model.SimpleNoteRichData
import com.example.data.model.FavoritePenPreset
import com.example.data.model.InkTool
import com.example.data.model.NoteItem
import com.example.data.model.NoteLinkItem
import com.example.data.model.PaperTemplate
import com.example.data.model.SyncStatus
import com.example.data.model.TagItem
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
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
  val bodySpans: List<RichSpanStyle> = emptyList(),
  val bodyTextAlign: RichTextAlign = RichTextAlign.LEFT,
  val checklist: List<ChecklistItem> = emptyList(),
  val autoMoveCompleted: Boolean = true,
  val imagePaths: List<String> = emptyList(),
  val isExtractingOcr: Boolean = false,
  val canUndoText: Boolean = false,
  val canRedoText: Boolean = false,
  val reminderAt: Long? = null,
  val isLocked: Boolean = false,
  val isEditing: Boolean = false,
  // Layers, Floating Canvas Text Boxes & Canvas Images
  val layers: List<CanvasLayerMeta> = CanvasLayerMeta.defaultLayers(),
  val activeLayerId: String = CanvasLayerMeta.DEFAULT_INK_LAYER_ID,
  val strokeLayerIds: Map<Stroke, String> = emptyMap(),
  val textBoxes: List<CanvasTextBoxItem> = emptyList(),
  val canvasImages: List<CanvasImageItem> = emptyList(),
  val selectedTextBoxId: String? = null,
  val editingTextBoxId: String? = null,
  val selectedImageId: String? = null,
  val isTextBoxMode: Boolean = false,
  val isLayersPanelOpen: Boolean = false,
  val isImageSourceSheetOpen: Boolean = false,
  // 6 Pro Canvas Tools (Shape, Ruler, Lasso, Table, Video, Pointer)
  val shapes: List<CanvasShapeItem> = emptyList(),
  val tables: List<CanvasTableItem> = emptyList(),
  val videos: List<CanvasVideoItem> = emptyList(),
  val selectedShapeId: String? = null,
  val editingStyleShapeId: String? = null,
  val selectedTableId: String? = null,
  val selectedVideoId: String? = null,
  val isShapeMode: Boolean = false,
  val selectedShapeKind: CanvasShapeKind = CanvasShapeKind.RECTANGLE,
  val shapeColorHex: String = "#0EA5E9",
  val shapeStrokeWidthDp: Float = 3f,
  val shapeFilled: Boolean = false,
  val isRulerActive: Boolean = false,
  val rulerState: RulerState = RulerState(),
  val isLassoMode: Boolean = false,
  val selectionMode: SelectionMode = SelectionMode.FREEHAND,
  val isTapMultiSelect: Boolean = false,
  val lassoSelection: LassoSelectionState = LassoSelectionState(),
  val isTablePickerOpen: Boolean = false,
  val activeVideoToPlay: CanvasVideoItem? = null,
  val isPointerMode: Boolean = false,
  val laserColorHex: String = "#FF2D55",
  // Circle to Ask AI (PDF & Ink Lasso crop explanation)
  val isCircleAiVisible: Boolean = false,
  val isCircleAiLoading: Boolean = false,
  val circleAiResponse: String = "",
  val circleAiError: String? = null,
  // Snap to Grid & Angle Snap (default OFF so freehand stays natural)
  val snapToGridEnabled: Boolean = false,
  val angleSnapEnabled: Boolean = false,
  // Selection → Convert to Text (Gemini Vision OCR)
  val isConvertTextVisible: Boolean = false,
  val isConvertTextLoading: Boolean = false,
  val convertTextResult: String = "",
  val convertTextError: String? = null,
  // Selection → Save as Image (PNG Gallery / Share)
  val isSaveImageSheetOpen: Boolean = false,
  val saveImageTransparentBg: Boolean = true,
  // Voice Note AI Summary & Action Items
  val summarizingAudioId: String? = null,
  val audioSummaryResult: AudioSummaryResult? = null,
)

data class AudioSummaryResult(
  val clipTitle: String,
  val summary: String,
  val actionItems: List<String>,
  val rawMarkdown: String,
)

private data class CanvasHistorySnapshot(
  val strokes: List<Stroke>,
  val strokeLayerIds: Map<Stroke, String>,
  val textBoxes: List<CanvasTextBoxItem>,
  val images: List<CanvasImageItem>,
  val shapes: List<CanvasShapeItem>,
  val tables: List<CanvasTableItem>,
  val videos: List<CanvasVideoItem>,
  val tapes: List<NoteTapeEntity>,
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
  private val startInTextMode: Boolean = false,
  private val startInAudioSheet: Boolean = false,
) : ViewModel() {

  val isAiConfigured: Boolean
    get() = geminiAiService.isConnected

  val aiService: GeminiAiService
    get() = geminiAiService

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

  val strokeStabilization: StateFlow<Float> =
    preferencesRepository.strokeStabilization.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = 0.25f,
    )

  val favoritePenPresets: StateFlow<List<FavoritePenPreset>> =
    preferencesRepository.favoritePenPresets.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = FavoritePenPreset.defaults(),
    )

  private var lastCanvasWidthPx: Float = 1080f
  private var lastCanvasHeightPx: Float = 1920f

  private val _uiState =
    MutableStateFlow(
      DrawingUiState(
        noteId = noteId,
        isEditing = startInEditMode,
        isTextMode = startInTextMode,
        isAudioSheetOpen = startInAudioSheet,
      )
    )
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

  // Tracks exact InkTool & layerId identity per Stroke instance
  private val strokeTools = IdentityHashMap<Stroke, InkTool>()
  private val strokeLayers = IdentityHashMap<Stroke, String>()

  // Unified Linear Undo / Redo history across Ink strokes, Recall Tape, Text Boxes & Images
  private val history = mutableListOf<CanvasHistorySnapshot>()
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
      val loadedRich = RichPageJsonHelper.parseSimpleRichData(note?.richPageJson, loadedBody.length)
      val loadedChecklist = NoteContentJsonHelper.parseChecklist(note?.checklistJson)
      val loadedImages = NoteContentJsonHelper.parseImagePaths(note?.imagePathsJson)

      textHistory.clear()
      textHistory.add(loadedBody)
      textHistoryIndex = 0

      _uiState.update {
        it.copy(
          bodyText = loadedBody,
          bodySpans = loadedRich.spans,
          bodyTextAlign = loadedRich.textAlign,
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
    val pageMeta = noteRepository.loadPageCanvasMeta(noteId, pageIndex = safeIndex)
    val pageTapesList = noteRepository.getTapesForPage(noteId, pageIndex = safeIndex)
    val savedSummary = noteRepository.getPageAiSummary(noteId, pageIndex = safeIndex)
    val pdfBitmap =
      if (!pdfPath.isNullOrBlank()) {
        PdfDocumentHelper.renderPdfPageToBitmap(pdfPath, safeIndex)
      } else {
        null
      }

    strokeTools.clear()
    strokeLayers.clear()
    val validLayerIds = pageMeta.layers.map { it.id }.toSet()
    val loadedList =
      decodedStrokes.map { decoded ->
        strokeTools[decoded.stroke] = decoded.tool
        val resolvedLayer =
          if (decoded.layerId in validLayerIds) decoded.layerId
          else CanvasLayerMeta.DEFAULT_INK_LAYER_ID
        strokeLayers[decoded.stroke] = resolvedLayer
        decoded.stroke
      }
    val layerSnapshot = IdentityHashMap(strokeLayers)

    history.clear()
    history.add(
      CanvasHistorySnapshot(
        strokes = loadedList,
        strokeLayerIds = layerSnapshot,
        textBoxes = pageMeta.textBoxes,
        images = pageMeta.images,
        shapes = pageMeta.shapes,
        tables = pageMeta.tables,
        videos = pageMeta.videos,
        tapes = pageTapesList,
      )
    )
    historyIndex = 0
    activePageIndexFlow.value = safeIndex

    _uiState.update { state ->
      state.copy(
        title = title,
        template = template,
        syncStatus = syncStatus,
        strokes = loadedList,
        strokeLayerIds = layerSnapshot,
        layers = pageMeta.layers,
        activeLayerId = pageMeta.activeLayerId,
        textBoxes = pageMeta.textBoxes,
        canvasImages = pageMeta.images,
        shapes = pageMeta.shapes,
        tables = pageMeta.tables,
        videos = pageMeta.videos,
        selectedTextBoxId = null,
        editingTextBoxId = null,
        selectedImageId = null,
        selectedShapeId = null,
        selectedTableId = null,
        selectedVideoId = null,
        lassoSelection = LassoSelectionState(),
        isTextBoxMode = false,
        isShapeMode = false,
        isLassoMode = false,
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
        isTextBoxMode = false,
        isShapeMode = false,
        isLassoMode = false,
        isPointerMode = false,
        lassoSelection = LassoSelectionState(),
        selectedTextBoxId = null,
        editingTextBoxId = null,
        selectedImageId = null,
        selectedShapeId = null,
        selectedTableId = null,
        selectedVideoId = null,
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
        isTextBoxMode = false,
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

  fun setStrokeStabilization(level: Float) {
    val clamped = level.coerceIn(0f, 1f)
    viewModelScope.launch { preferencesRepository.setStrokeStabilization(clamped) }
  }

  fun addCurrentToPenBox() {
    val state = _uiState.value
    val preset =
      FavoritePenPreset(
        tool = state.selectedTool,
        colorArgb = state.selectedColor.toArgb(),
        size = state.brushSize,
        stabilization = strokeStabilization.value,
        label = state.selectedTool.displayName,
      )
    viewModelScope.launch { preferencesRepository.addFavoritePenPreset(preset) }
  }

  fun removePenPreset(presetId: String) {
    viewModelScope.launch { preferencesRepository.removeFavoritePenPreset(presetId) }
  }

  fun applyFavoritePenPreset(preset: FavoritePenPreset) {
    val targetColor = Color(preset.colorArgb).copy(alpha = 1f)
    val clampedSize = preset.size.coerceIn(preset.tool.minSize, preset.tool.maxSize)
    toolSizes[preset.tool] = clampedSize
    val nextBrush =
      InkStorageSerializer.buildBrush(
        tool = preset.tool,
        baseColor = targetColor,
        size = clampedSize,
        preferredEpsilon = preset.tool.defaultEpsilon,
      )
    _currentBrush.value = nextBrush
    _uiState.update { state ->
      state.copy(
        selectedTool = preset.tool,
        selectedColor = targetColor,
        brushSize = nextBrush.size,
        isEraserMode = false,
        isTapeMode = false,
        isTextBoxMode = false,
        isShapeMode = false,
        isLassoMode = false,
        isPointerMode = false,
        lassoSelection = LassoSelectionState(),
      )
    }
    viewModelScope.launch { preferencesRepository.setStrokeStabilization(preset.stabilization) }
  }

  fun toggleEraserMode() {
    _uiState.update { state ->
      val next = !state.isEraserMode
      state.copy(
        isEraserMode = next,
        isTapeMode = if (next) false else state.isTapeMode,
        isTextBoxMode = if (next) false else state.isTextBoxMode,
        isShapeMode = if (next) false else state.isShapeMode,
        isLassoMode = if (next) false else state.isLassoMode,
        isPointerMode = if (next) false else state.isPointerMode,
        lassoSelection = LassoSelectionState(),
        selectedTextBoxId = null,
        editingTextBoxId = null,
        selectedImageId = null,
        selectedShapeId = null,
        selectedTableId = null,
        selectedVideoId = null,
      )
    }
  }

  fun setEraserMode(enabled: Boolean) {
    _uiState.update { state ->
      state.copy(
        isEraserMode = enabled,
        isTapeMode = if (enabled) false else state.isTapeMode,
        isTextBoxMode = if (enabled) false else state.isTextBoxMode,
        isShapeMode = if (enabled) false else state.isShapeMode,
        isLassoMode = if (enabled) false else state.isLassoMode,
        isPointerMode = if (enabled) false else state.isPointerMode,
      )
    }
  }

  // Group 4: Active Recall Tape Mode (tracked in unified Undo/Redo history)
  fun toggleTapeMode() {
    _uiState.update { state ->
      val next = !state.isTapeMode
      state.copy(
        isTapeMode = next,
        isEraserMode = if (next) false else state.isEraserMode,
        isTextBoxMode = if (next) false else state.isTextBoxMode,
        isShapeMode = if (next) false else state.isShapeMode,
        isLassoMode = if (next) false else state.isLassoMode,
        isPointerMode = if (next) false else state.isPointerMode,
        lassoSelection = LassoSelectionState(),
        selectedTextBoxId = null,
        editingTextBoxId = null,
        selectedImageId = null,
        selectedShapeId = null,
        selectedTableId = null,
        selectedVideoId = null,
      )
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
    val nextTapes = currentHistoryTapes() + tape
    pushSnapshot(tapes = nextTapes)
    viewModelScope.launch { noteRepository.saveTape(tape) }
  }

  fun toggleTapeReveal(tape: NoteTapeEntity) {
    val toggled = tape.copy(isRevealed = !tape.isRevealed)
    val nextTapes = currentHistoryTapes().map { if (it.id == tape.id) toggled else it }
    pushSnapshot(tapes = nextTapes)
    viewModelScope.launch { noteRepository.setTapeRevealed(tape.id, toggled.isRevealed) }
  }

  fun deleteTape(tapeId: String) {
    val nextTapes = currentHistoryTapes().filterNot { it.id == tapeId }
    pushSnapshot(tapes = nextTapes)
    viewModelScope.launch { noteRepository.deleteTape(tapeId) }
  }

  fun setAllTapesRevealed(revealed: Boolean) {
    val pageIdx = _uiState.value.currentPageIndex
    val nextTapes = currentHistoryTapes().map { it.copy(isRevealed = revealed) }
    pushSnapshot(tapes = nextTapes)
    viewModelScope.launch { noteRepository.setAllTapesRevealed(noteId, pageIdx, revealed) }
  }

  private fun currentHistoryTapes(): List<NoteTapeEntity> =
    history.getOrNull(historyIndex)?.tapes ?: pageTapes.value

  // Canvas Text Box Tool (`T`)
  fun toggleTextBoxMode() {
    _uiState.update { state ->
      val next = !state.isTextBoxMode
      state.copy(
        isTextBoxMode = next,
        isEraserMode = if (next) false else state.isEraserMode,
        isTapeMode = if (next) false else state.isTapeMode,
        isShapeMode = if (next) false else state.isShapeMode,
        isLassoMode = if (next) false else state.isLassoMode,
        isPointerMode = if (next) false else state.isPointerMode,
        lassoSelection = LassoSelectionState(),
        selectedImageId = null,
        selectedShapeId = null,
        selectedTableId = null,
        selectedVideoId = null,
      )
    }
  }

  fun placeTextBox(x: Float, y: Float) {
    val state = _uiState.value
    val mediaLayer = state.layers.firstOrNull { it.kind == CanvasLayerKind.MEDIA }
    if (mediaLayer != null && mediaLayer.isLocked) return
    val newBox =
      CanvasTextBoxItem(
        x = (x - 80f).coerceAtLeast(16f),
        y = (y - 36f).coerceAtLeast(120f),
        width = 480f,
        height = 170f,
        text = "",
        fontSizeSp = 17f,
        colorHex = "#0F172A",
        isBold = false,
        isHighlighted = false,
        layerId = mediaLayer?.id ?: CanvasLayerMeta.DEFAULT_MEDIA_LAYER_ID,
      )
    val nextBoxes = state.textBoxes + newBox
    pushSnapshot(textBoxes = nextBoxes)
    _uiState.update {
      it.copy(
        isTextBoxMode = false,
        isShapeMode = false,
        isLassoMode = false,
        isTapeMode = false,
        isEraserMode = false,
        isPointerMode = false,
        lassoSelection = LassoSelectionState(),
        selectedTextBoxId = newBox.id,
        editingTextBoxId = newBox.id,
        selectedImageId = null,
        selectedShapeId = null,
        selectedTableId = null,
        selectedVideoId = null,
      )
    }
    persistCanvasMeta()
  }

  fun selectTextBox(id: String?) {
    _uiState.update {
      it.copy(
        selectedTextBoxId = id,
        editingTextBoxId = if (it.editingTextBoxId == id) id else null,
        selectedImageId = if (id != null) null else it.selectedImageId,
        selectedShapeId = if (id != null) null else it.selectedShapeId,
        selectedTableId = if (id != null) null else it.selectedTableId,
        selectedVideoId = if (id != null) null else it.selectedVideoId,
        lassoSelection = if (id != null) LassoSelectionState() else it.lassoSelection,
      )
    }
  }

  fun duplicateTextBox(id: String) {
    val state = _uiState.value
    val src = state.textBoxes.firstOrNull { it.id == id } ?: return
    val copy = src.copy(id = UUID.randomUUID().toString(), x = src.x + 32f, y = src.y + 32f)
    pushSnapshot(textBoxes = state.textBoxes + copy)
    _uiState.update {
      it.copy(
        selectedTextBoxId = copy.id,
        editingTextBoxId = null,
        selectedImageId = null,
        selectedShapeId = null,
        selectedTableId = null,
        selectedVideoId = null,
        isShapeMode = false,
        isLassoMode = false,
        isTextBoxMode = false,
        isTapeMode = false,
        isEraserMode = false,
        isPointerMode = false,
        lassoSelection = LassoSelectionState(),
      )
    }
    persistCanvasMeta()
  }

  fun startEditingTextBox(id: String?) {
    _uiState.update {
      it.copy(
        selectedTextBoxId = id ?: it.selectedTextBoxId,
        editingTextBoxId = id,
      )
    }
  }

  fun moveResizeTextBox(
    id: String,
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    commitHistory: Boolean,
  ) {
    val nextBoxes =
      _uiState.value.textBoxes.map { box ->
        if (box.id == id) box.copy(x = x, y = y, width = width, height = height) else box
      }
    if (commitHistory) {
      pushSnapshot(textBoxes = nextBoxes)
      persistCanvasMeta()
    } else {
      _uiState.update { it.copy(textBoxes = nextBoxes) }
    }
  }

  fun updateTextBoxStyle(updated: CanvasTextBoxItem) {
    val nextBoxes = _uiState.value.textBoxes.map { if (it.id == updated.id) updated else it }
    pushSnapshot(textBoxes = nextBoxes)
    persistCanvasMeta()
  }

  fun deleteTextBox(id: String) {
    val nextBoxes = _uiState.value.textBoxes.filterNot { it.id == id }
    pushSnapshot(textBoxes = nextBoxes)
    _uiState.update {
      it.copy(
        selectedTextBoxId = if (it.selectedTextBoxId == id) null else it.selectedTextBoxId,
        editingTextBoxId = if (it.editingTextBoxId == id) null else it.editingTextBoxId,
      )
    }
    persistCanvasMeta()
  }

  // Canvas Image Input Tool (Gallery / Camera)
  fun openImageSourceSheet() {
    _uiState.update { it.copy(isImageSourceSheetOpen = true) }
  }

  fun closeImageSourceSheet() {
    _uiState.update { it.copy(isImageSourceSheetOpen = false) }
  }

  fun addCanvasImage(imagePath: String) {
    val state = _uiState.value
    val mediaLayer = state.layers.firstOrNull { it.kind == CanvasLayerKind.MEDIA }
    val width = (lastCanvasWidthPx * 0.56f).coerceIn(260f, 640f)
    val height = (width * 0.72f).coerceIn(200f, 520f)
    val newImg =
      CanvasImageItem(
        imagePath = imagePath,
        x = ((lastCanvasWidthPx - width) / 2f).coerceAtLeast(24f),
        y = ((lastCanvasHeightPx - height) / 2f).coerceAtLeast(180f),
        width = width,
        height = height,
        behindInk = false,
        layerId = mediaLayer?.id ?: CanvasLayerMeta.DEFAULT_MEDIA_LAYER_ID,
      )
    val nextImages = state.canvasImages + newImg
    pushSnapshot(images = nextImages)
    _uiState.update {
      it.copy(
        selectedImageId = newImg.id,
        selectedTextBoxId = null,
        editingTextBoxId = null,
        selectedShapeId = null,
        selectedTableId = null,
        selectedVideoId = null,
        isTextBoxMode = false,
        isShapeMode = false,
        isLassoMode = false,
        isTapeMode = false,
        isEraserMode = false,
        isPointerMode = false,
        lassoSelection = LassoSelectionState(),
      )
    }
    persistCanvasMeta()
  }

  fun selectImage(id: String?) {
    _uiState.update {
      it.copy(
        selectedImageId = id,
        selectedTextBoxId = if (id != null) null else it.selectedTextBoxId,
        editingTextBoxId = if (id != null) null else it.editingTextBoxId,
        selectedShapeId = if (id != null) null else it.selectedShapeId,
        selectedTableId = if (id != null) null else it.selectedTableId,
        selectedVideoId = if (id != null) null else it.selectedVideoId,
        lassoSelection = if (id != null) LassoSelectionState() else it.lassoSelection,
      )
    }
  }

  fun duplicateCanvasImage(id: String) {
    val state = _uiState.value
    val src = state.canvasImages.firstOrNull { it.id == id } ?: return
    val copy = src.copy(id = UUID.randomUUID().toString(), x = src.x + 32f, y = src.y + 32f)
    pushSnapshot(images = state.canvasImages + copy)
    _uiState.update {
      it.copy(
        selectedImageId = copy.id,
        selectedTextBoxId = null,
        editingTextBoxId = null,
        selectedShapeId = null,
        selectedTableId = null,
        selectedVideoId = null,
        isShapeMode = false,
        isLassoMode = false,
        isTextBoxMode = false,
        isTapeMode = false,
        isEraserMode = false,
        isPointerMode = false,
        lassoSelection = LassoSelectionState(),
      )
    }
    persistCanvasMeta()
  }

  fun moveResizeImage(
    id: String,
    x: Float,
    y: Float,
    width: Float,
    height: Float,
    commitHistory: Boolean,
  ) {
    val nextImages =
      _uiState.value.canvasImages.map { img ->
        if (img.id == id) img.copy(x = x, y = y, width = width, height = height) else img
      }
    if (commitHistory) {
      pushSnapshot(images = nextImages)
      persistCanvasMeta()
    } else {
      _uiState.update { it.copy(canvasImages = nextImages) }
    }
  }

  fun toggleImageBehindInk(id: String) {
    val nextImages =
      _uiState.value.canvasImages.map { img ->
        if (img.id == id) img.copy(behindInk = !img.behindInk) else img
      }
    pushSnapshot(images = nextImages)
    persistCanvasMeta()
  }

  fun deleteCanvasImage(id: String) {
    val nextImages = _uiState.value.canvasImages.filterNot { it.id == id }
    pushSnapshot(images = nextImages)
    _uiState.update {
      it.copy(selectedImageId = if (it.selectedImageId == id) null else it.selectedImageId)
    }
    persistCanvasMeta()
  }

  // Layers System
  fun openLayersPanel() {
    _uiState.update { it.copy(isLayersPanelOpen = true) }
  }

  fun closeLayersPanel() {
    _uiState.update { it.copy(isLayersPanelOpen = false) }
  }

  fun selectLayer(layerId: String) {
    _uiState.update {
      it.copy(
        activeLayerId = layerId,
        selectedTextBoxId = null,
        editingTextBoxId = null,
        selectedImageId = null,
      )
    }
    persistCanvasMeta()
  }

  fun toggleLayerVisible(layerId: String) {
    _uiState.update { state ->
      state.copy(
        layers = state.layers.map { if (it.id == layerId) it.copy(isVisible = !it.isVisible) else it }
      )
    }
    persistCanvasMeta()
  }

  fun toggleLayerLocked(layerId: String) {
    _uiState.update { state ->
      state.copy(
        layers = state.layers.map { if (it.id == layerId) it.copy(isLocked = !it.isLocked) else it }
      )
    }
    persistCanvasMeta()
  }

  fun setLayerOpacity(layerId: String, opacity: Float) {
    val clamped = opacity.coerceIn(0.1f, 1f)
    _uiState.update { state ->
      state.copy(
        layers = state.layers.map { if (it.id == layerId) it.copy(opacity = clamped) else it }
      )
    }
    persistCanvasMeta()
  }

  fun moveLayerUp(layerId: String) {
    _uiState.update { state ->
      val list = state.layers.toMutableList()
      val idx = list.indexOfFirst { it.id == layerId }
      if (idx > 0) {
        val tmp = list[idx - 1]
        list[idx - 1] = list[idx]
        list[idx] = tmp
      }
      state.copy(layers = list)
    }
    persistCanvasMeta()
  }

  fun moveLayerDown(layerId: String) {
    _uiState.update { state ->
      val list = state.layers.toMutableList()
      val idx = list.indexOfFirst { it.id == layerId }
      if (idx >= 0 && idx < list.lastIndex) {
        val tmp = list[idx + 1]
        list[idx + 1] = list[idx]
        list[idx] = tmp
      }
      state.copy(layers = list)
    }
    persistCanvasMeta()
  }

  fun addCustomLayer(name: String) {
    val newLayer =
      CanvasLayerMeta(
        id = "layer_${UUID.randomUUID().toString().take(8)}",
        name = name.trim().ifEmpty { "Layer ${_uiState.value.layers.size + 1}" },
        kind = CanvasLayerKind.INK,
        isVisible = true,
        isLocked = false,
        opacity = 1f,
        isCustom = true,
      )
    _uiState.update { state ->
      val next = listOf(newLayer) + state.layers
      state.copy(layers = next, activeLayerId = newLayer.id)
    }
    persistCanvasMeta()
  }

  fun deleteCustomLayer(layerId: String) {
    val state = _uiState.value
    val target = state.layers.firstOrNull { it.id == layerId && it.isCustom } ?: return
    val nextLayers = state.layers.filterNot { it.id == target.id }
    val nextActive =
      if (state.activeLayerId == target.id) CanvasLayerMeta.DEFAULT_INK_LAYER_ID
      else state.activeLayerId
    val remainingStrokes = state.strokes.filter { stroke -> strokeLayers[stroke] != target.id }
    remainingStrokes.forEach { if (strokeLayers[it] == target.id) strokeLayers.remove(it) }
    val remainingMap = IdentityHashMap(strokeLayers)
    _uiState.update { it.copy(layers = nextLayers, activeLayerId = nextActive) }
    pushSnapshot(strokes = remainingStrokes, strokeLayerIds = remainingMap)
    persistCurrentStrokes()
    persistCanvasMeta()
  }

  private fun resolveTargetInkLayerId(): String {
    val state = _uiState.value
    val active = state.layers.firstOrNull { it.id == state.activeLayerId }
    if (active != null && active.kind == CanvasLayerKind.INK) return active.id
    return state.layers.firstOrNull { it.kind == CanvasLayerKind.INK && !it.isLocked && it.isVisible }?.id
      ?: CanvasLayerMeta.DEFAULT_INK_LAYER_ID
  }

  // ── 1. Shape Vector Tool ──
  fun toggleShapeMode() {
    _uiState.update { state ->
      val next = !state.isShapeMode
      state.copy(
        isShapeMode = next,
        isEraserMode = if (next) false else state.isEraserMode,
        isTapeMode = if (next) false else state.isTapeMode,
        isTextBoxMode = if (next) false else state.isTextBoxMode,
        isLassoMode = if (next) false else state.isLassoMode,
        isPointerMode = if (next) false else state.isPointerMode,
        lassoSelection = LassoSelectionState(),
        selectedTextBoxId = null,
        editingTextBoxId = null,
        selectedImageId = null,
        selectedTableId = null,
        selectedVideoId = null,
      )
    }
  }

  fun selectShapeKind(kind: CanvasShapeKind) {
    _uiState.update { it.copy(selectedShapeKind = kind) }
  }

  fun selectShapeColor(hex: String) {
    _uiState.update { it.copy(shapeColorHex = hex) }
  }

  fun setShapeStrokeWidth(dp: Float) {
    _uiState.update { it.copy(shapeStrokeWidthDp = dp.coerceIn(1.5f, 12f)) }
  }

  fun toggleShapeFilled() {
    _uiState.update { it.copy(shapeFilled = !it.shapeFilled) }
  }

  fun commitShape(raw: CanvasShapeItem) {
    val state = _uiState.value
    val targetLayer = state.layers.firstOrNull { it.id == state.activeLayerId && it.kind != CanvasLayerKind.TAPE }
      ?: state.layers.firstOrNull { it.kind == CanvasLayerKind.INK && !it.isLocked && it.isVisible }
      ?: return
    if (targetLayer.isLocked || !targetLayer.isVisible) return
    val shape = raw.copy(layerId = targetLayer.id)
    val nextShapes = state.shapes + shape
    pushSnapshot(shapes = nextShapes)
    _uiState.update {
      it.copy(
        isShapeMode = false,
        isLassoMode = false,
        isTextBoxMode = false,
        isTapeMode = false,
        isEraserMode = false,
        isPointerMode = false,
        editingTextBoxId = null,
        lassoSelection = LassoSelectionState(),
        selectedShapeId = shape.id,
        selectedTextBoxId = null,
        selectedImageId = null,
        selectedTableId = null,
        selectedVideoId = null,
      )
    }
    persistCanvasMeta()
  }

  fun selectShape(id: String?) {
    _uiState.update {
      it.copy(
        selectedShapeId = id,
        selectedTextBoxId = if (id != null) null else it.selectedTextBoxId,
        editingTextBoxId = if (id != null) null else it.editingTextBoxId,
        selectedImageId = if (id != null) null else it.selectedImageId,
        selectedTableId = if (id != null) null else it.selectedTableId,
        selectedVideoId = if (id != null) null else it.selectedVideoId,
        lassoSelection = if (id != null) LassoSelectionState() else it.lassoSelection,
      )
    }
  }

  fun duplicateShape(id: String) {
    val state = _uiState.value
    val src = state.shapes.firstOrNull { it.id == id } ?: return
    val copy = src.copy(id = UUID.randomUUID().toString(), x = src.x + 32f, y = src.y + 32f)
    pushSnapshot(shapes = state.shapes + copy)
    _uiState.update {
      it.copy(
        selectedShapeId = copy.id,
        selectedTextBoxId = null,
        editingTextBoxId = null,
        selectedImageId = null,
        selectedTableId = null,
        selectedVideoId = null,
        isShapeMode = false,
        isLassoMode = false,
        isTextBoxMode = false,
        isTapeMode = false,
        isEraserMode = false,
        isPointerMode = false,
        lassoSelection = LassoSelectionState(),
      )
    }
    persistCanvasMeta()
  }

  fun moveResizeShape(id: String, x: Float, y: Float, w: Float, h: Float, commit: Boolean) {
    val next = _uiState.value.shapes.map { if (it.id == id) it.copy(x = x, y = y, width = w, height = h) else it }
    if (commit) {
      pushSnapshot(shapes = next)
      persistCanvasMeta()
    } else {
      _uiState.update { it.copy(shapes = next) }
    }
  }

  fun updateShapeStyle(updated: CanvasShapeItem) {
    val next = _uiState.value.shapes.map { if (it.id == updated.id) updated else it }
    pushSnapshot(shapes = next)
    persistCanvasMeta()
  }

  fun openShapeStyleEditor(id: String) {
    _uiState.update { it.copy(editingStyleShapeId = id, selectedShapeId = id) }
  }

  fun openStyleForLassoSelection() {
    val shapeId = _uiState.value.lassoSelection.shapeIds.firstOrNull() ?: return
    _uiState.update { it.copy(editingStyleShapeId = shapeId) }
  }

  fun closeShapeStyleEditor() {
    _uiState.update { it.copy(editingStyleShapeId = null) }
  }

  /**
   * Spawns a connected child Mind Map / Flowchart node in the chosen direction
   * (0 = Right, 1 = Bottom, 2 = Left, 3 = Top) along with a curved Bézier branch
   * or straight arrow connector attached between parent and child edges.
   */
  fun spawnChildNodeFromShape(parentId: String, direction: Int) {
    val state = _uiState.value
    val parent = state.shapes.firstOrNull { it.id == parentId } ?: return
    val isFlowchart = parent.kind in setOf(
      CanvasShapeKind.MM_PROCESS,
      CanvasShapeKind.MM_DECISION,
      CanvasShapeKind.MM_TERMINAL,
    )
    val childKind = if (isFlowchart) CanvasShapeKind.MM_PROCESS else CanvasShapeKind.MM_BRANCH
    val baseW = 240f
    val baseH = if (childKind == CanvasShapeKind.MM_PROCESS) 110f else 98f
    val gap = 120f

    val rawX: Float
    val rawY: Float
    val connStartX: Float
    val connStartY: Float
    val connEndX: Float
    val connEndY: Float

    when (direction) {
      1 -> { // Bottom
        rawX = parent.x + (parent.width - baseW) / 2f
        rawY = parent.y + parent.height + gap
        connStartX = parent.x + parent.width / 2f
        connStartY = parent.y + parent.height
        connEndX = rawX + baseW / 2f
        connEndY = rawY
      }
      2 -> { // Left
        rawX = (parent.x - gap - baseW).coerceAtLeast(16f)
        rawY = parent.y + (parent.height - baseH) / 2f
        connStartX = parent.x
        connStartY = parent.y + parent.height / 2f
        connEndX = rawX + baseW
        connEndY = rawY + baseH / 2f
      }
      3 -> { // Top
        rawX = parent.x + (parent.width - baseW) / 2f
        rawY = (parent.y - gap - baseH).coerceAtLeast(16f)
        connStartX = parent.x + parent.width / 2f
        connStartY = parent.y
        connEndX = rawX + baseW / 2f
        connEndY = rawY + baseH
      }
      else -> { // Right (default)
        rawX = parent.x + parent.width + gap
        rawY = parent.y + (parent.height - baseH) / 2f
        connStartX = parent.x + parent.width
        connStartY = parent.y + parent.height / 2f
        connEndX = rawX
        connEndY = rawY + baseH / 2f
      }
    }

    val childX = if (state.snapToGridEnabled) com.example.data.model.MindMapEngine.snapCoord(rawX, true, 24f) else rawX
    val childY = if (state.snapToGridEnabled) com.example.data.model.MindMapEngine.snapCoord(rawY, true, 24f) else rawY

    val presetPalette = com.example.data.model.ShapeGradientPreset.entries
    val nextPreset = presetPalette[(state.shapes.count { it.kind.isMindMapStamp }) % presetPalette.size]
    val childShape = CanvasInfographicShapes.defaultShapeForKind(
      kind = childKind,
      strokeColorHex = nextPreset.accentHex,
      strokeWidthDp = 2.5f,
      legacyFilled = true,
    ).copy(
      x = childX,
      y = childY,
      width = baseW,
      height = baseH,
      gradientPreset = nextPreset,
      labelText = if (isFlowchart) "Next Step" else "Sub-topic",
      layerId = parent.layerId,
      parentNodeId = parent.id,
    )

    val minX = minOf(connStartX, connEndX)
    val minY = minOf(connStartY, connEndY)
    val connW = kotlin.math.abs(connEndX - connStartX).coerceAtLeast(12f)
    val connH = kotlin.math.abs(connEndY - connStartY).coerceAtLeast(12f)
    val connectorKind = if (isFlowchart) CanvasShapeKind.ARROW else CanvasShapeKind.CURVED_CONNECTOR
    val connector = CanvasInfographicShapes.defaultShapeForKind(
      kind = connectorKind,
      strokeColorHex = nextPreset.accentHex,
      strokeWidthDp = 3f,
      legacyFilled = false,
    ).copy(
      x = minX,
      y = minY,
      width = connW,
      height = connH,
      reversedX = connEndX < connStartX,
      reversedY = connEndY < connStartY,
      layerId = parent.layerId,
      parentNodeId = parent.id,
      arrowMode = if (isFlowchart) com.example.data.model.ConnectorArrowMode.END else com.example.data.model.ConnectorArrowMode.NONE,
    )

    val nextShapes = state.shapes + connector + childShape
    pushSnapshot(shapes = nextShapes)
    _uiState.update { it.copy(selectedShapeId = childShape.id) }
    persistCanvasMeta()
  }

  fun deleteShape(id: String) {
    val next = _uiState.value.shapes.filterNot { it.id == id }
    pushSnapshot(shapes = next)
    _uiState.update {
      it.copy(
        selectedShapeId = if (it.selectedShapeId == id) null else it.selectedShapeId,
        editingStyleShapeId = if (it.editingStyleShapeId == id) null else it.editingStyleShapeId,
      )
    }
    persistCanvasMeta()
  }

  // ── 2. Virtual Ruler Tool (non-destructive) ──
  fun toggleRuler() {
    _uiState.update { state ->
      val next = !state.isRulerActive
      val cx = if (lastCanvasWidthPx > 0f) lastCanvasWidthPx / 2f else 520f
      val cy = if (lastCanvasHeightPx > 0f) lastCanvasHeightPx * 0.48f else 820f
      state.copy(
        isRulerActive = next,
        rulerState = if (next) state.rulerState.copy(centerX = cx, centerY = cy) else state.rulerState,
        isEraserMode = if (next) false else state.isEraserMode,
        isTapeMode = if (next) false else state.isTapeMode,
        isTextBoxMode = if (next) false else state.isTextBoxMode,
        isShapeMode = if (next) false else state.isShapeMode,
        isLassoMode = if (next) false else state.isLassoMode,
        isPointerMode = if (next) false else state.isPointerMode,
      )
    }
  }

  fun updateRulerState(ruler: RulerState) {
    _uiState.update { it.copy(rulerState = ruler) }
  }

  fun closeRuler() {
    _uiState.update { it.copy(isRulerActive = false) }
  }

  // ── 3. Lasso Selection Tool ──
  fun toggleLassoMode() {
    _uiState.update { state ->
      val next = !state.isLassoMode
      state.copy(
        isLassoMode = next,
        isEraserMode = if (next) false else state.isEraserMode,
        isTapeMode = if (next) false else state.isTapeMode,
        isTextBoxMode = if (next) false else state.isTextBoxMode,
        isShapeMode = if (next) false else state.isShapeMode,
        isPointerMode = if (next) false else state.isPointerMode,
        isRulerActive = if (next) false else state.isRulerActive,
        lassoSelection = LassoSelectionState(),
        selectedTextBoxId = null,
        editingTextBoxId = null,
        selectedImageId = null,
        selectedShapeId = null,
        selectedTableId = null,
        selectedVideoId = null,
      )
    }
  }

  fun clearLassoSelection() {
    _uiState.update { it.copy(lassoSelection = LassoSelectionState()) }
  }

  fun selectSelectionMode(mode: SelectionMode) {
    _uiState.update { it.copy(selectionMode = mode, isLassoMode = true) }
  }

  fun toggleTapMultiSelect() {
    _uiState.update { it.copy(isTapMultiSelect = !it.isTapMultiSelect) }
  }

  private fun computeSelectionBounds(
    state: DrawingUiState,
    strokeIdxs: Set<Int>,
    shapeIds: Set<String>,
    textIds: Set<String>,
    imgIds: Set<String>,
    tblIds: Set<String>,
  ): Rect? {
    var minX = Float.POSITIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    fun expand(r: Rect) {
      if (r.left < minX) minX = r.left
      if (r.top < minY) minY = r.top
      if (r.right > maxX) maxX = r.right
      if (r.bottom > maxY) maxY = r.bottom
    }
    strokeIdxs.forEach { idx ->
      state.strokes.getOrNull(idx)?.let { strokeBounds(it)?.let(::expand) }
    }
    state.shapes.forEach { if (it.id in shapeIds) expand(Rect(it.x, it.y, it.x + it.width, it.y + it.height)) }
    state.textBoxes.forEach { if (it.id in textIds) expand(Rect(it.x, it.y, it.x + it.width, it.y + it.height)) }
    state.canvasImages.forEach { if (it.id in imgIds) expand(Rect(it.x, it.y, it.x + it.width, it.y + it.height)) }
    state.tables.forEach { if (it.id in tblIds) expand(Rect(it.x, it.y, it.x + it.width, it.y + it.height)) }
    return if (minX.isFinite() && minY.isFinite()) Rect(minX, minY, maxX, maxY) else null
  }

  fun performLassoSelection(polygon: List<Offset>) {
    val state = _uiState.value
    val unlockedVisibleLayers = state.layers.filter { it.isVisible && !it.isLocked }.map { it.id }.toSet()
    val strokeIdxs = mutableSetOf<Int>()
    val shapeIds = mutableSetOf<String>()
    val textIds = mutableSetOf<String>()
    val imgIds = mutableSetOf<String>()
    val tblIds = mutableSetOf<String>()

    state.strokes.forEachIndexed { idx, stroke ->
      val lid = strokeLayers[stroke] ?: CanvasLayerMeta.DEFAULT_INK_LAYER_ID
      if (lid !in unlockedVisibleLayers) return@forEachIndexed
      val b = strokeBounds(stroke) ?: return@forEachIndexed
      if (pointInPolygon(b.center, polygon) || strokeIntersectsPolygon(stroke, polygon)) {
        strokeIdxs.add(idx)
      }
    }
    state.shapes.forEach { shape ->
      if (shape.layerId !in unlockedVisibleLayers) return@forEach
      val r = Rect(shape.x, shape.y, shape.x + shape.width, shape.y + shape.height)
      if (pointInPolygon(r.center, polygon)) shapeIds.add(shape.id)
    }
    state.textBoxes.forEach { tb ->
      if (tb.layerId !in unlockedVisibleLayers) return@forEach
      val r = Rect(tb.x, tb.y, tb.x + tb.width, tb.y + tb.height)
      if (pointInPolygon(r.center, polygon)) textIds.add(tb.id)
    }
    state.canvasImages.forEach { img ->
      if (img.layerId !in unlockedVisibleLayers) return@forEach
      val r = Rect(img.x, img.y, img.x + img.width, img.y + img.height)
      if (pointInPolygon(r.center, polygon)) imgIds.add(img.id)
    }
    state.tables.forEach { tbl ->
      if (tbl.layerId !in unlockedVisibleLayers) return@forEach
      val r = Rect(tbl.x, tbl.y, tbl.x + tbl.width, tbl.y + tbl.height)
      if (pointInPolygon(r.center, polygon)) tblIds.add(tbl.id)
    }

    val selectedBounds = computeSelectionBounds(state, strokeIdxs, shapeIds, textIds, imgIds, tblIds)
    val fallbackPolygonBounds =
      if (selectedBounds == null && polygon.size >= 3) {
        val pMinX = polygon.minOf { it.x }
        val pMinY = polygon.minOf { it.y }
        val pMaxX = polygon.maxOf { it.x }
        val pMaxY = polygon.maxOf { it.y }
        if ((pMaxX - pMinX) >= 48f && (pMaxY - pMinY) >= 48f) Rect(pMinX, pMinY, pMaxX, pMaxY) else null
      } else null
    val bounds = selectedBounds ?: fallbackPolygonBounds
    _uiState.update {
      it.copy(lassoSelection = LassoSelectionState(strokeIdxs, shapeIds, textIds, imgIds, tblIds, bounds))
    }
  }

  fun performRectSelection(rect: Rect) {
    val state = _uiState.value
    val unlockedVisibleLayers = state.layers.filter { it.isVisible && !it.isLocked }.map { it.id }.toSet()
    val strokeIdxs = mutableSetOf<Int>()
    val shapeIds = mutableSetOf<String>()
    val textIds = mutableSetOf<String>()
    val imgIds = mutableSetOf<String>()
    val tblIds = mutableSetOf<String>()

    state.strokes.forEachIndexed { idx, stroke ->
      val lid = strokeLayers[stroke] ?: CanvasLayerMeta.DEFAULT_INK_LAYER_ID
      if (lid !in unlockedVisibleLayers) return@forEachIndexed
      val b = strokeBounds(stroke) ?: return@forEachIndexed
      if (b.overlaps(rect) || rect.contains(b.center)) {
        strokeIdxs.add(idx)
      }
    }
    state.shapes.forEach { shape ->
      if (shape.layerId !in unlockedVisibleLayers) return@forEach
      val r = Rect(shape.x, shape.y, shape.x + shape.width, shape.y + shape.height)
      if (r.overlaps(rect)) shapeIds.add(shape.id)
    }
    state.textBoxes.forEach { tb ->
      if (tb.layerId !in unlockedVisibleLayers) return@forEach
      val r = Rect(tb.x, tb.y, tb.x + tb.width, tb.y + tb.height)
      if (r.overlaps(rect)) textIds.add(tb.id)
    }
    state.canvasImages.forEach { img ->
      if (img.layerId !in unlockedVisibleLayers) return@forEach
      val r = Rect(img.x, img.y, img.x + img.width, img.y + img.height)
      if (r.overlaps(rect)) imgIds.add(img.id)
    }
    state.tables.forEach { tbl ->
      if (tbl.layerId !in unlockedVisibleLayers) return@forEach
      val r = Rect(tbl.x, tbl.y, tbl.x + tbl.width, tbl.y + tbl.height)
      if (r.overlaps(rect)) tblIds.add(tbl.id)
    }

    val selectedBounds = computeSelectionBounds(state, strokeIdxs, shapeIds, textIds, imgIds, tblIds)
    val fallbackRect =
      if (selectedBounds == null && rect.width >= 48f && rect.height >= 48f) rect else null
    _uiState.update {
      it.copy(
        lassoSelection = LassoSelectionState(
          strokeIndices = strokeIdxs,
          shapeIds = shapeIds,
          textBoxIds = textIds,
          imageIds = imgIds,
          tableIds = tblIds,
          bounds = selectedBounds ?: fallbackRect,
        )
      )
    }
  }

  /**
   * Selects the topmost unlocked, visible floating object under [point].
   * Used by both single-tap selection and long-press fallback while in drawing mode.
   */
  fun selectTopObjectAt(point: Offset): Boolean {
    val state = _uiState.value
    val unlockedVisibleLayers = state.layers.filter { it.isVisible && !it.isLocked }.map { it.id }.toSet()

    val hitText = state.textBoxes.lastOrNull { tb ->
      tb.layerId in unlockedVisibleLayers &&
        Rect(tb.x, tb.y, tb.x + tb.width, tb.y + tb.height).inflate(20f).contains(point)
    }
    if (hitText != null) {
      _uiState.update {
        it.copy(
          selectedTextBoxId = hitText.id,
          editingTextBoxId = null,
          selectedImageId = null,
          selectedShapeId = null,
          selectedTableId = null,
          selectedVideoId = null,
          isLassoMode = false,
          isShapeMode = false,
          isTextBoxMode = false,
          lassoSelection = LassoSelectionState(),
        )
      }
      return true
    }

    val hitTbl = state.tables.lastOrNull { tbl ->
      tbl.layerId in unlockedVisibleLayers &&
        Rect(tbl.x, tbl.y, tbl.x + tbl.width, tbl.y + tbl.height).inflate(14f).contains(point)
    }
    if (hitTbl != null) {
      _uiState.update {
        it.copy(
          selectedTableId = hitTbl.id,
          selectedTextBoxId = null,
          editingTextBoxId = null,
          selectedImageId = null,
          selectedShapeId = null,
          selectedVideoId = null,
          isLassoMode = false,
          isShapeMode = false,
          isTextBoxMode = false,
          lassoSelection = LassoSelectionState(),
        )
      }
      return true
    }

    val hitVid = state.videos.lastOrNull { v ->
      v.layerId in unlockedVisibleLayers &&
        Rect(v.x, v.y, v.x + v.width, v.y + v.height).inflate(14f).contains(point)
    }
    if (hitVid != null) {
      _uiState.update {
        it.copy(
          selectedVideoId = hitVid.id,
          selectedTextBoxId = null,
          editingTextBoxId = null,
          selectedImageId = null,
          selectedShapeId = null,
          selectedTableId = null,
          isLassoMode = false,
          isShapeMode = false,
          isTextBoxMode = false,
          lassoSelection = LassoSelectionState(),
        )
      }
      return true
    }

    val hitFrontImg = state.canvasImages.lastOrNull { img ->
      !img.behindInk &&
        img.layerId in unlockedVisibleLayers &&
        Rect(img.x, img.y, img.x + img.width, img.y + img.height).inflate(12f).contains(point)
    }
    if (hitFrontImg != null) {
      _uiState.update {
        it.copy(
          selectedImageId = hitFrontImg.id,
          selectedTextBoxId = null,
          editingTextBoxId = null,
          selectedShapeId = null,
          selectedTableId = null,
          selectedVideoId = null,
          isLassoMode = false,
          isShapeMode = false,
          isTextBoxMode = false,
          lassoSelection = LassoSelectionState(),
        )
      }
      return true
    }

    val hitShape = state.shapes.lastOrNull { sh ->
      sh.layerId in unlockedVisibleLayers &&
        CanvasInfographicShapes.isPointNearCanvasShape(point.x, point.y, sh, tolerance = 36f)
    }
    if (hitShape != null) {
      _uiState.update {
        it.copy(
          selectedShapeId = hitShape.id,
          selectedTextBoxId = null,
          editingTextBoxId = null,
          selectedImageId = null,
          selectedTableId = null,
          selectedVideoId = null,
          isLassoMode = false,
          isShapeMode = false,
          isTextBoxMode = false,
          lassoSelection = LassoSelectionState(),
        )
      }
      return true
    }

    val hitBackImg = state.canvasImages.lastOrNull { img ->
      img.behindInk &&
        img.layerId in unlockedVisibleLayers &&
        Rect(img.x, img.y, img.x + img.width, img.y + img.height).inflate(12f).contains(point)
    }
    if (hitBackImg != null) {
      _uiState.update {
        it.copy(
          selectedImageId = hitBackImg.id,
          selectedTextBoxId = null,
          editingTextBoxId = null,
          selectedShapeId = null,
          selectedTableId = null,
          selectedVideoId = null,
          isLassoMode = false,
          isShapeMode = false,
          isTextBoxMode = false,
          lassoSelection = LassoSelectionState(),
        )
      }
      return true
    }

    return false
  }

  fun performTapSelection(point: Offset, additive: Boolean) {
    if (!additive && selectTopObjectAt(point)) {
      return
    }

    val state = _uiState.value
    val unlockedVisibleLayers = state.layers.filter { it.isVisible && !it.isLocked }.map { it.id }.toSet()
    val prev = if (additive) state.lassoSelection else LassoSelectionState()
    val strokeIdxs = prev.strokeIndices.toMutableSet()
    val shapeIds = prev.shapeIds.toMutableSet()
    val textIds = prev.textBoxIds.toMutableSet()
    val imgIds = prev.imageIds.toMutableSet()
    val tblIds = prev.tableIds.toMutableSet()

    // Additive multi-select or ink-stroke hit-testing
    val hitText = state.textBoxes.lastOrNull { tb ->
      tb.layerId in unlockedVisibleLayers &&
        Rect(tb.x, tb.y, tb.x + tb.width, tb.y + tb.height).inflate(18f).contains(point)
    }
    if (hitText != null) {
      if (additive && hitText.id in textIds) textIds.remove(hitText.id) else textIds.add(hitText.id)
    } else {
      val hitImg = state.canvasImages.lastOrNull { img ->
        img.layerId in unlockedVisibleLayers &&
          Rect(img.x, img.y, img.x + img.width, img.y + img.height).inflate(12f).contains(point)
      }
      if (hitImg != null) {
        if (additive && hitImg.id in imgIds) imgIds.remove(hitImg.id) else imgIds.add(hitImg.id)
      } else {
        val hitTbl = state.tables.lastOrNull { tbl ->
          tbl.layerId in unlockedVisibleLayers &&
            Rect(tbl.x, tbl.y, tbl.x + tbl.width, tbl.y + tbl.height).inflate(12f).contains(point)
        }
        if (hitTbl != null) {
          if (additive && hitTbl.id in tblIds) tblIds.remove(hitTbl.id) else tblIds.add(hitTbl.id)
        } else {
          val hitShape = state.shapes.lastOrNull { sh ->
            sh.layerId in unlockedVisibleLayers &&
              CanvasInfographicShapes.isPointNearCanvasShape(point.x, point.y, sh, tolerance = 36f)
          }
          if (hitShape != null) {
            if (additive && hitShape.id in shapeIds) shapeIds.remove(hitShape.id) else shapeIds.add(hitShape.id)
          } else {
            var bestIdx = -1
            var bestDist = 30f
            state.strokes.forEachIndexed { idx, stroke ->
              val lid = strokeLayers[stroke] ?: CanvasLayerMeta.DEFAULT_INK_LAYER_ID
              if (lid !in unlockedVisibleLayers) return@forEachIndexed
              val b = strokeBounds(stroke) ?: return@forEachIndexed
              if (!b.inflate(34f).contains(point)) return@forEachIndexed
              val d = distanceToStroke(point, stroke)
              if (d < bestDist) {
                bestDist = d
                bestIdx = idx
              }
            }
            if (bestIdx >= 0) {
              if (additive && bestIdx in strokeIdxs) strokeIdxs.remove(bestIdx) else strokeIdxs.add(bestIdx)
            } else if (!additive) {
              _uiState.update { it.copy(lassoSelection = LassoSelectionState()) }
              return
            }
          }
        }
      }
    }

    val bounds = computeSelectionBounds(state, strokeIdxs, shapeIds, textIds, imgIds, tblIds)
    _uiState.update {
      it.copy(
        lassoSelection = LassoSelectionState(
          strokeIndices = strokeIdxs,
          shapeIds = shapeIds,
          textBoxIds = textIds,
          imageIds = imgIds,
          tableIds = tblIds,
          bounds = bounds,
        )
      )
    }
  }

  fun rotateLassoSelection(deltaDegrees: Float, commit: Boolean) {
    val state = _uiState.value
    val sel = state.lassoSelection
    val b = sel.bounds ?: return
    if (sel.isEmpty) return
    if (commit) {
      val recomputed = computeSelectionBounds(state, sel.strokeIndices, sel.shapeIds, sel.textBoxIds, sel.imageIds, sel.tableIds)
      _uiState.update { it.copy(lassoSelection = sel.copy(bounds = recomputed ?: b)) }
      pushSnapshot(
        strokes = state.strokes,
        strokeLayerIds = IdentityHashMap(strokeLayers),
        textBoxes = state.textBoxes,
        images = state.canvasImages,
        shapes = state.shapes,
        tables = state.tables,
      )
      persistCurrentStrokes()
      persistCanvasMeta()
      return
    }
    val deltaRad = (deltaDegrees * Math.PI / 180.0).toFloat()
    val cx = b.center.x
    val cy = b.center.y
    val cosA = kotlin.math.cos(deltaRad)
    val sinA = kotlin.math.sin(deltaRad)
    fun rotateCenter(x: Float, y: Float, w: Float, h: Float): Pair<Float, Float> {
      val rx = (x + w / 2f) - cx
      val ry = (y + h / 2f) - cy
      return (cx + rx * cosA - ry * sinA - w / 2f) to (cy + rx * sinA + ry * cosA - h / 2f)
    }
    val nextStrokes = state.strokes.mapIndexed { idx, s ->
      if (idx !in sel.strokeIndices) s
      else {
        val transformed = rotateInkStroke(s, cx, cy, deltaRad) ?: s
        strokeTools[transformed] = strokeTools[s] ?: InkStorageSerializer.inferTool(s)
        strokeLayers[transformed] = strokeLayers[s] ?: CanvasLayerMeta.DEFAULT_INK_LAYER_ID
        transformed
      }
    }
    val nextShapes = state.shapes.map {
      if (it.id !in sel.shapeIds) it
      else {
        val (nx, ny) = rotateCenter(it.x, it.y, it.width, it.height)
        it.copy(x = nx, y = ny)
      }
    }
    val nextBoxes = state.textBoxes.map {
      if (it.id !in sel.textBoxIds) it
      else {
        val (nx, ny) = rotateCenter(it.x, it.y, it.width, it.height)
        it.copy(x = nx, y = ny)
      }
    }
    val nextImgs = state.canvasImages.map {
      if (it.id !in sel.imageIds) it
      else {
        val (nx, ny) = rotateCenter(it.x, it.y, it.width, it.height)
        it.copy(x = nx, y = ny)
      }
    }
    val nextTables = state.tables.map {
      if (it.id !in sel.tableIds) it
      else {
        val (nx, ny) = rotateCenter(it.x, it.y, it.width, it.height)
        it.copy(x = nx, y = ny)
      }
    }
    val nextBounds = computeSelectionBounds(
      state.copy(strokes = nextStrokes, shapes = nextShapes, textBoxes = nextBoxes, canvasImages = nextImgs, tables = nextTables),
      sel.strokeIndices,
      sel.shapeIds,
      sel.textBoxIds,
      sel.imageIds,
      sel.tableIds,
    ) ?: b
    _uiState.update {
      it.copy(
        strokes = nextStrokes,
        strokeLayerIds = IdentityHashMap(strokeLayers),
        shapes = nextShapes,
        textBoxes = nextBoxes,
        canvasImages = nextImgs,
        tables = nextTables,
        lassoSelection = sel.copy(bounds = nextBounds),
      )
    }
  }

  fun dismissCircleAi() {
    _uiState.update {
      it.copy(
        isCircleAiVisible = false,
        isCircleAiLoading = false,
        circleAiError = null,
      )
    }
  }

  fun askCircleAiOnSelection() {
    val state = _uiState.value
    val bounds = state.lassoSelection.bounds ?: return
    if (!geminiAiService.isConnected) {
      _uiState.update {
        it.copy(
          isCircleAiVisible = true,
          isCircleAiLoading = false,
          circleAiResponse = "",
          circleAiError = "Add your Gemini API key in Settings → Gemini AI to use Circle AI.",
        )
      }
      return
    }
    _uiState.update {
      it.copy(
        isCircleAiVisible = true,
        isCircleAiLoading = true,
        circleAiResponse = "",
        circleAiError = null,
      )
    }
    viewModelScope.launch {
      val rectF = RectF(bounds.left, bounds.top, bounds.right, bounds.bottom)
      val base64 =
        CanvasSnapshotHelper.renderRegionToJpegBase64(
          region = rectF,
          strokes = state.strokes,
          pdfPageBitmap = state.pdfPageBitmap,
          textureStore = textureBitmapStore,
          canvasWidthPx = lastCanvasWidthPx,
          canvasHeightPx = lastCanvasHeightPx,
        )
      if (base64.isNullOrBlank()) {
        _uiState.update {
          it.copy(
            isCircleAiLoading = false,
            circleAiError = "Could not capture the selected region. Try circling a slightly larger area.",
          )
        }
        return@launch
      }
      val langLabel = AppLanguage.fromCode(appLanguageCode.value).aiLanguageLabel
      val response =
        geminiAiService.runAction(
          AiRequest(
            noteId = noteId,
            noteTitle = state.title,
            action = AiActionType.ASK_AI,
            prompt =
              "Carefully inspect this circled region from my notebook/PDF page. " +
                "If it is a question, math/science equation, or problem, solve it step by step clearly. " +
                "If it is a graph, diagram, or paragraph, explain what it shows concisely with key takeaways.",
            strokeCount = state.lassoSelection.strokeIndices.size,
            templateName = state.template.displayName,
            imageBase64Jpeg = base64,
            preferredLanguageName = langLabel,
          )
        )
      if (response.isError) {
        _uiState.update {
          it.copy(
            isCircleAiLoading = false,
            circleAiResponse = "",
            circleAiError = response.body,
          )
        }
      } else {
        _uiState.update {
          it.copy(
            isCircleAiLoading = false,
            circleAiResponse = response.body.trim(),
            circleAiError = null,
          )
        }
      }
    }
  }

  fun saveCircleAiToNote() {
    val answer = _uiState.value.circleAiResponse.trim()
    if (answer.isBlank()) return
    val currentBody = _uiState.value.bodyText
    val block = "✨ Circle AI Explanation:\n$answer"
    val merged = if (currentBody.isBlank()) block else "${currentBody.trimEnd()}\n\n$block"
    updateBodyText(merged)
    viewModelScope.launch { noteRepository.appendNoteOcrText(noteId, block) }
    dismissCircleAi()
  }

  // ── Snap to Grid & Angle Snap Toggles ──
  fun toggleSnapToGrid() {
    _uiState.update { it.copy(snapToGridEnabled = !it.snapToGridEnabled) }
  }

  fun toggleAngleSnap() {
    _uiState.update { it.copy(angleSnapEnabled = !it.angleSnapEnabled) }
  }

  // ── Selection → Convert to Text (Gemini Vision OCR) ──
  fun dismissConvertToText() {
    _uiState.update {
      it.copy(
        isConvertTextVisible = false,
        isConvertTextLoading = false,
        convertTextError = null,
      )
    }
  }

  fun updateConvertTextResult(text: String) {
    _uiState.update { it.copy(convertTextResult = text) }
  }

  fun convertSelectionToText(isDarkTheme: Boolean, onErrorToast: (String) -> Unit = {}) {
    val state = _uiState.value
    val sel = state.lassoSelection
    val bounds = sel.bounds ?: return
    if (!geminiAiService.isConnected) {
      val msg = "Add your Gemini API key in Settings → Gemini AI to convert handwriting to text."
      _uiState.update {
        it.copy(
          isConvertTextVisible = true,
          isConvertTextLoading = false,
          convertTextResult = "",
          convertTextError = msg,
        )
      }
      onErrorToast(msg)
      return
    }
    _uiState.update {
      it.copy(
        isConvertTextVisible = true,
        isConvertTextLoading = true,
        convertTextResult = "",
        convertTextError = null,
      )
    }
    viewModelScope.launch {
      val selectedStrokes =
        if (sel.strokeIndices.isNotEmpty()) state.strokes.filterIndexed { idx, _ -> idx in sel.strokeIndices }
        else state.strokes
      val selectedShapes =
        if (sel.shapeIds.isNotEmpty()) state.shapes.filter { it.id in sel.shapeIds }
        else emptyList()
      val selectedBoxes =
        if (sel.textBoxIds.isNotEmpty()) state.textBoxes.filter { it.id in sel.textBoxIds }
        else emptyList()
      val selectedImages =
        if (sel.imageIds.isNotEmpty()) state.canvasImages.filter { it.id in sel.imageIds }
        else emptyList()
      val selectedTables =
        if (sel.tableIds.isNotEmpty()) state.tables.filter { it.id in sel.tableIds }
        else emptyList()

      val base64 = CanvasSnapshotHelper.renderSelectionToJpegBase64(
        region = RectF(bounds.left, bounds.top, bounds.right, bounds.bottom),
        strokes = selectedStrokes,
        shapes = selectedShapes,
        textBoxes = selectedBoxes,
        images = selectedImages,
        tables = selectedTables,
        textureStore = textureBitmapStore,
        isDarkTheme = isDarkTheme,
      )
      if (base64.isNullOrBlank()) {
        val msg = "Could not capture the selected region. Try selecting a slightly larger area."
        _uiState.update {
          it.copy(isConvertTextLoading = false, convertTextError = msg)
        }
        onErrorToast(msg)
        return@launch
      }

      val langLabel = AppLanguage.fromCode(appLanguageCode.value).aiLanguageLabel
      val response = geminiAiService.runAction(
        AiRequest(
          noteId = noteId,
          noteTitle = state.title,
          action = AiActionType.OCR,
          prompt =
            "Accurately transcribe ONLY the handwritten or printed text visible in this selected image region. " +
              "Preserve line breaks and punctuation. Do NOT add commentary, headings, markdown fences, or greetings.",
          strokeCount = sel.strokeIndices.size,
          templateName = state.template.displayName,
          imageBase64Jpeg = base64,
          preferredLanguageName = langLabel,
        )
      )
      if (response.isError) {
        val msg = response.body.ifBlank { "Unable to transcribe text. Check your internet connection and API key." }
        _uiState.update {
          it.copy(isConvertTextLoading = false, convertTextError = msg)
        }
        onErrorToast(msg)
      } else {
        _uiState.update {
          it.copy(
            isConvertTextLoading = false,
            convertTextResult = response.body.trim(),
            convertTextError = null,
          )
        }
      }
    }
  }

  fun replaceSelectionWithTextBox() {
    val state = _uiState.value
    val text = state.convertTextResult.trim()
    val sel = state.lassoSelection
    val bounds = sel.bounds
    if (text.isBlank() || bounds == null) {
      dismissConvertToText()
      return
    }
    val mediaLayer = state.layers.firstOrNull { it.kind == CanvasLayerKind.MEDIA }
    val newBox = CanvasTextBoxItem(
      x = bounds.left.coerceAtLeast(16f),
      y = bounds.top.coerceAtLeast(60f),
      width = bounds.width.coerceIn(220f, 720f),
      height = bounds.height.coerceIn(110f, 520f),
      text = text,
      fontSizeSp = 17f,
      colorHex = "#0F172A",
      isBold = false,
      isHighlighted = false,
      layerId = mediaLayer?.id ?: CanvasLayerMeta.DEFAULT_MEDIA_LAYER_ID,
    )
    // Remove only the converted ink strokes, keeping other objects intact
    val nextStrokes = state.strokes.filterIndexed { idx, _ -> idx !in sel.strokeIndices }
    val nextBoxes = state.textBoxes + newBox
    pushSnapshot(
      strokes = nextStrokes,
      strokeLayerIds = IdentityHashMap(strokeLayers),
      textBoxes = nextBoxes,
      images = state.canvasImages,
      shapes = state.shapes,
      tables = state.tables,
    )
    _uiState.update {
      it.copy(
        lassoSelection = LassoSelectionState(),
        selectedTextBoxId = newBox.id,
        editingTextBoxId = null,
        isConvertTextVisible = false,
        convertTextResult = "",
        convertTextError = null,
      )
    }
    persistCurrentStrokes()
    persistCanvasMeta()
  }

  fun insertTextSelectionAsNewBlock() {
    val state = _uiState.value
    val text = state.convertTextResult.trim()
    val bounds = state.lassoSelection.bounds
    if (text.isBlank() || bounds == null) {
      dismissConvertToText()
      return
    }
    val mediaLayer = state.layers.firstOrNull { it.kind == CanvasLayerKind.MEDIA }
    val newBox = CanvasTextBoxItem(
      x = bounds.left.coerceAtLeast(16f),
      y = (bounds.bottom + 24f).coerceAtLeast(80f),
      width = bounds.width.coerceIn(260f, 720f),
      height = (bounds.height * 0.75f).coerceIn(110f, 420f),
      text = text,
      fontSizeSp = 17f,
      colorHex = "#0F172A",
      isBold = false,
      isHighlighted = false,
      layerId = mediaLayer?.id ?: CanvasLayerMeta.DEFAULT_MEDIA_LAYER_ID,
    )
    val nextBoxes = state.textBoxes + newBox
    pushSnapshot(textBoxes = nextBoxes)
    _uiState.update {
      it.copy(
        lassoSelection = LassoSelectionState(),
        selectedTextBoxId = newBox.id,
        editingTextBoxId = null,
        isConvertTextVisible = false,
        convertTextResult = "",
        convertTextError = null,
      )
    }
    persistCanvasMeta()
  }

  // ── Selection → Save as Image (PNG Gallery / Share) ──
  fun openSaveSelectionImage() {
    if (_uiState.value.lassoSelection.bounds == null) return
    _uiState.update { it.copy(isSaveImageSheetOpen = true) }
  }

  fun closeSaveSelectionImage() {
    _uiState.update { it.copy(isSaveImageSheetOpen = false) }
  }

  fun setSaveImageTransparentBg(transparent: Boolean) {
    _uiState.update { it.copy(saveImageTransparentBg = transparent) }
  }

  suspend fun renderSelectionExportBitmap(transparentBg: Boolean, isDarkTheme: Boolean): Bitmap? {
    val state = _uiState.value
    val sel = state.lassoSelection
    val bounds = sel.bounds ?: return null
    val selectedStrokes =
      if (!sel.isEmpty) state.strokes.filterIndexed { idx, _ -> idx in sel.strokeIndices }
      else state.strokes
    val selectedShapes = if (!sel.isEmpty) state.shapes.filter { it.id in sel.shapeIds } else state.shapes
    val selectedBoxes = if (!sel.isEmpty) state.textBoxes.filter { it.id in sel.textBoxIds } else state.textBoxes
    val selectedImages = if (!sel.isEmpty) state.canvasImages.filter { it.id in sel.imageIds } else state.canvasImages
    val selectedTables = if (!sel.isEmpty) state.tables.filter { it.id in sel.tableIds } else state.tables
    return CanvasSnapshotHelper.renderSelectionBitmap(
      region = RectF(bounds.left, bounds.top, bounds.right, bounds.bottom),
      strokes = selectedStrokes,
      shapes = selectedShapes,
      textBoxes = selectedBoxes,
      images = selectedImages,
      tables = selectedTables,
      textureStore = textureBitmapStore,
      transparentBackground = transparentBg,
      isDarkTheme = isDarkTheme,
      paddingPx = 28f,
    )
  }

  fun moveLassoSelection(dx: Float, dy: Float, commit: Boolean) {
    val state = _uiState.value
    val sel = state.lassoSelection
    if (sel.isEmpty) return
    if (commit) {
      pushSnapshot(
        strokes = state.strokes,
        strokeLayerIds = IdentityHashMap(strokeLayers),
        textBoxes = state.textBoxes,
        images = state.canvasImages,
        shapes = state.shapes,
        tables = state.tables,
      )
      persistCurrentStrokes()
      persistCanvasMeta()
      return
    }
    val nextStrokes = state.strokes.mapIndexed { idx, s ->
      if (idx !in sel.strokeIndices) s
      else {
        val transformed = transformInkStroke(s, dx, dy) ?: s
        strokeTools[transformed] = strokeTools[s] ?: InkStorageSerializer.inferTool(s)
        strokeLayers[transformed] = strokeLayers[s] ?: CanvasLayerMeta.DEFAULT_INK_LAYER_ID
        transformed
      }
    }
    val nextShapes = state.shapes.map { if (it.id in sel.shapeIds) it.copy(x = it.x + dx, y = it.y + dy) else it }
    val nextBoxes = state.textBoxes.map { if (it.id in sel.textBoxIds) it.copy(x = it.x + dx, y = it.y + dy) else it }
    val nextImgs = state.canvasImages.map { if (it.id in sel.imageIds) it.copy(x = it.x + dx, y = it.y + dy) else it }
    val nextTables = state.tables.map { if (it.id in sel.tableIds) it.copy(x = it.x + dx, y = it.y + dy) else it }
    val nextBounds = sel.bounds?.translate(Offset(dx, dy))
    _uiState.update {
      it.copy(
        strokes = nextStrokes,
        strokeLayerIds = IdentityHashMap(strokeLayers),
        shapes = nextShapes,
        textBoxes = nextBoxes,
        canvasImages = nextImgs,
        tables = nextTables,
        lassoSelection = sel.copy(bounds = nextBounds),
      )
    }
  }

  fun resizeLassoSelection(scale: Float, commit: Boolean) {
    val state = _uiState.value
    val sel = state.lassoSelection
    val b = sel.bounds ?: return
    if (commit) {
      pushSnapshot(
        strokes = state.strokes,
        strokeLayerIds = IdentityHashMap(strokeLayers),
        textBoxes = state.textBoxes,
        images = state.canvasImages,
        shapes = state.shapes,
        tables = state.tables,
      )
      persistCurrentStrokes()
      persistCanvasMeta()
      return
    }
    val px = b.left
    val py = b.top
    val nextStrokes = state.strokes.mapIndexed { idx, s ->
      if (idx !in sel.strokeIndices) s
      else {
        val transformed = transformInkStroke(s, 0f, 0f, pivotX = px, pivotY = py, scale = scale) ?: s
        strokeTools[transformed] = strokeTools[s] ?: InkStorageSerializer.inferTool(s)
        strokeLayers[transformed] = strokeLayers[s] ?: CanvasLayerMeta.DEFAULT_INK_LAYER_ID
        transformed
      }
    }
    val nextShapes = state.shapes.map {
      if (it.id !in sel.shapeIds) it
      else it.copy(
        x = px + (it.x - px) * scale,
        y = py + (it.y - py) * scale,
        width = (it.width * scale).coerceAtLeast(32f),
        height = (it.height * scale).coerceAtLeast(32f),
      )
    }
    val nextBoxes = state.textBoxes.map {
      if (it.id !in sel.textBoxIds) it
      else it.copy(
        x = px + (it.x - px) * scale,
        y = py + (it.y - py) * scale,
        width = (it.width * scale).coerceAtLeast(160f),
        height = (it.height * scale).coerceAtLeast(80f),
      )
    }
    val nextImgs = state.canvasImages.map {
      if (it.id !in sel.imageIds) it
      else it.copy(
        x = px + (it.x - px) * scale,
        y = py + (it.y - py) * scale,
        width = (it.width * scale).coerceAtLeast(120f),
        height = (it.height * scale).coerceAtLeast(120f),
      )
    }
    val nextTables = state.tables.map {
      if (it.id !in sel.tableIds) it
      else it.copy(
        x = px + (it.x - px) * scale,
        y = py + (it.y - py) * scale,
        width = (it.width * scale).coerceAtLeast(240f),
        height = (it.height * scale).coerceAtLeast(130f),
      )
    }
    val nextBounds = Rect(px, py, px + b.width * scale, py + b.height * scale)
    _uiState.update {
      it.copy(
        strokes = nextStrokes,
        strokeLayerIds = IdentityHashMap(strokeLayers),
        shapes = nextShapes,
        textBoxes = nextBoxes,
        canvasImages = nextImgs,
        tables = nextTables,
        lassoSelection = sel.copy(bounds = nextBounds),
      )
    }
  }

  fun duplicateLassoSelection() {
    val state = _uiState.value
    val sel = state.lassoSelection
    if (sel.isEmpty) return
    val offset = 40f
    val dupStrokes = mutableListOf<Stroke>()
    val newStrokeIdxs = mutableSetOf<Int>()
    state.strokes.forEachIndexed { idx, s ->
      if (idx in sel.strokeIndices) {
        val copy = transformInkStroke(s, offset, offset) ?: return@forEachIndexed
        strokeTools[copy] = strokeTools[s] ?: InkStorageSerializer.inferTool(s)
        strokeLayers[copy] = strokeLayers[s] ?: CanvasLayerMeta.DEFAULT_INK_LAYER_ID
        newStrokeIdxs.add(state.strokes.size + dupStrokes.size)
        dupStrokes.add(copy)
      }
    }
    val dupShapes = state.shapes.filter { it.id in sel.shapeIds }.map { it.copy(id = UUID.randomUUID().toString(), x = it.x + offset, y = it.y + offset) }
    val dupBoxes = state.textBoxes.filter { it.id in sel.textBoxIds }.map { it.copy(id = UUID.randomUUID().toString(), x = it.x + offset, y = it.y + offset) }
    val dupImgs = state.canvasImages.filter { it.id in sel.imageIds }.map { it.copy(id = UUID.randomUUID().toString(), x = it.x + offset, y = it.y + offset) }
    val dupTables = state.tables.filter { it.id in sel.tableIds }.map { it.copy(id = UUID.randomUUID().toString(), x = it.x + offset, y = it.y + offset) }

    pushSnapshot(
      strokes = state.strokes + dupStrokes,
      strokeLayerIds = IdentityHashMap(strokeLayers),
      textBoxes = state.textBoxes + dupBoxes,
      images = state.canvasImages + dupImgs,
      shapes = state.shapes + dupShapes,
      tables = state.tables + dupTables,
    )
    _uiState.update {
      it.copy(
        lassoSelection = LassoSelectionState(
          strokeIndices = newStrokeIdxs,
          shapeIds = dupShapes.map { s -> s.id }.toSet(),
          textBoxIds = dupBoxes.map { b -> b.id }.toSet(),
          imageIds = dupImgs.map { i -> i.id }.toSet(),
          tableIds = dupTables.map { t -> t.id }.toSet(),
          bounds = sel.bounds?.translate(Offset(offset, offset)),
        ),
      )
    }
    persistCurrentStrokes()
    persistCanvasMeta()
  }

  fun recolorLassoSelection(hexColor: String) {
    val state = _uiState.value
    val sel = state.lassoSelection
    if (sel.isEmpty) return
    val nextStrokes = state.strokes.mapIndexed { idx, s ->
      if (idx !in sel.strokeIndices) s
      else {
        val recolored = recolorInkStroke(s, hexColor)
        strokeTools[recolored] = strokeTools[s] ?: InkStorageSerializer.inferTool(s)
        strokeLayers[recolored] = strokeLayers[s] ?: CanvasLayerMeta.DEFAULT_INK_LAYER_ID
        recolored
      }
    }
    val nextShapes = state.shapes.map { if (it.id in sel.shapeIds) it.copy(strokeColorHex = hexColor, fillColorHex = hexColor) else it }
    val nextBoxes = state.textBoxes.map { if (it.id in sel.textBoxIds) it.copy(colorHex = hexColor) else it }
    val nextTables = state.tables.map { if (it.id in sel.tableIds) it.copy(borderColorHex = hexColor) else it }

    pushSnapshot(
      strokes = nextStrokes,
      strokeLayerIds = IdentityHashMap(strokeLayers),
      textBoxes = nextBoxes,
      shapes = nextShapes,
      tables = nextTables,
    )
    persistCurrentStrokes()
    persistCanvasMeta()
  }

  fun deleteLassoSelection() {
    val state = _uiState.value
    val sel = state.lassoSelection
    if (sel.isEmpty) return
    val nextStrokes = state.strokes.filterIndexed { idx, _ -> idx !in sel.strokeIndices }
    val nextShapes = state.shapes.filterNot { it.id in sel.shapeIds }
    val nextBoxes = state.textBoxes.filterNot { it.id in sel.textBoxIds }
    val nextImgs = state.canvasImages.filterNot { it.id in sel.imageIds }
    val nextTables = state.tables.filterNot { it.id in sel.tableIds }
    pushSnapshot(
      strokes = nextStrokes,
      strokeLayerIds = IdentityHashMap(strokeLayers),
      textBoxes = nextBoxes,
      images = nextImgs,
      shapes = nextShapes,
      tables = nextTables,
    )
    _uiState.update { it.copy(lassoSelection = LassoSelectionState()) }
    persistCurrentStrokes()
    persistCanvasMeta()
  }

  // ── 4. Editable Table Tool ──
  fun openTablePicker() {
    _uiState.update { it.copy(isTablePickerOpen = true) }
  }

  fun closeTablePicker() {
    _uiState.update { it.copy(isTablePickerOpen = false) }
  }

  fun insertTable(rows: Int, cols: Int, hasHeaderRow: Boolean) {
    val state = _uiState.value
    val mediaLayer = state.layers.firstOrNull { it.kind == CanvasLayerKind.MEDIA }
    val r = rows.coerceIn(2, 8)
    val c = cols.coerceIn(2, 6)
    val w = (lastCanvasWidthPx * 0.82f).coerceIn(360f, 820f)
    val h = (r * 74f).coerceIn(180f, 560f)
    val tbl = CanvasTableItem(
      x = ((lastCanvasWidthPx - w) / 2f).coerceAtLeast(24f),
      y = ((lastCanvasHeightPx - h) / 2f).coerceAtLeast(200f),
      width = w,
      height = h,
      rows = r,
      cols = c,
      cells = List(r) { List(c) { "" } },
      hasHeaderRow = hasHeaderRow,
      layerId = mediaLayer?.id ?: CanvasLayerMeta.DEFAULT_MEDIA_LAYER_ID,
    )
    pushSnapshot(tables = state.tables + tbl)
    _uiState.update {
      it.copy(
        isTablePickerOpen = false,
        selectedTableId = tbl.id,
        selectedTextBoxId = null,
        selectedImageId = null,
        selectedShapeId = null,
        selectedVideoId = null,
        isShapeMode = false,
        isLassoMode = false,
        isTextBoxMode = false,
        isTapeMode = false,
        isEraserMode = false,
      )
    }
    persistCanvasMeta()
  }

  fun selectTable(id: String?) {
    _uiState.update {
      it.copy(
        selectedTableId = id,
        selectedTextBoxId = if (id != null) null else it.selectedTextBoxId,
        editingTextBoxId = if (id != null) null else it.editingTextBoxId,
        selectedImageId = if (id != null) null else it.selectedImageId,
        selectedShapeId = if (id != null) null else it.selectedShapeId,
        selectedVideoId = if (id != null) null else it.selectedVideoId,
        lassoSelection = if (id != null) LassoSelectionState() else it.lassoSelection,
      )
    }
  }

  fun duplicateTable(id: String) {
    val state = _uiState.value
    val src = state.tables.firstOrNull { it.id == id } ?: return
    val copy = src.copy(id = UUID.randomUUID().toString(), x = src.x + 32f, y = src.y + 32f)
    pushSnapshot(tables = state.tables + copy)
    _uiState.update {
      it.copy(
        selectedTableId = copy.id,
        selectedTextBoxId = null,
        editingTextBoxId = null,
        selectedImageId = null,
        selectedShapeId = null,
        selectedVideoId = null,
        isShapeMode = false,
        isLassoMode = false,
        isTextBoxMode = false,
        isTapeMode = false,
        isEraserMode = false,
        isPointerMode = false,
        lassoSelection = LassoSelectionState(),
      )
    }
    persistCanvasMeta()
  }

  fun moveResizeTable(id: String, x: Float, y: Float, w: Float, h: Float, commit: Boolean) {
    val next = _uiState.value.tables.map { if (it.id == id) it.copy(x = x, y = y, width = w, height = h) else it }
    if (commit) {
      pushSnapshot(tables = next)
      persistCanvasMeta()
    } else {
      _uiState.update { it.copy(tables = next) }
    }
  }

  fun updateTable(updated: CanvasTableItem, commitHistory: Boolean) {
    val next = _uiState.value.tables.map { if (it.id == updated.id) updated else it }
    if (commitHistory) {
      pushSnapshot(tables = next)
      persistCanvasMeta()
    } else {
      _uiState.update { it.copy(tables = next) }
      persistCanvasMeta()
    }
  }

  fun deleteTable(id: String) {
    val next = _uiState.value.tables.filterNot { it.id == id }
    pushSnapshot(tables = next)
    _uiState.update { it.copy(selectedTableId = if (it.selectedTableId == id) null else it.selectedTableId) }
    persistCanvasMeta()
  }

  // ── 5. Video Attachment Tool ──
  fun addCanvasVideo(pathOrUri: String, isContentUri: Boolean, displayName: String, durationMs: Long) {
    val state = _uiState.value
    val mediaLayer = state.layers.firstOrNull { it.kind == CanvasLayerKind.MEDIA }
    val w = (lastCanvasWidthPx * 0.62f).coerceIn(300f, 640f)
    val h = (w * 0.62f).coerceIn(190f, 400f)
    val vid = CanvasVideoItem(
      videoPathOrUri = pathOrUri,
      isContentUri = isContentUri,
      displayName = displayName,
      durationMs = durationMs,
      x = ((lastCanvasWidthPx - w) / 2f).coerceAtLeast(24f),
      y = ((lastCanvasHeightPx - h) / 2f).coerceAtLeast(200f),
      width = w,
      height = h,
      layerId = mediaLayer?.id ?: CanvasLayerMeta.DEFAULT_MEDIA_LAYER_ID,
    )
    pushSnapshot(videos = state.videos + vid)
    _uiState.update {
      it.copy(
        selectedVideoId = vid.id,
        selectedTextBoxId = null,
        selectedImageId = null,
        selectedShapeId = null,
        selectedTableId = null,
        isShapeMode = false,
        isLassoMode = false,
        isTextBoxMode = false,
        isTapeMode = false,
        isEraserMode = false,
      )
    }
    persistCanvasMeta()
  }

  fun selectVideo(id: String?) {
    _uiState.update {
      it.copy(
        selectedVideoId = id,
        selectedTextBoxId = if (id != null) null else it.selectedTextBoxId,
        editingTextBoxId = if (id != null) null else it.editingTextBoxId,
        selectedImageId = if (id != null) null else it.selectedImageId,
        selectedShapeId = if (id != null) null else it.selectedShapeId,
        selectedTableId = if (id != null) null else it.selectedTableId,
        lassoSelection = if (id != null) LassoSelectionState() else it.lassoSelection,
      )
    }
  }

  fun playVideo(video: CanvasVideoItem) {
    _uiState.update { it.copy(activeVideoToPlay = video) }
  }

  fun dismissVideoPlayer() {
    _uiState.update { it.copy(activeVideoToPlay = null) }
  }

  fun moveResizeVideo(id: String, x: Float, y: Float, w: Float, h: Float, commit: Boolean) {
    val next = _uiState.value.videos.map { if (it.id == id) it.copy(x = x, y = y, width = w, height = h) else it }
    if (commit) {
      pushSnapshot(videos = next)
      persistCanvasMeta()
    } else {
      _uiState.update { it.copy(videos = next) }
    }
  }

  fun deleteVideo(id: String) {
    val target = _uiState.value.videos.firstOrNull { it.id == id }
    val next = _uiState.value.videos.filterNot { it.id == id }
    pushSnapshot(videos = next)
    _uiState.update { it.copy(selectedVideoId = if (it.selectedVideoId == id) null else it.selectedVideoId) }
    persistCanvasMeta()
    if (target != null) {
      NoteVideoHelper.deleteVideoIfInternal(target.videoPathOrUri, target.isContentUri)
    }
  }

  // ── 6. Ephemeral Laser Pointer Tool (never saved / never undone!) ──
  fun togglePointerMode() {
    _uiState.update { state ->
      val next = !state.isPointerMode
      state.copy(
        isPointerMode = next,
        isEraserMode = if (next) false else state.isEraserMode,
        isTapeMode = if (next) false else state.isTapeMode,
        isTextBoxMode = if (next) false else state.isTextBoxMode,
        isShapeMode = if (next) false else state.isShapeMode,
        isLassoMode = if (next) false else state.isLassoMode,
        lassoSelection = LassoSelectionState(),
      )
    }
  }

  fun selectLaserColor(hex: String) {
    _uiState.update { it.copy(laserColorHex = hex) }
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

  val exportTextureStore: AppTextureBitmapStore get() = textureBitmapStore
  val exportCanvasSizePx: Pair<Float, Float> get() = lastCanvasWidthPx to lastCanvasHeightPx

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

  fun summarizeAudioClip(clip: NoteAudioEntity, displayTitle: String = "Voice Note") {
    if (_uiState.value.summarizingAudioId != null) return
    if (!geminiAiService.isConnected) {
      _uiState.update {
        it.copy(audioError = "Add your Gemini API key in Settings → Gemini AI to summarize voice notes.")
      }
      return
    }
    _uiState.update { it.copy(summarizingAudioId = clip.id, audioError = null) }
    viewModelScope.launch {
      var transcript = clip.transcript.trim()
      if (transcript.isBlank()) {
        val (base64, encodeErr) = AudioRecorderHelper.encodeAudioFileBase64(clip.filePath)
        if (base64 == null) {
          _uiState.update { it.copy(summarizingAudioId = null, audioError = encodeErr) }
          return@launch
        }
        val transcribeRes =
          geminiAiService.transcribeAudio(
            audioBase64 = base64,
            mimeType = "audio/mp4",
            noteTitle = _uiState.value.title,
          )
        if (transcribeRes.isError) {
          _uiState.update { it.copy(summarizingAudioId = null, audioError = transcribeRes.body) }
          return@launch
        }
        transcript = transcribeRes.body.trim()
        noteRepository.updateAudioTranscript(clip.id, transcript)
      }

      val langLabel = AppLanguage.fromCode(appLanguageCode.value).aiLanguageLabel
      val summaryRes =
        geminiAiService.runAction(
          AiRequest(
            noteId = noteId,
            noteTitle = _uiState.value.title,
            action = AiActionType.SUMMARIZE,
            prompt =
              "Summarize this voice note meeting/class transcript concisely and extract concrete action items.",
            strokeCount = 0,
            templateName = _uiState.value.template.displayName,
            existingOcrText = transcript,
            preferredLanguageName = langLabel,
          )
        )
      if (summaryRes.isError) {
        _uiState.update { it.copy(summarizingAudioId = null, audioError = summaryRes.body) }
      } else {
        val parsed = parseAudioSummaryResult(displayTitle, summaryRes.body)
        _uiState.update {
          it.copy(
            summarizingAudioId = null,
            audioSummaryResult = parsed,
            audioError = null,
          )
        }
      }
    }
  }

  fun dismissAudioSummary() {
    _uiState.update { it.copy(audioSummaryResult = null) }
  }

  fun applyAudioSummaryToNote() {
    val result = _uiState.value.audioSummaryResult ?: return
    val currentBody = _uiState.value.bodyText
    val sectionText = "🎙️ ${result.clipTitle} — Summary:\n${result.summary.trim()}"
    val merged = if (currentBody.isBlank()) sectionText else "${currentBody.trimEnd()}\n\n$sectionText"
    updateBodyText(merged)

    if (result.actionItems.isNotEmpty()) {
      val existingTexts = _uiState.value.checklist.map { it.text.lowercase().trim() }.toSet()
      val newItems =
        result.actionItems
          .map { it.trim() }
          .filter { it.isNotEmpty() && it.lowercase() !in existingTexts }
          .map { ChecklistItem(text = it, isChecked = false) }
      if (newItems.isNotEmpty()) {
        val updatedChecklist = _uiState.value.checklist + newItems
        _uiState.update { it.copy(checklist = updatedChecklist) }
        val json = NoteContentJsonHelper.encodeChecklist(updatedChecklist)
        viewModelScope.launch { noteRepository.updateNoteChecklist(noteId, json) }
      }
    }
    viewModelScope.launch { noteRepository.appendNoteOcrText(noteId, sectionText) }
    dismissAudioSummary()
  }

  private fun parseAudioSummaryResult(clipTitle: String, raw: String): AudioSummaryResult {
    val lines = raw.lines()
    val summaryLines = mutableListOf<String>()
    val actionLines = mutableListOf<String>()
    var inActions = false
    for (line in lines) {
      val trimmed = line.trim()
      if (trimmed.isEmpty()) continue
      val lower = trimmed.lowercase()
      if (lower.startsWith("action items") || lower.startsWith("action item") || lower.startsWith("checklist")) {
        inActions = true
        continue
      }
      if (lower.startsWith("summary:")) {
        inActions = false
        val after = trimmed.substringAfter(':').trim()
        if (after.isNotEmpty()) summaryLines.add(after)
        continue
      }
      if (inActions) {
        if (!lower.contains("none found")) {
          val cleaned =
            trimmed
              .removePrefix("☐")
              .removePrefix("- [ ]")
              .removePrefix("[ ]")
              .removePrefix("•")
              .removePrefix("-")
              .removePrefix("*")
              .trim()
          if (cleaned.isNotEmpty()) actionLines.add(cleaned)
        }
      } else {
        summaryLines.add(trimmed)
      }
    }
    return AudioSummaryResult(
      clipTitle = clipTitle,
      summary = if (summaryLines.isNotEmpty()) summaryLines.joinToString("\n") else raw.trim(),
      actionItems = actionLines,
      rawMarkdown = raw.trim(),
    )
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
    val targetLayerId = resolveTargetInkLayerId()
    val stabilization = strokeStabilization.value
    val processedStrokes =
      if (stabilization > 0.005f) {
        finishedStrokes.map { StrokeStabilizer.stabilize(it, stabilization) }
      } else {
        finishedStrokes
      }
    processedStrokes.forEach { stroke ->
      strokeTools[stroke] = activeTool
      strokeLayers[stroke] = targetLayerId
    }
    val currentSnap = history.getOrNull(historyIndex)
    val baseStrokes = currentSnap?.strokes ?: _uiState.value.strokes
    val nextStrokes = baseStrokes + processedStrokes
    val nextLayerMap = IdentityHashMap(strokeLayers)
    pushSnapshot(strokes = nextStrokes, strokeLayerIds = nextLayerMap)
    persistCurrentStrokes()
  }

  fun undo() {
    if (historyIndex <= 0) return
    historyIndex--
    val restored = history[historyIndex]
    applyHistorySnapshot(restored)
  }

  fun redo() {
    if (historyIndex >= history.size - 1) return
    historyIndex++
    val restored = history[historyIndex]
    applyHistorySnapshot(restored)
  }

  private fun applyHistorySnapshot(snapshot: CanvasHistorySnapshot) {
    strokeLayers.clear()
    strokeLayers.putAll(snapshot.strokeLayerIds)
    val layerCopy = IdentityHashMap(strokeLayers)
    val pageIdx = _uiState.value.currentPageIndex
    _uiState.update { state ->
      state.copy(
        strokes = snapshot.strokes,
        strokeLayerIds = layerCopy,
        textBoxes = snapshot.textBoxes,
        canvasImages = snapshot.images,
        shapes = snapshot.shapes,
        tables = snapshot.tables,
        videos = snapshot.videos,
        selectedTextBoxId = null,
        editingTextBoxId = null,
        selectedImageId = null,
        selectedShapeId = null,
        selectedTableId = null,
        selectedVideoId = null,
        lassoSelection = LassoSelectionState(),
        canUndo = historyIndex > 0,
        canRedo = historyIndex < history.size - 1,
      )
    }
    persistCurrentStrokes()
    persistCanvasMeta()
    viewModelScope.launch {
      noteRepository.replacePageTapes(noteId, pageIdx, snapshot.tapes)
    }
  }

  fun clearPage() {
    val state = _uiState.value
    if (
      state.strokes.isEmpty() &&
        state.textBoxes.isEmpty() &&
        state.canvasImages.isEmpty() &&
        state.shapes.isEmpty() &&
        state.tables.isEmpty() &&
        state.videos.isEmpty()
    ) return
    pushSnapshot(
      strokes = emptyList(),
      strokeLayerIds = emptyMap(),
      textBoxes = emptyList(),
      images = emptyList(),
      shapes = emptyList(),
      tables = emptyList(),
      videos = emptyList(),
    )
    persistCurrentStrokes()
    persistCanvasMeta()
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
    val currentSnap = history.getOrNull(historyIndex)
    val currentStrokes = currentSnap?.strokes ?: _uiState.value.strokes
    if (currentStrokes.isEmpty()) return

    val protectedLayerIds =
      _uiState.value.layers
        .filter { it.isLocked || !it.isVisible }
        .map { it.id }
        .toSet()

    val segment = MutableSegment(prev, current)
    val parallelogram =
      MutableParallelogram().populateFromSegmentAndPadding(segment, eraserPaddingPx)

    val remaining =
      currentStrokes.filterNot { stroke ->
        val lid = strokeLayers[stroke] ?: CanvasLayerMeta.DEFAULT_INK_LAYER_ID
        if (lid in protectedLayerIds) return@filterNot false
        stroke.shape.intersects(parallelogram, AffineTransform.IDENTITY)
      }

    if (remaining.size != currentStrokes.size) {
      val layerCopy = IdentityHashMap(strokeLayers)
      if (!erasedDuringGesture) {
        pushSnapshot(strokes = remaining, strokeLayerIds = layerCopy)
        erasedDuringGesture = true
      } else {
        val base = history[historyIndex]
        history[historyIndex] = base.copy(strokes = remaining, strokeLayerIds = layerCopy)
        _uiState.update { it.copy(strokes = remaining, strokeLayerIds = layerCopy) }
      }
    }
  }

  private fun pushSnapshot(
    strokes: List<Stroke> = history.getOrNull(historyIndex)?.strokes ?: _uiState.value.strokes,
    strokeLayerIds: Map<Stroke, String> = history.getOrNull(historyIndex)?.strokeLayerIds ?: IdentityHashMap(strokeLayers),
    textBoxes: List<CanvasTextBoxItem> = _uiState.value.textBoxes,
    images: List<CanvasImageItem> = _uiState.value.canvasImages,
    shapes: List<CanvasShapeItem> = _uiState.value.shapes,
    tables: List<CanvasTableItem> = _uiState.value.tables,
    videos: List<CanvasVideoItem> = _uiState.value.videos,
    tapes: List<NoteTapeEntity> = currentHistoryTapes(),
  ) {
    val snapshot =
      CanvasHistorySnapshot(
        strokes = strokes,
        strokeLayerIds = IdentityHashMap(strokeLayerIds),
        textBoxes = textBoxes,
        images = images,
        shapes = shapes,
        tables = tables,
        videos = videos,
        tapes = tapes,
      )
    if (historyIndex < history.size - 1) {
      history.subList(historyIndex + 1, history.size).clear()
    }
    history.add(snapshot)
    historyIndex++
    while (history.size > maxHistorySize) {
      history.removeAt(0)
      historyIndex--
    }
    _uiState.update { state ->
      state.copy(
        strokes = snapshot.strokes,
        strokeLayerIds = snapshot.strokeLayerIds,
        textBoxes = snapshot.textBoxes,
        canvasImages = snapshot.images,
        shapes = snapshot.shapes,
        tables = snapshot.tables,
        videos = snapshot.videos,
        canUndo = historyIndex > 0,
        canRedo = historyIndex < history.size - 1,
      )
    }
  }

  private fun buildCanvasMetaJson(): String {
    val state = _uiState.value
    return CanvasMetaJsonHelper.encode(
      CanvasPageMeta(
        layers = state.layers,
        activeLayerId = state.activeLayerId,
        textBoxes = state.textBoxes,
        images = state.canvasImages,
        shapes = state.shapes,
        tables = state.tables,
        videos = state.videos,
      )
    )
  }

  private fun persistCanvasMeta() {
    val pageIdx = _uiState.value.currentPageIndex
    val json = buildCanvasMetaJson()
    viewModelScope.launch {
      noteRepository.savePageCanvasMeta(noteId = noteId, pageIndex = pageIdx, canvasMetaJson = json)
    }
  }

  private fun persistCurrentStrokes() {
    val strokesSnapshot = history.getOrNull(historyIndex)?.strokes ?: _uiState.value.strokes
    val pageIdx = _uiState.value.currentPageIndex
    val toolSnapshot = IdentityHashMap(strokeTools)
    val layerSnapshot = IdentityHashMap(strokeLayers)
    val metaJson = buildCanvasMetaJson()
    _uiState.update { it.copy(isSaving = true) }
    viewModelScope.launch {
      val syncStatus =
        noteRepository.savePageStrokes(
          noteId = noteId,
          strokes = strokesSnapshot,
          toolResolver = { stroke -> toolSnapshot[stroke] ?: InkStorageSerializer.inferTool(stroke) },
          pageIndex = pageIdx,
          layerResolver = { stroke -> layerSnapshot[stroke] ?: CanvasLayerMeta.DEFAULT_INK_LAYER_ID },
          canvasMetaJson = metaJson,
        )
      _uiState.update { it.copy(isSaving = false, syncStatus = syncStatus) }
    }
  }

  private suspend fun persistCurrentStrokesSync() {
    val strokesSnapshot = history.getOrNull(historyIndex)?.strokes ?: _uiState.value.strokes
    val pageIdx = _uiState.value.currentPageIndex
    val toolSnapshot = IdentityHashMap(strokeTools)
    val layerSnapshot = IdentityHashMap(strokeLayers)
    val metaJson = buildCanvasMetaJson()
    noteRepository.savePageStrokes(
      noteId = noteId,
      strokes = strokesSnapshot,
      toolResolver = { stroke -> toolSnapshot[stroke] ?: InkStorageSerializer.inferTool(stroke) },
      pageIndex = pageIdx,
      layerResolver = { stroke -> layerSnapshot[stroke] ?: CanvasLayerMeta.DEFAULT_INK_LAYER_ID },
      canvasMetaJson = metaJson,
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
        isTextBoxMode = false,
        isShapeMode = false,
        isLassoMode = false,
        isRulerActive = false,
        lassoSelection = LassoSelectionState(),
        selectedTextBoxId = null,
        editingTextBoxId = null,
        selectedImageId = null,
        selectedShapeId = null,
        selectedTableId = null,
        selectedVideoId = null,
      )
    }
    viewModelScope.launch {
      persistCurrentStrokesSync()
      persistSimpleRichBody(_uiState.value.bodyText, _uiState.value.bodySpans, _uiState.value.bodyTextAlign)
      noteRepository.syncWikiLinks(noteId, _uiState.value.bodyText)
    }
  }

  fun saveAllBeforeExit() {
    viewModelScope.launch {
      persistCurrentStrokesSync()
      persistSimpleRichBody(_uiState.value.bodyText, _uiState.value.bodySpans, _uiState.value.bodyTextAlign)
      noteRepository.syncWikiLinks(noteId, _uiState.value.bodyText)
    }
  }

  // Rich Text, Checklist, Images, Reminders & Locks
  fun setTextMode(enabled: Boolean) {
    _uiState.update {
      it.copy(
        isTextMode = enabled,
        isEraserMode = false,
        isTapeMode = false,
        isTextBoxMode = false,
        selectedTextBoxId = null,
        editingTextBoxId = null,
        selectedImageId = null,
      )
    }
  }

  fun updateBodyText(newText: String, pendingStyle: RichSpanStyle? = null) {
    val prevText = _uiState.value.bodyText
    val adjustedSpans = RichSpanEngine.adjustSpansForTextChange(
      oldText = prevText,
      newText = newText,
      spans = _uiState.value.bodySpans,
      pendingStyle = pendingStyle,
    )
    if (textHistoryIndex < textHistory.lastIndex) {
      textHistory.subList(textHistoryIndex + 1, textHistory.size).clear()
    }
    textHistory.add(newText)
    if (textHistory.size > 40) textHistory.removeAt(0)
    textHistoryIndex = textHistory.lastIndex
    val align = _uiState.value.bodyTextAlign
    _uiState.update {
      it.copy(
        bodyText = newText,
        bodySpans = adjustedSpans,
        canUndoText = textHistoryIndex > 0,
        canRedoText = false,
      )
    }
    viewModelScope.launch {
      persistSimpleRichBody(newText, adjustedSpans, align)
      noteRepository.syncWikiLinks(noteId, newText)
    }
  }

  fun updateBodyRichFormatting(
    newText: String = _uiState.value.bodyText,
    newSpans: List<RichSpanStyle> = _uiState.value.bodySpans,
    newAlign: RichTextAlign = _uiState.value.bodyTextAlign,
  ) {
    val safeSpans = RichSpanEngine.normalizeSpans(newSpans, newText.length)
    val textChanged = newText != _uiState.value.bodyText
    if (textChanged) {
      if (textHistoryIndex < textHistory.lastIndex) {
        textHistory.subList(textHistoryIndex + 1, textHistory.size).clear()
      }
      textHistory.add(newText)
      if (textHistory.size > 40) textHistory.removeAt(0)
      textHistoryIndex = textHistory.lastIndex
    }
    _uiState.update {
      it.copy(
        bodyText = newText,
        bodySpans = safeSpans,
        bodyTextAlign = newAlign,
        canUndoText = textHistoryIndex > 0,
        canRedoText = textHistoryIndex < textHistory.lastIndex,
      )
    }
    viewModelScope.launch {
      persistSimpleRichBody(newText, safeSpans, newAlign)
      if (textChanged) noteRepository.syncWikiLinks(noteId, newText)
    }
  }

  private suspend fun persistSimpleRichBody(
    text: String,
    spans: List<RichSpanStyle>,
    align: RichTextAlign,
  ) {
    try {
      val safeSpans = RichSpanEngine.normalizeSpans(spans, text.length)
      val encoded = RichPageJsonHelper.encodeSimpleRichData(
        SimpleNoteRichData(spans = safeSpans, textAlign = align),
        text.length,
      )
      if (encoded.isNotBlank()) {
        noteRepository.updateRichPageJson(noteId, encoded, text)
      } else {
        noteRepository.updateNoteBodyText(noteId, text)
      }
    } catch (ex: Exception) {
      Log.e("DrawingViewModel", "Failed to save Simple Note rich formatting for note=$noteId", ex)
      runCatching { noteRepository.updateNoteBodyText(noteId, text) }
    }
  }

  fun undoText() {
    if (textHistoryIndex <= 0) return
    textHistoryIndex--
    val prev = textHistory[textHistoryIndex]
    val safeSpans = RichSpanEngine.normalizeSpans(_uiState.value.bodySpans, prev.length)
    val align = _uiState.value.bodyTextAlign
    _uiState.update {
      it.copy(
        bodyText = prev,
        bodySpans = safeSpans,
        canUndoText = textHistoryIndex > 0,
        canRedoText = textHistoryIndex < textHistory.lastIndex,
      )
    }
    viewModelScope.launch { persistSimpleRichBody(prev, safeSpans, align) }
  }

  fun redoText() {
    if (textHistoryIndex >= textHistory.lastIndex) return
    textHistoryIndex++
    val next = textHistory[textHistoryIndex]
    val safeSpans = RichSpanEngine.normalizeSpans(_uiState.value.bodySpans, next.length)
    val align = _uiState.value.bodyTextAlign
    _uiState.update {
      it.copy(
        bodyText = next,
        bodySpans = safeSpans,
        canUndoText = textHistoryIndex > 0,
        canRedoText = textHistoryIndex < textHistory.lastIndex,
      )
    }
    viewModelScope.launch { persistSimpleRichBody(next, safeSpans, align) }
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
    private val startInTextMode: Boolean = false,
    private val startInAudioSheet: Boolean = false,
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
        startInTextMode = startInTextMode,
        startInAudioSheet = startInAudioSheet,
      ) as T
    }
  }
}

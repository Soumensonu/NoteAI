package com.example.ui.richpage

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.NoteItem
import com.example.data.model.NoteType
import com.example.data.model.PaperTemplate
import com.example.data.model.RichBlock
import com.example.data.model.RichBlockType
import com.example.data.model.MindMapData
import com.example.data.model.MindMapEngine
import com.example.data.model.MindMapLayoutMode
import com.example.data.model.RichCardGridData
import com.example.data.model.RichLinkHelper
import com.example.data.model.RichMatrixData
import com.example.data.model.RichMcqData
import com.example.data.model.RichPageDocument
import com.example.data.model.RichPageFontStyle
import com.example.data.model.RichPageJsonHelper
import com.example.data.model.RichPageTheme
import com.example.data.model.RichSpanEngine
import com.example.data.model.RichSpanStyle
import com.example.data.model.RichStepFlowData
import com.example.data.model.RichStyledBoxData
import com.example.data.model.RichTableData
import com.example.data.model.RichTextAlign
import com.example.data.remote.AiActionType
import com.example.data.remote.AiRequest
import com.example.data.remote.GeminiAiService
import com.example.data.repository.NoteRepository
import java.util.UUID
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RichPageBreadcrumb(
  val noteId: String,
  val title: String,
)

data class RichPageUiState(
  val isLoading: Boolean = true,
  val noteId: String = "",
  val title: String = "",
  val isLocked: Boolean = false,
  val isVaultProtected: Boolean = false,
  val tags: List<String> = emptyList(),
  val parentNoteId: String? = null,
  val categoryId: Long? = null,
  val coverColor: String = "#1D3557",
  val updatedAt: Long = System.currentTimeMillis(),
  val document: RichPageDocument = RichPageDocument(),
  val isEditing: Boolean = false,
  val focusedBlockId: String? = null,
  val activeSelectionStart: Int = 0,
  val activeSelectionEnd: Int = 0,
  val lastNonCollapsedBlockId: String? = null,
  val lastNonCollapsedStart: Int = 0,
  val lastNonCollapsedEnd: Int = 0,
  val pendingStyle: RichSpanStyle? = null,
  val pendingCursorJump: Pair<String, Int>? = null,
  val canUndo: Boolean = false,
  val canRedo: Boolean = false,
  val breadcrumbs: List<RichPageBreadcrumb> = emptyList(),
  val childPages: List<NoteItem> = emptyList(),
  val linkableNotes: List<NoteItem> = emptyList(),
  val allNotesById: Map<String, NoteItem> = emptyMap(),
  val isSaving: Boolean = false,
  val isAiLoading: Boolean = false,
  val aiTitle: String = "",
  val aiResponse: String? = null,
  val aiError: Boolean = false,
  val aiContextBlockId: String? = null,
  val previewMindMapData: MindMapData? = null,
  val isGeneratingMindMap: Boolean = false,
  val mindMapAiError: String? = null,
  val pendingVaultMindMapLayout: MindMapLayoutMode? = null,
) {
  val wordCount: Int get() = RichPageJsonHelper.wordCount(document)
  val charCount: Int get() = RichPageJsonHelper.charCount(document)
  val focusedBlock: RichBlock? get() = document.blocks.firstOrNull { it.id == focusedBlockId }

  val hasSelectedText: Boolean
    get() {
      val block = focusedBlock ?: return false
      val (s, e) = effectiveSelectionRange(block) ?: return false
      return e > s
    }

  fun effectiveSelectionRange(block: RichBlock): Pair<Int, Int>? {
    if (block.text.isEmpty()) return null
    val (cs, ce) = RichSpanEngine.safeRange(activeSelectionStart, activeSelectionEnd, block.text.length)
    if (focusedBlockId == block.id && ce > cs) return cs to ce
    if (lastNonCollapsedBlockId == block.id) {
      val (ls, le) = RichSpanEngine.safeRange(lastNonCollapsedStart, lastNonCollapsedEnd, block.text.length)
      if (le > ls) return ls to le
    }
    return null
  }

  val activeStyle: RichSpanStyle
    get() {
      val block = focusedBlock ?: return pendingStyle ?: RichSpanStyle(0, 0)
      val nonCollapsed = effectiveSelectionRange(block)
      return if (nonCollapsed != null) {
        RichSpanEngine.resolveActiveStyle(block.spans, block.text.length, nonCollapsed.first, nonCollapsed.second)
      } else {
        RichSpanEngine.resolveActiveStyle(
          block.spans,
          block.text.length,
          activeSelectionStart,
          activeSelectionEnd,
          pendingStyle = pendingStyle,
        )
      }
    }
}

class RichPageViewModel(
  private val noteId: String,
  private val noteRepository: NoteRepository,
  private val geminiAiService: GeminiAiService,
  startInEditMode: Boolean,
  private val preferredLanguageName: String = "English",
) : ViewModel() {

  private val _uiState = MutableStateFlow(RichPageUiState(noteId = noteId, isEditing = startInEditMode))
  val uiState: StateFlow<RichPageUiState> = _uiState.asStateFlow()

  val isAiConfigured: Boolean get() = geminiAiService.isConnected
  val aiService: GeminiAiService get() = geminiAiService
  val repository: NoteRepository get() = noteRepository
  val languageName: String get() = preferredLanguageName

  private val undoStack = ArrayDeque<RichPageDocument>()
  private val redoStack = ArrayDeque<RichPageDocument>()
  private var saveJob: Job? = null
  private var titleSaveJob: Job? = null
  private var loadedOnce = false

  init {
    viewModelScope.launch {
      combine(
        noteRepository.observeNoteById(noteId),
        noteRepository.observeNotes(),
        noteRepository.observeCategories(),
      ) { note, allNotes, allCategories ->
        Triple(note, allNotes, allCategories)
      }.collect { (note, allNotes, allCategories) ->
        if (note == null) return@collect
        val notesById = allNotes.associateBy { it.id }
        val lockedCatIds = allCategories.filter { it.isLocked }.map { it.id }.toSet()

        // Privacy rule: never expose hidden/locked Vault notes in Hyperlink picker
        // unless the current Rich Page itself lives inside the unlocked Vault.
        val insideLockedCategory = note.categoryId?.let { catId ->
          com.example.data.model.CategoryHierarchyHelper
            .breadcrumbPath(catId, allCategories)
            .any { it.isLocked }
        } == true
        val sourceInsideVault = note.isLocked || insideLockedCategory
        val linkable = allNotes.filter { candidate ->
          if (candidate.id == note.id || candidate.isTrashed) return@filter false
          if (sourceInsideVault) true
          else {
            val candLockedCat = candidate.categoryId?.let { cid ->
              cid in lockedCatIds ||
                com.example.data.model.CategoryHierarchyHelper
                  .breadcrumbPath(cid, allCategories)
                  .any { it.isLocked }
            } == true
            !candidate.isLocked && !candLockedCat
          }
        }.sortedByDescending { it.updatedAt }

        val crumbs = buildBreadcrumbs(note, notesById)
        val children = allNotes
          .filter { !it.isTrashed && it.parentNoteId == note.id }
          .sortedBy { it.createdAt }

        if (!loadedOnce) {
          loadedOnce = true
          val parsed = RichPageJsonHelper.parse(note.richPageJson)
          _uiState.update {
            it.copy(
              isLoading = false,
              noteId = note.id,
              title = note.title,
              isLocked = note.isLocked,
              isVaultProtected = sourceInsideVault,
              tags = note.tags.map { tag -> tag.name },
              parentNoteId = note.parentNoteId,
              categoryId = note.categoryId,
              coverColor = note.coverColor,
              updatedAt = note.updatedAt,
              document = parsed,
              focusedBlockId = parsed.blocks.firstOrNull()?.id,
              breadcrumbs = crumbs,
              childPages = children,
              linkableNotes = linkable,
              allNotesById = notesById,
            )
          }
        } else {
          _uiState.update {
            it.copy(
              isLocked = note.isLocked,
              isVaultProtected = sourceInsideVault,
              tags = note.tags.map { tag -> tag.name },
              parentNoteId = note.parentNoteId,
              categoryId = note.categoryId,
              coverColor = note.coverColor,
              updatedAt = maxOf(it.updatedAt, note.updatedAt),
              breadcrumbs = crumbs,
              childPages = children,
              linkableNotes = linkable,
              allNotesById = notesById,
            )
          }
        }
      }
    }
  }

  private fun buildBreadcrumbs(current: NoteItem, notesById: Map<String, NoteItem>): List<RichPageBreadcrumb> {
    val chain = mutableListOf<RichPageBreadcrumb>()
    val visited = mutableSetOf<String>()
    var parentId = current.parentNoteId
    while (!parentId.isNullOrBlank() && parentId !in visited && chain.size < 6) {
      visited.add(parentId)
      val parent = notesById[parentId] ?: break
      chain.add(RichPageBreadcrumb(parent.id, parent.title.ifBlank { "Untitled" }))
      parentId = parent.parentNoteId
    }
    return chain.reversed()
  }

  fun setEditing(editing: Boolean) {
    _uiState.update { it.copy(isEditing = editing) }
    if (!editing) flushSaveImmediately()
  }

  fun updateTitle(newTitle: String) {
    _uiState.update { it.copy(title = newTitle, updatedAt = System.currentTimeMillis()) }
    titleSaveJob?.cancel()
    titleSaveJob = viewModelScope.launch {
      delay(350L)
      noteRepository.renameNote(noteId, newTitle.trim().ifBlank { "Untitled Page" })
    }
  }

  fun focusBlock(blockId: String) {
    _uiState.update { state ->
      if (state.focusedBlockId == blockId) {
        // Preserve existing selection when toolbar or focus briefly flickers on the same block
        state
      } else {
        state.copy(
          focusedBlockId = blockId,
          activeSelectionStart = 0,
          activeSelectionEnd = 0,
          pendingStyle = null,
        )
      }
    }
  }

  fun updateSelection(blockId: String, start: Int, end: Int) {
    _uiState.update { state ->
      val blockLen = state.document.blocks.firstOrNull { it.id == blockId }?.text?.length ?: maxOf(start, end, 0)
      val (s, e) = RichSpanEngine.safeRange(start, end, blockLen)
      if (e > s) {
        state.copy(
          focusedBlockId = blockId,
          activeSelectionStart = s,
          activeSelectionEnd = e,
          lastNonCollapsedBlockId = blockId,
          lastNonCollapsedStart = s,
          lastNonCollapsedEnd = e,
          pendingStyle = null,
        )
      } else {
        val movedCursor = state.focusedBlockId != blockId || state.activeSelectionStart != s || state.activeSelectionEnd != e
        state.copy(
          focusedBlockId = blockId,
          activeSelectionStart = s,
          activeSelectionEnd = e,
          // Keep lastNonCollapsed only when focus momentarily collapses without moving text? Clear on deliberate tap.
          lastNonCollapsedBlockId = if (movedCursor && state.activeSelectionEnd > state.activeSelectionStart) null else state.lastNonCollapsedBlockId,
          lastNonCollapsedStart = if (movedCursor && state.activeSelectionEnd > state.activeSelectionStart) 0 else state.lastNonCollapsedStart,
          lastNonCollapsedEnd = if (movedCursor && state.activeSelectionEnd > state.activeSelectionStart) 0 else state.lastNonCollapsedEnd,
        )
      }
    }
  }

  private fun pushUndo(snapshot: RichPageDocument) {
    if (undoStack.lastOrNull() == snapshot) return
    undoStack.addLast(snapshot)
    if (undoStack.size > 40) undoStack.removeFirst()
    redoStack.clear()
  }

  private fun applyDocumentMutation(
    newDoc: RichPageDocument,
    recordUndo: Boolean = true,
    newFocusBlockId: String? = _uiState.value.focusedBlockId,
  ) {
    val current = _uiState.value.document
    if (recordUndo) pushUndo(current)
    _uiState.update {
      it.copy(
        document = newDoc,
        focusedBlockId = newFocusBlockId,
        updatedAt = System.currentTimeMillis(),
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
      )
    }
    scheduleSave(newDoc)
  }

  fun undo() {
    if (undoStack.isEmpty()) return
    val prev = undoStack.removeLast()
    redoStack.addLast(_uiState.value.document)
    _uiState.update {
      it.copy(
        document = prev,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
        updatedAt = System.currentTimeMillis(),
      )
    }
    scheduleSave(prev)
  }

  fun redo() {
    if (redoStack.isEmpty()) return
    val next = redoStack.removeLast()
    undoStack.addLast(_uiState.value.document)
    _uiState.update {
      it.copy(
        document = next,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
        updatedAt = System.currentTimeMillis(),
      )
    }
    scheduleSave(next)
  }

  private fun scheduleSave(doc: RichPageDocument) {
    saveJob?.cancel()
    saveJob = viewModelScope.launch {
      delay(300L)
      persistDocument(doc)
    }
  }

  fun flushSaveImmediately() {
    saveJob?.cancel()
    titleSaveJob?.cancel()
    val state = _uiState.value
    viewModelScope.launch {
      val cleanTitle = state.title.trim().ifBlank { "Untitled Page" }
      noteRepository.renameNote(noteId, cleanTitle)
      persistDocument(state.document)
    }
  }

  private suspend fun persistDocument(doc: RichPageDocument) {
    _uiState.update { it.copy(isSaving = true) }
    try {
      val encoded = RichPageJsonHelper.encode(doc)
      if (encoded.isNotBlank()) {
        val plain = RichPageJsonHelper.buildPlainText(doc)
        noteRepository.updateRichPageJson(noteId, encoded, plain)
      }
    } catch (ex: Exception) {
      Log.e("RichPageViewModel", "Failed to persist RichPageDocument for note=$noteId", ex)
    } finally {
      _uiState.update { it.copy(isSaving = false) }
    }
  }

  // ---- Header & Theme ----
  fun setIconEmoji(emoji: String) {
    applyDocumentMutation(_uiState.value.document.copy(iconEmoji = emoji))
  }

  fun setCoverGradient(presetKey: String) {
    applyDocumentMutation(_uiState.value.document.copy(coverType = "GRADIENT", coverValue = presetKey))
  }

  fun setCoverImage(path: String) {
    applyDocumentMutation(_uiState.value.document.copy(coverType = "IMAGE", coverValue = path))
  }

  fun removeCover() {
    applyDocumentMutation(_uiState.value.document.copy(coverType = "NONE", coverValue = ""))
  }

  fun setTheme(theme: RichPageTheme) {
    applyDocumentMutation(_uiState.value.document.copy(theme = theme))
  }

  fun setCustomBackgroundImage(path: String?) {
    val doc = _uiState.value.document
    if (path.isNullOrBlank()) {
      applyDocumentMutation(doc.copy(customBgImagePath = null, theme = RichPageTheme.DARK_GLASS))
    } else {
      applyDocumentMutation(doc.copy(customBgImagePath = path, theme = RichPageTheme.CUSTOM_IMAGE))
    }
  }

  fun setDefaultFontStyle(style: RichPageFontStyle) {
    applyDocumentMutation(_uiState.value.document.copy(defaultFontStyle = style))
  }

  // ---- Block CRUD ----
  fun addBlock(
    type: RichBlockType,
    afterBlockId: String? = _uiState.value.focusedBlockId,
    initialText: String = "",
    mediaPath: String? = null,
    isContentUri: Boolean = false,
    mediaTitle: String = "",
    mediaDurationMs: Long = 0L,
  ): String {
    val newBlock = RichBlock(
      id = UUID.randomUUID().toString(),
      type = type,
      text = initialText,
      isExpanded = true,
      table = if (type == RichBlockType.TABLE) RichTableData(rows = 3, cols = 3) else null,
      mcq = if (type == RichBlockType.MCQ) RichMcqData() else null,
      cardGrid = if (type == RichBlockType.CARD_GRID) RichCardGridData() else null,
      styledBox = if (type == RichBlockType.STYLED_BOX) RichStyledBoxData() else null,
      matrix = if (type == RichBlockType.MATRIX_2X2) RichMatrixData() else null,
      stepFlow = if (type == RichBlockType.STEP_FLOW) RichStepFlowData() else null,
      mindMap = if (type == RichBlockType.MIND_MAP) MindMapEngine.defaultMindMap(_uiState.value.title.ifBlank { "Central Topic" }) else null,
      mediaPath = mediaPath,
      isContentUri = isContentUri,
      mediaTitle = mediaTitle,
      mediaDurationMs = mediaDurationMs,
    )
    val blocks = _uiState.value.document.blocks.toMutableList()
    val idx = afterBlockId?.let { id -> blocks.indexOfFirst { it.id == id } } ?: -1
    if (idx >= 0) blocks.add(idx + 1, newBlock) else blocks.add(newBlock)
    applyDocumentMutation(_uiState.value.document.copy(blocks = blocks), newFocusBlockId = newBlock.id)
    return newBlock.id
  }

  fun updateBlockText(blockId: String, newText: String, newSelectionStart: Int? = null, newSelectionEnd: Int? = null) {
    val state = _uiState.value
    val doc = state.document
    val pending = if (state.focusedBlockId == blockId) state.pendingStyle else null
    val blocks = doc.blocks.map { block ->
      if (block.id != blockId) return@map block
      val adjustedSpans = RichSpanEngine.adjustSpansForTextChange(block.text, newText, block.spans, pendingStyle = pending)
      block.copy(text = newText, spans = adjustedSpans)
    }
    applyDocumentMutation(doc.copy(blocks = blocks), recordUndo = false, newFocusBlockId = blockId)
    if (newSelectionStart != null && newSelectionEnd != null) {
      val (s, e) = RichSpanEngine.safeRange(newSelectionStart, newSelectionEnd, newText.length)
      _uiState.update {
        it.copy(
          activeSelectionStart = s,
          activeSelectionEnd = e,
          lastNonCollapsedBlockId = if (e > s) blockId else null,
          lastNonCollapsedStart = if (e > s) s else 0,
          lastNonCollapsedEnd = if (e > s) e else 0,
        )
      }
    }
  }

  fun commitBlockUndoCheckpoint() {
    pushUndo(_uiState.value.document)
    _uiState.update { it.copy(canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty()) }
  }

  fun toggleBlockExpanded(blockId: String) {
    mutateBlock(blockId) { it.copy(isExpanded = !it.isExpanded) }
  }

  fun toggleTodoChecked(blockId: String) {
    mutateBlock(blockId) { it.copy(isChecked = !it.isChecked) }
  }

  fun updateTableData(blockId: String, table: RichTableData) {
    mutateBlock(blockId) { it.copy(table = table) }
  }

  fun updateMcqData(blockId: String, mcq: RichMcqData, recordUndo: Boolean = true) {
    mutateBlock(blockId, recordUndo = recordUndo) { it.copy(mcq = mcq) }
  }

  fun updateCardGridData(blockId: String, data: RichCardGridData) {
    mutateBlock(blockId, recordUndo = false) { it.copy(cardGrid = data) }
  }

  fun updateStyledBoxData(blockId: String, data: RichStyledBoxData) {
    mutateBlock(blockId, recordUndo = false) { it.copy(styledBox = data) }
  }

  fun updateMatrixData(blockId: String, data: RichMatrixData) {
    mutateBlock(blockId, recordUndo = false) { it.copy(matrix = data) }
  }

  fun updateStepFlowData(blockId: String, data: RichStepFlowData) {
    mutateBlock(blockId, recordUndo = false) { it.copy(stepFlow = data) }
  }

  fun updateMindMapData(blockId: String, data: MindMapData) {
    mutateBlock(blockId, recordUndo = false) { it.copy(mindMap = data) }
  }

  fun addMindMapBlock(layoutMode: MindMapLayoutMode, initialData: MindMapData? = null): String {
    val pageTitle = _uiState.value.title.ifBlank {
      if (layoutMode == MindMapLayoutMode.FLOWCHART_TB) "Flowchart" else "Mind Map"
    }
    val data = initialData ?: MindMapEngine.defaultMindMap(pageTitle, layoutMode)
    val newBlock = RichBlock(
      id = UUID.randomUUID().toString(),
      type = RichBlockType.MIND_MAP,
      isExpanded = true,
      mindMap = data,
    )
    val blocks = _uiState.value.document.blocks.toMutableList()
    val idx = _uiState.value.focusedBlockId?.let { id -> blocks.indexOfFirst { it.id == id } } ?: -1
    if (idx >= 0) blocks.add(idx + 1, newBlock) else blocks.add(newBlock)
    applyDocumentMutation(_uiState.value.document.copy(blocks = blocks), newFocusBlockId = newBlock.id)
    return newBlock.id
  }

  fun viewPageAsMindMap() {
    val state = _uiState.value
    val generated = MindMapEngine.fromRichPageHeadingsAndBullets(state.title, state.document)
    _uiState.update { it.copy(previewMindMapData = generated, mindMapAiError = null, isGeneratingMindMap = false) }
  }

  fun updatePreviewMindMap(data: MindMapData) {
    _uiState.update { it.copy(previewMindMapData = data) }
  }

  fun dismissMindMapPreview() {
    _uiState.update { it.copy(previewMindMapData = null, isGeneratingMindMap = false, mindMapAiError = null) }
  }

  fun insertPreviewMindMapAsBlock() {
    val data = _uiState.value.previewMindMapData ?: return
    addMindMapBlock(data.layoutMode, initialData = data)
    dismissMindMapPreview()
  }

  fun aiGenerateMindMap(
    layoutMode: MindMapLayoutMode = MindMapLayoutMode.MIND_MAP_RADIAL,
    vaultConsentGranted: Boolean = false,
  ) {
    val state = _uiState.value
    if ((state.isLocked || state.isVaultProtected) && !vaultConsentGranted) {
      _uiState.update { it.copy(pendingVaultMindMapLayout = layoutMode) }
      return
    }
    if (!geminiAiService.isConnected) {
      _uiState.update {
        it.copy(
          previewMindMapData = MindMapEngine.fromRichPageHeadingsAndBullets(state.title, state.document),
          isGeneratingMindMap = false,
          mindMapAiError = "Add your Gemini API key in Settings → Gemini AI for AI generation. Showing auto-outline preview instead.",
        )
      }
      return
    }
    val pageText = RichPageJsonHelper.buildPlainText(state.document).take(5500)
    val prompt = if (layoutMode == MindMapLayoutMode.FLOWCHART_TB) {
      """
      Create a concise Flowchart from the note below in $preferredLanguageName.
      Return ONLY JSON (no markdown commentary) with schema:
      {"title":"...","nodes":[{"id":"n1","parentId":null,"label":"Start","nodeType":"TERMINAL"},{"id":"n2","parentId":"n1","label":"Step","nodeType":"PROCESS"}],"edges":[{"fromId":"n1","toId":"n2","label":""}]}
      Use 6 to 12 short nodes. Valid nodeType values: TERMINAL, PROCESS, DECISION.
      Note Title: ${state.title}
      Note Content:
      $pageText
      """.trimIndent()
    } else {
      """
      Create a concise Mind Map from the note below in $preferredLanguageName.
      Return ONLY JSON (no markdown commentary) with schema:
      {"title":"...","nodes":[{"id":"n1","parentId":null,"label":"Central Topic","nodeType":"CENTRAL"},{"id":"n2","parentId":"n1","label":"Branch","nodeType":"BRANCH"}],"edges":[{"fromId":"n1","toId":"n2","label":""}]}
      Use 7 to 14 crisp short labels (max 5 words per node).
      Note Title: ${state.title}
      Note Content:
      $pageText
      """.trimIndent()
    }
    _uiState.update {
      it.copy(
        previewMindMapData = MindMapEngine.fromRichPageHeadingsAndBullets(state.title, state.document),
        isGeneratingMindMap = true,
        mindMapAiError = null,
      )
    }
    viewModelScope.launch {
      val res = geminiAiService.runAction(
        AiRequest(
          noteId = state.noteId,
          noteTitle = state.title,
          action = AiActionType.ASK_AI,
          prompt = prompt,
          strokeCount = 0,
          templateName = "Rich Page",
          existingOcrText = pageText,
          preferredLanguageName = preferredLanguageName,
        )
      )
      if (res.isError) {
        _uiState.update { it.copy(isGeneratingMindMap = false, mindMapAiError = res.body) }
      } else {
        val parsed = MindMapEngine.parseAiOutput(
          fallbackTitle = state.title.ifBlank { "AI Mind Map" },
          raw = res.body,
          preferredMode = layoutMode,
        )
        _uiState.update { it.copy(previewMindMapData = parsed, isGeneratingMindMap = false, mindMapAiError = null) }
      }
    }
  }

  fun confirmVaultMindMapAi() {
    val mode = _uiState.value.pendingVaultMindMapLayout ?: return
    _uiState.update { it.copy(pendingVaultMindMapLayout = null) }
    aiGenerateMindMap(layoutMode = mode, vaultConsentGranted = true)
  }

  fun dismissVaultMindMapAi() {
    _uiState.update { it.copy(pendingVaultMindMapLayout = null) }
  }

  fun turnBlockInto(blockId: String, newType: RichBlockType) {
    mutateBlock(blockId) { block ->
      block.copy(
        type = newType,
        table = if (newType == RichBlockType.TABLE) block.table ?: RichTableData() else block.table,
        mcq = if (newType == RichBlockType.MCQ) block.mcq ?: RichMcqData() else block.mcq,
        cardGrid = if (newType == RichBlockType.CARD_GRID) block.cardGrid ?: RichCardGridData() else block.cardGrid,
        styledBox = if (newType == RichBlockType.STYLED_BOX) block.styledBox ?: RichStyledBoxData() else block.styledBox,
        matrix = if (newType == RichBlockType.MATRIX_2X2) block.matrix ?: RichMatrixData() else block.matrix,
        stepFlow = if (newType == RichBlockType.STEP_FLOW) block.stepFlow ?: RichStepFlowData() else block.stepFlow,
        mindMap = if (newType == RichBlockType.MIND_MAP) block.mindMap ?: MindMapEngine.defaultMindMap(_uiState.value.title.ifBlank { "Mind Map" }) else block.mindMap,
      )
    }
  }

  fun setBlockAccentColor(blockId: String, accentHex: String?, bgHex: String? = null) {
    mutateBlock(blockId) { it.copy(accentColorHex = accentHex, blockBgHex = bgHex) }
  }

  fun duplicateBlock(blockId: String) {
    val doc = _uiState.value.document
    val idx = doc.blocks.indexOfFirst { it.id == blockId }
    if (idx < 0) return
    val clone = doc.blocks[idx].copy(id = UUID.randomUUID().toString())
    val blocks = doc.blocks.toMutableList().apply { add(idx + 1, clone) }
    applyDocumentMutation(doc.copy(blocks = blocks), newFocusBlockId = clone.id)
  }

  fun moveBlockUp(blockId: String) {
    val doc = _uiState.value.document
    val idx = doc.blocks.indexOfFirst { it.id == blockId }
    if (idx <= 0) return
    val blocks = doc.blocks.toMutableList()
    val item = blocks.removeAt(idx)
    blocks.add(idx - 1, item)
    applyDocumentMutation(doc.copy(blocks = blocks), newFocusBlockId = blockId)
  }

  fun moveBlockDown(blockId: String) {
    val doc = _uiState.value.document
    val idx = doc.blocks.indexOfFirst { it.id == blockId }
    if (idx < 0 || idx >= doc.blocks.lastIndex) return
    val blocks = doc.blocks.toMutableList()
    val item = blocks.removeAt(idx)
    blocks.add(idx + 1, item)
    applyDocumentMutation(doc.copy(blocks = blocks), newFocusBlockId = blockId)
  }

  fun deleteBlock(blockId: String) {
    val doc = _uiState.value.document
    val blocks = doc.blocks.filterNot { it.id == blockId }
      .ifEmpty { listOf(RichBlock(type = RichBlockType.TEXT, text = "")) }
    applyDocumentMutation(doc.copy(blocks = blocks), newFocusBlockId = blocks.firstOrNull()?.id)
  }

  // ---- Rich Text Formatting & Alignment ----
  fun setBlockTextAlign(align: RichTextAlign) {
    val blockId = _uiState.value.focusedBlockId ?: _uiState.value.document.blocks.firstOrNull()?.id ?: return
    mutateBlock(blockId) { it.copy(textAlign = align) }
  }

  /**
   * Returns true if applied to a selected range, or false if toggled as a pending typing style.
   */
  fun toggleSpanFlag(flag: String): Boolean {
    val state = _uiState.value
    val block = state.focusedBlock ?: return false
    val range = state.effectiveSelectionRange(block)
    if (range != null) {
      val updated = RichSpanEngine.toggleFlag(block.spans, block.text.length, range.first, range.second, flag)
      mutateBlock(block.id) { it.copy(spans = updated) }
      return true
    }
    val cur = state.pendingStyle ?: RichSpanStyle(0, 0)
    val next = when (flag) {
      "bold" -> cur.copy(bold = !cur.bold)
      "italic" -> cur.copy(italic = !cur.italic)
      "underline" -> cur.copy(underline = !cur.underline)
      "strike" -> cur.copy(strikethrough = !cur.strikethrough)
      else -> return false
    }
    _uiState.update { it.copy(pendingStyle = if (next.isEmpty) null else next) }
    return false
  }

  fun applyFontSize(sizeSp: Float?): Boolean {
    val state = _uiState.value
    val block = state.focusedBlock ?: return false
    val range = state.effectiveSelectionRange(block)
    if (range != null) {
      val updated = RichSpanEngine.applyToRange(block.spans, block.text.length, range.first, range.second) {
        it.copy(fontSizeSp = sizeSp)
      }
      mutateBlock(block.id) { it.copy(spans = updated) }
      return true
    }
    val next = (state.pendingStyle ?: RichSpanStyle(0, 0)).copy(fontSizeSp = sizeSp)
    _uiState.update { it.copy(pendingStyle = if (next.isEmpty) null else next) }
    return false
  }

  fun applySpanFontStyle(style: RichPageFontStyle?): Boolean {
    val state = _uiState.value
    val block = state.focusedBlock ?: return false
    val range = state.effectiveSelectionRange(block)
    if (range != null) {
      val updated = RichSpanEngine.applyToRange(block.spans, block.text.length, range.first, range.second) {
        it.copy(fontStyle = style)
      }
      mutateBlock(block.id) { it.copy(spans = updated) }
      return true
    }
    val next = (state.pendingStyle ?: RichSpanStyle(0, 0)).copy(fontStyle = style)
    _uiState.update { it.copy(pendingStyle = if (next.isEmpty) null else next) }
    return false
  }

  fun applyTextColor(colorHex: String?): Boolean {
    val state = _uiState.value
    val block = state.focusedBlock ?: return false
    val range = state.effectiveSelectionRange(block)
    if (range != null) {
      val updated = RichSpanEngine.applyToRange(block.spans, block.text.length, range.first, range.second) {
        it.copy(textColorHex = colorHex)
      }
      mutateBlock(block.id) { it.copy(spans = updated) }
      return true
    }
    val next = (state.pendingStyle ?: RichSpanStyle(0, 0)).copy(textColorHex = colorHex)
    _uiState.update { it.copy(pendingStyle = if (next.isEmpty) null else next) }
    return false
  }

  fun applyHighlightColor(colorHex: String?): Boolean {
    val state = _uiState.value
    val block = state.focusedBlock ?: return false
    val range = state.effectiveSelectionRange(block)
    if (range != null) {
      val updated = RichSpanEngine.applyToRange(block.spans, block.text.length, range.first, range.second) {
        it.copy(highlightColorHex = colorHex)
      }
      mutateBlock(block.id) { it.copy(spans = updated) }
      return true
    }
    val next = (state.pendingStyle ?: RichSpanStyle(0, 0)).copy(highlightColorHex = colorHex)
    _uiState.update { it.copy(pendingStyle = if (next.isEmpty) null else next) }
    return false
  }

  fun consumePendingCursorJump(blockId: String) {
    _uiState.update { state ->
      if (state.pendingCursorJump?.first == blockId) state.copy(pendingCursorJump = null) else state
    }
  }

  fun applyHyperlink(
    blockId: String,
    start: Int,
    end: Int,
    displayTextOverride: String? = null,
    linkNoteId: String? = null,
    linkUrl: String? = null,
  ): Boolean {
    return try {
      val safeUrl = if (!linkUrl.isNullOrBlank()) RichLinkHelper.normalizeUrl(linkUrl) ?: return false else null
      val doc = _uiState.value.document
      var applied = false
      var jumpCursor: Int? = null
      val blocks = doc.blocks.map { block ->
        if (block.id != blockId) return@map block
        var newText = block.text
        var adjustedSpans = block.spans
        val (rawS, rawE) = RichSpanEngine.safeRange(start, end, newText.length)
        val s: Int
        val e: Int
        if (rawS == rawE) {
          val fallbackLabel = displayTextOverride?.takeIf { it.isNotBlank() }
            ?: linkNoteId?.let { id -> _uiState.value.allNotesById[id]?.title?.takeIf { it.isNotBlank() } }
            ?: safeUrl
            ?: "Link"
          val insertAt = rawS.coerceIn(0, newText.length)
          val prefix = if (insertAt > 0 && !newText[insertAt - 1].isWhitespace()) " " else ""
          val insertion = "$prefix$fallbackLabel"
          val updatedText = newText.substring(0, insertAt) + insertion + newText.substring(insertAt)
          adjustedSpans = RichSpanEngine.adjustSpansForTextChange(newText, updatedText, adjustedSpans)
          newText = updatedText
          s = (insertAt + prefix.length).coerceIn(0, newText.length)
          e = (s + fallbackLabel.length).coerceIn(s, newText.length)
          jumpCursor = e
        } else {
          s = rawS
          e = rawE
          jumpCursor = e
        }
        if (e <= s) return@map block
        val nextSpans = RichSpanEngine.applyToRange(adjustedSpans, newText.length, s, e) { sp ->
          sp.copy(linkNoteId = linkNoteId, linkUrl = safeUrl)
        }
        applied = true
        block.copy(text = newText, spans = nextSpans)
      }
      if (applied) {
        applyDocumentMutation(doc.copy(blocks = blocks), newFocusBlockId = blockId)
        val cursor = jumpCursor
        if (cursor != null) {
          _uiState.update {
            it.copy(
              activeSelectionStart = cursor,
              activeSelectionEnd = cursor,
              lastNonCollapsedBlockId = null,
              lastNonCollapsedStart = 0,
              lastNonCollapsedEnd = 0,
              pendingCursorJump = blockId to cursor,
            )
          }
        }
      }
      applied
    } catch (ex: Exception) {
      Log.e("RichPageViewModel", "Failed to apply hyperlink on block=$blockId", ex)
      false
    }
  }

  fun removeHyperlink(blockId: String, spanToRemove: RichSpanStyle) {
    try {
      mutateBlock(blockId) { block ->
        block.copy(spans = RichSpanEngine.removeHyperlink(block.spans, spanToRemove, block.text.length))
      }
    } catch (ex: Exception) {
      Log.e("RichPageViewModel", "Failed to remove hyperlink on block=$blockId", ex)
    }
  }

  private fun mutateBlock(
    blockId: String,
    recordUndo: Boolean = true,
    transform: (RichBlock) -> RichBlock,
  ) {
    val doc = _uiState.value.document
    val blocks = doc.blocks.map { if (it.id == blockId) transform(it) else it }
    applyDocumentMutation(doc.copy(blocks = blocks), recordUndo = recordUndo, newFocusBlockId = blockId)
  }

  // ---- Sub-Pages ----
  fun createSubPage(title: String, onCreated: (String) -> Unit) {
    val state = _uiState.value
    val cleanTitle = title.trim().ifBlank { "Untitled Sub-page" }
    val starter = RichPageJsonHelper.encode(RichPageJsonHelper.starterDocument(cleanTitle))
    viewModelScope.launch {
      val created = noteRepository.createNote(
        title = cleanTitle,
        template = PaperTemplate.BLANK,
        categoryId = state.categoryId,
        coverColor = state.coverColor,
        noteType = NoteType.RICH_PAGE,
        parentNoteId = noteId,
        initialRichPageJson = starter,
      )
      if (state.isLocked) {
        noteRepository.updateNoteLocked(created.id, true)
      }
      onCreated(created.id)
    }
  }

  fun convertBlockToSubPage(
    blockId: String,
    onDone: (createdNoteId: String, title: String) -> Unit,
    onError: (String) -> Unit = {},
  ) {
    val state = _uiState.value
    val sourceBlock = state.document.blocks.firstOrNull { it.id == blockId } ?: return
    val cleanTitle = sourceBlock.text.trim().ifBlank { "Untitled Page" }
    val starter = RichPageJsonHelper.encode(RichPageJsonHelper.starterDocument(cleanTitle))
    viewModelScope.launch {
      try {
        val created = noteRepository.createNote(
          title = cleanTitle,
          template = PaperTemplate.BLANK,
          categoryId = state.categoryId,
          coverColor = state.coverColor,
          noteType = NoteType.RICH_PAGE,
          parentNoteId = noteId,
          initialRichPageJson = starter,
        )
        if (state.isLocked) {
          noteRepository.updateNoteLocked(created.id, true)
        }
        val linkLabel = "📄 $cleanTitle"
        val linkSpan = RichSpanStyle(
          start = 0,
          end = linkLabel.length,
          bold = true,
          linkNoteId = created.id,
        )
        mutateBlock(blockId, recordUndo = true) { current ->
          current.copy(
            type = RichBlockType.TEXT,
            text = linkLabel,
            spans = listOf(linkSpan),
          )
        }
        _uiState.update {
          it.copy(
            activeSelectionStart = linkLabel.length,
            activeSelectionEnd = linkLabel.length,
            lastNonCollapsedBlockId = null,
            lastNonCollapsedStart = 0,
            lastNonCollapsedEnd = 0,
            pendingCursorJump = blockId to linkLabel.length,
          )
        }
        flushSaveImmediately()
        onDone(created.id, cleanTitle)
      } catch (ex: Exception) {
        Log.e("RichPageViewModel", "Failed to convert block=$blockId to sub-page", ex)
        onError("Could not create sub-page. Please try again.")
      }
    }
  }

  // ---- Ask AI ----
  fun askAi(prompt: String, block: RichBlock? = null) {
    val state = _uiState.value
    val contextText =
      if (block != null) {
        when (block.type) {
          RichBlockType.TABLE -> block.table?.normalizedCells()?.joinToString("\n") { it.joinToString(" | ") }.orEmpty()
          RichBlockType.MCQ -> block.mcq?.let { "Q: ${it.question}\nOptions: ${it.options.joinToString(", ")}\nExplanation: ${it.explanation}" }.orEmpty()
          RichBlockType.CARD_GRID -> block.cardGrid?.cards?.joinToString("\n") { "[${it.badge}] ${it.title}: ${it.body}" }.orEmpty()
          RichBlockType.STYLED_BOX -> block.styledBox?.let { "${it.title}\n${it.body}" }.orEmpty()
          RichBlockType.MATRIX_2X2 -> block.matrix?.let { "${it.title}\n" + it.normalizedQuadrants().joinToString("\n") { q -> "${q.label}: ${q.body}" } }.orEmpty()
          RichBlockType.STEP_FLOW -> block.stepFlow?.let { "${it.title}\n" + it.steps.joinToString("\n") { s -> "${s.label}. ${s.title}: ${s.body}" } }.orEmpty()
          RichBlockType.MIND_MAP -> block.mindMap?.let { MindMapEngine.toPlainText(it) }.orEmpty()
          else -> block.text
        }
      } else {
        RichPageJsonHelper.buildPlainText(state.document)
      }

    _uiState.update {
      it.copy(
        isAiLoading = true,
        aiTitle = if (block != null) "NoteAI Assistant • ${block.type.label}" else "NoteAI Assistant",
        aiResponse = null,
        aiError = false,
        aiContextBlockId = block?.id,
      )
    }
    viewModelScope.launch {
      val res = geminiAiService.runAction(
        AiRequest(
          noteId = state.noteId,
          noteTitle = state.title,
          action = AiActionType.ASK_AI,
          prompt = prompt,
          strokeCount = 0,
          templateName = "Rich Page",
          existingOcrText = contextText.take(6000),
        )
      )
      _uiState.update {
        it.copy(
          isAiLoading = false,
          aiTitle = res.title,
          aiResponse = res.body,
          aiError = res.isError,
        )
      }
    }
  }

  fun dismissAiSheet() {
    _uiState.update { it.copy(aiResponse = null, isAiLoading = false, aiError = false, aiContextBlockId = null) }
  }

  fun insertAiResponseAsBlock() {
    val response = _uiState.value.aiResponse?.takeIf { it.isNotBlank() } ?: return
    addBlock(
      type = RichBlockType.CALLOUT,
      afterBlockId = _uiState.value.aiContextBlockId ?: _uiState.value.focusedBlockId,
      initialText = response.trim(),
    )
    dismissAiSheet()
  }

  fun deleteCurrentPage(onDeleted: () -> Unit) {
    viewModelScope.launch {
      noteRepository.moveNoteToTrash(noteId)
      onDeleted()
    }
  }

  class Factory(
    private val noteId: String,
    private val noteRepository: NoteRepository,
    private val geminiAiService: GeminiAiService,
    private val startInEditMode: Boolean,
    private val preferredLanguageName: String = "English",
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return RichPageViewModel(
        noteId = noteId,
        noteRepository = noteRepository,
        geminiAiService = geminiAiService,
        startInEditMode = startInEditMode,
        preferredLanguageName = preferredLanguageName,
      ) as T
    }
  }
}

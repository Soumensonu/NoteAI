package com.example.ui.richpage

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.NoteItem
import com.example.data.model.NoteType
import com.example.data.model.PaperTemplate
import com.example.data.model.RichBlock
import com.example.data.model.RichBlockType
import com.example.data.model.RichMcqData
import com.example.data.model.RichPageDocument
import com.example.data.model.RichPageFontStyle
import com.example.data.model.RichPageJsonHelper
import com.example.data.model.RichPageTheme
import com.example.data.model.RichSpanStyle
import com.example.data.model.RichTableData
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
  val parentNoteId: String? = null,
  val categoryId: Long? = null,
  val coverColor: String = "#1D3557",
  val updatedAt: Long = System.currentTimeMillis(),
  val document: RichPageDocument = RichPageDocument(),
  val isEditing: Boolean = false,
  val focusedBlockId: String? = null,
  val activeSelectionStart: Int = 0,
  val activeSelectionEnd: Int = 0,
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
) {
  val wordCount: Int get() = RichPageJsonHelper.wordCount(document)
  val charCount: Int get() = RichPageJsonHelper.charCount(document)
  val focusedBlock: RichBlock? get() = document.blocks.firstOrNull { it.id == focusedBlockId }
}

class RichPageViewModel(
  private val noteId: String,
  private val noteRepository: NoteRepository,
  private val geminiAiService: GeminiAiService,
  startInEditMode: Boolean,
) : ViewModel() {

  private val _uiState = MutableStateFlow(RichPageUiState(noteId = noteId, isEditing = startInEditMode))
  val uiState: StateFlow<RichPageUiState> = _uiState.asStateFlow()

  val isAiConfigured: Boolean get() = geminiAiService.isConnected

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
        val sourceInsideVault = note.isLocked || (note.categoryId != null && note.categoryId in lockedCatIds)
        val linkable = allNotes.filter { candidate ->
          if (candidate.id == note.id || candidate.isTrashed) return@filter false
          if (sourceInsideVault) true
          else !candidate.isLocked && (candidate.categoryId == null || candidate.categoryId !in lockedCatIds)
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

  fun focusBlock(blockId: String, selectionStart: Int = 0, selectionEnd: Int = 0) {
    _uiState.update {
      it.copy(
        focusedBlockId = blockId,
        activeSelectionStart = selectionStart,
        activeSelectionEnd = selectionEnd,
      )
    }
  }

  fun updateSelection(blockId: String, start: Int, end: Int) {
    _uiState.update {
      it.copy(
        focusedBlockId = blockId,
        activeSelectionStart = minOf(start, end),
        activeSelectionEnd = maxOf(start, end),
      )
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
    val encoded = RichPageJsonHelper.encode(doc)
    val plain = RichPageJsonHelper.buildPlainText(doc)
    noteRepository.updateRichPageJson(noteId, encoded, plain)
    _uiState.update { it.copy(isSaving = false) }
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

  fun updateBlockText(blockId: String, newText: String) {
    val doc = _uiState.value.document
    val blocks = doc.blocks.map { block ->
      if (block.id != blockId) return@map block
      val adjustedSpans = adjustSpansForTextChange(block.text, newText, block.spans)
      block.copy(text = newText, spans = adjustedSpans)
    }
    applyDocumentMutation(doc.copy(blocks = blocks), recordUndo = false, newFocusBlockId = blockId)
  }

  fun commitBlockUndoCheckpoint() {
    pushUndo(_uiState.value.document)
    _uiState.update { it.copy(canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty()) }
  }

  private fun adjustSpansForTextChange(
    oldText: String,
    newText: String,
    spans: List<RichSpanStyle>,
  ): List<RichSpanStyle> {
    if (spans.isEmpty() || oldText == newText) return spans
    val maxLen = newText.length
    if (maxLen == 0) return emptyList()
    val delta = newText.length - oldText.length
    var prefix = 0
    val minLen = minOf(oldText.length, newText.length)
    while (prefix < minLen && oldText[prefix] == newText[prefix]) prefix++
    return spans.mapNotNull { span ->
      val s = when {
        span.start >= prefix -> (span.start + delta).coerceIn(0, maxLen)
        else -> span.start.coerceIn(0, maxLen)
      }
      val e = when {
        span.end > prefix -> (span.end + delta).coerceIn(0, maxLen)
        else -> span.end.coerceIn(0, maxLen)
      }
      if (e <= s) null else span.copy(start = s, end = e)
    }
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

  fun turnBlockInto(blockId: String, newType: RichBlockType) {
    mutateBlock(blockId) { block ->
      block.copy(
        type = newType,
        table = if (newType == RichBlockType.TABLE) block.table ?: RichTableData() else block.table,
        mcq = if (newType == RichBlockType.MCQ) block.mcq ?: RichMcqData() else block.mcq,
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

  // ---- Rich Text Formatting ----
  private fun activeRangeFor(block: RichBlock): Pair<Int, Int>? {
    if (block.text.isEmpty()) return null
    val state = _uiState.value
    val s = state.activeSelectionStart.coerceIn(0, block.text.length)
    val e = state.activeSelectionEnd.coerceIn(0, block.text.length)
    return if (e > s) s to e else 0 to block.text.length
  }

  fun toggleSpanFlag(flag: String) {
    val block = _uiState.value.focusedBlock ?: return
    val (s, e) = activeRangeFor(block) ?: return
    val matching = block.spans.firstOrNull { it.start == s && it.end == e }
    val updatedSpan =
      when (flag) {
        "bold" -> (matching ?: RichSpanStyle(s, e)).let { it.copy(bold = !it.bold) }
        "italic" -> (matching ?: RichSpanStyle(s, e)).let { it.copy(italic = !it.italic) }
        "underline" -> (matching ?: RichSpanStyle(s, e)).let { it.copy(underline = !it.underline) }
        "strike" -> (matching ?: RichSpanStyle(s, e)).let { it.copy(strikethrough = !it.strikethrough) }
        else -> return
      }
    upsertSpan(block.id, updatedSpan)
  }

  fun applyFontSize(sizeSp: Float?) {
    val block = _uiState.value.focusedBlock ?: return
    val (s, e) = activeRangeFor(block) ?: return
    val matching = block.spans.firstOrNull { it.start == s && it.end == e } ?: RichSpanStyle(s, e)
    upsertSpan(block.id, matching.copy(fontSizeSp = sizeSp))
  }

  fun applySpanFontStyle(style: RichPageFontStyle?) {
    val block = _uiState.value.focusedBlock ?: return
    val (s, e) = activeRangeFor(block) ?: return
    val matching = block.spans.firstOrNull { it.start == s && it.end == e } ?: RichSpanStyle(s, e)
    upsertSpan(block.id, matching.copy(fontStyle = style))
  }

  fun applyTextColor(colorHex: String?) {
    val block = _uiState.value.focusedBlock ?: return
    val (s, e) = activeRangeFor(block) ?: return
    val matching = block.spans.firstOrNull { it.start == s && it.end == e } ?: RichSpanStyle(s, e)
    upsertSpan(block.id, matching.copy(textColorHex = colorHex))
  }

  fun applyHighlightColor(colorHex: String?) {
    val block = _uiState.value.focusedBlock ?: return
    val (s, e) = activeRangeFor(block) ?: return
    val matching = block.spans.firstOrNull { it.start == s && it.end == e } ?: RichSpanStyle(s, e)
    upsertSpan(block.id, matching.copy(highlightColorHex = colorHex))
  }

  fun applyHyperlink(
    blockId: String,
    start: Int,
    end: Int,
    displayTextOverride: String? = null,
    linkNoteId: String? = null,
    linkUrl: String? = null,
  ) {
    val doc = _uiState.value.document
    val blocks = doc.blocks.map { block ->
      if (block.id != blockId) return@map block
      var newText = block.text
      val s: Int
      val e: Int
      if (!displayTextOverride.isNullOrBlank() && start == end) {
        val insertAt = start.coerceIn(0, newText.length)
        val prefix = if (insertAt > 0 && !newText[insertAt - 1].isWhitespace()) " " else ""
        val insertion = "$prefix$displayTextOverride"
        newText = newText.substring(0, insertAt) + insertion + newText.substring(insertAt)
        s = insertAt + prefix.length
        e = s + displayTextOverride.length
      } else {
        s = minOf(start, end).coerceIn(0, newText.length)
        e = maxOf(start, end).coerceIn(0, newText.length)
      }
      if (e <= s) return@map block
      val existing = block.spans.firstOrNull { it.start == s && it.end == e } ?: RichSpanStyle(s, e)
      val nextSpan = existing.copy(linkNoteId = linkNoteId, linkUrl = linkUrl)
      val filtered = block.spans.filterNot { it.start == s && it.end == e }
      block.copy(text = newText, spans = filtered + nextSpan)
    }
    applyDocumentMutation(doc.copy(blocks = blocks), newFocusBlockId = blockId)
  }

  fun removeHyperlink(blockId: String, spanToRemove: RichSpanStyle) {
    mutateBlock(blockId) { block ->
      val updated = block.spans.mapNotNull { sp ->
        if (sp == spanToRemove) {
          val cleaned = sp.copy(linkNoteId = null, linkUrl = null)
          if (
            !cleaned.bold && !cleaned.italic && !cleaned.underline && !cleaned.strikethrough &&
            cleaned.fontSizeSp == null && cleaned.fontStyle == null &&
            cleaned.textColorHex == null && cleaned.highlightColorHex == null
          ) null else cleaned
        } else {
          sp
        }
      }
      block.copy(spans = updated)
    }
  }

  private fun upsertSpan(blockId: String, updated: RichSpanStyle) {
    mutateBlock(blockId) { block ->
      val filtered = block.spans.filterNot { it.start == updated.start && it.end == updated.end }
      block.copy(spans = filtered + updated)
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

  // ---- Ask AI ----
  fun askAi(prompt: String, block: RichBlock? = null) {
    val state = _uiState.value
    val contextText =
      if (block != null) {
        when (block.type) {
          RichBlockType.TABLE -> block.table?.normalizedCells()?.joinToString("\n") { it.joinToString(" | ") }.orEmpty()
          RichBlockType.MCQ -> block.mcq?.let { "Q: ${it.question}\nOptions: ${it.options.joinToString(", ")}\nExplanation: ${it.explanation}" }.orEmpty()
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
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return RichPageViewModel(
        noteId = noteId,
        noteRepository = noteRepository,
        geminiAiService = geminiAiService,
        startInEditMode = startInEditMode,
      ) as T
    }
  }
}

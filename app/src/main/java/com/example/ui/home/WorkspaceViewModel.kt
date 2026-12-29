package com.example.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.backup.BackupOperationResult
import com.example.data.backup.BackupPreview
import com.example.data.backup.NoteAiBackupManager
import com.example.data.local.AiChatMessageEntity
import com.example.data.local.AiConfigSnapshot
import com.example.data.local.AiConfigStorage
import com.example.data.local.AiResponseLanguage
import com.example.data.local.AppSecurityStorage
import com.example.data.local.PreferencesRepository
import com.example.data.local.SecuritySettingsSnapshot
import com.example.data.model.AppLanguage
import com.example.data.model.AppThemeMode
import com.example.data.model.CategoryDeletionImpact
import com.example.data.model.CategoryHierarchyHelper
import com.example.data.model.CategoryItem
import com.example.data.model.CategoryTreeNode
import com.example.data.model.NoteItem
import com.example.data.model.NoteLinkItem
import com.example.data.model.PaperTemplate
import com.example.data.model.PinnedEntry
import com.example.data.model.SearchFilter
import com.example.data.model.TagItem
import com.example.data.remote.AiActionType
import com.example.data.remote.AiRequest
import com.example.data.remote.AiResponse
import com.example.data.remote.GeminiAiService
import com.example.data.remote.GeminiApiClient
import com.example.data.remote.GeminiConnectionTestResult
import com.example.data.remote.GeminiResult
import com.example.data.repository.NoteRepository
import com.example.data.sync.DriveSyncStatus
import com.example.data.sync.GoogleDriveSyncManager
import com.example.data.update.GitHubUpdateChecker
import com.example.data.update.UpdateCheckResult
import com.example.ui.theme.FontPack
import com.example.ui.theme.NotebookThemePreset
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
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
import kotlinx.coroutines.withContext

data class WorkspaceUiState(
  val notes: List<NoteItem> = emptyList(),
  val categories: List<CategoryItem> = emptyList(),
  val tags: List<TagItem> = emptyList(),
  val allLinks: List<NoteLinkItem> = emptyList(),
  val categoryTree: List<CategoryTreeNode> = emptyList(),
  val uncategorizedNotes: List<NoteItem> = emptyList(),
  val pinnedEntries: List<PinnedEntry> = emptyList(),
  val searchQuery: String = "",
  val searchFilter: SearchFilter = SearchFilter.ALL,
  val isCloudSyncEnabled: Boolean = false,
  val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
  val themePreset: NotebookThemePreset = NotebookThemePreset.MIDNIGHT_GLASS,
  val fontPack: FontPack = FontPack.MODERN_SANS,
  val appLanguageCode: String = "en",
  val defaultPaperTemplate: PaperTemplate = PaperTemplate.DOT_GRID,
  val isLoaded: Boolean = false,
) {
  val filteredNotes: List<NoteItem>
    get() {
      val q = searchQuery.trim().lowercase()
      val base =
        if (searchFilter == SearchFilter.PINNED) notes.filter { it.isPinned }
        else if (searchFilter == SearchFilter.CATEGORIES) emptyList()
        else notes

      if (q.isEmpty()) return base
      val categoryNameById = categories.associate { it.id to it.name.lowercase() }
      return base.filter { note ->
        val matchesTitle = note.title.lowercase().contains(q)
        val matchesOcr = note.ocrText.lowercase().contains(q)
        val matchesTag = note.tags.any { it.name.lowercase().contains(q) }
        val matchesCategory = note.categoryId?.let { categoryNameById[it]?.contains(q) == true } ?: false
        when (searchFilter) {
          SearchFilter.TAGS -> matchesTag
          SearchFilter.NOTES -> matchesTitle || matchesOcr
          SearchFilter.PINNED -> note.isPinned && (matchesTitle || matchesOcr || matchesTag || matchesCategory)
          SearchFilter.CATEGORIES -> false
          SearchFilter.ALL -> matchesTitle || matchesOcr || matchesTag || matchesCategory
        }
      }
    }

  val filteredCategories: List<CategoryItem>
    get() {
      val q = searchQuery.trim().lowercase()
      val base =
        if (searchFilter == SearchFilter.PINNED) categories.filter { it.isPinned }
        else if (searchFilter == SearchFilter.NOTES || searchFilter == SearchFilter.TAGS) emptyList()
        else categories

      if (q.isEmpty()) return base
      return base.filter { it.name.lowercase().contains(q) }
    }

  val filteredTags: List<TagItem>
    get() {
      val q = searchQuery.trim().lowercase()
      if (q.isEmpty()) return tags
      return tags.filter { it.name.lowercase().contains(q) }
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class WorkspaceViewModel(
  private val noteRepository: NoteRepository,
  private val preferencesRepository: PreferencesRepository,
  private val geminiAiService: GeminiAiService,
  private val aiConfigStorage: AiConfigStorage,
  private val geminiApiClient: GeminiApiClient,
  private val appSecurityStorage: AppSecurityStorage,
  private val backupManager: NoteAiBackupManager,
  private val driveSyncManager: GoogleDriveSyncManager,
  private val updateChecker: GitHubUpdateChecker,
) : ViewModel() {

  private val searchQueryFlow = MutableStateFlow("")
  private val searchFilterFlow = MutableStateFlow(SearchFilter.ALL)

  private val _expandedCategoryIds = MutableStateFlow<Set<Long>>(emptySet())
  val expandedCategoryIds: StateFlow<Set<Long>> = _expandedCategoryIds.asStateFlow()

  // Group 3: Gemini AI config & diagnostics
  val aiConfig: StateFlow<AiConfigSnapshot> = aiConfigStorage.configFlow

  private val _isTestingConnection = MutableStateFlow(false)
  val isTestingConnection: StateFlow<Boolean> = _isTestingConnection.asStateFlow()

  private val _connectionTestResult = MutableStateFlow<GeminiConnectionTestResult?>(null)
  val connectionTestResult: StateFlow<GeminiConnectionTestResult?> = _connectionTestResult.asStateFlow()

  private val _isRefreshingModels = MutableStateFlow(false)
  val isRefreshingModels: StateFlow<Boolean> = _isRefreshingModels.asStateFlow()

  private val _modelsRefreshMessage = MutableStateFlow<String?>(null)
  val modelsRefreshMessage: StateFlow<String?> = _modelsRefreshMessage.asStateFlow()

  // Group 3: Persistent Ask My Notebook chat (null = All Notes, non-null = single note)
  private val _chatContextNoteId = MutableStateFlow<String?>(null)
  val chatContextNoteId: StateFlow<String?> = _chatContextNoteId.asStateFlow()

  val chatMessages: StateFlow<List<AiChatMessageEntity>> =
    _chatContextNoteId
      .flatMapLatest { noteId ->
        if (noteId == null) noteRepository.observeGlobalAiMessages()
        else noteRepository.observeNoteAiMessages(noteId)
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
      )

  private val _chatLoading = MutableStateFlow(false)
  val chatLoading: StateFlow<Boolean> = _chatLoading.asStateFlow()

  private val _chatError = MutableStateFlow<String?>(null)
  val chatError: StateFlow<String?> = _chatError.asStateFlow()

  // Group 4: Security (App Lock) & Local ZIP Backup/Restore
  val securitySettings: StateFlow<SecuritySettingsSnapshot> = appSecurityStorage.settingsFlow

  private val _isBackupBusy = MutableStateFlow(false)
  val isBackupBusy: StateFlow<Boolean> = _isBackupBusy.asStateFlow()

  private val _backupStatusMessage = MutableStateFlow<String?>(null)
  val backupStatusMessage: StateFlow<String?> = _backupStatusMessage.asStateFlow()

  private val _pendingBackupPreview = MutableStateFlow<BackupPreview?>(null)
  val pendingBackupPreview: StateFlow<BackupPreview?> = _pendingBackupPreview.asStateFlow()

  // Group 5: Google Drive Cloud Sync & GitHub OTA Update Check
  val driveSyncStatus: StateFlow<DriveSyncStatus> = driveSyncManager.statusFlow

  private val _isCheckingUpdate = MutableStateFlow(false)
  val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

  private val _updateCheckResult = MutableStateFlow<UpdateCheckResult?>(null)
  val updateCheckResult: StateFlow<UpdateCheckResult?> = _updateCheckResult.asStateFlow()

  val uiState: StateFlow<WorkspaceUiState> =
    combine(
      combine(
        noteRepository.observeNotes(),
        noteRepository.observeCategories(),
        noteRepository.observeTags(),
        noteRepository.observeAllLinks(),
      ) { notes, categories, tags, links ->
        Quadruple(notes, categories, tags, links)
      },
      combine(
        searchQueryFlow,
        searchFilterFlow,
        preferencesRepository.themeMode,
        preferencesRepository.defaultPaperTemplate,
      ) { query, filter, theme, template ->
        Quadruple(query, filter, theme, template)
      },
      combine(
        preferencesRepository.themePreset,
        preferencesRepository.fontPack,
        preferencesRepository.appLanguageCode,
      ) { preset, font, langCode ->
        Triple(preset, font, langCode)
      },
    ) { data, controls, appearance ->
      val (notes, categories, tags, links) = data
      val (query, filter, theme, defaultTemplate) = controls
      val (preset, font, langCode) = appearance

      val tree = CategoryHierarchyHelper.buildTree(categories, notes)
      val validCategoryIds = categories.map { it.id }.toSet()
      val uncategorized = notes.filter { it.categoryId == null || it.categoryId !in validCategoryIds }

      val totalCountByCatId = mutableMapOf<Long, Int>()
      fun indexCounts(node: CategoryTreeNode) {
        totalCountByCatId[node.category.id] = node.totalNoteCount
        node.children.forEach(::indexCounts)
      }
      tree.forEach(::indexCounts)

      val pinnedCats =
        categories
          .filter { it.isPinned }
          .map { cat ->
            PinnedEntry.CategoryEntry(cat, totalCountByCatId[cat.id] ?: 0)
          }
      val pinnedNotes = notes.filter { it.isPinned }.map { PinnedEntry.NoteEntry(it) }
      val combinedPinned =
        (pinnedCats + pinnedNotes).sortedWith(
          compareBy<PinnedEntry> { it.pinOrder }.thenBy { it.title.lowercase() }
        )

      WorkspaceUiState(
        notes = notes,
        categories = categories,
        tags = tags,
        allLinks = links,
        categoryTree = tree,
        uncategorizedNotes = uncategorized,
        pinnedEntries = combinedPinned,
        searchQuery = query,
        searchFilter = filter,
        isCloudSyncEnabled = noteRepository.isCloudSyncEnabled,
        themeMode = theme,
        themePreset = preset,
        fontPack = font,
        appLanguageCode = langCode,
        defaultPaperTemplate = defaultTemplate,
        isLoaded = true,
      )
    }.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = WorkspaceUiState(isCloudSyncEnabled = noteRepository.isCloudSyncEnabled),
    )

  // Search & Filter
  fun onSearchQueryChange(query: String) {
    searchQueryFlow.value = query
  }

  fun clearSearch() {
    searchQueryFlow.value = ""
    searchFilterFlow.value = SearchFilter.ALL
  }

  fun onSearchFilterChange(filter: SearchFilter) {
    searchFilterFlow.value = filter
  }

  // Tree expansion
  fun toggleCategoryExpanded(categoryId: Long) {
    _expandedCategoryIds.update { current ->
      if (categoryId in current) current - categoryId else current + categoryId
    }
  }

  fun expandCategory(categoryId: Long) {
    _expandedCategoryIds.update { it + categoryId }
  }

  // Notes CRUD
  fun createNote(
    title: String,
    template: PaperTemplate,
    categoryId: Long? = null,
    coverColor: String = "#1D3557",
    initialTagNames: List<String> = emptyList(),
    onCreated: (String) -> Unit,
  ) {
    viewModelScope.launch {
      val created =
        noteRepository.createNote(
          title = title,
          template = template,
          categoryId = categoryId,
          coverColor = coverColor,
          initialTagNames = initialTagNames,
        )
      onCreated(created.id)
    }
  }

  fun createNoteWithPdf(
    title: String,
    pdfAbsolutePath: String,
    categoryId: Long? = null,
    onCreated: (String) -> Unit,
  ) {
    viewModelScope.launch {
      val created =
        noteRepository.createNote(
          title = title,
          template = PaperTemplate.BLANK,
          categoryId = categoryId,
          coverColor = "#C4553F",
        )
      noteRepository.updateNotePdfPath(created.id, pdfAbsolutePath)
      onCreated(created.id)
    }
  }

  fun renameNote(noteId: String, title: String) {
    viewModelScope.launch { noteRepository.renameNote(noteId, title) }
  }

  fun updateNoteCategory(noteId: String, categoryId: Long?) {
    viewModelScope.launch { noteRepository.updateNoteCategory(noteId, categoryId) }
  }

  fun updateNoteCoverColor(noteId: String, coverColor: String) {
    viewModelScope.launch { noteRepository.updateNoteCoverColor(noteId, coverColor) }
  }

  fun toggleNotePin(noteId: String, pinned: Boolean) {
    viewModelScope.launch { noteRepository.togglePin(noteId, pinned) }
  }

  fun deleteNote(noteId: String) {
    if (_chatContextNoteId.value == noteId) {
      _chatContextNoteId.value = null
    }
    viewModelScope.launch { noteRepository.deleteNote(noteId) }
  }

  // Categories CRUD
  fun createCategory(
    name: String,
    parentId: Long?,
    colorHex: String,
    icon: String,
  ) {
    viewModelScope.launch {
      noteRepository.createCategory(name, parentId, colorHex, icon)
      if (parentId != null) {
        _expandedCategoryIds.update { it + parentId }
      }
    }
  }

  fun renameCategory(categoryId: Long, name: String) {
    viewModelScope.launch { noteRepository.renameCategory(categoryId, name) }
  }

  fun updateCategoryAppearance(categoryId: Long, colorHex: String, icon: String) {
    viewModelScope.launch { noteRepository.updateCategoryAppearance(categoryId, colorHex, icon) }
  }

  fun moveCategory(categoryId: Long, newParentId: Long?) {
    viewModelScope.launch {
      noteRepository.moveCategory(categoryId, newParentId)
      if (newParentId != null) {
        _expandedCategoryIds.update { it + newParentId }
      }
    }
  }

  fun toggleCategoryPin(categoryId: Long, pinned: Boolean) {
    viewModelScope.launch { noteRepository.toggleCategoryPin(categoryId, pinned) }
  }

  fun movePinnedEntry(entry: PinnedEntry, delta: Int) {
    val entries = uiState.value.pinnedEntries.toMutableList()
    val index = entries.indexOfFirst { it.stableKey == entry.stableKey }
    if (index == -1) return
    val targetIndex = (index + delta).coerceIn(0, entries.lastIndex)
    if (targetIndex == index) return

    val moved = entries.removeAt(index)
    entries.add(targetIndex, moved)

    viewModelScope.launch {
      entries.forEachIndexed { idx, item ->
        val order = idx + 1
        when (item) {
          is PinnedEntry.CategoryEntry -> noteRepository.reorderCategoryPin(item.category.id, order)
          is PinnedEntry.NoteEntry -> noteRepository.reorderNotePin(item.note.id, order)
        }
      }
    }
  }

  suspend fun getCategoryDeletionImpact(categoryId: Long): CategoryDeletionImpact =
    noteRepository.getCategoryDeletionImpact(categoryId)

  fun deleteCategory(categoryId: Long) {
    viewModelScope.launch { noteRepository.deleteCategory(categoryId) }
  }

  // Tags & Links
  fun attachTag(noteId: String, tagName: String) {
    viewModelScope.launch { noteRepository.attachTagToNote(noteId, tagName) }
  }

  fun detachTag(noteId: String, tagId: Long) {
    viewModelScope.launch { noteRepository.detachTagFromNote(noteId, tagId) }
  }

  fun createTag(name: String) {
    viewModelScope.launch { noteRepository.getOrCreateTag(name) }
  }

  fun deleteTag(tagId: Long) {
    viewModelScope.launch { noteRepository.deleteTag(tagId) }
  }

  fun addNoteLink(sourceNoteId: String, targetNoteId: String) {
    viewModelScope.launch { noteRepository.addNoteLink(sourceNoteId, targetNoteId) }
  }

  fun removeNoteLink(sourceNoteId: String, targetNoteId: String) {
    viewModelScope.launch { noteRepository.removeNoteLink(sourceNoteId, targetNoteId) }
  }

  // Settings Preferences
  fun setThemeMode(mode: AppThemeMode) {
    viewModelScope.launch { preferencesRepository.setThemeMode(mode) }
  }

  fun setThemePreset(preset: NotebookThemePreset) {
    viewModelScope.launch { preferencesRepository.setThemePreset(preset) }
  }

  fun setFontPack(pack: FontPack) {
    viewModelScope.launch { preferencesRepository.setFontPack(pack) }
  }

  fun setAppLanguage(language: AppLanguage) {
    viewModelScope.launch { preferencesRepository.setAppLanguageCode(language.code) }
    AppLanguage.applyLocale(language.code)
  }

  fun setDefaultPaperTemplate(template: PaperTemplate) {
    viewModelScope.launch { preferencesRepository.setDefaultPaperTemplate(template) }
  }

  // Group 5: Google Drive Cloud Sync & GitHub Update Check
  fun syncWithDrive() {
    viewModelScope.launch {
      driveSyncManager.syncNow()
    }
  }

  fun checkForUpdates() {
    if (_isCheckingUpdate.value) return
    _isCheckingUpdate.value = true
    viewModelScope.launch {
      val result = updateChecker.checkForUpdates()
      _updateCheckResult.value = result
      _isCheckingUpdate.value = false
    }
  }

  fun clearUpdateResult() {
    _updateCheckResult.value = null
  }

  // Group 3: Gemini AI Settings Actions
  fun saveApiKey(rawKey: String): Boolean {
    val saved = aiConfigStorage.saveApiKey(rawKey)
    _connectionTestResult.value = null
    _modelsRefreshMessage.value = null
    return saved
  }

  fun clearApiKey() {
    aiConfigStorage.clearApiKey()
    _connectionTestResult.value = null
    _modelsRefreshMessage.value = null
  }

  fun testAiConnection(apiKeyOverride: String? = null) {
    if (_isTestingConnection.value) return
    _isTestingConnection.value = true
    _connectionTestResult.value = null
    viewModelScope.launch {
      val result = geminiApiClient.testConnection(apiKeyOverride)
      _connectionTestResult.value = result
      _isTestingConnection.value = false
    }
  }

  fun clearConnectionTestResult() {
    _connectionTestResult.value = null
  }

  fun refreshAiModels() {
    if (_isRefreshingModels.value) return
    _isRefreshingModels.value = true
    _modelsRefreshMessage.value = null
    viewModelScope.launch {
      when (val result = geminiApiClient.listAvailableModels()) {
        is GeminiResult.Success -> {
          _modelsRefreshMessage.value =
            if (result.data.isNotEmpty()) "Loaded ${result.data.size} Gemini models."
            else "No compatible models returned."
        }
        is GeminiResult.Failure -> {
          _modelsRefreshMessage.value = result.userMessage
        }
      }
      _isRefreshingModels.value = false
    }
  }

  fun setFastModel(modelId: String) {
    aiConfigStorage.setFastModel(modelId)
  }

  fun setChatModel(modelId: String) {
    aiConfigStorage.setChatModel(modelId)
  }

  fun setResponseLanguage(language: AiResponseLanguage) {
    aiConfigStorage.setResponseLanguage(language)
  }

  fun resetTokenUsage() {
    aiConfigStorage.resetTokenUsage()
  }

  // Group 4: App Lock Security Actions
  fun setAppLockPin(pin: String): Boolean = appSecurityStorage.setPin(pin)

  fun verifyAppLockPin(pin: String): Boolean = appSecurityStorage.verifyPin(pin)

  fun setAppLockEnabled(enabled: Boolean) {
    appSecurityStorage.setAppLockEnabled(enabled)
  }

  fun disableAndClearPin() {
    appSecurityStorage.disableAndClearPin()
  }

  fun setBiometricEnabled(enabled: Boolean) {
    appSecurityStorage.setBiometricEnabled(enabled)
  }

  // Group 4: Local ZIP Backup & Restore Actions
  fun exportBackupZip(openOutputStream: () -> OutputStream?) {
    if (_isBackupBusy.value) return
    _isBackupBusy.value = true
    _backupStatusMessage.value = null
    viewModelScope.launch {
      val result =
        withContext(Dispatchers.IO) {
          val stream = openOutputStream()
          if (stream == null) {
            BackupOperationResult.Failure("Unable to open the destination file for backup.")
          } else {
            stream.use { backupManager.exportBackupZip(it) }
          }
        }
      _backupStatusMessage.value =
        when (result) {
          is BackupOperationResult.Success -> result.message
          is BackupOperationResult.Failure -> result.message
        }
      _isBackupBusy.value = false
    }
  }

  fun inspectBackupZip(openInputStream: () -> InputStream?) {
    if (_isBackupBusy.value) return
    _isBackupBusy.value = true
    _backupStatusMessage.value = null
    _pendingBackupPreview.value = null
    viewModelScope.launch {
      val outcome =
        withContext(Dispatchers.IO) {
          val stream = openInputStream()
          if (stream == null) {
            Result.failure(IllegalArgumentException("Unable to open the selected ZIP file."))
          } else {
            stream.use { backupManager.inspectBackupZip(it) }
          }
        }
      outcome
        .onSuccess { preview ->
          _pendingBackupPreview.value = preview
        }
        .onFailure { err ->
          _backupStatusMessage.value =
            err.message ?: "Could not inspect the selected backup archive."
        }
      _isBackupBusy.value = false
    }
  }

  fun confirmRestoreBackup(openInputStream: () -> InputStream?) {
    if (_isBackupBusy.value) return
    _isBackupBusy.value = true
    _pendingBackupPreview.value = null
    _backupStatusMessage.value = null
    viewModelScope.launch {
      val result =
        withContext(Dispatchers.IO) {
          val stream = openInputStream()
          if (stream == null) {
            BackupOperationResult.Failure("Unable to reopen the selected backup ZIP file.")
          } else {
            stream.use { backupManager.restoreBackupZip(it) }
          }
        }
      _backupStatusMessage.value =
        when (result) {
          is BackupOperationResult.Success -> result.message
          is BackupOperationResult.Failure -> result.message
        }
      _isBackupBusy.value = false
    }
  }

  fun clearBackupPreview() {
    _pendingBackupPreview.value = null
  }

  fun clearBackupStatus() {
    _backupStatusMessage.value = null
  }

  // Group 3: Live "Ask My Notebook" Persistent Chat
  fun selectChatContext(noteId: String?) {
    _chatContextNoteId.value = noteId
    _chatError.value = null
  }

  fun dismissChatError() {
    _chatError.value = null
  }

  fun clearActiveChat() {
    val contextId = _chatContextNoteId.value
    _chatError.value = null
    viewModelScope.launch {
      if (contextId == null) noteRepository.clearGlobalAiMessages()
      else noteRepository.clearNoteAiMessages(contextId)
    }
  }

  fun sendChatPrompt(prompt: String, action: AiActionType = AiActionType.ASK_AI) {
    val clean = prompt.trim()
    if (clean.isEmpty() || _chatLoading.value) return
    if (!aiConfigStorage.hasApiKey()) {
      _chatError.value = "Add your Gemini API key in Settings → Gemini AI to chat with your notebook."
      return
    }

    val contextNoteId = _chatContextNoteId.value
    val state = uiState.value
    val historySnapshot = chatMessages.value.takeLast(12).map { it.role to it.content }

    _chatLoading.value = true
    _chatError.value = null

    viewModelScope.launch {
      noteRepository.saveAiMessage(
        noteId = contextNoteId,
        role = "user",
        content = clean,
        modelUsed = "user",
      )

      val targetNote = contextNoteId?.let { id -> state.notes.firstOrNull { it.id == id } }
      val groundingContext = buildGroundingContext(state, targetNote)

      val response: AiResponse =
        geminiAiService.runAction(
          AiRequest(
            noteId = contextNoteId ?: "workspace",
            noteTitle = targetNote?.title ?: "All Notes (${state.notes.size})",
            action = action,
            prompt = clean,
            strokeCount = if (targetNote != null) 0 else state.notes.size,
            templateName =
              targetNote?.template?.displayName
                ?: "${state.categories.size} categories • ${state.tags.size} tags",
            existingOcrText = targetNote?.ocrText.orEmpty(),
            notebookGroundingContext = groundingContext,
            conversationHistory = historySnapshot,
          )
        )

      if (response.isError) {
        _chatError.value = response.body
      } else {
        noteRepository.saveAiMessage(
          noteId = contextNoteId,
          role = "assistant",
          content = response.body,
          modelUsed = response.modelUsed.ifBlank { aiConfigStorage.getChatModel() },
        )
      }
      _chatLoading.value = false
    }
  }

  private suspend fun buildGroundingContext(
    state: WorkspaceUiState,
    selectedNote: NoteItem?,
  ): String {
    val sb = StringBuilder()
    val notesToInclude =
      if (selectedNote != null) listOf(selectedNote)
      else state.notes.sortedByDescending { it.updatedAt }.take(30)

    if (notesToInclude.isEmpty()) {
      return "The user has no notes created yet."
    }

    if (selectedNote == null) {
      sb.append("Workspace overview: ${state.notes.size} notes, ${state.categories.size} categories, ${state.tags.size} tags.\n\n")
    }

    for (note in notesToInclude) {
      if (sb.length >= MAX_GROUNDING_CHARS) break

      val categoryPath =
        note.categoryId?.let { catId ->
          CategoryHierarchyHelper.breadcrumbPath(catId, state.categories)
            .joinToString(" › ") { it.name }
            .ifBlank { null }
        } ?: "Uncategorized"
      val tagList = note.tags.joinToString(", ") { "#${it.name}" }.ifBlank { "None" }
      val aiSummary = noteRepository.getPageAiSummary(note.id, pageIndex = 0).trim()
      val ocrText = note.ocrText.trim()

      val block = buildString {
        append("--- Note: \"${note.title}\" ---\n")
        append("Category: $categoryPath | Tags: $tagList | Template: ${note.template.displayName}\n")
        if (aiSummary.isNotBlank()) {
          val maxSummary = if (selectedNote != null) 4_000 else 900
          append("AI Summary:\n${aiSummary.take(maxSummary)}\n")
        }
        if (ocrText.isNotBlank()) {
          val maxOcr = if (selectedNote != null) 6_000 else 1_200
          append("OCR Text:\n${ocrText.take(maxOcr)}\n")
        }
        append("\n")
      }

      val remaining = MAX_GROUNDING_CHARS - sb.length
      if (remaining <= 0) break
      sb.append(block.take(remaining))
    }

    return sb.toString().trim()
  }

  private data class Quadruple<A, B, C, D>(val a: A, val b: B, val c: C, val d: D)

  class Factory(
    private val noteRepository: NoteRepository,
    private val preferencesRepository: PreferencesRepository,
    private val geminiAiService: GeminiAiService,
    private val aiConfigStorage: AiConfigStorage,
    private val geminiApiClient: GeminiApiClient,
    private val appSecurityStorage: AppSecurityStorage,
    private val backupManager: NoteAiBackupManager,
    private val driveSyncManager: GoogleDriveSyncManager,
    private val updateChecker: GitHubUpdateChecker,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return WorkspaceViewModel(
        noteRepository = noteRepository,
        preferencesRepository = preferencesRepository,
        geminiAiService = geminiAiService,
        aiConfigStorage = aiConfigStorage,
        geminiApiClient = geminiApiClient,
        appSecurityStorage = appSecurityStorage,
        backupManager = backupManager,
        driveSyncManager = driveSyncManager,
        updateChecker = updateChecker,
      ) as T
    }
  }

  companion object {
    private const val MAX_GROUNDING_CHARS = 12_000
  }
}

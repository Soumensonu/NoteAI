package com.example.ui.home

import android.content.Context
import android.content.Intent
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
import com.example.data.model.AppTextScale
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
import com.example.data.model.StickyNoteColor
import com.example.data.model.StickyNoteItem
import com.example.data.model.TagItem
import com.example.data.remote.AiActionType
import com.example.data.remote.AiRequest
import com.example.data.remote.AiResponse
import com.example.data.remote.GeminiAiService
import com.example.data.remote.GeminiApiClient
import com.example.data.remote.GeminiConnectionTestResult
import com.example.data.remote.GeminiResult
import com.example.data.repository.NoteRepository
import com.example.data.sync.DriveRestorePrepareResult
import com.example.data.sync.DriveSyncResult
import com.example.data.sync.DriveSyncStatus
import com.example.data.sync.GoogleDriveSyncManager
import com.example.data.update.GitHubUpdateChecker
import com.example.data.update.UpdateCheckResult
import com.example.ui.theme.FontPack
import com.example.ui.theme.NotebookThemePreset
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class WorkspaceUiState(
  val notes: List<NoteItem> = emptyList(),
  val stickyNotes: List<StickyNoteItem> = emptyList(),
  val allNotes: List<NoteItem> = emptyList(),
  val allCategories: List<CategoryItem> = emptyList(),
  val allStickyNotes: List<StickyNoteItem> = emptyList(),
  val vaultNotes: List<NoteItem> = emptyList(),
  val vaultCategories: List<CategoryItem> = emptyList(),
  val vaultStickyNotes: List<StickyNoteItem> = emptyList(),
  val trashedNotes: List<NoteItem> = emptyList(),
  val trashedStickyNotes: List<StickyNoteItem> = emptyList(),
  val categories: List<CategoryItem> = emptyList(),
  val tags: List<TagItem> = emptyList(),
  val customTags: List<String> = emptyList(),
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
  val uiTextScale: AppTextScale = AppTextScale.NORMAL,
  val appLanguageCode: String = "en",
  val defaultPaperTemplate: PaperTemplate = PaperTemplate.DOT_GRID,
  val isLoaded: Boolean = false,
) {
  val trashCount: Int get() = trashedNotes.size + trashedStickyNotes.size
  val vaultItemCount: Int get() = vaultCategories.size + vaultNotes.size + vaultStickyNotes.size
  val filteredNotes: List<NoteItem>
    get() {
      val q = searchQuery.trim().lowercase()
      val base =
        if (searchFilter == SearchFilter.PINNED) notes.filter { it.isPinned && it.parentNoteId.isNullOrBlank() }
        else if (searchFilter == SearchFilter.CATEGORIES) emptyList()
        else notes

      if (q.isEmpty()) return base.filter { it.parentNoteId.isNullOrBlank() }
      val categoryNameById = categories.associate { it.id to it.name.lowercase() }
      val noteTitleById = notes.associate { it.id to it.title.lowercase() }
      return base.filter { note ->
        val matchesTitle = note.title.lowercase().contains(q)
        val matchesOcr = note.ocrText.lowercase().contains(q)
        val matchesBody = note.bodyText.lowercase().contains(q)
        val matchesTag = note.tags.any { it.name.lowercase().contains(q) }
        val matchesCategory = note.categoryId?.let { categoryNameById[it]?.contains(q) == true } ?: false
        val matchesParent = note.parentNoteId?.let { noteTitleById[it]?.contains(q) == true } ?: false
        when (searchFilter) {
          SearchFilter.TAGS -> matchesTag
          SearchFilter.NOTES -> matchesTitle || matchesOcr || matchesBody
          SearchFilter.PINNED -> note.isPinned && (matchesTitle || matchesOcr || matchesBody || matchesTag || matchesCategory)
          SearchFilter.CATEGORIES -> false
          SearchFilter.ALL -> matchesTitle || matchesOcr || matchesBody || matchesTag || matchesCategory || matchesParent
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
  private val onStickyNotesChanged: () -> Unit = {},
) : ViewModel() {

  init {
    viewModelScope.launch {
      noteRepository.purgeExpiredTrash(30)
    }
  }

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

  private val _pendingDriveRestorePreview = MutableStateFlow<Pair<BackupPreview, String?>?>(null)
  val pendingDriveRestorePreview: StateFlow<Pair<BackupPreview, String?>?> =
    _pendingDriveRestorePreview.asStateFlow()

  private val _driveConsentIntent = MutableStateFlow<Intent?>(null)
  val driveConsentIntent: StateFlow<Intent?> = _driveConsentIntent.asStateFlow()

  val autoCheckUpdates: StateFlow<Boolean> =
    preferencesRepository.autoCheckUpdates.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5_000),
      initialValue = true,
    )

  private var didRunStartupUpdateCheck = false

  private val _isCheckingUpdate = MutableStateFlow(false)
  val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

  private val _updateCheckResult = MutableStateFlow<UpdateCheckResult?>(null)
  val updateCheckResult: StateFlow<UpdateCheckResult?> = _updateCheckResult.asStateFlow()

  private val _isDownloadingUpdate = MutableStateFlow(false)
  val isDownloadingUpdate: StateFlow<Boolean> = _isDownloadingUpdate.asStateFlow()

  private val _updateDownloadProgress = MutableStateFlow(0f)
  val updateDownloadProgress: StateFlow<Float> = _updateDownloadProgress.asStateFlow()

  private val _updateDownloadError = MutableStateFlow<String?>(null)
  val updateDownloadError: StateFlow<String?> = _updateDownloadError.asStateFlow()

  private val _downloadedApkFile = MutableStateFlow<File?>(null)
  val downloadedApkFile: StateFlow<File?> = _downloadedApkFile.asStateFlow()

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
        preferencesRepository.uiTextScale,
      ) { preset, font, langCode, textScale ->
        Quadruple(preset, font, langCode, textScale)
      },
      combine(
        noteRepository.observeStickyNotes(),
        noteRepository.observeTrashedNotes(),
        noteRepository.observeTrashedStickyNotes(),
        preferencesRepository.customTags,
      ) { stickies, trashedNotes, trashedStickies, customTags ->
        Quadruple(stickies, trashedNotes, trashedStickies, customTags)
      },
    ) { data, controls, appearance, extra ->
      val (rawNotes, rawCategories, tags, links) = data
      val (query, filter, theme, defaultTemplate) = controls
      val (preset, font, langCode, textScale) = appearance
      val (rawStickies, trashedNotes, trashedStickies, customTags) = extra

      // Compute all hidden/locked Section IDs (including all nested subsections)
      val hiddenCategoryIds = mutableSetOf<Long>()
      rawCategories.filter { it.isLocked }.forEach { lockedCat ->
        hiddenCategoryIds.addAll(
          CategoryHierarchyHelper.collectSelfAndDescendantIds(lockedCat.id, rawCategories)
        )
      }

      val visibleCategories = rawCategories.filter { it.id !in hiddenCategoryIds }
      val vaultCategories = rawCategories.filter { it.id in hiddenCategoryIds }

      val visibleNotes = rawNotes.filter { !it.isLocked && (it.categoryId == null || it.categoryId !in hiddenCategoryIds) }
      val vaultNotes = rawNotes.filter { it.isLocked || (it.categoryId != null && it.categoryId in hiddenCategoryIds) }

      val visibleStickies = rawStickies.filter { !it.isLocked }
      val vaultStickies = rawStickies.filter { it.isLocked }

      // Filter internal links so hidden notes never surface in visible workspaces
      val visibleNoteIds = visibleNotes.map { it.id }.toSet()
      val visibleLinks = links.filter { it.sourceNoteId in visibleNoteIds && it.targetNoteId in visibleNoteIds }

      val topLevelVisibleNotes = visibleNotes.filter { it.parentNoteId.isNullOrBlank() }
      val tree = CategoryHierarchyHelper.buildTree(visibleCategories, topLevelVisibleNotes)
      val validCategoryIds = visibleCategories.map { it.id }.toSet()
      val uncategorized = topLevelVisibleNotes.filter { it.categoryId == null || it.categoryId !in validCategoryIds }

      val totalCountByCatId = mutableMapOf<Long, Int>()
      fun indexCounts(node: CategoryTreeNode) {
        totalCountByCatId[node.category.id] = node.totalNoteCount
        node.children.forEach(::indexCounts)
      }
      tree.forEach(::indexCounts)

      val pinnedCats =
        visibleCategories
          .filter { it.isPinned }
          .map { cat ->
            PinnedEntry.CategoryEntry(cat, totalCountByCatId[cat.id] ?: 0)
          }
      val pinnedNotes = topLevelVisibleNotes.filter { it.isPinned }.map { PinnedEntry.NoteEntry(it) }
      val combinedPinned =
        (pinnedCats + pinnedNotes).sortedWith(
          compareBy<PinnedEntry> { it.pinOrder }.thenBy { it.title.lowercase() }
        )

      WorkspaceUiState(
        notes = visibleNotes,
        stickyNotes = visibleStickies,
        allNotes = rawNotes,
        allCategories = rawCategories,
        allStickyNotes = rawStickies,
        vaultNotes = vaultNotes,
        vaultCategories = vaultCategories,
        vaultStickyNotes = vaultStickies,
        trashedNotes = trashedNotes,
        trashedStickyNotes = trashedStickies,
        categories = visibleCategories,
        tags = tags,
        customTags = customTags,
        allLinks = visibleLinks,
        categoryTree = tree,
        uncategorizedNotes = uncategorized,
        pinnedEntries = combinedPinned,
        searchQuery = query,
        searchFilter = filter,
        isCloudSyncEnabled = noteRepository.isCloudSyncEnabled,
        themeMode = theme,
        themePreset = preset,
        fontPack = font,
        uiTextScale = textScale,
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
    initialBodyText: String = "",
    initialChecklistJson: String = "[]",
    noteType: com.example.data.model.NoteType = com.example.data.model.NoteType.STANDARD,
    parentNoteId: String? = null,
    initialRichPageJson: String = "",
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
          initialBodyText = initialBodyText,
          initialChecklistJson = initialChecklistJson,
          noteType = noteType,
          parentNoteId = parentNoteId,
          initialRichPageJson = initialRichPageJson,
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

  fun moveNoteToTrash(noteId: String) {
    if (_chatContextNoteId.value == noteId) {
      _chatContextNoteId.value = null
    }
    viewModelScope.launch { noteRepository.moveNoteToTrash(noteId) }
  }

  fun restoreNoteFromTrash(noteId: String) {
    viewModelScope.launch { noteRepository.restoreNoteFromTrash(noteId) }
  }

  fun deleteNote(noteId: String) {
    if (_chatContextNoteId.value == noteId) {
      _chatContextNoteId.value = null
    }
    viewModelScope.launch { noteRepository.deleteNote(noteId) }
  }

  fun updateNoteLocked(noteId: String, isLocked: Boolean) {
    if (isLocked && _chatContextNoteId.value == noteId) {
      _chatContextNoteId.value = null
    }
    viewModelScope.launch { noteRepository.updateNoteLocked(noteId, isLocked) }
  }

  fun updateCategoryLocked(categoryId: Long, isLocked: Boolean) {
    if (isLocked) {
      val currentChatNoteId = _chatContextNoteId.value
      if (currentChatNoteId != null) {
        val allCats = uiState.value.allCategories
        val hiddenIds = CategoryHierarchyHelper.collectSelfAndDescendantIds(categoryId, allCats)
        val noteCatId = uiState.value.allNotes.firstOrNull { it.id == currentChatNoteId }?.categoryId
        if (noteCatId != null && noteCatId in hiddenIds) {
          _chatContextNoteId.value = null
        }
      }
    }
    viewModelScope.launch { noteRepository.updateCategoryLocked(categoryId, isLocked) }
  }

  fun toggleStickyLocked(id: String, isLocked: Boolean) {
    viewModelScope.launch {
      noteRepository.updateStickyLocked(id, isLocked)
      onStickyNotesChanged()
    }
  }

  fun emptyAllTrash() {
    viewModelScope.launch { noteRepository.emptyAllTrash() }
  }

  // Sticky Notes CRUD
  fun createStickyNote(
    title: String,
    content: String,
    color: StickyNoteColor = StickyNoteColor.YELLOW,
    checklistJson: String = "[]",
    isPinned: Boolean = false,
    isWidgetPinned: Boolean = false,
    onCreated: (String) -> Unit = {},
  ) {
    viewModelScope.launch {
      val created = noteRepository.createStickyNote(title, content, color, checklistJson)
      if (isPinned) noteRepository.toggleStickyPin(created.id, true)
      if (isWidgetPinned) noteRepository.setStickyWidgetPinned(created.id, true)
      onStickyNotesChanged()
      onCreated(created.id)
    }
  }

  fun updateStickyNote(
    id: String,
    title: String,
    content: String,
    color: StickyNoteColor,
    checklistJson: String,
    isPinned: Boolean,
    isWidgetPinned: Boolean,
  ) {
    viewModelScope.launch {
      val now = System.currentTimeMillis()
      val existing = noteRepository.getStickyNoteById(id)
      val updated =
        (existing ?: StickyNoteItem(
          id = id,
          title = title,
          content = content,
          color = color,
          createdAt = now,
          updatedAt = now,
        ))
          .copy(
            title = title,
            content = content,
            color = color,
            checklistJson = checklistJson,
            isPinned = isPinned,
            isWidgetPinned = isWidgetPinned,
            updatedAt = now,
          )
      noteRepository.updateStickyNote(updated)
      onStickyNotesChanged()
    }
  }

  fun updateStickyColor(id: String, color: StickyNoteColor) {
    viewModelScope.launch {
      noteRepository.updateStickyColor(id, color)
      onStickyNotesChanged()
    }
  }

  fun toggleStickyPin(id: String, isPinned: Boolean) {
    viewModelScope.launch {
      noteRepository.toggleStickyPin(id, isPinned)
      onStickyNotesChanged()
    }
  }

  fun toggleStickyWidgetPin(id: String, isWidgetPinned: Boolean) {
    viewModelScope.launch {
      noteRepository.setStickyWidgetPinned(id, isWidgetPinned)
      onStickyNotesChanged()
    }
  }

  fun updateStickyReminder(id: String, reminderAt: Long?) {
    viewModelScope.launch {
      noteRepository.updateStickyReminder(id, reminderAt)
      onStickyNotesChanged()
    }
  }

  fun moveSticky(id: String, delta: Int) {
    val list = uiState.value.stickyNotes.toMutableList()
    val index = list.indexOfFirst { it.id == id }
    if (index == -1) return
    val target = (index + delta).coerceIn(0, list.lastIndex)
    if (target == index) return
    val moved = list.removeAt(index)
    list.add(target, moved)
    viewModelScope.launch {
      noteRepository.reorderStickyNotes(list.map { it.id })
      onStickyNotesChanged()
    }
  }

  fun moveStickyToTrash(id: String) {
    viewModelScope.launch {
      noteRepository.moveStickyToTrash(id)
      onStickyNotesChanged()
    }
  }

  fun restoreStickyFromTrash(id: String) {
    viewModelScope.launch {
      noteRepository.restoreStickyFromTrash(id)
      onStickyNotesChanged()
    }
  }

  fun deleteStickyForever(id: String) {
    viewModelScope.launch {
      noteRepository.deleteStickyForever(id)
      onStickyNotesChanged()
    }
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
    viewModelScope.launch {
      val saved = preferencesRepository.addCustomTag(name)
      if (saved != null) noteRepository.getOrCreateTag(saved)
    }
  }

  fun addCustomTag(name: String) {
    viewModelScope.launch { preferencesRepository.addCustomTag(name) }
  }

  fun removeCustomTag(name: String) {
    viewModelScope.launch { preferencesRepository.removeCustomTag(name) }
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

  fun setUiTextScale(scale: AppTextScale) {
    viewModelScope.launch { preferencesRepository.setUiTextScale(scale) }
  }

  fun setAppLanguage(language: AppLanguage) {
    viewModelScope.launch { preferencesRepository.setAppLanguageCode(language.code) }
    AppLanguage.applyLocale(language.code)
  }

  fun setDefaultPaperTemplate(template: PaperTemplate) {
    viewModelScope.launch { preferencesRepository.setDefaultPaperTemplate(template) }
  }

  // Group 5: Google Drive Cloud Sync & GitHub OTA Update Check
  fun getDriveSignInIntent(): Intent = driveSyncManager.getSignInIntent()

  fun handleDriveSignInResult(data: Intent?) {
    driveSyncManager.handleSignInResult(data)
  }

  fun disconnectDrive() {
    viewModelScope.launch {
      _pendingDriveRestorePreview.value = null
      driveSyncManager.disconnect()
    }
  }

  fun syncWithDrive() {
    viewModelScope.launch {
      when (val result = driveSyncManager.syncNow()) {
        is DriveSyncResult.NeedsConsent -> _driveConsentIntent.value = result.recoveryIntent
        else -> Unit
      }
    }
  }

  fun prepareDriveRestore() {
    viewModelScope.launch {
      when (val result = driveSyncManager.prepareRestoreFromDrive()) {
        is DriveRestorePrepareResult.Ready -> {
          _pendingDriveRestorePreview.value = result.preview to result.modifiedTimeIso
        }
        is DriveRestorePrepareResult.NeedsConsent -> {
          _driveConsentIntent.value = result.recoveryIntent
        }
        is DriveRestorePrepareResult.Failure -> Unit
      }
    }
  }

  fun confirmDriveRestore() {
    _pendingDriveRestorePreview.value = null
    viewModelScope.launch {
      driveSyncManager.confirmRestoreFromDrive()
    }
  }

  fun cancelDriveRestore() {
    _pendingDriveRestorePreview.value = null
    driveSyncManager.cancelRestorePreview()
  }

  fun clearDriveMessage() {
    driveSyncManager.clearMessage()
  }

  fun consumeDriveConsentIntent() {
    _driveConsentIntent.value = null
  }

  fun setAutoCheckUpdates(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setAutoCheckUpdates(enabled) }
  }

  fun maybeCheckForUpdatesOnStartup() {
    if (didRunStartupUpdateCheck) return
    didRunStartupUpdateCheck = true
    viewModelScope.launch {
      val enabled = preferencesRepository.autoCheckUpdates.first()
      if (enabled) {
        checkForUpdates(silentIfUpToDate = true)
      }
    }
  }

  fun checkForUpdates(silentIfUpToDate: Boolean = false) {
    if (_isCheckingUpdate.value) return
    _isCheckingUpdate.value = true
    viewModelScope.launch {
      val result = updateChecker.checkForUpdates()
      if (!silentIfUpToDate || result is UpdateCheckResult.UpdateAvailable) {
        _updateCheckResult.value = result
        _updateDownloadError.value = null
        _downloadedApkFile.value = null
        _updateDownloadProgress.value = 0f
      }
      _isCheckingUpdate.value = false
    }
  }

  fun downloadUpdateApk(context: Context, update: UpdateCheckResult.UpdateAvailable) {
    val url = update.apkDownloadUrl ?: return
    if (_isDownloadingUpdate.value) return
    _isDownloadingUpdate.value = true
    _updateDownloadError.value = null
    _updateDownloadProgress.value = 0f
    _downloadedApkFile.value = null

    viewModelScope.launch {
      val result =
        updateChecker.downloadApk(
          context = context,
          downloadUrl = url,
          suggestedFileName = update.apkFileName,
          onProgress = { progress -> _updateDownloadProgress.value = progress },
        )
      result
        .onSuccess { file -> _downloadedApkFile.value = file }
        .onFailure { err ->
          _updateDownloadError.value = err.message ?: "Could not download the update."
        }
      _isDownloadingUpdate.value = false
    }
  }

  fun clearUpdateResult() {
    if (_isDownloadingUpdate.value) return
    _updateCheckResult.value = null
    _updateDownloadError.value = null
    _downloadedApkFile.value = null
    _updateDownloadProgress.value = 0f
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
                ?: "${state.categories.size} sections • ${state.tags.size} tags",
            existingOcrText = targetNote?.ocrText.orEmpty(),
            notebookGroundingContext = groundingContext,
            conversationHistory = historySnapshot,
            preferredLanguageName = AppLanguage.fromCode(state.appLanguageCode).aiLanguageLabel,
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
      sb.append("Workspace overview: ${state.notes.size} notes, ${state.categories.size} sections, ${state.tags.size} tags.\n\n")
    }

    for (note in notesToInclude) {
      if (sb.length >= MAX_GROUNDING_CHARS) break

      val categoryPath =
        note.categoryId?.let { catId ->
          CategoryHierarchyHelper.breadcrumbPath(catId, state.categories)
            .joinToString(" › ") { it.name }
            .ifBlank { null }
        } ?: "No Section"
      val tagList = note.tags.joinToString(", ") { "#${it.name}" }.ifBlank { "None" }
      val aiSummary = noteRepository.getPageAiSummary(note.id, pageIndex = 0).trim()
      val ocrText = note.ocrText.trim()

      val block = buildString {
        append("--- Note: \"${note.title}\" ---\n")
        append("Section: $categoryPath | Tags: $tagList | Template: ${note.template.displayName}\n")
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
    private val onStickyNotesChanged: () -> Unit = {},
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
        onStickyNotesChanged = onStickyNotesChanged,
      ) as T
    }
  }

  companion object {
    private const val MAX_GROUNDING_CHARS = 12_000
  }
}

package com.example

import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.local.AppSecurityStorage
import com.example.data.media.PdfDocumentHelper
import com.example.data.model.AppThemeMode
import com.example.data.model.CategoryDeletionImpact
import com.example.data.model.CategoryItem
import com.example.data.model.NoteItem
import com.example.data.model.SearchFilter
import com.example.ui.aichat.AiChatScreen
import com.example.ui.canvas.DrawingCanvasScreen
import com.example.ui.canvas.DrawingViewModel
import com.example.ui.canvas.LocalTextureStore
import com.example.ui.category.CategoryDetailScreen
import com.example.ui.components.AnimatedSplashOverlay
import com.example.ui.components.CategoryEditorDialog
import com.example.ui.components.CreateChoiceSheet
import com.example.ui.components.DeleteCategoryDialog
import com.example.ui.components.MoveCategoryDialog
import com.example.ui.components.NoteAiAmbientBackground
import com.example.ui.components.NoteMetadataSheet
import com.example.ui.home.CreateNoteDialog
import com.example.ui.home.HomeDashboardScreen
import com.example.ui.home.WorkspaceViewModel
import com.example.ui.notebooks.NotebooksScreen
import com.example.ui.security.AppLockScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.theme.FontPack
import com.example.ui.theme.LocalNoteAiVisuals
import com.example.ui.theme.NoteAiTheme
import com.example.ui.theme.NotebookThemePreset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
data object WorkspaceRoute

@Serializable
data class DrawingCanvasRoute(val noteId: String)

private enum class MainTab(@StringRes val labelRes: Int) {
  HOME(R.string.nav_home),
  NOTEBOOKS(R.string.nav_notebooks),
  AI_CHAT(R.string.nav_ai_chat),
  SETTINGS(R.string.nav_settings),
}

class MainActivity : AppCompatActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    installSplashScreen()
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    val appContainer = (application as NoteAiApplication).container

    setContent {
      val themeMode by appContainer.preferencesRepository.themeMode
        .collectAsStateWithLifecycle(initialValue = AppThemeMode.SYSTEM)
      val themePreset by appContainer.preferencesRepository.themePreset
        .collectAsStateWithLifecycle(initialValue = NotebookThemePreset.MIDNIGHT_GLASS)
      val fontPack by appContainer.preferencesRepository.fontPack
        .collectAsStateWithLifecycle(initialValue = FontPack.MODERN_SANS)
      val securitySettings by appContainer.appSecurityStorage.settingsFlow
        .collectAsStateWithLifecycle()
      val lifecycleOwner = LocalLifecycleOwner.current

      var showSplashOverlay by remember { mutableStateOf(true) }
      var isAppLocked by remember {
        mutableStateOf(appContainer.appSecurityStorage.isAppLockEnabled())
      }
      var lastStoppedAtMs by remember { mutableLongStateOf(0L) }

      DisposableEffect(lifecycleOwner) {
        val observer =
          LifecycleEventObserver { _, event ->
            when (event) {
              Lifecycle.Event.ON_STOP -> {
                lastStoppedAtMs = System.currentTimeMillis()
              }
              Lifecycle.Event.ON_START -> {
                val stoppedAt = lastStoppedAtMs
                if (
                  appContainer.appSecurityStorage.isAppLockEnabled() &&
                    stoppedAt > 0L &&
                    System.currentTimeMillis() - stoppedAt >=
                      AppSecurityStorage.BACKGROUND_LOCK_TIMEOUT_MS
                ) {
                  isAppLocked = true
                }
              }
              else -> Unit
            }
          }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
      }

      val darkTheme =
        when (themeMode) {
          AppThemeMode.SYSTEM -> isSystemInDarkTheme()
          AppThemeMode.LIGHT -> false
          AppThemeMode.DARK -> true
        }

      NoteAiTheme(
        darkTheme = darkTheme,
        themePreset = themePreset,
        fontPack = fontPack,
      ) {
        CompositionLocalProvider(LocalTextureStore provides appContainer.textureBitmapStore) {
          val navController = rememberNavController()

          Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
              navController = navController,
              startDestination = WorkspaceRoute,
            ) {
              composable<WorkspaceRoute> {
                val workspaceViewModel: WorkspaceViewModel =
                  viewModel(
                    factory =
                      WorkspaceViewModel.Factory(
                        noteRepository = appContainer.noteRepository,
                        preferencesRepository = appContainer.preferencesRepository,
                        geminiAiService = appContainer.geminiAiService,
                        aiConfigStorage = appContainer.aiConfigStorage,
                        geminiApiClient = appContainer.geminiApiClient,
                        appSecurityStorage = appContainer.appSecurityStorage,
                        backupManager = appContainer.backupManager,
                        driveSyncManager = appContainer.driveSyncManager,
                        updateChecker = appContainer.updateChecker,
                      )
                  )

                WorkspaceShellScreen(
                  viewModel = workspaceViewModel,
                  onOpenNote = { noteId ->
                    navController.navigate(DrawingCanvasRoute(noteId = noteId))
                  },
                  onExitApp = { finish() },
                )
              }

              composable<DrawingCanvasRoute> { backStackEntry ->
                val route: DrawingCanvasRoute = backStackEntry.toRoute()
                val drawingViewModel: DrawingViewModel =
                  viewModel(
                    key = "drawing_${route.noteId}",
                    factory =
                      DrawingViewModel.Factory(
                        noteId = route.noteId,
                        noteRepository = appContainer.noteRepository,
                        preferencesRepository = appContainer.preferencesRepository,
                        geminiAiService = appContainer.geminiAiService,
                        textureBitmapStore = appContainer.textureBitmapStore,
                      ),
                  )
                DrawingCanvasScreen(
                  viewModel = drawingViewModel,
                  onNavigateBack = { navController.popBackStack() },
                  onNavigateToNote = { linkedNoteId ->
                    navController.navigate(DrawingCanvasRoute(noteId = linkedNoteId))
                  },
                )
              }
            }

            if (isAppLocked && securitySettings.isAppLockEnabled) {
              AppLockScreen(
                pinLength = securitySettings.pinLength,
                biometricEnabled = securitySettings.isBiometricEnabled,
                onVerifyPin = { pin -> appContainer.appSecurityStorage.verifyPin(pin) },
                onUnlocked = { isAppLocked = false },
              )
            }

            AnimatedSplashOverlay(
              visible = showSplashOverlay,
              onFinished = { showSplashOverlay = false },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun WorkspaceShellScreen(
  viewModel: WorkspaceViewModel,
  onOpenNote: (String) -> Unit,
  onExitApp: () -> Unit,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val expandedCategoryIds by viewModel.expandedCategoryIds.collectAsStateWithLifecycle()
  val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
  val chatContextNoteId by viewModel.chatContextNoteId.collectAsStateWithLifecycle()
  val chatLoading by viewModel.chatLoading.collectAsStateWithLifecycle()
  val chatError by viewModel.chatError.collectAsStateWithLifecycle()
  val aiConfig by viewModel.aiConfig.collectAsStateWithLifecycle()
  val isTestingConnection by viewModel.isTestingConnection.collectAsStateWithLifecycle()
  val connectionTestResult by viewModel.connectionTestResult.collectAsStateWithLifecycle()
  val isRefreshingModels by viewModel.isRefreshingModels.collectAsStateWithLifecycle()
  val modelsRefreshMessage by viewModel.modelsRefreshMessage.collectAsStateWithLifecycle()
  val securitySettings by viewModel.securitySettings.collectAsStateWithLifecycle()
  val isBackupBusy by viewModel.isBackupBusy.collectAsStateWithLifecycle()
  val backupStatusMessage by viewModel.backupStatusMessage.collectAsStateWithLifecycle()
  val pendingBackupPreview by viewModel.pendingBackupPreview.collectAsStateWithLifecycle()
  val driveSyncStatus by viewModel.driveSyncStatus.collectAsStateWithLifecycle()
  val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
  val updateCheckResult by viewModel.updateCheckResult.collectAsStateWithLifecycle()

  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  var currentTab by remember { mutableStateOf(MainTab.HOME) }
  var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
  var categoryBackStack by remember { mutableStateOf<List<Long>>(emptyList()) }

  val importPdfLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
      if (uri != null) {
        scope.launch {
          val importedFile =
            withContext(Dispatchers.IO) {
              PdfDocumentHelper.importPdfFromUri(context, uri)
            }
          val displayTitle = resolvePdfDisplayTitle(context, uri)
          if (importedFile != null) {
            viewModel.createNoteWithPdf(
              title = displayTitle,
              pdfAbsolutePath = importedFile.absolutePath,
              categoryId = selectedCategoryId,
              onCreated = onOpenNote,
            )
          } else {
            snackbarHostState.showSnackbar("Could not import the selected PDF.")
          }
        }
      }
    }

  // Active Sheets / Dialogs
  var showCreateChoiceSheet by remember { mutableStateOf(false) }
  var showCreateNoteDialog by remember { mutableStateOf(false) }
  var createNoteInitialCategoryId by remember { mutableStateOf<Long?>(null) }
  var showCategoryEditor by remember { mutableStateOf(false) }
  var editingCategory by remember { mutableStateOf<CategoryItem?>(null) }
  var createCategoryParentId by remember { mutableStateOf<Long?>(null) }
  var movingCategory by remember { mutableStateOf<CategoryItem?>(null) }
  var pendingDeleteCategory by remember { mutableStateOf<Pair<CategoryItem, CategoryDeletionImpact>?>(null) }
  var pendingDeleteNote by remember { mutableStateOf<NoteItem?>(null) }
  var metadataNoteId by remember { mutableStateOf<String?>(null) }
  var lastBackPressMs by remember { mutableLongStateOf(0L) }

  fun openCategoryDetail(categoryId: Long) {
    if (selectedCategoryId == categoryId) return
    val current = selectedCategoryId
    if (current != null) {
      categoryBackStack = categoryBackStack + current
    }
    selectedCategoryId = categoryId
  }

  fun popCategoryDetail() {
    if (categoryBackStack.isNotEmpty()) {
      selectedCategoryId = categoryBackStack.last()
      categoryBackStack = categoryBackStack.dropLast(1)
    } else {
      selectedCategoryId = null
    }
  }

  fun requestDeleteCategory(category: CategoryItem) {
    scope.launch {
      val impact = viewModel.getCategoryDeletionImpact(category.id)
      pendingDeleteCategory = category to impact
    }
  }

  // Step-by-step Back Navigation: dialogs/sheets -> search -> category detail -> Home tab -> double-tap exit
  BackHandler {
    when {
      showCreateChoiceSheet -> showCreateChoiceSheet = false
      showCreateNoteDialog -> showCreateNoteDialog = false
      showCategoryEditor -> showCategoryEditor = false
      movingCategory != null -> movingCategory = null
      pendingDeleteCategory != null -> pendingDeleteCategory = null
      pendingDeleteNote != null -> pendingDeleteNote = null
      metadataNoteId != null -> metadataNoteId = null
      currentTab == MainTab.HOME && selectedCategoryId != null -> popCategoryDetail()
      currentTab == MainTab.HOME &&
        (uiState.searchQuery.isNotEmpty() || uiState.searchFilter != SearchFilter.ALL) -> {
        viewModel.clearSearch()
      }
      currentTab != MainTab.HOME -> currentTab = MainTab.HOME
      else -> {
        val now = System.currentTimeMillis()
        if (now - lastBackPressMs < 2_000L) {
          onExitApp()
        } else {
          lastBackPressMs = now
          scope.launch { snackbarHostState.showSnackbar("Press back again to exit NoteAI") }
        }
      }
    }
  }

  val showFab = currentTab == MainTab.HOME || currentTab == MainTab.NOTEBOOKS
  val visuals = LocalNoteAiVisuals.current

  NoteAiAmbientBackground(showAiGlow = currentTab == MainTab.AI_CHAT) {
    Scaffold(
      containerColor = Color.Transparent,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      floatingActionButton = {
        if (showFab) {
          FloatingActionButton(
            onClick = { showCreateChoiceSheet = true },
            shape = RoundedCornerShape(18.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 8.dp),
            modifier = Modifier.testTag("home_fab_add"),
          ) {
            Icon(imageVector = Icons.Rounded.Add, contentDescription = stringResource(R.string.home_empty_cta))
          }
        }
      },
      bottomBar = {
        Surface(
          color = visuals.bottomBarGlass,
          border = BorderStroke(1.dp, visuals.glassBorderTop.copy(alpha = 0.55f)),
          shadowElevation = 10.dp,
        ) {
          NavigationBar(
            containerColor = Color.Transparent,
            tonalElevation = 0.dp,
          ) {
            MainTab.entries.forEach { tab ->
              val selected = currentTab == tab
              val label = stringResource(tab.labelRes)
              val icon =
                when (tab) {
                  MainTab.HOME -> if (selected) Icons.Rounded.Home else Icons.Outlined.Home
                  MainTab.NOTEBOOKS -> if (selected) Icons.Rounded.LibraryBooks else Icons.Outlined.LibraryBooks
                  MainTab.AI_CHAT -> if (selected) Icons.Rounded.AutoAwesome else Icons.Outlined.AutoAwesome
                  MainTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
                }
              NavigationBarItem(
                selected = selected,
                onClick = {
                  if (tab == MainTab.HOME && currentTab == MainTab.HOME) {
                    selectedCategoryId = null
                    categoryBackStack = emptyList()
                  }
                  currentTab = tab
                },
                icon = { Icon(imageVector = icon, contentDescription = label) },
                label = { Text(label, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                  selectedIconColor = MaterialTheme.colorScheme.primary,
                  selectedTextColor = MaterialTheme.colorScheme.primary,
                  unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                ),
                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        when (currentTab) {
        MainTab.HOME -> {
          val activeCatId = selectedCategoryId
          if (activeCatId != null) {
            CategoryDetailScreen(
              categoryId = activeCatId,
              allCategories = uiState.categories,
              allNotes = uiState.notes,
              onNavigateBack = ::popCategoryDetail,
              onNavigateHome = {
                selectedCategoryId = null
                categoryBackStack = emptyList()
              },
              onOpenCategory = ::openCategoryDetail,
              onOpenNote = onOpenNote,
              onOpenNoteMetadata = { note -> metadataNoteId = note.id },
              onRequestDeleteNote = { note -> pendingDeleteNote = note },
              onToggleNotePin = { note -> viewModel.toggleNotePin(note.id, !note.isPinned) },
              onRequestCreateNoteHere = { catId ->
                createNoteInitialCategoryId = catId
                showCreateNoteDialog = true
              },
              onRequestCreateSubcategory = { parentId ->
                editingCategory = null
                createCategoryParentId = parentId
                showCategoryEditor = true
              },
              onRequestEditCategory = { cat ->
                editingCategory = cat
                createCategoryParentId = cat.parentId
                showCategoryEditor = true
              },
              onRequestMoveCategory = { cat -> movingCategory = cat },
              onToggleCategoryPin = { cat -> viewModel.toggleCategoryPin(cat.id, !cat.isPinned) },
              onRequestDeleteCategory = ::requestDeleteCategory,
            )
          } else {
            HomeDashboardScreen(
              uiState = uiState,
              expandedCategoryIds = expandedCategoryIds,
              onSearchQueryChange = viewModel::onSearchQueryChange,
              onSearchFilterChange = viewModel::onSearchFilterChange,
              onClearSearch = viewModel::clearSearch,
              onToggleCategoryExpanded = viewModel::toggleCategoryExpanded,
              onOpenCategory = ::openCategoryDetail,
              onOpenNote = onOpenNote,
              onOpenNoteMetadata = { note -> metadataNoteId = note.id },
              onRequestDeleteNote = { note -> pendingDeleteNote = note },
              onToggleNotePin = { note -> viewModel.toggleNotePin(note.id, !note.isPinned) },
              onRequestCreateSubcategory = { parentId ->
                editingCategory = null
                createCategoryParentId = parentId
                showCategoryEditor = true
              },
              onRequestEditCategory = { cat ->
                editingCategory = cat
                createCategoryParentId = cat.parentId
                showCategoryEditor = true
              },
              onRequestMoveCategory = { cat -> movingCategory = cat },
              onRequestDeleteCategory = ::requestDeleteCategory,
              onToggleCategoryPin = { cat -> viewModel.toggleCategoryPin(cat.id, !cat.isPinned) },
              onReorderPinned = viewModel::movePinnedEntry,
              onRequestCreateFirst = { showCreateChoiceSheet = true },
              onProfileClick = {
                scope.launch {
                  snackbarHostState.showSnackbar(
                    if (uiState.isCloudSyncEnabled) "Cloud sync active"
                    else "Saved privately on this device"
                  )
                }
              },
            )
          }
        }

        MainTab.NOTEBOOKS ->
          NotebooksScreen(
            notes = uiState.notes,
            tags = uiState.tags,
            onOpenNote = onOpenNote,
            onOpenNoteMetadata = { note -> metadataNoteId = note.id },
            onTogglePin = { note -> viewModel.toggleNotePin(note.id, !note.isPinned) },
            onRequestDeleteNote = { note -> pendingDeleteNote = note },
          )

        MainTab.AI_CHAT ->
          AiChatScreen(
            messages = chatMessages,
            notes = uiState.notes,
            selectedNoteId = chatContextNoteId,
            isAiConfigured = aiConfig.hasApiKey,
            activeModelName = aiConfig.chatModel,
            isLoading = chatLoading,
            errorMessage = chatError,
            categoryCount = uiState.categories.size,
            onSelectContextNote = viewModel::selectChatContext,
            onSendMessage = viewModel::sendChatPrompt,
            onClearChat = viewModel::clearActiveChat,
            onDismissError = viewModel::dismissChatError,
            onOpenSettings = { currentTab = MainTab.SETTINGS },
            onOpenNote = onOpenNote,
          )

        MainTab.SETTINGS ->
          SettingsScreen(
            themeMode = uiState.themeMode,
            themePreset = uiState.themePreset,
            fontPack = uiState.fontPack,
            appLanguageCode = uiState.appLanguageCode,
            defaultPaperTemplate = uiState.defaultPaperTemplate,
            noteCount = uiState.notes.size,
            categories = uiState.categories,
            tags = uiState.tags,
            linkCount = uiState.allLinks.size,
            aiConfig = aiConfig,
            isTestingConnection = isTestingConnection,
            connectionTestResult = connectionTestResult,
            isRefreshingModels = isRefreshingModels,
            modelsRefreshMessage = modelsRefreshMessage,
            securitySettings = securitySettings,
            driveSyncStatus = driveSyncStatus,
            isBackupBusy = isBackupBusy,
            backupStatusMessage = backupStatusMessage,
            pendingBackupPreview = pendingBackupPreview,
            isCheckingUpdate = isCheckingUpdate,
            updateCheckResult = updateCheckResult,
            onSaveApiKey = viewModel::saveApiKey,
            onClearApiKey = viewModel::clearApiKey,
            onTestConnection = viewModel::testAiConnection,
            onRefreshModels = viewModel::refreshAiModels,
            onFastModelChange = viewModel::setFastModel,
            onChatModelChange = viewModel::setChatModel,
            onResponseLanguageChange = viewModel::setResponseLanguage,
            onResetTokenUsage = viewModel::resetTokenUsage,
            onThemeModeChange = viewModel::setThemeMode,
            onThemePresetChange = viewModel::setThemePreset,
            onFontPackChange = viewModel::setFontPack,
            onAppLanguageChange = viewModel::setAppLanguage,
            onDefaultTemplateChange = viewModel::setDefaultPaperTemplate,
            onCreateCategory = {
              editingCategory = null
              createCategoryParentId = null
              showCategoryEditor = true
            },
            onEditCategory = { cat ->
              editingCategory = cat
              createCategoryParentId = cat.parentId
              showCategoryEditor = true
            },
            onDeleteCategory = ::requestDeleteCategory,
            onCreateTag = viewModel::createTag,
            onDeleteTag = { tag -> viewModel.deleteTag(tag.id) },
            onSetPin = viewModel::setAppLockPin,
            onVerifyPin = viewModel::verifyAppLockPin,
            onSetAppLockEnabled = viewModel::setAppLockEnabled,
            onDisableAndClearPin = viewModel::disableAndClearPin,
            onSetBiometricEnabled = viewModel::setBiometricEnabled,
            onExportBackupUri = { uri ->
              viewModel.exportBackupZip { context.contentResolver.openOutputStream(uri) }
            },
            onInspectBackupUri = { uri ->
              viewModel.inspectBackupZip { context.contentResolver.openInputStream(uri) }
            },
            onConfirmRestoreUri = { uri ->
              viewModel.confirmRestoreBackup { context.contentResolver.openInputStream(uri) }
            },
            onClearBackupPreview = viewModel::clearBackupPreview,
            onClearBackupStatus = viewModel::clearBackupStatus,
            onDriveSyncNow = viewModel::syncWithDrive,
            onCheckForUpdates = viewModel::checkForUpdates,
            onClearUpdateResult = viewModel::clearUpdateResult,
          )
        }
      }
    }
  }

  // ---- Sheets & Dialogs ----

  if (showCreateChoiceSheet) {
    CreateChoiceSheet(
      onDismiss = { showCreateChoiceSheet = false },
      onNewNote = {
        createNoteInitialCategoryId = selectedCategoryId
        showCreateNoteDialog = true
      },
      onNewCategory = {
        editingCategory = null
        createCategoryParentId = selectedCategoryId
        showCategoryEditor = true
      },
      onImportPdf = {
        importPdfLauncher.launch(arrayOf("application/pdf"))
      },
    )
  }

  if (showCreateNoteDialog) {
    CreateNoteDialog(
      categories = uiState.categories,
      existingTags = uiState.tags,
      initialCategoryId = createNoteInitialCategoryId,
      defaultTemplate = uiState.defaultPaperTemplate,
      onDismiss = { showCreateNoteDialog = false },
      onCreate = { title, template, categoryId, coverColor, tagNames ->
        showCreateNoteDialog = false
        viewModel.createNote(
          title = title,
          template = template,
          categoryId = categoryId,
          coverColor = coverColor,
          initialTagNames = tagNames,
          onCreated = onOpenNote,
        )
      },
    )
  }

  if (showCategoryEditor) {
    val existing = editingCategory
    val excludedIds =
      if (existing != null) {
        com.example.data.model.CategoryHierarchyHelper
          .collectSelfAndDescendantIds(existing.id, uiState.categories)
      } else {
        emptySet()
      }

    CategoryEditorDialog(
      title = if (existing == null) "New Category" else "Edit Category",
      initialName = existing?.name.orEmpty(),
      initialParentId = existing?.parentId ?: createCategoryParentId,
      initialColorHex = existing?.colorHex ?: "#1D3557",
      initialIconKey = existing?.icon ?: "folder",
      availableCategories = uiState.categories,
      excludedParentIds = excludedIds,
      allowParentSelection = true,
      confirmLabel = if (existing == null) "Create" else "Save",
      onDismiss = { showCategoryEditor = false },
      onConfirm = { name, parentId, colorHex, iconKey ->
        showCategoryEditor = false
        if (existing == null) {
          viewModel.createCategory(name, parentId, colorHex, iconKey)
        } else {
          viewModel.renameCategory(existing.id, name)
          viewModel.updateCategoryAppearance(existing.id, colorHex, iconKey)
          if (existing.parentId != parentId) {
            viewModel.moveCategory(existing.id, parentId)
          }
        }
      },
    )
  }

  movingCategory?.let { cat ->
    MoveCategoryDialog(
      category = cat,
      allCategories = uiState.categories,
      onDismiss = { movingCategory = null },
      onSelectParent = { newParentId ->
        viewModel.moveCategory(cat.id, newParentId)
        movingCategory = null
      },
    )
  }

  pendingDeleteCategory?.let { (cat, impact) ->
    DeleteCategoryDialog(
      categoryName = cat.name,
      impact = impact,
      onDismiss = { pendingDeleteCategory = null },
      onConfirmDelete = {
        viewModel.deleteCategory(cat.id)
        if (selectedCategoryId == cat.id) popCategoryDetail()
        pendingDeleteCategory = null
      },
    )
  }

  pendingDeleteNote?.let { note ->
    AlertDialog(
      onDismissRequest = { pendingDeleteNote = null },
      title = { Text("Delete note?") },
      text = {
        Text("\"${note.title}\" and its vector ink pages will be removed from this device.")
      },
      confirmButton = {
        TextButton(
          onClick = {
            viewModel.deleteNote(note.id)
            pendingDeleteNote = null
          },
          modifier = Modifier.testTag("confirm_delete_note_button"),
        ) {
          Text("Delete", color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteNote = null }) {
          Text("Cancel")
        }
      },
    )
  }

  val activeMetaNote = metadataNoteId?.let { id -> uiState.notes.firstOrNull { it.id == id } }
  if (activeMetaNote != null) {
    val outgoing = uiState.allLinks.filter { it.sourceNoteId == activeMetaNote.id }
    val backlinks = uiState.allLinks.filter { it.targetNoteId == activeMetaNote.id }
    NoteMetadataSheet(
      note = activeMetaNote,
      allNotes = uiState.notes,
      allCategories = uiState.categories,
      allTags = uiState.tags,
      outgoingLinks = outgoing,
      backlinks = backlinks,
      onRename = { viewModel.renameNote(activeMetaNote.id, it) },
      onSelectCategory = { viewModel.updateNoteCategory(activeMetaNote.id, it) },
      onSelectCoverColor = { viewModel.updateNoteCoverColor(activeMetaNote.id, it) },
      onTogglePin = { viewModel.toggleNotePin(activeMetaNote.id, it) },
      onAttachTag = { viewModel.attachTag(activeMetaNote.id, it) },
      onDetachTag = { viewModel.detachTag(activeMetaNote.id, it) },
      onAddLink = { targetId -> viewModel.addNoteLink(activeMetaNote.id, targetId) },
      onRemoveLink = { targetId -> viewModel.removeNoteLink(activeMetaNote.id, targetId) },
      onNavigateToNote = onOpenNote,
      onDismiss = { metadataNoteId = null },
    )
  }
}

private fun resolvePdfDisplayTitle(context: android.content.Context, uri: Uri): String {
  return try {
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
      ?.use { cursor ->
        if (cursor.moveToFirst()) {
          val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          if (idx >= 0) {
            val raw = cursor.getString(idx).orEmpty().trim()
            if (raw.isNotEmpty()) {
              return raw.removeSuffix(".pdf").removeSuffix(".PDF").ifBlank { "Imported PDF" }
            }
          }
        }
      }
    "Imported PDF"
  } catch (_: Exception) {
    "Imported PDF"
  }
}

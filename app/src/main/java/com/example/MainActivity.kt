package com.example

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.WindowCompat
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
import com.example.data.model.AppTextScale
import com.example.data.model.AppThemeMode
import com.example.data.model.CategoryDeletionImpact
import com.example.data.model.CategoryItem
import com.example.data.model.NoteItem
import com.example.data.model.PaperTemplate
import com.example.data.model.SearchFilter
import com.example.data.model.StickyNoteColor
import com.example.data.reminders.ReminderScheduler
import com.example.data.sync.DriveSyncStatus
import com.example.data.update.GitHubUpdateChecker
import com.example.data.update.UpdateCheckResult
import com.example.widget.StickyNoteWidgetProvider
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.example.ui.aichat.AiChatScreen
import com.example.ui.canvas.DrawingCanvasScreen
import com.example.ui.canvas.DrawingViewModel
import com.example.ui.canvas.LocalTextureStore
import com.example.ui.study.StudyKitSheet
import com.example.ui.study.StudyToolKind
import com.example.ui.widgets.WidgetContracts
import com.example.ui.widgets.WidgetPrivacyFilter
import com.example.ui.category.CategoryDetailScreen
import com.example.ui.components.AnimatedSplashOverlay
import com.example.ui.components.CategoryEditorDialog
import com.example.ui.components.CreateSpeedDialOverlay
import com.example.ui.components.DeleteCategoryDialog
import com.example.ui.components.MoveCategoryDialog
import com.example.ui.components.NoteAiAmbientBackground
import com.example.ui.components.NoteMetadataSheet
import com.example.ui.components.UpdateAvailableDialog
import com.example.ui.home.CreateNoteDialog
import com.example.ui.home.HomeDashboardScreen
import com.example.ui.home.WorkspaceViewModel
import com.example.ui.notebooks.NotebooksScreen
import com.example.data.model.CreationMode
import com.example.data.model.NoteType
import com.example.data.model.RichPageJsonHelper
import com.example.ui.richpage.RichPageEditorScreen
import com.example.ui.richpage.RichPageViewModel
import com.example.ui.security.AppLockScreen
import com.example.ui.security.SecretVaultScreen
import com.example.ui.security.VerifyPinDialog
import com.example.ui.settings.SettingsScreen
import com.example.ui.sticky.StickyNotesStandaloneScreen
import com.example.ui.theme.FontPack
import com.example.ui.theme.LocalNoteAiVisuals
import com.example.ui.theme.NoteAiTheme
import com.example.ui.theme.NotebookThemePreset
import com.example.ui.trash.RecycleBinScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

@Serializable
data object WorkspaceRoute

@Serializable
data class DrawingCanvasRoute(
  val noteId: String,
  val startInEditMode: Boolean = false,
  val startInTextMode: Boolean = false,
  val startInAudioSheet: Boolean = false,
)

@Serializable
data class RichPageEditorRoute(
  val noteId: String,
  val startInEditMode: Boolean = false,
)

private enum class MainTab(@StringRes val labelRes: Int) {
  HOME(R.string.nav_home),
  NOTEBOOKS(R.string.nav_notebooks),
  AI_CHAT(R.string.nav_ai_chat),
  SETTINGS(R.string.nav_settings),
}

class MainActivity : AppCompatActivity() {
  private val widgetIntentFlow = kotlinx.coroutines.flow.MutableStateFlow<Pair<Long, Intent>?>(null)

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    widgetIntentFlow.value = System.nanoTime() to intent
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    installSplashScreen()
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    intent?.let { widgetIntentFlow.value = System.nanoTime() to it }

    val appContainer = (application as NoteAiApplication).container

    setContent {
      val themeMode by appContainer.preferencesRepository.themeMode
        .collectAsStateWithLifecycle(initialValue = AppThemeMode.SYSTEM)
      val themePreset by appContainer.preferencesRepository.themePreset
        .collectAsStateWithLifecycle(initialValue = NotebookThemePreset.MIDNIGHT_GLASS)
      val fontPack by appContainer.preferencesRepository.fontPack
        .collectAsStateWithLifecycle(initialValue = FontPack.MODERN_SANS)
      val uiTextScale by appContainer.preferencesRepository.uiTextScale
        .collectAsStateWithLifecycle(initialValue = AppTextScale.NORMAL)
      val appLanguageCode by appContainer.preferencesRepository.appLanguageCode
        .collectAsStateWithLifecycle(initialValue = "en")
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

      val view = LocalView.current
      SideEffect {
        enableEdgeToEdge(
          statusBarStyle =
            if (darkTheme) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
          navigationBarStyle =
            if (darkTheme) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
            else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        val insetsController = WindowCompat.getInsetsController(window, view)
        insetsController.isAppearanceLightStatusBars = !darkTheme
        insetsController.isAppearanceLightNavigationBars = !darkTheme
      }

      NoteAiTheme(
        darkTheme = darkTheme,
        themePreset = themePreset,
        fontPack = fontPack,
        textScale = uiTextScale,
        languageCode = appLanguageCode,
      ) {
        val resolvedLayoutDirection =
          if (com.example.data.model.AppLanguage.fromCode(appLanguageCode).isRtl) {
            androidx.compose.ui.unit.LayoutDirection.Rtl
          } else {
            androidx.compose.ui.unit.LayoutDirection.Ltr
          }
        CompositionLocalProvider(
          LocalTextureStore provides appContainer.textureBitmapStore,
          androidx.compose.ui.platform.LocalLayoutDirection provides resolvedLayoutDirection,
        ) {
          val navController = rememberNavController()
          val incomingWidgetEvent by widgetIntentFlow.collectAsStateWithLifecycle()
          var pendingWorkspaceSignal by remember { mutableStateOf<Triple<Long, String, String?>?>(null) }

          val rootScope = androidx.compose.runtime.rememberCoroutineScope()
          fun navigateToNoteSmart(
            noteId: String,
            startInEditMode: Boolean,
            startInTextMode: Boolean = false,
            startInAudioSheet: Boolean = false,
          ) {
            if (noteId.isBlank()) return
            rootScope.launch {
              val target = runCatching {
                withContext(Dispatchers.IO) {
                  appContainer.noteRepository.getNoteById(noteId)
                }
              }.getOrNull() ?: return@launch
              if (target.isTrashed) return@launch
              runCatching {
                if (target.isRichPage) {
                  navController.navigate(RichPageEditorRoute(noteId = noteId, startInEditMode = startInEditMode))
                } else {
                  navController.navigate(
                    DrawingCanvasRoute(
                      noteId = noteId,
                      startInEditMode = startInEditMode,
                      startInTextMode = startInTextMode,
                      startInAudioSheet = startInAudioSheet,
                    )
                  )
                }
              }
            }
          }

          fun openNoteSafelyFromWidget(noteId: String) {
            rootScope.launch {
              val allowed = withContext(Dispatchers.IO) {
                val db = appContainer.database
                val cats = db.categoryDao().getAllCategories()
                val entity = db.noteDao().getNoteById(noteId)
                WidgetPrivacyFilter.isNoteVisible(entity, cats)
              }
              if (allowed) {
                navigateToNoteSmart(noteId, startInEditMode = false)
              }
            }
          }

          LaunchedEffect(incomingWidgetEvent) {
            val event = incomingWidgetEvent ?: return@LaunchedEffect
            val nonce = event.first
            val srcIntent = event.second
            val action = srcIntent.getStringExtra(WidgetContracts.EXTRA_WIDGET_ACTION)
            val noteId = srcIntent.getStringExtra(WidgetContracts.EXTRA_OPEN_NOTE_ID)
            val stickyId = srcIntent.getStringExtra(WidgetContracts.EXTRA_OPEN_STICKY_ID)
              ?: srcIntent.getStringExtra(StickyNoteWidgetProvider.EXTRA_OPEN_STICKY_ID)
            val openStickyBoard =
              srcIntent.getBooleanExtra(StickyNoteWidgetProvider.EXTRA_OPEN_STICKY_BOARD, false)

            when {
              action == WidgetContracts.ACTION_NEW_SIMPLE_NOTE -> {
                val created = withContext(Dispatchers.IO) {
                  appContainer.noteRepository.createNote(
                    title = "Untitled Note",
                    template = com.example.data.model.PaperTemplate.BLANK,
                    noteType = com.example.data.model.NoteType.STANDARD,
                  )
                }
                navigateToNoteSmart(created.id, startInEditMode = true, startInTextMode = true)
              }
              action == WidgetContracts.ACTION_NEW_RICH_PAGE -> {
                val created = withContext(Dispatchers.IO) {
                  appContainer.noteRepository.createNote(
                    title = "Untitled Page",
                    template = com.example.data.model.PaperTemplate.BLANK,
                    noteType = com.example.data.model.NoteType.RICH_PAGE,
                  )
                }
                navigateToNoteSmart(created.id, startInEditMode = true)
              }
              action == WidgetContracts.ACTION_NEW_INK_CANVAS -> {
                val created = withContext(Dispatchers.IO) {
                  appContainer.noteRepository.createNote(
                    title = "Ink Sketch",
                    template = com.example.data.model.PaperTemplate.DOT_GRID,
                    noteType = com.example.data.model.NoteType.STANDARD,
                  )
                }
                navigateToNoteSmart(created.id, startInEditMode = true)
              }
              action == WidgetContracts.ACTION_VOICE_NOTE -> {
                val created = withContext(Dispatchers.IO) {
                  appContainer.noteRepository.createNote(
                    title = "Voice Note",
                    template = com.example.data.model.PaperTemplate.BLANK,
                    noteType = com.example.data.model.NoteType.STANDARD,
                  )
                }
                navigateToNoteSmart(
                  created.id,
                  startInEditMode = true,
                  startInTextMode = true,
                  startInAudioSheet = true,
                )
              }
              action == WidgetContracts.ACTION_SCAN_NOTE ||
                action == WidgetContracts.ACTION_OPEN_FLASHCARDS ||
                action == WidgetContracts.ACTION_OPEN_SEARCH ||
                action == WidgetContracts.ACTION_OPEN_ASSISTANT -> {
                navController.popBackStack(WorkspaceRoute, inclusive = false)
                pendingWorkspaceSignal = Triple(nonce, action, null)
              }
              action == WidgetContracts.ACTION_OPEN_STICKY || openStickyBoard -> {
                val safeStickyId =
                  if (!stickyId.isNullOrBlank()) {
                    withContext(Dispatchers.IO) {
                      val st = appContainer.database.stickyNoteDao().getById(stickyId)
                      if (st != null && !st.isLocked && !st.isTrashed) st.id else null
                    }
                  } else {
                    null
                  }
                navController.popBackStack(WorkspaceRoute, inclusive = false)
                pendingWorkspaceSignal = Triple(nonce, WidgetContracts.ACTION_OPEN_STICKY, safeStickyId)
              }
              !noteId.isNullOrBlank() -> {
                openNoteSafelyFromWidget(noteId)
              }
            }
            if (action != null || !noteId.isNullOrBlank() || openStickyBoard) {
              srcIntent.removeExtra(WidgetContracts.EXTRA_WIDGET_ACTION)
              srcIntent.removeExtra(WidgetContracts.EXTRA_OPEN_NOTE_ID)
              srcIntent.removeExtra(WidgetContracts.EXTRA_OPEN_STICKY_ID)
              srcIntent.removeExtra(StickyNoteWidgetProvider.EXTRA_OPEN_STICKY_BOARD)
              srcIntent.removeExtra(StickyNoteWidgetProvider.EXTRA_OPEN_STICKY_ID)
              widgetIntentFlow.value = null
            }
          }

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
                        onStickyNotesChanged = {
                          StickyNoteWidgetProvider.refreshAll(applicationContext)
                        },
                      )
                  )

                WorkspaceShellScreen(
                  viewModel = workspaceViewModel,
                  widgetSignal = pendingWorkspaceSignal,
                  onConsumeWidgetSignal = { pendingWorkspaceSignal = null },
                  aiConfigStorage = appContainer.aiConfigStorage,
                  geminiApiClient = appContainer.geminiApiClient,
                  noteRepository = appContainer.noteRepository,
                  onOpenNote = { noteId -> navigateToNoteSmart(noteId, startInEditMode = false) },
                  onOpenNewNote = { noteId -> navigateToNoteSmart(noteId, startInEditMode = true) },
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
                        startInEditMode = route.startInEditMode,
                        startInTextMode = route.startInTextMode,
                        startInAudioSheet = route.startInAudioSheet,
                      ),
                  )
                DrawingCanvasScreen(
                  viewModel = drawingViewModel,
                  onNavigateBack = { navController.popBackStack() },
                  onNavigateToNote = { linkedNoteId ->
                    navigateToNoteSmart(linkedNoteId, startInEditMode = false)
                  },
                  aiConfigStorage = appContainer.aiConfigStorage,
                  geminiApiClient = appContainer.geminiApiClient,
                  noteRepository = appContainer.noteRepository,
                )
              }

              composable<RichPageEditorRoute> { backStackEntry ->
                val route: RichPageEditorRoute = backStackEntry.toRoute()
                val richPageViewModel: RichPageViewModel =
                  viewModel(
                    key = "richpage_${route.noteId}",
                    factory =
                      RichPageViewModel.Factory(
                        noteId = route.noteId,
                        noteRepository = appContainer.noteRepository,
                        geminiAiService = appContainer.geminiAiService,
                        startInEditMode = route.startInEditMode,
                        preferredLanguageName = com.example.data.model.AppLanguage.fromCode(appLanguageCode).aiLanguageLabel,
                      ),
                  )
                RichPageEditorScreen(
                  viewModel = richPageViewModel,
                  onNavigateBack = { navController.popBackStack() },
                  onNavigateToNote = { linkedNoteId ->
                    navigateToNoteSmart(linkedNoteId, startInEditMode = false)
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
  widgetSignal: Triple<Long, String, String?>? = null,
  onConsumeWidgetSignal: () -> Unit = {},
  aiConfigStorage: com.example.data.local.AiConfigStorage? = null,
  geminiApiClient: com.example.data.remote.GeminiApiClient? = null,
  noteRepository: com.example.data.repository.NoteRepository? = null,
  onOpenNote: (String) -> Unit,
  onOpenNewNote: (String) -> Unit = onOpenNote,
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
  val pendingDriveRestorePreview by viewModel.pendingDriveRestorePreview.collectAsStateWithLifecycle()
  val driveConsentIntent by viewModel.driveConsentIntent.collectAsStateWithLifecycle()
  val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
  val autoCheckUpdates by viewModel.autoCheckUpdates.collectAsStateWithLifecycle()
  val updateCheckResult by viewModel.updateCheckResult.collectAsStateWithLifecycle()
  val isDownloadingUpdate by viewModel.isDownloadingUpdate.collectAsStateWithLifecycle()
  val updateDownloadProgress by viewModel.updateDownloadProgress.collectAsStateWithLifecycle()
  val updateDownloadError by viewModel.updateDownloadError.collectAsStateWithLifecycle()
  val downloadedApkFile by viewModel.downloadedApkFile.collectAsStateWithLifecycle()

  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  var currentTab by remember { mutableStateOf(MainTab.HOME) }
  var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
  var categoryBackStack by remember { mutableStateOf<List<Long>>(emptyList()) }

  // Google Sign-In launcher for Drive AppData backup/sync
  val driveSignInLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
      viewModel.handleDriveSignInResult(result.data)
    }

  // OAuth incremental consent recovery launcher (if Google Play Services asks for Drive scope consent)
  val driveConsentLauncher =
    rememberLauncherForActivityResult(
      contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
      if (result.resultCode == Activity.RESULT_OK) {
        scope.launch {
          snackbarHostState.showSnackbar("Google Drive permission approved. Tap Sync Now or Restore to continue.")
        }
      }
    }

  LaunchedEffect(driveConsentIntent) {
    val intent = driveConsentIntent
    if (intent != null) {
      viewModel.consumeDriveConsentIntent()
      runCatching { driveConsentLauncher.launch(intent) }
    }
  }

  // Optional startup release check (silent unless a newer release is available)
  LaunchedEffect(Unit) {
    viewModel.maybeCheckForUpdatesOnStartup()
  }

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
              onCreated = onOpenNewNote,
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
  var showStudyKitSheet by remember { mutableStateOf(false) }
  var studyKitInitialTool by remember { mutableStateOf(StudyToolKind.HUB) }
  var createNoteInitialCategoryId by remember { mutableStateOf<Long?>(null) }
  var createNoteInitialMode by remember { mutableStateOf(CreationMode.SIMPLE_NOTE) }
  var showCategoryEditor by remember { mutableStateOf(false) }
  var editingCategory by remember { mutableStateOf<CategoryItem?>(null) }
  var createCategoryParentId by remember { mutableStateOf<Long?>(null) }
  var movingCategory by remember { mutableStateOf<CategoryItem?>(null) }
  var pendingDeleteCategory by remember { mutableStateOf<Pair<CategoryItem, CategoryDeletionImpact>?>(null) }
  var pendingDeleteNote by remember { mutableStateOf<NoteItem?>(null) }
  var metadataNoteId by remember { mutableStateOf<String?>(null) }
  var showAccountSheet by remember { mutableStateOf(false) }
  var showRecycleBin by remember { mutableStateOf(false) }
  var showSecretVault by remember { mutableStateOf(false) }
  var showStickyOverlay by remember { mutableStateOf(false) }
  var deepLinkStickyId by remember { mutableStateOf<String?>(null) }
  var pendingUnlockNote by remember { mutableStateOf<NoteItem?>(null) }
  var lastBackPressMs by remember { mutableLongStateOf(0L) }

  LaunchedEffect(widgetSignal) {
    val signal = widgetSignal ?: return@LaunchedEffect
    when (signal.second) {
      WidgetContracts.ACTION_OPEN_SEARCH -> {
        currentTab = MainTab.HOME
        showStickyOverlay = false
      }
      WidgetContracts.ACTION_OPEN_ASSISTANT -> {
        currentTab = MainTab.AI_CHAT
        showStickyOverlay = false
      }
      WidgetContracts.ACTION_SCAN_NOTE -> {
        currentTab = MainTab.AI_CHAT
        showStickyOverlay = false
        studyKitInitialTool = StudyToolKind.HANDWRITTEN_SCAN
        showStudyKitSheet = true
      }
      WidgetContracts.ACTION_OPEN_FLASHCARDS -> {
        currentTab = MainTab.AI_CHAT
        showStickyOverlay = false
        studyKitInitialTool = StudyToolKind.FLASHCARDS
        showStudyKitSheet = true
      }
      WidgetContracts.ACTION_OPEN_STICKY -> {
        deepLinkStickyId = signal.third
        showStickyOverlay = true
      }
    }
    onConsumeWidgetSignal()
  }

  fun notifyMovedToVault() {
    scope.launch {
      val res = snackbarHostState.showSnackbar(
        message = context.getString(R.string.vault_moved_snackbar),
        actionLabel = context.getString(R.string.vault_open_action),
      )
      if (res == androidx.compose.material3.SnackbarResult.ActionPerformed) {
        showSecretVault = true
      }
    }
  }

  fun openNoteWithLockCheck(noteId: String) {
    val target = uiState.allNotes.firstOrNull { it.id == noteId }
    val parentLocked =
      target?.categoryId?.let { cid ->
        uiState.allCategories.firstOrNull { it.id == cid }?.isLocked == true
      } == true
    if (target != null && (target.isLocked || parentLocked) && securitySettings.hasPin) {
      pendingUnlockNote = target
    } else {
      onOpenNote(noteId)
    }
  }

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
      pendingUnlockNote != null -> pendingUnlockNote = null
      showSecretVault -> showSecretVault = false
      showRecycleBin -> showRecycleBin = false
      showStickyOverlay -> showStickyOverlay = false
      showAccountSheet -> showAccountSheet = false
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
  val haptics = LocalHapticFeedback.current
  val fabCyan = Color(0xFF0EA5E9)
  val fabBlue = Color(0xFF2563EB)
  val fabViolet = Color(0xFF7C3AED)
  val activeNavCyan = if (visuals.isDark) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary
  val fabRotation by animateFloatAsState(
    targetValue = if (showCreateChoiceSheet) 45f else 0f,
    animationSpec =
      spring(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessMediumLow,
      ),
    label = "fab_plus_to_close_rotation",
  )

  NoteAiAmbientBackground(showAiGlow = currentTab == MainTab.AI_CHAT) {
    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
      containerColor = Color.Transparent,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        Surface(
          color = visuals.bottomBarGlass,
          shadowElevation = 12.dp,
        ) {
          Column {
            HorizontalDivider(
              thickness = 0.8.dp,
              color =
                if (visuals.isDark) Color(0xFF38BDF8).copy(alpha = 0.18f)
                else visuals.glassBorderBottom,
            )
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
                  icon = {
                    Icon(
                      imageVector = icon,
                      contentDescription = label,
                      modifier =
                        if (selected && visuals.isDark) {
                          Modifier.shadow(
                            elevation = 8.dp,
                            shape = CircleShape,
                            ambientColor = activeNavCyan,
                            spotColor = activeNavCyan,
                          )
                        } else Modifier,
                    )
                  },
                  label = {
                    Text(
                      text = label,
                      maxLines = 1,
                      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    )
                  },
                  colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = activeNavCyan,
                    selectedTextColor = activeNavCyan,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    indicatorColor =
                      if (visuals.isDark) Color(0xFF0EA5E9).copy(alpha = 0.22f)
                      else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                  ),
                  modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                )
              }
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
              onOpenNote = ::openNoteWithLockCheck,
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
              onLockHideCategory = { cat ->
                viewModel.updateCategoryLocked(cat.id, true)
                popCategoryDetail()
                notifyMovedToVault()
              },
              onLockHideNote = { note ->
                viewModel.updateNoteLocked(note.id, true)
                notifyMovedToVault()
              },
              onRequestDeleteCategory = ::requestDeleteCategory,
            )
          } else {
            HomeDashboardScreen(
              uiState = uiState,
              driveSyncStatus = driveSyncStatus,
              expandedCategoryIds = expandedCategoryIds,
              onSearchQueryChange = viewModel::onSearchQueryChange,
              onSearchFilterChange = viewModel::onSearchFilterChange,
              onClearSearch = viewModel::clearSearch,
              onToggleCategoryExpanded = viewModel::toggleCategoryExpanded,
              onOpenCategory = ::openCategoryDetail,
              onOpenNote = ::openNoteWithLockCheck,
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
              onLockHideNote = { note ->
                viewModel.updateNoteLocked(note.id, true)
                notifyMovedToVault()
              },
              onLockHideCategory = { cat ->
                viewModel.updateCategoryLocked(cat.id, true)
                notifyMovedToVault()
              },
              onReorderPinned = viewModel::movePinnedEntry,
              onQuickInkSketch = {
                viewModel.createNote(
                  title = "Ink Sketch",
                  template = PaperTemplate.DOT_GRID,
                  categoryId = null,
                  coverColor = "#0EA5E9",
                  onCreated = onOpenNewNote,
                )
              },
              onQuickAiNote = {
                viewModel.createNote(
                  title = "AI Brainstorm",
                  template = PaperTemplate.RULED,
                  categoryId = null,
                  coverColor = "#7C3AED",
                  onCreated = onOpenNewNote,
                )
              },
              onQuickNewCategory = {
                editingCategory = null
                createCategoryParentId = null
                showCategoryEditor = true
              },
              onQuickTextNote = {
                createNoteInitialCategoryId = null
                showCreateNoteDialog = true
              },
              onOpenStickyNotes = { showStickyOverlay = true },
              onOpenRecycleBin = { showRecycleBin = true },
              onRemoveCustomTag = viewModel::removeCustomTag,
              onCloudSyncClick = {
                if (driveSyncStatus.isConnected) {
                  viewModel.syncWithDrive()
                  scope.launch {
                    snackbarHostState.showSnackbar("Syncing notes to Google Drive…")
                  }
                } else {
                  showAccountSheet = true
                }
              },
              onProfileClick = { showAccountSheet = true },
            )
          }
        }

        MainTab.NOTEBOOKS ->
          NotebooksScreen(
            notes = uiState.notes,
            tags = uiState.tags,
            customTags = uiState.customTags,
            stickyNotes = uiState.stickyNotes,
            trashCount = uiState.trashCount,
            onOpenNote = ::openNoteWithLockCheck,
            onOpenNoteMetadata = { note -> metadataNoteId = note.id },
            onTogglePin = { note -> viewModel.toggleNotePin(note.id, !note.isPinned) },
            onRequestDeleteNote = { note -> pendingDeleteNote = note },
            onOpenRecycleBin = { showRecycleBin = true },
            onRemoveCustomTag = viewModel::removeCustomTag,
            onCreateSticky = { color ->
              viewModel.createStickyNote(
                title = "",
                content = "",
                color = color,
                onCreated = { createdId -> deepLinkStickyId = createdId },
              )
            },
            initialEditStickyId = deepLinkStickyId,
            onInitialEditConsumed = { deepLinkStickyId = null },
            onSaveSticky = { sticky ->
              viewModel.updateStickyNote(
                id = sticky.id,
                title = sticky.title,
                content = sticky.content,
                color = sticky.color,
                checklistJson = sticky.checklistJson,
                isPinned = sticky.isPinned,
                isWidgetPinned = sticky.isWidgetPinned,
              )
            },
            onChangeStickyColor = { id, color -> viewModel.updateStickyColor(id, color) },
            onToggleStickyPin = { sticky -> viewModel.toggleStickyPin(sticky.id, !sticky.isPinned) },
            onToggleStickyWidgetPin = { sticky ->
              viewModel.toggleStickyWidgetPin(sticky.id, !sticky.isWidgetPinned)
            },
            onMoveSticky = { from, to ->
              val item = uiState.stickyNotes.getOrNull(from)
              if (item != null) viewModel.moveSticky(item.id, to - from)
            },
            onSetStickyReminder = { sticky, ts ->
              viewModel.updateStickyReminder(sticky.id, ts)
              if (ts != null) {
                ReminderScheduler.scheduleReminder(
                  context = context,
                  targetId = sticky.id,
                  targetType = "sticky",
                  title = sticky.title.ifBlank { "Sticky Note" },
                  body = sticky.content.take(120),
                  triggerAtMs = ts,
                )
              } else {
                ReminderScheduler.cancelReminder(context, sticky.id, "sticky")
              }
            },
            onDeleteStickyToTrash = { sticky ->
              viewModel.moveStickyToTrash(sticky.id)
              scope.launch { snackbarHostState.showSnackbar("Sticky note moved to Recycle Bin") }
            },
            onLockHideNote = { note ->
              viewModel.updateNoteLocked(note.id, true)
              notifyMovedToVault()
            },
            onLockHideSticky = { sticky ->
              viewModel.toggleStickyLocked(sticky.id, true)
              notifyMovedToVault()
            },
          )

        MainTab.AI_CHAT -> {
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
            onOpenStudyKit =
              if (aiConfigStorage != null && geminiApiClient != null && noteRepository != null) {
                {
                  studyKitInitialTool = StudyToolKind.HUB
                  showStudyKitSheet = true
                }
              } else {
                null
              },
          )

          if (showStudyKitSheet && aiConfigStorage != null && geminiApiClient != null && noteRepository != null) {
            val focusedNote =
              chatContextNoteId?.let { id -> uiState.notes.firstOrNull { it.id == id && !it.isLocked } }
            val focusedContext =
              buildString {
                if (focusedNote != null) {
                  if (focusedNote.bodyText.isNotBlank()) append(focusedNote.bodyText.trim())
                  if (focusedNote.ocrText.isNotBlank()) {
                    if (isNotEmpty()) append("\n\n")
                    append(focusedNote.ocrText.trim())
                  }
                }
              }
            StudyKitSheet(
              noteTitle = focusedNote?.title.orEmpty(),
              noteContextText = focusedContext,
              appLanguageCode = uiState.appLanguageCode,
              aiConfigStorage = aiConfigStorage,
              geminiApiClient = geminiApiClient,
              noteRepository = noteRepository,
              initialTool = studyKitInitialTool,
              isLockedContext = focusedNote?.isLocked ?: false,
              sourceNoteId = focusedNote?.id.orEmpty(),
              onOpenCreatedNote = onOpenNewNote,
              onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
              onDismiss = {
                showStudyKitSheet = false
                studyKitInitialTool = StudyToolKind.HUB
              },
            )
          }
        }

        MainTab.SETTINGS ->
          SettingsScreen(
            themeMode = uiState.themeMode,
            themePreset = uiState.themePreset,
            fontPack = uiState.fontPack,
            uiTextScale = uiState.uiTextScale,
            appLanguageCode = uiState.appLanguageCode,
            defaultPaperTemplate = uiState.defaultPaperTemplate,
            noteCount = uiState.notes.size,
            trashCount = uiState.trashCount,
            vaultItemCount = uiState.vaultItemCount,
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
            pendingDriveRestorePreview = pendingDriveRestorePreview,
            isCheckingUpdate = isCheckingUpdate,
            autoCheckUpdates = autoCheckUpdates,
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
            onUiTextScaleChange = viewModel::setUiTextScale,
            onAppLanguageChange = viewModel::setAppLanguage,
            onDefaultTemplateChange = viewModel::setDefaultPaperTemplate,
            onOpenRecycleBin = { showRecycleBin = true },
            onOpenSecretVault = { showSecretVault = true },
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
            onDriveConnectClick = {
              runCatching { driveSignInLauncher.launch(viewModel.getDriveSignInIntent()) }
                .onFailure {
                  scope.launch {
                    snackbarHostState.showSnackbar("Google Play Services sign-in is unavailable on this device.")
                  }
                }
            },
            onDriveSyncNow = viewModel::syncWithDrive,
            onDriveRestoreClick = viewModel::prepareDriveRestore,
            onDriveDisconnectClick = viewModel::disconnectDrive,
            onConfirmDriveRestore = viewModel::confirmDriveRestore,
            onCancelDriveRestore = viewModel::cancelDriveRestore,
            onClearDriveMessage = viewModel::clearDriveMessage,
            onToggleAutoCheckUpdates = viewModel::setAutoCheckUpdates,
            onCheckForUpdates = { viewModel.checkForUpdates(silentIfUpToDate = false) },
            onClearUpdateResult = viewModel::clearUpdateResult,
          )
        }
      }
    }

    // Floating Glassmorphic Morphing Speed Dial Overlay (above Scaffold & BottomBar)
    CreateSpeedDialOverlay(
      visible = showFab && showCreateChoiceSheet,
      onDismiss = { showCreateChoiceSheet = false },
      onNewNote = {
        createNoteInitialCategoryId = selectedCategoryId
        createNoteInitialMode = CreationMode.SIMPLE_NOTE
        showCreateNoteDialog = true
      },
      onNewInkCanvas = {
        createNoteInitialCategoryId = selectedCategoryId
        createNoteInitialMode = CreationMode.INK_CANVAS
        showCreateNoteDialog = true
      },
      onNewRichPage = {
        createNoteInitialCategoryId = selectedCategoryId
        createNoteInitialMode = CreationMode.RICH_PAGE
        showCreateNoteDialog = true
      },
      onImportPdf = {
        importPdfLauncher.launch(arrayOf("application/pdf"))
      },
      onNewCategory = {
        editingCategory = null
        createCategoryParentId = selectedCategoryId
        showCategoryEditor = true
      },
    )

    // Floating Action Buttons rendered above the speed-dial scrim so '+' morphs cleanly into '×'
    if (showFab) {
      Row(
        modifier =
          Modifier
            .align(Alignment.BottomEnd)
            .navigationBarsPadding()
            .padding(end = 16.dp, bottom = 96.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        // Primary Extended Pill FAB: "+ New Note" morphs into "×" with bouncy spring
        Surface(
          modifier =
            Modifier
              .height(54.dp)
              .shadow(
                elevation = 14.dp,
                shape = RoundedCornerShape(28.dp),
                ambientColor = fabCyan.copy(alpha = 0.55f),
                spotColor = fabViolet.copy(alpha = 0.55f),
              )
              .clip(RoundedCornerShape(28.dp))
              .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                showCreateChoiceSheet = !showCreateChoiceSheet
              }
              .testTag("home_fab_add"),
          shape = RoundedCornerShape(28.dp),
          color = Color.Transparent,
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
        ) {
          Row(
            modifier =
              Modifier
                .background(Brush.horizontalGradient(listOf(fabCyan, fabBlue, fabViolet)))
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = if (showCreateChoiceSheet) stringResource(R.string.action_close) else null,
              tint = Color.White,
              modifier = Modifier.size(22.dp).rotate(fabRotation),
            )
            Text(
              text =
                if (showCreateChoiceSheet) stringResource(R.string.action_close)
                else stringResource(R.string.fab_new_note),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = Color.White,
            )
          }
        }

        // Secondary Circular FAB: Sparkle AI Chat launcher
        Surface(
          modifier =
            Modifier
              .size(54.dp)
              .shadow(
                elevation = 12.dp,
                shape = CircleShape,
                ambientColor = fabViolet.copy(alpha = 0.45f),
                spotColor = fabCyan.copy(alpha = 0.40f),
              )
              .clip(CircleShape)
              .clickable {
                showCreateChoiceSheet = false
                currentTab = MainTab.AI_CHAT
              }
              .testTag("home_fab_ai"),
          shape = CircleShape,
          color = if (visuals.isDark) Color(0xFF141D33).copy(alpha = 0.94f) else visuals.glassSurfaceElevated,
          border =
            BorderStroke(
              width = 1.4.dp,
              brush = Brush.linearGradient(listOf(Color(0xFF22D3EE), Color(0xFFA78BFA))),
            ),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = stringResource(R.string.nav_ai_chat),
              tint = if (visuals.isDark) Color(0xFFC4B5FD) else Color(0xFF7C3AED),
              modifier = Modifier.size(23.dp),
            )
          }
        }
      }
    }
    }
  }

  // ---- Sheets & Dialogs ----

  if (showCreateNoteDialog) {
    CreateNoteDialog(
      categories = uiState.categories,
      existingTags = uiState.tags,
      customTags = uiState.customTags,
      initialCategoryId = createNoteInitialCategoryId,
      initialMode = createNoteInitialMode,
      defaultTemplate = uiState.defaultPaperTemplate,
      onQuickCreateCategory = { name, colorHex ->
        viewModel.createCategory(
          name = name,
          parentId = createNoteInitialCategoryId,
          colorHex = colorHex,
          icon = "folder",
        )
      },
      onAddCustomTag = viewModel::addCustomTag,
      onRemoveCustomTag = viewModel::removeCustomTag,
      onDismiss = { showCreateNoteDialog = false },
      onCreate = { title, template, categoryId, coverColor, tagNames, initialBodyText, initialChecklistJson, noteType ->
        showCreateNoteDialog = false
        val starterRichJson =
          if (noteType == NoteType.RICH_PAGE) {
            RichPageJsonHelper.encode(RichPageJsonHelper.starterDocument(title))
          } else {
            ""
          }
        viewModel.createNote(
          title = title,
          template = template,
          categoryId = categoryId,
          coverColor = coverColor,
          initialTagNames = tagNames,
          initialBodyText = initialBodyText,
          initialChecklistJson = initialChecklistJson,
          noteType = noteType,
          initialRichPageJson = starterRichJson,
          onCreated = onOpenNewNote,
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
      title = if (existing == null) "New Section" else "Edit Section",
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
      title = { Text("Move to Recycle Bin?") },
      text = {
        Text("\"${note.title}\" will stay in the Recycle Bin for 30 days before permanent deletion.")
      },
      confirmButton = {
        TextButton(
          onClick = {
            val targetId = note.id
            viewModel.moveNoteToTrash(targetId)
            pendingDeleteNote = null
            scope.launch {
              val res =
                snackbarHostState.showSnackbar(
                  message = "Moved to Recycle Bin",
                  actionLabel = "Undo",
                )
              if (res == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                viewModel.restoreNoteFromTrash(targetId)
              }
            }
          },
          modifier = Modifier.testTag("confirm_delete_note_button"),
        ) {
          Text("Move to Bin", color = MaterialTheme.colorScheme.error)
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
      customTags = uiState.customTags,
      outgoingLinks = outgoing,
      backlinks = backlinks,
      onRename = { viewModel.renameNote(activeMetaNote.id, it) },
      onSelectCategory = { viewModel.updateNoteCategory(activeMetaNote.id, it) },
      onSelectCoverColor = { viewModel.updateNoteCoverColor(activeMetaNote.id, it) },
      onTogglePin = { viewModel.toggleNotePin(activeMetaNote.id, it) },
      onToggleLock = { locked ->
        if (locked && !securitySettings.hasPin) {
          scope.launch {
            snackbarHostState.showSnackbar(context.getString(R.string.lock_pin_required))
          }
        } else {
          viewModel.updateNoteLocked(activeMetaNote.id, locked)
        }
      },
      onAttachTag = { viewModel.attachTag(activeMetaNote.id, it) },
      onDetachTag = { viewModel.detachTag(activeMetaNote.id, it) },
      onAddCustomTag = viewModel::addCustomTag,
      onRemoveCustomTag = viewModel::removeCustomTag,
      onAddLink = { targetId -> viewModel.addNoteLink(activeMetaNote.id, targetId) },
      onRemoveLink = { targetId -> viewModel.removeNoteLink(activeMetaNote.id, targetId) },
      onNavigateToNote = ::openNoteWithLockCheck,
      onDismiss = { metadataNoteId = null },
    )
  }

  pendingUnlockNote?.let { lockedNote ->
    VerifyPinDialog(
      title = stringResource(R.string.lock_item_title),
      pinLength = securitySettings.pinLength,
      onVerify = viewModel::verifyAppLockPin,
      onSuccess = {
        pendingUnlockNote = null
        onOpenNote(lockedNote.id)
      },
      onDismiss = { pendingUnlockNote = null },
    )
  }

  if (showStickyOverlay) {
    StickyNotesStandaloneScreen(
      stickyNotes = uiState.stickyNotes,
      initialEditStickyId = deepLinkStickyId,
      onInitialEditConsumed = { deepLinkStickyId = null },
      onCreateSticky = { color ->
        viewModel.createStickyNote(
          title = "",
          content = "",
          color = color,
          onCreated = { createdId -> deepLinkStickyId = createdId },
        )
      },
      onSaveSticky = { sticky ->
        viewModel.updateStickyNote(
          id = sticky.id,
          title = sticky.title,
          content = sticky.content,
          color = sticky.color,
          checklistJson = sticky.checklistJson,
          isPinned = sticky.isPinned,
          isWidgetPinned = sticky.isWidgetPinned,
        )
      },
      onChangeColor = { id, color -> viewModel.updateStickyColor(id, color) },
      onTogglePin = { sticky -> viewModel.toggleStickyPin(sticky.id, !sticky.isPinned) },
      onToggleWidgetPin = { sticky ->
        viewModel.toggleStickyWidgetPin(sticky.id, !sticky.isWidgetPinned)
      },
      onMoveSticky = { from, to ->
        val item = uiState.stickyNotes.getOrNull(from)
        if (item != null) viewModel.moveSticky(item.id, to - from)
      },
      onSetReminder = { sticky, ts ->
        viewModel.updateStickyReminder(sticky.id, ts)
        if (ts != null) {
          ReminderScheduler.scheduleReminder(
            context = context,
            targetId = sticky.id,
            targetType = "sticky",
            title = sticky.title.ifBlank { "Sticky Note" },
            body = sticky.content.take(120),
            triggerAtMs = ts,
          )
        } else {
          ReminderScheduler.cancelReminder(context, sticky.id, "sticky")
        }
      },
      onDeleteToTrash = { sticky ->
        viewModel.moveStickyToTrash(sticky.id)
      },
      onLockHideSticky = { sticky ->
        viewModel.toggleStickyLocked(sticky.id, true)
        notifyMovedToVault()
      },
      onBack = { showStickyOverlay = false },
    )
  }

  if (showSecretVault) {
    SecretVaultScreen(
      securitySettings = securitySettings,
      allCategories = uiState.allCategories,
      vaultCategories = uiState.vaultCategories,
      vaultNotes = uiState.vaultNotes,
      vaultStickyNotes = uiState.vaultStickyNotes,
      onVerifyPin = viewModel::verifyAppLockPin,
      onSetPin = viewModel::setAppLockPin,
      onOpenNote = { noteId -> onOpenNote(noteId) },
      onUnhideCategory = { cat -> viewModel.updateCategoryLocked(cat.id, false) },
      onUnhideNote = { note -> viewModel.updateNoteLocked(note.id, false) },
      onUnhideSticky = { sticky -> viewModel.toggleStickyLocked(sticky.id, false) },
      onBack = { showSecretVault = false },
    )
  }

  if (showRecycleBin) {
    RecycleBinScreen(
      trashedNotes = uiState.trashedNotes,
      trashedStickyNotes = uiState.trashedStickyNotes,
      onRestoreNote = viewModel::restoreNoteFromTrash,
      onDeleteNoteForever = viewModel::deleteNote,
      onRestoreSticky = viewModel::restoreStickyFromTrash,
      onDeleteStickyForever = viewModel::deleteStickyForever,
      onEmptyTrash = viewModel::emptyAllTrash,
      onBack = { showRecycleBin = false },
    )
  }

  val availableUpdate = updateCheckResult as? UpdateCheckResult.UpdateAvailable
  if (availableUpdate != null) {
    UpdateAvailableDialog(
      update = availableUpdate,
      isDownloading = isDownloadingUpdate,
      downloadProgress = updateDownloadProgress,
      downloadError = updateDownloadError,
      downloadedApkFile = downloadedApkFile,
      onDownloadClick = {
        viewModel.downloadUpdateApk(context, availableUpdate)
      },
      onInstallClick = { apkFile ->
        if (context.packageManager.canRequestPackageInstalls()) {
          runCatching {
            context.startActivity(GitHubUpdateChecker.buildInstallIntent(context, apkFile))
          }.onFailure {
            scope.launch {
              snackbarHostState.showSnackbar("Unable to launch the Android installer.")
            }
          }
        } else {
          scope.launch {
            snackbarHostState.showSnackbar("Allow NoteAI to install updates, then tap Install Now again.")
          }
          runCatching {
            context.startActivity(GitHubUpdateChecker.buildUnknownSourcesSettingsIntent(context))
          }
        }
      },
      onDismiss = viewModel::clearUpdateResult,
    )
  }

  if (showAccountSheet) {
    AccountSyncStatusDialog(
      driveSyncStatus = driveSyncStatus,
      onConnectOrSwitch = {
        showAccountSheet = false
        if (driveSyncStatus.isConnected) {
          scope.launch {
            viewModel.disconnectDrive()
            runCatching { driveSignInLauncher.launch(viewModel.getDriveSignInIntent()) }
          }
        } else {
          runCatching { driveSignInLauncher.launch(viewModel.getDriveSignInIntent()) }
            .onFailure {
              scope.launch {
                snackbarHostState.showSnackbar("Google Play Services sign-in is unavailable on this device.")
              }
            }
        }
      },
      onOpenSettings = {
        showAccountSheet = false
        currentTab = MainTab.SETTINGS
      },
      onDismiss = { showAccountSheet = false },
    )
  }
}

@Composable
private fun AccountSyncStatusDialog(
  driveSyncStatus: DriveSyncStatus,
  onConnectOrSwitch: () -> Unit,
  onOpenSettings: () -> Unit,
  onDismiss: () -> Unit,
) {
  val visuals = LocalNoteAiVisuals.current
  val syncLabel =
    remember(driveSyncStatus.lastSyncedTimestamp) {
      if (driveSyncStatus.lastSyncedTimestamp <= 0L) null
      else SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault()).format(Date(driveSyncStatus.lastSyncedTimestamp))
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(24.dp),
    containerColor = if (visuals.isDark) Color(0xFF121A2E) else MaterialTheme.colorScheme.surface,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = if (driveSyncStatus.isConnected) visuals.syncedBg else MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(38.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (driveSyncStatus.isConnected) Icons.Outlined.CloudDone else Icons.Outlined.CloudQueue,
              contentDescription = null,
              tint = if (driveSyncStatus.isConnected) visuals.syncedFg else MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
          }
        }
        Text(
          text = stringResource(R.string.account_sync_title),
          style = MaterialTheme.typography.titleMedium,
        )
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text =
                if (driveSyncStatus.isConnected) driveSyncStatus.connectedEmail ?: "Google Account"
                else stringResource(R.string.account_not_connected),
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text =
                if (syncLabel != null) stringResource(R.string.account_last_synced, syncLabel)
                else stringResource(R.string.account_never_synced),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onConnectOrSwitch,
            modifier = Modifier.weight(1f).testTag("account_dialog_switch_button"),
          ) {
            Text(
              text =
                if (driveSyncStatus.isConnected) stringResource(R.string.account_switch)
                else stringResource(R.string.account_connect),
              maxLines = 1,
            )
          }
          OutlinedButton(
            onClick = onOpenSettings,
            modifier = Modifier.weight(1f).testTag("account_dialog_settings_button"),
          ) {
            Text(stringResource(R.string.account_open_settings), maxLines = 1)
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_close))
      }
    },
  )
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

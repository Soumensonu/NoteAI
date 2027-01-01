package com.example.ui.canvas

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.media.NoteExportHelper
import com.example.data.media.NoteImageHelper
import com.example.data.media.NoteVideoHelper
import com.example.data.media.PdfDocumentHelper
import com.example.data.media.ShareableContent
import com.example.data.model.PaperTemplate
import com.example.data.model.SyncStatus
import com.example.data.reminders.ReminderScheduler
import com.example.ui.components.NoteAiAmbientBackground
import com.example.ui.components.NoteMetadataSheet
import com.example.ui.components.ReminderPickerDialog
import com.example.data.model.AppLanguage
import com.example.ui.components.ShareExportSheet
import com.example.ui.infographic.InfographicStudioDialog
import com.example.ui.theme.InkMuted
import com.example.ui.theme.LocalNoteAiVisuals
import com.example.ui.theme.SageSynced
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.launch

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import com.example.data.local.AiConfigStorage
import com.example.data.remote.GeminiApiClient
import com.example.data.repository.NoteRepository
import com.example.ui.study.StudyKitSheet

@Composable
fun DrawingCanvasScreen(
  viewModel: DrawingViewModel,
  onNavigateBack: () -> Unit,
  onNavigateToNote: (String) -> Unit = {},
  aiConfigStorage: AiConfigStorage? = null,
  geminiApiClient: GeminiApiClient? = null,
  noteRepository: NoteRepository? = null,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  val keyboardController = LocalSoftwareKeyboardController.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val currentBrush by viewModel.currentBrush.collectAsStateWithLifecycle()
  val customColors by viewModel.customFavoriteColors.collectAsStateWithLifecycle()
  val metadataBundle by viewModel.metadataBundle.collectAsStateWithLifecycle()
  val noteAiMessages by viewModel.noteAiMessages.collectAsStateWithLifecycle()
  val pageTapes by viewModel.pageTapes.collectAsStateWithLifecycle()
  val noteAudioClips by viewModel.noteAudioClips.collectAsStateWithLifecycle()
  val audioPlaybackSpeed by viewModel.audioPlaybackSpeed.collectAsStateWithLifecycle()
  val appLanguageCode by viewModel.appLanguageCode.collectAsStateWithLifecycle()
  val dictationLanguageCode by viewModel.dictationLanguageCode.collectAsStateWithLifecycle()
  val audioClipLabels by viewModel.audioClipLabels.collectAsStateWithLifecycle()
  val customTags by viewModel.customTags.collectAsStateWithLifecycle()
  val strokeStabilization by viewModel.strokeStabilization.collectAsStateWithLifecycle()
  val favoritePenPresets by viewModel.favoritePenPresets.collectAsStateWithLifecycle()
  val clipboardManager = LocalClipboardManager.current

  var showOverflowMenu by remember { mutableStateOf(false) }
  var showClearConfirm by remember { mutableStateOf(false) }
  var showPdfExportDialog by remember { mutableStateOf(false) }
  var showReminderDialog by remember { mutableStateOf(false) }
  var showStudyKitSheet by remember { mutableStateOf(false) }
  var showInfographicStudio by remember { mutableStateOf(false) }
  var infographicSourceOverride by remember { mutableStateOf<String?>(null) }
  var showShareSheet by remember { mutableStateOf(false) }
  var pendingExportOptions by remember { mutableStateOf(Triple(false, true, false)) }
  var pendingCameraFile by remember { mutableStateOf<File?>(null) }

  val canvasImagePickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        scope.launch {
          val imported = NoteImageHelper.importImageFromUri(context, uri)
          if (imported != null) {
            viewModel.addCanvasImage(imported.absolutePath)
          } else {
            snackbarHostState.showSnackbar("Could not load selected image.")
          }
        }
      }
    }

  val canvasCameraLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
      val file = pendingCameraFile
      pendingCameraFile = null
      if (success && file != null && file.exists() && file.length() > 0L) {
        viewModel.addCanvasImage(file.absolutePath)
      } else {
        file?.delete()
      }
    }

  val canvasVideoPickerLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
      if (uri != null) {
        scope.launch {
          val imported = NoteVideoHelper.importVideoFromUri(context, uri)
          if (imported != null) {
            viewModel.addCanvasVideo(
              pathOrUri = imported.pathOrUri,
              isContentUri = imported.isContentUri,
              displayName = imported.displayName,
              durationMs = imported.durationMs,
            )
          } else {
            snackbarHostState.showSnackbar("Could not attach selected video.")
          }
        }
      }
    }

  val notificationPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ ->
      showReminderDialog = true
    }

  val importPdfLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        scope.launch {
          val imported = PdfDocumentHelper.importPdfFromUri(context, uri)
          if (imported != null) {
            viewModel.attachImportedPdf(imported.absolutePath)
            snackbarHostState.showSnackbar("PDF imported into this note.")
          } else {
            snackbarHostState.showSnackbar("Could not read selected PDF file.")
          }
        }
      }
    }

  val exportPdfLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
      if (uri != null) {
        val (allPages, includeHidden, includeRevealed) = pendingExportOptions
        scope.launch {
          val ok =
            try {
              context.contentResolver.openOutputStream(uri)?.use { out ->
                viewModel.exportToPdfStream(out, allPages, includeHidden, includeRevealed)
              } ?: false
            } catch (_: Exception) {
              false
            }
          snackbarHostState.showSnackbar(
            if (ok) "PDF exported cleanly." else "Failed to export PDF."
          )
        }
      }
    }

  val hasHiddenTapes = pageTapes.any { !it.isRevealed }
  val visuals = LocalNoteAiVisuals.current
  val view = LocalView.current

  // Keep status bar icons crisp & dark on bright archival paper in Ink mode (even in Dark Mode).
  DisposableEffect(visuals.isDark, uiState.isTextMode) {
    val window = context.findActivity()?.window
    val controller = if (window != null) WindowCompat.getInsetsController(window, view) else null
    controller?.isAppearanceLightStatusBars = if (!uiState.isTextMode) true else !visuals.isDark
    onDispose {
      controller?.isAppearanceLightStatusBars = !visuals.isDark
    }
  }

  val topBarIconColor = if (visuals.isDark) Color(0xFFF1F5F9) else MaterialTheme.colorScheme.onSurface
  val topBarIconDisabledColor =
    if (visuals.isDark) Color.White.copy(alpha = 0.35f)
    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f)
  val topBarTitleColor = if (visuals.isDark) Color(0xFFF8FAFC) else MaterialTheme.colorScheme.onSurface
  val topBarSubtitleColor =
    if (visuals.isDark) Color(0xFF94A3B8) else MaterialTheme.colorScheme.onSurfaceVariant

  BackHandler(enabled = uiState.isEditing) {
    focusManager.clearFocus()
    keyboardController?.hide()
    viewModel.finishEditing()
  }

  Scaffold(
    modifier = modifier.fillMaxSize(),
    containerColor = Color.Transparent,
    snackbarHost = { SnackbarHost(snackbarHostState) },
  ) { _ ->
  Box(modifier = Modifier.fillMaxSize()) {
    // Full-bleed background: Ink canvas in Ink mode, ambient dark glass in Text & List mode
    if (uiState.isTextMode) {
      NoteAiAmbientBackground(modifier = Modifier.fillMaxSize()) {}
    } else {
      InkCanvasView(
        template = uiState.template,
        strokes = uiState.strokes,
        strokeLayerIds = uiState.strokeLayerIds,
        layers = uiState.layers,
        activeLayerId = uiState.activeLayerId,
        textBoxes = uiState.textBoxes,
        canvasImages = uiState.canvasImages,
        shapes = uiState.shapes,
        tables = uiState.tables,
        videos = uiState.videos,
        selectedTextBoxId = uiState.selectedTextBoxId,
        editingTextBoxId = uiState.editingTextBoxId,
        selectedImageId = uiState.selectedImageId,
        selectedShapeId = uiState.selectedShapeId,
        selectedTableId = uiState.selectedTableId,
        selectedVideoId = uiState.selectedVideoId,
        isTextBoxMode = uiState.isTextBoxMode && uiState.isEditing,
        isShapeMode = uiState.isShapeMode && uiState.isEditing,
        selectedShapeKind = uiState.selectedShapeKind,
        shapeColorHex = uiState.shapeColorHex,
        shapeStrokeWidthDp = uiState.shapeStrokeWidthDp,
        shapeFilled = uiState.shapeFilled,
        isRulerActive = uiState.isRulerActive && uiState.isEditing,
        rulerState = uiState.rulerState,
        onRulerChange = viewModel::updateRulerState,
        onCloseRuler = viewModel::closeRuler,
        isLassoMode = uiState.isLassoMode && uiState.isEditing,
        selectionMode = uiState.selectionMode,
        isTapMultiSelect = uiState.isTapMultiSelect,
        snapToGridEnabled = uiState.snapToGridEnabled,
        angleSnapEnabled = uiState.angleSnapEnabled,
        lassoSelection = uiState.lassoSelection,
        onLassoLoopComplete = viewModel::performLassoSelection,
        onRectSelectComplete = viewModel::performRectSelection,
        onTapSelect = viewModel::performTapSelection,
        onMoveLassoSelection = viewModel::moveLassoSelection,
        onResizeLassoSelection = viewModel::resizeLassoSelection,
        onRotateLassoSelection = viewModel::rotateLassoSelection,
        onDuplicateLassoSelection = viewModel::duplicateLassoSelection,
        onRecolorLassoSelection = viewModel::recolorLassoSelection,
        onDeleteLassoSelection = viewModel::deleteLassoSelection,
        onClearLassoSelection = viewModel::clearLassoSelection,
        onAskCircleAi = viewModel::askCircleAiOnSelection,
        onConvertToText = {
          viewModel.convertSelectionToText(isDarkTheme = visuals.isDark) { msg ->
            scope.launch { snackbarHostState.showSnackbar(msg) }
          }
        },
        onSaveAsImage = viewModel::openSaveSelectionImage,
        isPointerMode = uiState.isPointerMode,
        laserColorHex = uiState.laserColorHex,
        currentBrush = currentBrush,
        onGetNextBrush = { viewModel.getCurrentBrush() },
        onStrokesFinished = viewModel::onStrokesFinished,
        isEraserMode = uiState.isEraserMode,
        eraserRadiusPx = viewModel.eraserPaddingPx,
        onEraseStart = viewModel::startErase,
        onErase = viewModel::erase,
        onEraseEnd = viewModel::endErase,
        pdfPageBitmap = uiState.pdfPageBitmap,
        tapes = pageTapes,
        isTapeMode = uiState.isTapeMode && uiState.isEditing,
        isReadOnly = !uiState.isEditing,
        selectedTapeColorHex = uiState.selectedTapeColorHex,
        onAddTape = viewModel::addTape,
        onToggleTapeReveal = viewModel::toggleTapeReveal,
        onDeleteTape = viewModel::deleteTape,
        onPlaceTextBox = viewModel::placeTextBox,
        onSelectTextBox = viewModel::selectTextBox,
        onStartEditingTextBox = viewModel::startEditingTextBox,
        onMoveResizeTextBox = viewModel::moveResizeTextBox,
        onUpdateTextBoxStyle = viewModel::updateTextBoxStyle,
        onDuplicateTextBox = viewModel::duplicateTextBox,
        onDeleteTextBox = viewModel::deleteTextBox,
        onSelectImage = viewModel::selectImage,
        onMoveResizeImage = viewModel::moveResizeImage,
        onToggleImageBehindInk = viewModel::toggleImageBehindInk,
        onDuplicateImage = viewModel::duplicateCanvasImage,
        onDeleteImage = viewModel::deleteCanvasImage,
        onCommitShape = viewModel::commitShape,
        onSelectShape = viewModel::selectShape,
        onMoveResizeShape = viewModel::moveResizeShape,
        onUpdateShapeStyle = viewModel::updateShapeStyle,
        onOpenShapeStyle = viewModel::openShapeStyleEditor,
        onSpawnChildNode = viewModel::spawnChildNodeFromShape,
        onStyleSelectedShape = viewModel::openStyleForLassoSelection,
        onDuplicateShape = viewModel::duplicateShape,
        onDeleteShape = viewModel::deleteShape,
        onSelectTable = viewModel::selectTable,
        onMoveResizeTable = viewModel::moveResizeTable,
        onUpdateTable = viewModel::updateTable,
        onDuplicateTable = viewModel::duplicateTable,
        onDeleteTable = viewModel::deleteTable,
        onSelectVideo = viewModel::selectVideo,
        onPlayVideo = viewModel::playVideo,
        onMoveResizeVideo = viewModel::moveResizeVideo,
        onDeleteVideo = viewModel::deleteVideo,
        onLongPressSelectAt = viewModel::selectTopObjectAt,
        onCanvasSizeMeasured = viewModel::onCanvasSizeMeasured,
        modifier = Modifier.fillMaxSize(),
      )
    }

    // Gentle empty-page hint that fades out as soon as the user begins sketching
    AnimatedVisibility(
      visible =
        !uiState.isTextMode &&
          !uiState.isLoading &&
          uiState.isEditing &&
          uiState.strokes.isEmpty() &&
          uiState.pdfPageBitmap == null &&
          pageTapes.isEmpty() &&
          uiState.textBoxes.isEmpty() &&
          uiState.canvasImages.isEmpty() &&
          uiState.shapes.isEmpty() &&
          uiState.tables.isEmpty() &&
          uiState.videos.isEmpty(),
      enter = fadeIn(),
      exit = fadeOut(),
      modifier = Modifier.align(Alignment.Center),
    ) {
      Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
      ) {
        Text(
          text = stringResource(R.string.canvas_empty_hint),
          style = MaterialTheme.typography.bodyMedium,
          color = InkMuted,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
      }
    }

    // Read-only Ink View Mode pill + Presentation Laser Pointer toggle at bottom center
    AnimatedVisibility(
      visible = !uiState.isTextMode && !uiState.isLoading && !uiState.isEditing,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier =
        Modifier
          .align(Alignment.BottomCenter)
          .navigationBarsPadding()
          .padding(bottom = 18.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(50),
          color =
            if (visuals.isDark) Color(0xFF0F182D).copy(alpha = 0.88f)
            else MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
          border = BorderStroke(
            1.dp,
            Brush.horizontalGradient(
              listOf(Color(0xFF22D3EE).copy(alpha = 0.35f), Color(0xFF8B5CF6).copy(alpha = 0.35f)),
            ),
          ),
          shadowElevation = 4.dp,
        ) {
          Text(
            text = if (uiState.isPointerMode) "Laser Pointer active" else stringResource(R.string.editor_read_only_ink_hint),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
          )
        }
        Surface(
          shape = CircleShape,
          color =
            if (uiState.isPointerMode) Color(0xFFFF2D55).copy(alpha = 0.92f)
            else if (visuals.isDark) Color(0xFF0F182D).copy(alpha = 0.92f)
            else MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
          border = BorderStroke(1.dp, Color(0xFFFF2D55).copy(alpha = if (uiState.isPointerMode) 0.9f else 0.45f)),
          shadowElevation = 4.dp,
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .clip(CircleShape)
              .clickable(onClick = viewModel::togglePointerMode)
              .testTag("view_mode_pointer_toggle"),
        ) {
          Box(modifier = Modifier.size(44.dp), contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (uiState.isPointerMode) Icons.Rounded.FiberManualRecord else Icons.Outlined.FiberManualRecord,
              contentDescription = "Toggle laser pointer",
              tint = if (uiState.isPointerMode) Color.White else Color(0xFFFF2D55),
              modifier = Modifier.size(20.dp),
            )
          }
        }
      }
    }

    if (uiState.isLoading) {
      Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
      ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
      }
    }

    // Top Chrome Bar + Mode Switcher (and Text & Checklist body strictly beneath it in a Column!)
    Column(
      modifier =
        Modifier
          .align(Alignment.TopCenter)
          .fillMaxWidth()
          .then(if (uiState.isTextMode) Modifier.fillMaxSize() else Modifier)
          .statusBarsPadding()
          .padding(horizontal = 12.dp, vertical = 8.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = if (visuals.isDark) Color(0xFF0F182D).copy(alpha = 0.94f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        contentColor = topBarIconColor,
        tonalElevation = 4.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(
          1.dp,
          Brush.linearGradient(listOf(visuals.glassBorderTop, visuals.glassBorderBottom)),
        ),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = {
              if (uiState.isEditing) {
                viewModel.saveAllBeforeExit()
              }
              focusManager.clearFocus()
              keyboardController?.hide()
              onNavigateBack()
            },
            colors = IconButtonDefaults.iconButtonColors(
              contentColor = topBarIconColor,
              disabledContentColor = topBarIconDisabledColor,
            ),
            modifier = Modifier.testTag("canvas_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.action_back),
              tint = topBarIconColor,
            )
          }

          Column(
            modifier = Modifier.weight(1f).padding(end = 4.dp),
          ) {
            Text(
              text = uiState.title,
              style = MaterialTheme.typography.titleMedium,
              color = topBarTitleColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              val statusDotColor =
                when (uiState.syncStatus) {
                  SyncStatus.SYNCED -> SageSynced
                  SyncStatus.PENDING -> MaterialTheme.colorScheme.secondary
                  SyncStatus.LOCAL, SyncStatus.OFFLINE -> topBarSubtitleColor
                }
              Box(
                modifier =
                  Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(statusDotColor),
              )
              val statusText =
                when {
                  uiState.isSaving -> stringResource(R.string.canvas_saving)
                  !uiState.isEditing -> "${stringResource(R.string.editor_view_mode)} • ${uiState.template.shortLabel}"
                  else -> "${uiState.template.shortLabel} • ${uiState.syncStatus.displayLabel}"
                }
              Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = topBarSubtitleColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          if (uiState.isEditing) {
            val undoEnabled = if (uiState.isTextMode) uiState.canUndoText else uiState.canUndo
            IconButton(
              onClick = { if (uiState.isTextMode) viewModel.undoText() else viewModel.undo() },
              enabled = undoEnabled,
              colors = IconButtonDefaults.iconButtonColors(
                contentColor = topBarIconColor,
                disabledContentColor = topBarIconDisabledColor,
              ),
              modifier = Modifier.testTag("undo_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Undo,
                contentDescription = stringResource(R.string.action_undo),
                tint = if (undoEnabled) topBarIconColor else topBarIconDisabledColor,
                modifier = Modifier.size(21.dp),
              )
            }

            val redoEnabled = if (uiState.isTextMode) uiState.canRedoText else uiState.canRedo
            IconButton(
              onClick = { if (uiState.isTextMode) viewModel.redoText() else viewModel.redo() },
              enabled = redoEnabled,
              colors = IconButtonDefaults.iconButtonColors(
                contentColor = topBarIconColor,
                disabledContentColor = topBarIconDisabledColor,
              ),
              modifier = Modifier.testTag("redo_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Redo,
                contentDescription = stringResource(R.string.action_redo),
                tint = if (redoEnabled) topBarIconColor else topBarIconDisabledColor,
                modifier = Modifier.size(21.dp),
              )
            }
          }

          // Top Bar Unified Share & Export Entry Point
          IconButton(
            onClick = { showShareSheet = true },
            colors = IconButtonDefaults.iconButtonColors(
              contentColor = topBarIconColor,
              disabledContentColor = topBarIconDisabledColor,
            ),
            modifier = Modifier.testTag("canvas_share_button"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Share,
              contentDescription = "Share & Export",
              tint = topBarIconColor,
              modifier = Modifier.size(20.dp),
            )
          }

          // Top Bar AI Sparkle Entry Point
          IconButton(
            onClick = viewModel::openAiSheet,
            modifier = Modifier.testTag("ai_sparkle_button"),
          ) {
            Box(
              modifier =
                Modifier
                  .size(34.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.secondaryContainer),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = stringResource(R.string.action_ai_assistant),
                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(18.dp),
              )
            }
          }

          // Overflow Menu: Paper Template Switcher & Clear Page
          Box {
            IconButton(
              onClick = { showOverflowMenu = true },
              colors = IconButtonDefaults.iconButtonColors(
                contentColor = topBarIconColor,
                disabledContentColor = topBarIconDisabledColor,
              ),
              modifier = Modifier.testTag("canvas_menu_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.MoreVert,
                contentDescription = stringResource(R.string.action_more_options),
                tint = topBarIconColor,
              )
            }

            DropdownMenu(
              expanded = showOverflowMenu,
              onDismissRequest = { showOverflowMenu = false },
            ) {
              DropdownMenuItem(
                text = { Text("Note Details, Tags & Links") },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                },
                onClick = {
                  showOverflowMenu = false
                  viewModel.openMetadataSheet()
                },
                modifier = Modifier.testTag("note_metadata_menu_item"),
              )
              DropdownMenuItem(
                text = {
                  Text(
                    if (noteAudioClips.isEmpty()) "Audio Notes"
                    else "Audio Notes (${noteAudioClips.size})"
                  )
                },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Outlined.Mic,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                },
                onClick = {
                  showOverflowMenu = false
                  viewModel.openAudioSheet()
                },
                modifier = Modifier.testTag("audio_notes_menu_item"),
              )
              if (pageTapes.isNotEmpty()) {
                DropdownMenuItem(
                  text = {
                    Text(if (hasHiddenTapes) "Reveal All Tapes" else "Hide All Tapes")
                  },
                  leadingIcon = {
                    Icon(
                      imageVector =
                        if (hasHiddenTapes) Icons.Outlined.Visibility
                        else Icons.Outlined.VisibilityOff,
                      contentDescription = null,
                      modifier = Modifier.size(18.dp),
                    )
                  },
                  onClick = {
                    showOverflowMenu = false
                    viewModel.setAllTapesRevealed(hasHiddenTapes)
                  },
                  modifier = Modifier.testTag("toggle_all_tapes_menu_item"),
                )
              }
              DropdownMenuItem(
                text = { Text("Import PDF Background") },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Outlined.PictureAsPdf,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                },
                onClick = {
                  showOverflowMenu = false
                  importPdfLauncher.launch(arrayOf("application/pdf"))
                },
                modifier = Modifier.testTag("import_pdf_menu_item"),
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.reminder_set_title)) },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Outlined.Alarm,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                },
                onClick = {
                  showOverflowMenu = false
                  if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                  } else {
                    showReminderDialog = true
                  }
                },
                modifier = Modifier.testTag("note_reminder_menu_item"),
              )
              DropdownMenuItem(
                text = { Text("Generate Infographic") },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = Color(0xFF22D3EE),
                    modifier = Modifier.size(18.dp),
                  )
                },
                onClick = {
                  showOverflowMenu = false
                  infographicSourceOverride = null
                  showInfographicStudio = true
                },
                modifier = Modifier.testTag("generate_infographic_menu_item"),
              )
              DropdownMenuItem(
                text = { Text("Share & Export") },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                },
                onClick = {
                  showOverflowMenu = false
                  showShareSheet = true
                },
                modifier = Modifier.testTag("share_export_menu_item"),
              )
              DropdownMenuItem(
                text = { Text("Export Clean PDF") },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                },
                onClick = {
                  showOverflowMenu = false
                  showPdfExportDialog = true
                },
                modifier = Modifier.testTag("export_pdf_menu_item"),
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.export_markdown)) },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Outlined.Description,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                },
                onClick = {
                  showOverflowMenu = false
                  val note = metadataBundle.note
                  if (note != null) {
                    val md =
                      NoteExportHelper.buildMarkdown(
                        note.copy(
                          bodyText = uiState.bodyText,
                          checklistJson = com.example.data.model.NoteContentJsonHelper.encodeChecklist(uiState.checklist),
                        ),
                        noteAudioClips,
                      )
                    NoteExportHelper.shareTextFile(context, note.title, md, "md", "text/markdown")
                  }
                },
                modifier = Modifier.testTag("export_markdown_menu_item"),
              )
              DropdownMenuItem(
                text = { Text(stringResource(R.string.export_plain_text)) },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Outlined.TextSnippet,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                },
                onClick = {
                  showOverflowMenu = false
                  val note = metadataBundle.note
                  if (note != null) {
                    val txt =
                      NoteExportHelper.buildPlainText(
                        note.copy(
                          bodyText = uiState.bodyText,
                          checklistJson = com.example.data.model.NoteContentJsonHelper.encodeChecklist(uiState.checklist),
                        ),
                        noteAudioClips,
                      )
                    NoteExportHelper.shareTextFile(context, note.title, txt, "txt", "text/plain")
                  }
                },
                modifier = Modifier.testTag("export_text_menu_item"),
              )
              DropdownMenuItem(
                text = { Text("Add Blank Page") },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Outlined.NoteAdd,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                },
                onClick = {
                  showOverflowMenu = false
                  viewModel.addBlankPage()
                },
                modifier = Modifier.testTag("add_blank_page_menu_item"),
              )
              HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
              Text(
                text = stringResource(R.string.action_paper_style),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
              )
              PaperTemplate.entries.forEach { template ->
                val isCurrent = uiState.template == template
                DropdownMenuItem(
                  text = { Text(template.displayName) },
                  leadingIcon = {
                    Icon(
                      imageVector = if (isCurrent) Icons.Outlined.Check else Icons.Outlined.GridOn,
                      contentDescription = null,
                      tint =
                        if (isCurrent) {
                          MaterialTheme.colorScheme.primary
                        } else {
                          MaterialTheme.colorScheme.onSurfaceVariant
                        },
                      modifier = Modifier.size(18.dp),
                    )
                  },
                  onClick = {
                    viewModel.changePaperTemplate(template)
                    showOverflowMenu = false
                  },
                  modifier = Modifier.testTag("template_option_${template.name.lowercase()}"),
                )
              }

              HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

              val isNoteLocked = metadataBundle.note?.isLocked == true
              DropdownMenuItem(
                text = {
                  Text(
                    text = stringResource(
                      if (isNoteLocked) R.string.vault_unhide_restore
                      else R.string.vault_lock_and_hide
                    )
                  )
                },
                leadingIcon = {
                  Icon(
                    imageVector = if (isNoteLocked) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                },
                onClick = {
                  showOverflowMenu = false
                  val newLocked = !isNoteLocked
                  viewModel.updateNoteLocked(newLocked)
                  scope.launch {
                    snackbarHostState.showSnackbar(
                      context.getString(
                        if (newLocked) R.string.vault_moved_snackbar
                        else R.string.vault_restored_snackbar
                      )
                    )
                  }
                },
                modifier = Modifier.testTag("lock_hide_note_menu_item"),
              )

              DropdownMenuItem(
                text = {
                  Text(
                    text = stringResource(R.string.action_clear_page),
                    color = MaterialTheme.colorScheme.error,
                  )
                },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Outlined.DeleteSweep,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                  )
                },
                enabled =
                  uiState.isEditing &&
                    (uiState.strokes.isNotEmpty() ||
                      uiState.textBoxes.isNotEmpty() ||
                      uiState.canvasImages.isNotEmpty() ||
                      uiState.shapes.isNotEmpty() ||
                      uiState.tables.isNotEmpty() ||
                      uiState.videos.isNotEmpty()),
                onClick = {
                  showOverflowMenu = false
                  showClearConfirm = true
                },
                modifier = Modifier.testTag("clear_page_menu_item"),
              )
            }
          }
        }
      }

      // Mode switcher pill + View/Edit toggle pill in one balanced row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(50),
          color = if (visuals.isDark) Color(0xFF0F182D).copy(alpha = 0.92f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
          border = BorderStroke(
            1.dp,
            Brush.horizontalGradient(listOf(Color(0xFF22D3EE).copy(alpha = 0.35f), Color(0xFF8B5CF6).copy(alpha = 0.35f))),
          ),
          shadowElevation = 4.dp,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            val inkSelected = !uiState.isTextMode
            Box(
              modifier =
                Modifier
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(50))
                  .background(
                    if (inkSelected) {
                      Brush.horizontalGradient(
                        listOf(Color(0xFF22D3EE).copy(alpha = if (visuals.isDark) 0.28f else 0.20f), Color(0xFF8B5CF6).copy(alpha = if (visuals.isDark) 0.28f else 0.20f)),
                      )
                    } else {
                      Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                    },
                  )
                  .clickable { viewModel.setTextMode(false) }
                  .padding(horizontal = 12.dp, vertical = 8.dp)
                  .testTag("mode_ink_chip"),
              contentAlignment = Alignment.Center,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Draw,
                  contentDescription = null,
                  tint = if (inkSelected) (if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.primary) else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text = stringResource(R.string.mode_ink),
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = if (inkSelected) FontWeight.SemiBold else FontWeight.Medium,
                  color = if (inkSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }

            val textSelected = uiState.isTextMode
            Box(
              modifier =
                Modifier
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(50))
                  .background(
                    if (textSelected) {
                      Brush.horizontalGradient(
                        listOf(Color(0xFF22D3EE).copy(alpha = if (visuals.isDark) 0.28f else 0.20f), Color(0xFF8B5CF6).copy(alpha = if (visuals.isDark) 0.28f else 0.20f)),
                      )
                    } else {
                      Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                    },
                  )
                  .clickable { viewModel.setTextMode(true) }
                  .padding(horizontal = 12.dp, vertical = 8.dp)
                  .testTag("mode_text_chip"),
              contentAlignment = Alignment.Center,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Description,
                  contentDescription = null,
                  tint = if (textSelected) (if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.primary) else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text = stringResource(R.string.mode_text_checklist),
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = if (textSelected) FontWeight.SemiBold else FontWeight.Medium,
                  color = if (textSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                  maxLines = 1,
                  softWrap = false,
                )
              }
            }
          }
        }

        // Sleek glassmorphic Edit / Done toggle button
        Surface(
          shape = RoundedCornerShape(50),
          color = Color.Transparent,
          shadowElevation = if (uiState.isEditing) 6.dp else 4.dp,
          border =
            if (uiState.isEditing) null
            else BorderStroke(
              1.dp,
              Brush.horizontalGradient(
                listOf(Color(0xFF22D3EE).copy(alpha = 0.65f), Color(0xFF8B5CF6).copy(alpha = 0.65f)),
              ),
            ),
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .heightIn(min = 48.dp)
              .clip(RoundedCornerShape(50))
              .clickable {
                if (uiState.isEditing) {
                  focusManager.clearFocus()
                  keyboardController?.hide()
                  viewModel.finishEditing()
                } else {
                  viewModel.enterEditMode()
                }
              }
              .testTag(if (uiState.isEditing) "editor_done_button" else "editor_edit_button"),
        ) {
          Box(
            modifier =
              Modifier
                .background(
                  if (uiState.isEditing) {
                    Brush.horizontalGradient(listOf(Color(0xFF06B6D4), Color(0xFF7C3AED)))
                  } else if (visuals.isDark) {
                    Brush.horizontalGradient(
                      listOf(Color(0xFF0F182D).copy(alpha = 0.94f), Color(0xFF151F3A).copy(alpha = 0.94f)),
                    )
                  } else {
                    Brush.horizontalGradient(
                      listOf(Color.White.copy(alpha = 0.95f), Color(0xFFF0F9FF).copy(alpha = 0.95f)),
                    )
                  },
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Icon(
                imageVector = if (uiState.isEditing) Icons.Rounded.Check else Icons.Outlined.Edit,
                contentDescription = stringResource(if (uiState.isEditing) R.string.editor_done else R.string.editor_edit),
                tint =
                  when {
                    uiState.isEditing -> Color.White
                    visuals.isDark -> Color(0xFF67E8F9)
                    else -> Color(0xFF0284C7)
                  },
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = stringResource(if (uiState.isEditing) R.string.editor_done else R.string.editor_edit),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color =
                  when {
                    uiState.isEditing -> Color.White
                    visuals.isDark -> Color(0xFFE0F2FE)
                    else -> Color(0xFF0C4A6E)
                  },
                maxLines = 1,
                softWrap = false,
              )
            }
          }
        }
      }

      if (uiState.isTextMode) {
        val otherNotes = remember(metadataBundle.allNotes, uiState.noteId) {
          metadataBundle.allNotes.filter { it.id != uiState.noteId }
        }
        NoteTextChecklistPanel(
          bodyText = uiState.bodyText,
          bodySpans = uiState.bodySpans,
          bodyTextAlign = uiState.bodyTextAlign,
          checklist = uiState.checklist,
          autoMoveCompleted = uiState.autoMoveCompleted,
          isEditing = uiState.isEditing,
          imagePaths = uiState.imagePaths,
          isExtractingOcr = uiState.isExtractingOcr,
          otherNotes = otherNotes,
          audioClips = noteAudioClips,
          audioClipLabels = audioClipLabels,
          isVaultedNote = uiState.isLocked,
          preferredPlaybackSpeed = audioPlaybackSpeed,
          appLanguageCode = appLanguageCode,
          dictationLanguageCode = dictationLanguageCode,
          isAiConfigured = viewModel.isAiConfigured,
          transcribingAudioId = uiState.transcribingAudioId,
          summarizingAudioId = uiState.summarizingAudioId,
          audioError = uiState.audioError,
          onPlaybackSpeedChange = viewModel::setAudioPlaybackSpeed,
          onDictationLanguageChange = viewModel::setDictationLanguageCode,
          onAudioRecorded = viewModel::saveRecordedAudio,
          onRenameAudio = viewModel::renameAudioClip,
          onTranscribeAudio = viewModel::transcribeAudioClip,
          onSummarizeAudio = { clip ->
            val label = audioClipLabels[clip.id]?.takeIf { it.isNotBlank() } ?: "Voice Note"
            viewModel.summarizeAudioClip(clip, displayTitle = label)
          },
          onAppendTranscript = { text ->
            viewModel.appendTranscriptToBodyAndOcr(text)
            scope.launch { snackbarHostState.showSnackbar("Transcript appended to note text.") }
          },
          onDeleteAudio = viewModel::deleteAudioClip,
          onClearAudioError = viewModel::clearAudioError,
          onBodyTextChange = viewModel::updateBodyText,
          onBodyRichChange = viewModel::updateBodyRichFormatting,
          onToggleChecklistItem = viewModel::toggleChecklistItem,
          onAddChecklistItem = viewModel::addChecklistItem,
          onRemoveChecklistItem = viewModel::removeChecklistItem,
          onToggleAutoMoveCompleted = viewModel::toggleAutoMoveCompleted,
          onImageAdded = viewModel::addImagePath,
          onImageRemoved = viewModel::removeImagePath,
          onExtractOcrFromImage = { path ->
            viewModel.extractOcrFromImage(path) { msg ->
              scope.launch { snackbarHostState.showSnackbar(msg) }
            }
          },
          onJumpToNote = { targetId ->
            val target = metadataBundle.allNotes.firstOrNull { it.id == targetId }
            when {
              target == null || target.isTrashed -> {
                scope.launch { snackbarHostState.showSnackbar("Linked note was moved or deleted.") }
              }
              target.isLocked && !uiState.isLocked -> {
                scope.launch { snackbarHostState.showSnackbar("This note is protected in Secret Vault.") }
              }
              else -> {
                runCatching { onNavigateToNote(targetId) }
                  .onFailure { scope.launch { snackbarHostState.showSnackbar("Could not open linked note.") } }
              }
            }
          },
          onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
          modifier = Modifier.weight(1f).fillMaxWidth().navigationBarsPadding(),
        )
      }

      // Eraser active banner
      AnimatedVisibility(
        visible = !uiState.isTextMode && uiState.isEditing && uiState.isEraserMode,
        enter = fadeIn(),
        exit = fadeOut(),
      ) {
        Surface(
          shape = RoundedCornerShape(50),
          color = MaterialTheme.colorScheme.tertiaryContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.AutoFixHigh,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onTertiaryContainer,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = stringResource(R.string.canvas_eraser_active),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
          }
        }
      }
      // Tape Mode active banner
      AnimatedVisibility(
        visible = !uiState.isTextMode && uiState.isEditing && uiState.isTapeMode,
        enter = fadeIn(),
        exit = fadeOut(),
      ) {
        Surface(
          shape = RoundedCornerShape(50),
          color = MaterialTheme.colorScheme.secondaryContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.4f)),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Label,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onSecondaryContainer,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = "Drag to add Recall Tape • Tap to reveal • Long-press to delete",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
          }
        }
      }
      // Text Box placement banner
      AnimatedVisibility(
        visible = !uiState.isTextMode && uiState.isEditing && uiState.isTextBoxMode,
        enter = fadeIn(),
        exit = fadeOut(),
      ) {
        Surface(
          shape = RoundedCornerShape(50),
          color = if (visuals.isDark) Color(0xFF0F182D).copy(alpha = 0.94f) else MaterialTheme.colorScheme.primaryContainer,
          border = BorderStroke(
            1.dp,
            Brush.horizontalGradient(listOf(Color(0xFF22D3EE).copy(alpha = 0.6f), Color(0xFF8B5CF6).copy(alpha = 0.6f))),
          ),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Title,
              contentDescription = null,
              tint = if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = "Tap anywhere on canvas to place a Text Box",
              style = MaterialTheme.typography.labelSmall,
              color = if (visuals.isDark) Color(0xFFF1F5F9) else MaterialTheme.colorScheme.onPrimaryContainer,
            )
          }
        }
      }
    }

    // Multi-page / PDF Prev / Next slim dark glass pill (bottom-center, clear of top bar & toolbar)
    if (!uiState.isTextMode && uiState.totalPageCount > 1) {
      Surface(
        shape = RoundedCornerShape(50),
        color = Color(0xFF0F182D).copy(alpha = 0.86f),
        shadowElevation = 6.dp,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier =
          Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(bottom = if (uiState.isEditing) 92.dp else 18.dp),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          val canPrev = uiState.currentPageIndex > 0
          val canNext = uiState.currentPageIndex < uiState.totalPageCount - 1
          IconButton(
            onClick = { viewModel.goToPage(uiState.currentPageIndex - 1) },
            enabled = canPrev,
            modifier = Modifier.testTag("pdf_prev_page_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
              contentDescription = "Previous page",
              tint = if (canPrev) Color.White else Color.White.copy(alpha = 0.35f),
            )
          }
          Text(
            text = "${uiState.currentPageIndex + 1} / ${uiState.totalPageCount}",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 6.dp),
          )
          IconButton(
            onClick = { viewModel.goToPage(uiState.currentPageIndex + 1) },
            enabled = canNext,
            modifier = Modifier.testTag("pdf_next_page_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
              contentDescription = "Next page",
              tint = if (canNext) Color.White else Color.White.copy(alpha = 0.35f),
            )
          }
        }
      }
    }

    // Edge-docked collapsible Pen Box (auto-hidden in View Mode and Text Mode)
    if (!uiState.isTextMode && uiState.isEditing) {
      FloatingPenBox(
        presets = favoritePenPresets,
        selectedTool = uiState.selectedTool,
        selectedColor = uiState.selectedColor,
        brushSize = uiState.brushSize,
        onSelectPreset = viewModel::applyFavoritePenPreset,
        onAddCurrentPreset = {
          viewModel.addCurrentToPenBox()
          scope.launch { snackbarHostState.showSnackbar("Added pen to Pen Box") }
        },
        onRemovePreset = viewModel::removePenPreset,
        modifier =
          Modifier
            .align(Alignment.CenterStart),
      )
    }

    // Inline Glassmorphic Circle AI Popup Card directly over the PDF/Ink page
    AnimatedVisibility(
      visible = uiState.isCircleAiVisible,
      enter = fadeIn(),
      exit = fadeOut(),
      modifier =
        Modifier
          .align(Alignment.BottomCenter)
          .navigationBarsPadding()
          .padding(horizontal = 16.dp, vertical = 96.dp),
    ) {
      val visuals = LocalNoteAiVisuals.current
      Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (visuals.isDark) Color(0xFF0C1528).copy(alpha = 0.96f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        border = BorderStroke(1.2.dp, Brush.horizontalGradient(listOf(Color(0xFF22D3EE), Color(0xFF8B5CF6)))),
        shadowElevation = 14.dp,
        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp).testTag("circle_ai_popup_card"),
      ) {
        Column(
          modifier = Modifier.padding(16.dp).verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = null,
              tint = Color(0xFF22D3EE),
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = "Circle AI",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
            IconButton(
              onClick = viewModel::dismissCircleAi,
              modifier = Modifier.testTag("circle_ai_close_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Close Circle AI",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          if (uiState.isCircleAiLoading) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.padding(vertical = 8.dp),
            ) {
              CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = Color(0xFF22D3EE),
              )
              Text(
                text = "Analyzing circled region…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          } else if (!uiState.circleAiError.isNullOrBlank()) {
            Text(
              text = uiState.circleAiError.orEmpty(),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.error,
            )
          } else if (uiState.circleAiResponse.isNotBlank()) {
            Text(
              text = uiState.circleAiResponse,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = {
                  clipboardManager.setText(AnnotatedString(uiState.circleAiResponse))
                  scope.launch { snackbarHostState.showSnackbar("Copied Circle AI answer") }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("circle_ai_copy_button"),
              ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Copy")
              }
              Button(
                onClick = {
                  viewModel.saveCircleAiToNote()
                  scope.launch { snackbarHostState.showSnackbar("Saved explanation to note") }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("circle_ai_save_button"),
              ) {
                Text("Save to Note")
              }
            }
            OutlinedButton(
              onClick = {
                infographicSourceOverride = uiState.circleAiResponse
                viewModel.dismissCircleAi()
                showInfographicStudio = true
              },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("circle_ai_infographic_button"),
            ) {
              Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color(0xFF22D3EE), modifier = Modifier.size(16.dp))
              Spacer(Modifier.size(6.dp))
              Text("Turn into Infographic")
            }
          }
        }
      }
    }

    // Floating Bottom Brush Toolbar (shown only in Ink Edit mode)
    if (!uiState.isTextMode && uiState.isEditing) {
      FloatingToolbar(
        selectedTool = uiState.selectedTool,
        selectedColor = uiState.selectedColor,
        brushSize = uiState.brushSize,
        strokeStabilization = strokeStabilization,
        isEraserMode = uiState.isEraserMode,
        isTapeMode = uiState.isTapeMode,
        isTextBoxMode = uiState.isTextBoxMode,
        isShapeMode = uiState.isShapeMode,
        selectedShapeKind = uiState.selectedShapeKind,
        shapeColorHex = uiState.shapeColorHex,
        shapeStrokeWidthDp = uiState.shapeStrokeWidthDp,
        shapeFilled = uiState.shapeFilled,
        isRulerActive = uiState.isRulerActive,
        isLassoMode = uiState.isLassoMode,
        selectionMode = uiState.selectionMode,
        isTapMultiSelect = uiState.isTapMultiSelect,
        snapToGridEnabled = uiState.snapToGridEnabled,
        angleSnapEnabled = uiState.angleSnapEnabled,
        isPointerMode = uiState.isPointerMode,
        laserColorHex = uiState.laserColorHex,
        layerCount = uiState.layers.size,
        selectedTapeColorHex = uiState.selectedTapeColorHex,
        customFavoriteColors = customColors,
        onSelectTool = viewModel::selectTool,
        onSelectColor = viewModel::selectColor,
        onSaveCustomColor = viewModel::saveCustomFavoriteColor,
        onRemoveCustomColor = viewModel::removeCustomFavoriteColor,
        onBrushSizeChange = viewModel::updateBrushSize,
        onStrokeStabilizationChange = viewModel::setStrokeStabilization,
        onAddCurrentToPenBox = {
          viewModel.addCurrentToPenBox()
          scope.launch { snackbarHostState.showSnackbar("Added pen to Pen Box") }
        },
        onToggleEraser = viewModel::toggleEraserMode,
        onToggleTapeMode = viewModel::toggleTapeMode,
        onToggleTextBoxMode = viewModel::toggleTextBoxMode,
        onToggleShapeMode = viewModel::toggleShapeMode,
        onSelectShapeKind = viewModel::selectShapeKind,
        onSelectShapeColor = viewModel::selectShapeColor,
        onShapeWidthChange = viewModel::setShapeStrokeWidth,
        onToggleShapeFilled = viewModel::toggleShapeFilled,
        onToggleRuler = viewModel::toggleRuler,
        onToggleLassoMode = viewModel::toggleLassoMode,
        onSelectSelectionMode = viewModel::selectSelectionMode,
        onToggleTapMultiSelect = viewModel::toggleTapMultiSelect,
        onToggleSnapToGrid = viewModel::toggleSnapToGrid,
        onToggleAngleSnap = viewModel::toggleAngleSnap,
        onOpenTablePicker = viewModel::openTablePicker,
        onOpenVideoPicker = {
          canvasVideoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
          )
        },
        onTogglePointerMode = viewModel::togglePointerMode,
        onSelectLaserColor = viewModel::selectLaserColor,
        onOpenImagePicker = viewModel::openImageSourceSheet,
        onOpenLayersPanel = viewModel::openLayersPanel,
        onSelectTapeColor = viewModel::selectTapeColor,
        modifier =
          Modifier
            .align(Alignment.BottomCenter)
            .navigationBarsPadding()
            .padding(bottom = 14.dp),
      )
    }

    Spacer(modifier = Modifier.size(0.dp))
  }
  }

  // Table Size Picker Sheet
  if (uiState.isTablePickerOpen) {
    TableSizePickerSheet(
      onInsertTable = viewModel::insertTable,
      onDismiss = viewModel::closeTablePicker,
    )
  }

  // Convert Selection to Text Preview Dialog (Gemini Vision)
  if (uiState.isConvertTextVisible) {
    ConvertToTextPreviewDialog(
      isLoading = uiState.isConvertTextLoading,
      recognizedText = uiState.convertTextResult,
      errorMessage = uiState.convertTextError,
      onTextChange = viewModel::updateConvertTextResult,
      onReplaceSelection = {
        viewModel.replaceSelectionWithTextBox()
        scope.launch { snackbarHostState.showSnackbar("Replaced selection with text box") }
      },
      onCopyText = {
        clipboardManager.setText(AnnotatedString(uiState.convertTextResult.trim()))
        scope.launch { snackbarHostState.showSnackbar("Copied recognized text") }
      },
      onInsertAsNewBlock = {
        viewModel.insertTextSelectionAsNewBlock()
        scope.launch { snackbarHostState.showSnackbar("Inserted recognized text as new block") }
      },
      onDismiss = viewModel::dismissConvertToText,
    )
  }

  // Save Selection as Image Sheet (Transparent PNG / Theme Match, MediaStore Gallery & FileProvider Share)
  var savePreviewBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var isRenderingSavePreview by remember { mutableStateOf(false) }
  var isSavingSelectionImage by remember { mutableStateOf(false) }

  LaunchedEffect(
    uiState.isSaveImageSheetOpen,
    uiState.saveImageTransparentBg,
    uiState.lassoSelection,
    visuals.isDark,
  ) {
    if (!uiState.isSaveImageSheetOpen) {
      savePreviewBitmap = null
      isRenderingSavePreview = false
      return@LaunchedEffect
    }
    isRenderingSavePreview = true
    savePreviewBitmap = viewModel.renderSelectionExportBitmap(
      transparentBg = uiState.saveImageTransparentBg,
      isDarkTheme = visuals.isDark,
    )
    isRenderingSavePreview = false
  }

  if (uiState.isSaveImageSheetOpen) {
    SaveSelectionImageSheet(
      previewBitmap = savePreviewBitmap,
      isRendering = isRenderingSavePreview,
      isSaving = isSavingSelectionImage,
      transparentBackground = uiState.saveImageTransparentBg,
      onToggleBackground = viewModel::setSaveImageTransparentBg,
      onSaveToGallery = {
        val bmp = savePreviewBitmap ?: return@SaveSelectionImageSheet
        isSavingSelectionImage = true
        scope.launch {
          val result = CanvasSnapshotHelper.saveBitmapToGallery(context, bmp)
          isSavingSelectionImage = false
          val msg = result.fold(
            onSuccess = { "Saved PNG to Pictures/NoteAI" },
            onFailure = { it.message ?: "Could not save image to Gallery" },
          )
          snackbarHostState.showSnackbar(msg)
        }
      },
      onSharePng = {
        val bmp = savePreviewBitmap ?: return@SaveSelectionImageSheet
        isSavingSelectionImage = true
        scope.launch {
          val file = CanvasSnapshotHelper.writePngToShareCache(context, bmp)
          isSavingSelectionImage = false
          if (file == null) {
            snackbarHostState.showSnackbar("Could not prepare PNG for sharing")
          } else {
            runCatching {
              val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file,
              )
              val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
              }
              context.startActivity(Intent.createChooser(shareIntent, "Share Selection PNG"))
            }.onFailure {
              snackbarHostState.showSnackbar("No app available to share image")
            }
          }
        }
      },
      onDismiss = viewModel::closeSaveSelectionImage,
    )
  }

  // Glassmorphic Video Playback Dialog
  val videoToPlay = uiState.activeVideoToPlay
  if (videoToPlay != null) {
    CanvasVideoPlayerDialog(
      video = videoToPlay,
      onDismiss = viewModel::dismissVideoPlayer,
    )
  }

  // Glassmorphic Layers Panel Sheet
  if (uiState.isLayersPanelOpen) {
    LayersPanelSheet(
      layers = uiState.layers,
      activeLayerId = uiState.activeLayerId,
      onSelectLayer = viewModel::selectLayer,
      onToggleVisible = viewModel::toggleLayerVisible,
      onToggleLocked = viewModel::toggleLayerLocked,
      onOpacityChange = viewModel::setLayerOpacity,
      onMoveLayerUp = viewModel::moveLayerUp,
      onMoveLayerDown = viewModel::moveLayerDown,
      onAddLayer = viewModel::addCustomLayer,
      onDeleteLayer = viewModel::deleteCustomLayer,
      onDismiss = viewModel::closeLayersPanel,
    )
  }

  // Canvas Image Source Chooser (Gallery / Camera)
  if (uiState.isImageSourceSheetOpen) {
    CanvasImageSourceSheet(
      onPickGallery = {
        viewModel.closeImageSourceSheet()
        canvasImagePickerLauncher.launch(
          PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
      },
      onTakePhoto = {
        viewModel.closeImageSourceSheet()
        runCatching {
          val dir = NoteImageHelper.getNoteImagesDir(context)
          val file = File(dir, "img_cam_${UUID.randomUUID()}.jpg")
          pendingCameraFile = file
          val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
          canvasCameraLauncher.launch(uri)
        }.onFailure {
          pendingCameraFile?.delete()
          pendingCameraFile = null
          scope.launch { snackbarHostState.showSnackbar("Camera is not available on this device.") }
        }
      },
      onDismiss = viewModel::closeImageSourceSheet,
    )
  }

  // Clear Page Confirmation Dialog
  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      title = { Text(stringResource(R.string.canvas_clear_title)) },
      text = { Text(stringResource(R.string.canvas_clear_body)) },
      confirmButton = {
        TextButton(
          onClick = {
            viewModel.clearPage()
            showClearConfirm = false
          },
          modifier = Modifier.testTag("confirm_clear_page_button"),
        ) {
          Text(
            text = stringResource(R.string.canvas_clear_confirm),
            color = MaterialTheme.colorScheme.error,
          )
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }

  // Live Gemini AI Assistant Bottom Sheet (Group 3)
  if (uiState.isAiSheetOpen) {
    val activeCatPath =
      metadataBundle.note?.categoryId?.let { catId ->
        com.example.data.model.CategoryHierarchyHelper
          .breadcrumbPath(catId, metadataBundle.allCategories)
          .joinToString(" › ") { it.name }
      }
    val appliedTags = metadataBundle.note?.tags?.map { it.name.lowercase() }?.toSet().orEmpty()

    AiAssistantSheet(
      noteTitle = uiState.title,
      strokeCount = uiState.strokes.size,
      isAiConfigured = viewModel.isAiConfigured,
      selectedAction = uiState.selectedAiAction,
      prompt = uiState.aiPrompt,
      isRunning = uiState.aiIsRunning,
      response = uiState.aiResponse,
      savedOcrText = metadataBundle.note?.ocrText.orEmpty(),
      savedAiSummary = uiState.savedAiSummary,
      noteMessages = noteAiMessages,
      appliedCategoryName = activeCatPath,
      appliedTagNames = appliedTags,
      onSelectAction = viewModel::selectAiAction,
      onPromptChange = viewModel::updateAiPrompt,
      onRunAction = { action -> viewModel.runAiAction(action) },
      onSaveOcrText = viewModel::saveOcrText,
      onApplySuggestedCategory = viewModel::applySuggestedCategoryPath,
      onApplySuggestedTag = viewModel::attachTag,
      onClearNoteChat = viewModel::clearNoteAiChat,
      onOpenStudyKit =
        if (aiConfigStorage != null && geminiApiClient != null && noteRepository != null) {
          { showStudyKitSheet = true }
        } else {
          null
        },
      onOpenInfographic = {
        infographicSourceOverride = null
        showInfographicStudio = true
      },
      onDismiss = viewModel::closeAiSheet,
    )
  }

  if (showInfographicStudio) {
    val combinedNoteText = infographicSourceOverride ?: buildString {
      if (uiState.bodyText.isNotBlank()) append(uiState.bodyText.trim())
      val ocr = metadataBundle.note?.ocrText.orEmpty().trim()
      if (ocr.isNotBlank()) {
        if (isNotEmpty()) append("\n\n")
        append(ocr)
      }
      val summary = uiState.savedAiSummary.trim()
      if (summary.isNotBlank()) {
        if (isNotEmpty()) append("\n\n")
        append(summary)
      }
      val textBoxContents = uiState.textBoxes.mapNotNull { it.text.trim().takeIf { t -> t.isNotBlank() } }
      if (textBoxContents.isNotEmpty()) {
        if (isNotEmpty()) append("\n\n")
        append(textBoxContents.joinToString("\n"))
      }
      val transcripts = noteAudioClips.mapNotNull { it.transcript.trim().takeIf { t -> t.isNotBlank() } }
      if (transcripts.isNotEmpty()) {
        if (isNotEmpty()) append("\n\n")
        append(transcripts.joinToString("\n"))
      }
    }
    val isParentCategoryLocked =
      metadataBundle.note?.categoryId?.let { catId ->
        com.example.data.model.CategoryHierarchyHelper
          .breadcrumbPath(catId, metadataBundle.allCategories)
          .any { it.isLocked }
      } == true
    InfographicStudioDialog(
      noteId = uiState.noteId,
      noteTitle = uiState.title.ifBlank { "Untitled Note" },
      noteText = combinedNoteText,
      isLockedNote = uiState.isLocked || metadataBundle.note?.isLocked == true || isParentCategoryLocked,
      preferredLanguageName = AppLanguage.fromCode(appLanguageCode).aiLanguageLabel,
      geminiAiService = viewModel.aiService,
      noteRepository = noteRepository,
      onOpenRichPage = { newId ->
        showInfographicStudio = false
        infographicSourceOverride = null
        onNavigateToNote(newId)
      },
      onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
      onDismiss = {
        showInfographicStudio = false
        infographicSourceOverride = null
      },
    )
  }

  // Unified Study Kit Bottom Sheet (Handwritten Scan, Summary, Quiz, Flashcards, Photo Solver)
  if (showStudyKitSheet && aiConfigStorage != null && geminiApiClient != null && noteRepository != null) {
    val contextText =
      buildString {
        if (uiState.bodyText.isNotBlank()) append(uiState.bodyText.trim())
        val ocr = metadataBundle.note?.ocrText.orEmpty().trim()
        if (ocr.isNotBlank()) {
          if (isNotEmpty()) append("\n\n")
          append(ocr)
        }
      }
    StudyKitSheet(
      noteTitle = uiState.title,
      noteContextText = contextText,
      appLanguageCode = appLanguageCode,
      aiConfigStorage = aiConfigStorage,
      geminiApiClient = geminiApiClient,
      noteRepository = noteRepository,
      isLockedContext = uiState.isLocked,
      sourceNoteId = uiState.noteId,
      onSaveTextToCurrentNote = { text ->
        val merged = if (uiState.bodyText.isBlank()) text else "${uiState.bodyText.trimEnd()}\n\n$text"
        viewModel.updateBodyText(merged)
      },
      onOpenCreatedNote = onNavigateToNote,
      onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
      onDismiss = { showStudyKitSheet = false },
    )
  }

  // Note Details / Metadata Sheet (Group 2: category, color, tags, links & backlinks)
  val activeNote = metadataBundle.note
  if (uiState.isMetadataSheetOpen && activeNote != null) {
    NoteMetadataSheet(
      note = activeNote,
      allNotes = metadataBundle.allNotes,
      allCategories = metadataBundle.allCategories,
      allTags = metadataBundle.allTags,
      customTags = customTags,
      outgoingLinks = metadataBundle.outgoingLinks,
      backlinks = metadataBundle.backlinks,
      onRename = viewModel::renameNote,
      onSelectCategory = viewModel::updateNoteCategory,
      onSelectCoverColor = viewModel::updateNoteCoverColor,
      onTogglePin = viewModel::toggleNotePin,
      onToggleLock = { locked ->
        viewModel.updateNoteLocked(locked)
      },
      onAttachTag = viewModel::attachTag,
      onDetachTag = viewModel::detachTag,
      onAddCustomTag = viewModel::addCustomTag,
      onRemoveCustomTag = viewModel::removeCustomTag,
      onAddLink = viewModel::addOutgoingLink,
      onRemoveLink = viewModel::removeOutgoingLink,
      onNavigateToNote = onNavigateToNote,
      onDismiss = viewModel::closeMetadataSheet,
    )
  }

  // Group 4: Audio Notes & Gemini Transcription Sheet
  if (uiState.isAudioSheetOpen) {
    AudioNotesSheet(
      noteTitle = uiState.title,
      audioClips = noteAudioClips,
      audioClipLabels = audioClipLabels,
      isVaultedNote = uiState.isLocked,
      preferredPlaybackSpeed = audioPlaybackSpeed,
      isAiConfigured = viewModel.isAiConfigured,
      transcribingAudioId = uiState.transcribingAudioId,
      errorMessage = uiState.audioError,
      onPlaybackSpeedChange = viewModel::setAudioPlaybackSpeed,
      onAudioRecorded = viewModel::saveRecordedAudio,
      onRenameAudio = viewModel::renameAudioClip,
      onTranscribeAudio = viewModel::transcribeAudioClip,
      onSummarizeAudio = { clip ->
        val label = audioClipLabels[clip.id]?.takeIf { it.isNotBlank() } ?: "Voice Note"
        viewModel.summarizeAudioClip(clip, displayTitle = label)
      },
      summarizingAudioId = uiState.summarizingAudioId,
      onAppendTranscriptToNote = { text ->
        viewModel.appendTranscriptToBodyAndOcr(text)
        scope.launch { snackbarHostState.showSnackbar("Transcript appended to note text.") }
      },
      onDeleteAudio = viewModel::deleteAudioClip,
      onClearError = viewModel::clearAudioError,
      onDismiss = viewModel::closeAudioSheet,
    )
  }

  // Voice Note AI Summary & Action Items Dialog
  val audioSummary = uiState.audioSummaryResult
  if (audioSummary != null) {
    AlertDialog(
      onDismissRequest = viewModel::dismissAudioSummary,
      title = { Text("${audioSummary.clipTitle} — Summary") },
      text = {
        Column(
          modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Text(
            text = audioSummary.summary,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          if (audioSummary.actionItems.isNotEmpty()) {
            HorizontalDivider()
            Text(
              text = "Action Items (${audioSummary.actionItems.size})",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.primary,
            )
            audioSummary.actionItems.forEach { item ->
              Text(
                text = "☐ $item",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      },
      confirmButton = {
        Button(
          onClick = {
            viewModel.applyAudioSummaryToNote()
            scope.launch { snackbarHostState.showSnackbar("Added summary & action items to note") }
          },
          modifier = Modifier.testTag("apply_audio_summary_button"),
        ) {
          Text("Add to Note")
        }
      },
      dismissButton = {
        TextButton(
          onClick = {
            clipboardManager.setText(AnnotatedString(audioSummary.rawMarkdown))
            viewModel.dismissAudioSummary()
            scope.launch { snackbarHostState.showSnackbar("Summary copied") }
          },
        ) {
          Text("Copy")
        }
      },
    )
  }

  // Group 4: Clean Vector PDF Export Dialog
  if (showPdfExportDialog) {
    PdfExportDialog(
      totalPages = uiState.totalPageCount,
      hasTapes = pageTapes.isNotEmpty(),
      onDismiss = { showPdfExportDialog = false },
      onSaveToDevice = { allPages, includeHidden, includeRevealed ->
        showPdfExportDialog = false
        pendingExportOptions = Triple(allPages, includeHidden, includeRevealed)
        val safeName = uiState.title.replace(Regex("[^a-zA-Z0-9._-]+"), "_").ifBlank { "NoteAI" }
        exportPdfLauncher.launch("${safeName}.pdf")
      },
      onSharePdf = { allPages, includeHidden, includeRevealed ->
        showPdfExportDialog = false
        scope.launch {
          val safeName = uiState.title.replace(Regex("[^a-zA-Z0-9._-]+"), "_").ifBlank { "NoteAI" }
          val outFile = File(PdfDocumentHelper.getExportedPdfCacheDir(context), "${safeName}.pdf")
          val ok =
            try {
              FileOutputStream(outFile).use { out ->
                viewModel.exportToPdfStream(out, allPages, includeHidden, includeRevealed)
              }
            } catch (_: Exception) {
              false
            }
          if (ok) {
            val uri = PdfDocumentHelper.createShareablePdfUri(context, outFile)
            val intent =
              Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
              }
            context.startActivity(Intent.createChooser(intent, "Share NoteAI PDF"))
          } else {
            snackbarHostState.showSnackbar("Failed to generate PDF for sharing.")
          }
        }
      },
    )
  }

  if (showShareSheet) {
    val activeNote = metadataBundle.note
    val isSectionLocked = activeNote?.categoryId?.let { cid ->
      metadataBundle.allCategories.any { it.id == cid && it.isLocked }
    } ?: false
    val isProtected = uiState.isLocked || activeNote?.isLocked == true || isSectionLocked
    val tags = activeNote?.tags?.map { it.name }.orEmpty()
    val updatedAt = activeNote?.updatedAt ?: System.currentTimeMillis()
    val coverColor = activeNote?.coverColor ?: "#1D3557"
    val (cw, ch) = viewModel.exportCanvasSizePx

    val shareContent =
      if (uiState.isTextMode) {
        ShareableContent.SimpleNoteContent(
          noteId = uiState.noteId,
          displayTitle = uiState.title.ifBlank { "Untitled Note" },
          bodyText = uiState.bodyText,
          bodySpans = uiState.bodySpans,
          bodyTextAlign = uiState.bodyTextAlign,
          checklist = uiState.checklist,
          ocrText = activeNote?.ocrText.orEmpty(),
          audioTranscripts = noteAudioClips.mapNotNull { it.transcript.takeIf { t -> t.isNotBlank() } },
          imagePaths = uiState.imagePaths,
          tags = tags,
          updatedAt = updatedAt,
          coverColor = coverColor,
          isLocked = isProtected,
        )
      } else {
        ShareableContent.InkCanvasContent(
          noteId = uiState.noteId,
          displayTitle = uiState.title.ifBlank { "Canvas Note" },
          template = uiState.template,
          pdfFilePath = uiState.pdfFilePath,
          pageIndex = uiState.currentPageIndex,
          totalPageCount = uiState.totalPageCount,
          strokes = uiState.strokes,
          tapes = pageTapes,
          textBoxes = uiState.textBoxes,
          images = uiState.canvasImages,
          shapes = uiState.shapes,
          tables = uiState.tables,
          bodyText = uiState.bodyText,
          checklist = uiState.checklist,
          tags = tags,
          updatedAt = updatedAt,
          isLocked = isProtected,
          canvasWidthPx = cw,
          canvasHeightPx = ch,
          textureStore = viewModel.exportTextureStore,
          pdfPageBitmap = uiState.pdfPageBitmap,
        )
      }

    ShareExportSheet(
      content = shareContent,
      onDismiss = { showShareSheet = false },
      onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
    )
  }

  if (showReminderDialog) {
    ReminderPickerDialog(
      title = uiState.title,
      currentReminderAt = uiState.reminderAt,
      onDismiss = { showReminderDialog = false },
      onSave = { ts ->
        viewModel.updateNoteReminder(ts)
        if (ts != null) {
          ReminderScheduler.scheduleReminder(
            context = context,
            targetId = uiState.noteId,
            targetType = "note",
            title = uiState.title,
            body = uiState.bodyText.take(120),
            triggerAtMs = ts,
          )
          scope.launch { snackbarHostState.showSnackbar("Reminder scheduled.") }
        } else {
          ReminderScheduler.cancelReminder(context, uiState.noteId, "note")
          scope.launch { snackbarHostState.showSnackbar("Reminder cleared.") }
        }
      },
    )
  }

  val editingStyleShape = uiState.editingStyleShapeId?.let { id ->
    uiState.shapes.firstOrNull { it.id == id }
  }
  if (editingStyleShape != null) {
    ShapeStyleEditorSheet(
      shape = editingStyleShape,
      onUpdate = viewModel::updateShapeStyle,
      onDismiss = viewModel::closeShapeStyleEditor,
    )
  }
}

private fun Context.findActivity(): Activity? {
  var current: Context? = this
  while (current is ContextWrapper) {
    if (current is Activity) return current
    current = current.baseContext
  }
  return null
}


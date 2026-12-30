package com.example.ui.canvas

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextSnippet
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.media.NoteExportHelper
import com.example.data.media.PdfDocumentHelper
import com.example.data.model.PaperTemplate
import com.example.data.model.SyncStatus
import com.example.data.reminders.ReminderScheduler
import com.example.ui.components.NoteAiAmbientBackground
import com.example.ui.components.NoteMetadataSheet
import com.example.ui.components.ReminderPickerDialog
import com.example.ui.theme.InkMuted
import com.example.ui.theme.LocalNoteAiVisuals
import com.example.ui.theme.SageSynced
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.launch

@Composable
fun DrawingCanvasScreen(
  viewModel: DrawingViewModel,
  onNavigateBack: () -> Unit,
  onNavigateToNote: (String) -> Unit = {},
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

  var showOverflowMenu by remember { mutableStateOf(false) }
  var showClearConfirm by remember { mutableStateOf(false) }
  var showPdfExportDialog by remember { mutableStateOf(false) }
  var showReminderDialog by remember { mutableStateOf(false) }
  var pendingExportOptions by remember { mutableStateOf(Triple(false, true, false)) }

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
        onCanvasSizeMeasured = viewModel::onCanvasSizeMeasured,
        modifier = Modifier.fillMaxSize(),
      )
    }

    // Gentle empty-page hint that fades out as soon as the user begins sketching
    AnimatedVisibility(
      visible = !uiState.isTextMode && !uiState.isLoading && uiState.isEditing && uiState.strokes.isEmpty() && uiState.pdfPageBitmap == null && pageTapes.isEmpty(),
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

    // Subtle read-only Ink View Mode pill at bottom center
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
          text = stringResource(R.string.editor_read_only_ink_hint),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        )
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
            modifier = Modifier.testTag("canvas_back_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.action_back),
            )
          }

          Column(
            modifier = Modifier.weight(1f).padding(end = 4.dp),
          ) {
            Text(
              text = uiState.title,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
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
                  SyncStatus.LOCAL, SyncStatus.OFFLINE -> MaterialTheme.colorScheme.onSurfaceVariant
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
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          if (uiState.isEditing) {
            IconButton(
              onClick = { if (uiState.isTextMode) viewModel.undoText() else viewModel.undo() },
              enabled = if (uiState.isTextMode) uiState.canUndoText else uiState.canUndo,
              modifier = Modifier.testTag("undo_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Undo,
                contentDescription = stringResource(R.string.action_undo),
                modifier = Modifier.size(21.dp),
              )
            }

            IconButton(
              onClick = { if (uiState.isTextMode) viewModel.redoText() else viewModel.redo() },
              enabled = if (uiState.isTextMode) uiState.canRedoText else uiState.canRedo,
              modifier = Modifier.testTag("redo_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.Redo,
                contentDescription = stringResource(R.string.action_redo),
                modifier = Modifier.size(21.dp),
              )
            }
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
              modifier = Modifier.testTag("canvas_menu_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.MoreVert,
                contentDescription = stringResource(R.string.action_more_options),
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
                enabled = uiState.isEditing && uiState.strokes.isNotEmpty(),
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
          audioError = uiState.audioError,
          onPlaybackSpeedChange = viewModel::setAudioPlaybackSpeed,
          onDictationLanguageChange = viewModel::setDictationLanguageCode,
          onAudioRecorded = viewModel::saveRecordedAudio,
          onRenameAudio = viewModel::renameAudioClip,
          onTranscribeAudio = viewModel::transcribeAudioClip,
          onAppendTranscript = { text ->
            viewModel.appendTranscriptToBodyAndOcr(text)
            scope.launch { snackbarHostState.showSnackbar("Transcript appended to note text.") }
          },
          onDeleteAudio = viewModel::deleteAudioClip,
          onClearAudioError = viewModel::clearAudioError,
          onBodyTextChange = viewModel::updateBodyText,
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
          onJumpToNote = onNavigateToNote,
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
              imageVector = Icons.Outlined.Layers,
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

      // Multi-page / PDF Prev / Next pill bar
      if (uiState.totalPageCount > 1) {
        Surface(
          shape = RoundedCornerShape(50),
          color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
          tonalElevation = 4.dp,
          shadowElevation = 4.dp,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            IconButton(
              onClick = { viewModel.goToPage(uiState.currentPageIndex - 1) },
              enabled = uiState.currentPageIndex > 0,
              modifier = Modifier.testTag("pdf_prev_page_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = "Previous page",
              )
            }
            Text(
              text = "${uiState.currentPageIndex + 1} / ${uiState.totalPageCount}",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.padding(horizontal = 6.dp),
            )
            IconButton(
              onClick = { viewModel.goToPage(uiState.currentPageIndex + 1) },
              enabled = uiState.currentPageIndex < uiState.totalPageCount - 1,
              modifier = Modifier.testTag("pdf_next_page_button"),
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Next page",
              )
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
        isEraserMode = uiState.isEraserMode,
        isTapeMode = uiState.isTapeMode,
        selectedTapeColorHex = uiState.selectedTapeColorHex,
        customFavoriteColors = customColors,
        onSelectTool = viewModel::selectTool,
        onSelectColor = viewModel::selectColor,
        onSaveCustomColor = viewModel::saveCustomFavoriteColor,
        onRemoveCustomColor = viewModel::removeCustomFavoriteColor,
        onBrushSizeChange = viewModel::updateBrushSize,
        onToggleEraser = viewModel::toggleEraserMode,
        onToggleTapeMode = viewModel::toggleTapeMode,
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
      onDismiss = viewModel::closeAiSheet,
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
      onAppendTranscriptToNote = { text ->
        viewModel.appendTranscriptToBodyAndOcr(text)
        scope.launch { snackbarHostState.showSnackbar("Transcript appended to note text.") }
      },
      onDeleteAudio = viewModel::deleteAudioClip,
      onClearError = viewModel::clearAudioError,
      onDismiss = viewModel::closeAudioSheet,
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
}

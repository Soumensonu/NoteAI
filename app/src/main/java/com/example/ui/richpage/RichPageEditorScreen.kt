package com.example.ui.richpage

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatAlignCenter
import androidx.compose.material.icons.outlined.FormatAlignJustify
import androidx.compose.material.icons.outlined.FormatAlignLeft
import androidx.compose.material.icons.outlined.FormatAlignRight
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatColorText
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatStrikethrough
import androidx.compose.material.icons.outlined.FormatUnderlined
import androidx.compose.material.icons.outlined.Highlight
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.media.AudioRecorderHelper
import com.example.data.media.NoteImageHelper
import com.example.data.media.NoteVideoHelper
import com.example.data.media.PdfDocumentHelper
import com.example.data.media.ShareableContent
import com.example.data.model.CanvasVideoItem
import com.example.data.model.RichBlock
import com.example.data.model.RichBlockType
import com.example.data.model.RichCoverBannerPresets
import com.example.data.model.RichHighlightPresets
import com.example.data.model.RichLinkHelper
import com.example.data.model.RichPageFontStyle
import com.example.data.model.RichPageJsonHelper
import com.example.data.model.RichPageTheme
import com.example.data.model.RichSpanEngine
import com.example.data.model.RichSpanStyle
import com.example.data.model.RichTextAlign
import com.example.ui.infographic.InfographicStudioDialog
import com.example.data.model.RichTextColorPresets
import com.example.data.model.toFontFamily
import com.example.ui.components.ShareExportSheet
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun RichPageEditorScreen(
  viewModel: RichPageViewModel,
  onNavigateBack: () -> Unit,
  onNavigateToNote: (String) -> Unit,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }
  val listState = rememberLazyListState()

  var showBlockMenu by remember { mutableStateOf(false) }
  var showOverflowMenu by remember { mutableStateOf(false) }
  var showAppearanceSheet by remember { mutableStateOf(false) }
  var showHyperlinkDialog by remember { mutableStateOf(false) }
  var editingLinkSpan by remember { mutableStateOf<RichSpanStyle?>(null) }
  var linkSnapshot by remember { mutableStateOf<Triple<String, Int, Int>?>(null) }
  var activeActionBlock by remember { mutableStateOf<RichBlock?>(null) }
  var showAiSheet by remember { mutableStateOf(false) }
  var showInfographicStudio by remember { mutableStateOf(false) }
  var showShareSheet by remember { mutableStateOf(false) }
  var showCreateSubPage by remember { mutableStateOf(false) }
  var showDeleteDialog by remember { mutableStateOf(false) }
  var showMindMapModePicker by remember { mutableStateOf(false) }
  var showTextColorRow by remember { mutableStateOf(false) }
  var showHighlightRow by remember { mutableStateOf(false) }
  var activeVideo by remember { mutableStateOf<CanvasVideoItem?>(null) }
  var expandedImageBlock by remember { mutableStateOf<RichBlock?>(null) }
  var expandedMindMapBlockId by remember { mutableStateOf<String?>(null) }

  // Voice Note inline recording state for AUDIO block
  val audioRecorder = remember(context) { AudioRecorderHelper(context) }
  var isRecordingAudio by remember { mutableStateOf(false) }
  var recordingElapsedMs by remember { mutableLongStateOf(0L) }

  LaunchedEffect(isRecordingAudio) {
    while (isRecordingAudio) {
      recordingElapsedMs = audioRecorder.currentElapsedMs()
      delay(250L)
    }
  }
  DisposableEffect(Unit) {
    onDispose {
      if (isRecordingAudio) audioRecorder.stopAndDiscard()
    }
  }

  val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      if (audioRecorder.startRecording(isVaulted = uiState.isLocked)) {
        isRecordingAudio = true
        recordingElapsedMs = 0L
      } else {
        scope.launch { snackbarHostState.showSnackbar("Unable to start audio recording.") }
      }
    } else {
      scope.launch { snackbarHostState.showSnackbar("Microphone permission is needed to record audio notes.") }
    }
  }

  // Zero-permission media pickers
  val coverImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) {
      scope.launch {
        val file = NoteImageHelper.importImageFromUri(context, uri)
        if (file != null) viewModel.setCoverImage(file.absolutePath)
        else snackbarHostState.showSnackbar("Could not load cover image.")
      }
    }
  }
  val customBgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) {
      scope.launch {
        val file = NoteImageHelper.importImageFromUri(context, uri)
        if (file != null) viewModel.setCustomBackgroundImage(file.absolutePath)
        else snackbarHostState.showSnackbar("Could not load background image.")
      }
    }
  }
  val blockImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) {
      scope.launch {
        val file = NoteImageHelper.importImageFromUri(context, uri)
        if (file != null) {
          viewModel.addBlock(RichBlockType.IMAGE, mediaPath = file.absolutePath, mediaTitle = "Image")
        } else {
          snackbarHostState.showSnackbar("Could not import image.")
        }
      }
    }
  }
  val blockVideoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    if (uri != null) {
      scope.launch {
        val imported = NoteVideoHelper.importVideoFromUri(context, uri)
        if (imported != null) {
          viewModel.addBlock(
            type = RichBlockType.VIDEO,
            mediaPath = imported.pathOrUri,
            isContentUri = imported.isContentUri,
            mediaTitle = imported.displayName,
            mediaDurationMs = imported.durationMs,
          )
        } else {
          snackbarHostState.showSnackbar("Could not import video.")
        }
      }
    }
  }
  val blockPdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
    if (uri != null) {
      scope.launch {
        val pdfFile = PdfDocumentHelper.importPdfFromUri(context, uri)
        if (pdfFile != null) {
          viewModel.addBlock(RichBlockType.PDF, mediaPath = pdfFile.absolutePath, mediaTitle = "PDF Document")
        } else {
          snackbarHostState.showSnackbar("Could not import PDF file.")
        }
      }
    }
  }

  // Handle system back cleanly
  BackHandler {
    viewModel.flushSaveImmediately()
    onNavigateBack()
  }

  val palette = remember(uiState.document.theme) { paletteForTheme(uiState.document.theme) }
  var bgBitmap by remember(uiState.document.customBgImagePath) { mutableStateOf<Bitmap?>(null) }
  LaunchedEffect(uiState.document.customBgImagePath) {
    val path = uiState.document.customBgImagePath
    bgBitmap = if (!path.isNullOrBlank()) NoteImageHelper.loadThumbnail(path, 1200) else null
  }

  var coverBitmap by remember(uiState.document.coverType, uiState.document.coverValue) { mutableStateOf<Bitmap?>(null) }
  LaunchedEffect(uiState.document.coverType, uiState.document.coverValue) {
    coverBitmap = if (uiState.document.coverType == "IMAGE" && uiState.document.coverValue.isNotBlank()) {
      NoteImageHelper.loadThumbnail(uiState.document.coverValue, 1280)
    } else null
  }

  // Compute visible blocks respecting collapsed Toggle / Toggle Headings
  val visibleBlocks = remember(uiState.document.blocks) {
    val out = mutableListOf<RichBlock>()
    var hideDepth: Int? = null
    uiState.document.blocks.forEach { block ->
      val isToggleHeading = block.type in setOf(RichBlockType.TOGGLE_H1, RichBlockType.TOGGLE_H2, RichBlockType.TOGGLE_H3)
      val isHeading = block.type in setOf(
        RichBlockType.H1, RichBlockType.H2, RichBlockType.H3, RichBlockType.H4,
        RichBlockType.TOGGLE_H1, RichBlockType.TOGGLE_H2, RichBlockType.TOGGLE_H3,
      )
      val depth = RichPageJsonHelper.headingDepth(block.type)

      if (hideDepth != null) {
        if (isHeading && depth <= hideDepth!!) {
          hideDepth = null
        } else {
          return@forEach
        }
      }
      out.add(block)
      if (isToggleHeading && !block.isExpanded) {
        hideDepth = depth
      }
    }
    out
  }

  val topBarBg = if (palette.isDark) Color(0xFF0A1120).copy(alpha = 0.90f) else Color.White.copy(alpha = 0.92f)
  val topIconTint = if (palette.isDark) Color.White else Color(0xFF0F172A)
  val topDisabledTint = topIconTint.copy(alpha = 0.35f)

  Scaffold(
    snackbarHost = { SnackbarHost(snackbarHostState) },
    containerColor = palette.bg,
    modifier = Modifier.fillMaxSize(),
  ) { innerPadding ->
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(palette.bg)
        .padding(bottom = innerPadding.calculateBottomPadding()),
    ) {
      // Optional custom background image
      if (uiState.document.theme == RichPageTheme.CUSTOM_IMAGE && bgBitmap != null) {
        Image(
          bitmap = bgBitmap!!.asImageBitmap(),
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize(),
          alpha = 0.32f,
        )
      }

      Column(modifier = Modifier.fillMaxSize().imePadding()) {
        // Glass Top Bar
        Surface(
          color = topBarBg,
          shadowElevation = 4.dp,
          border = BorderStroke(0.8.dp, palette.border),
          modifier = Modifier.fillMaxWidth().statusBarsPadding(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = {
                viewModel.flushSaveImmediately()
                onNavigateBack()
              },
              modifier = Modifier.testTag("rich_page_back_button"),
            ) {
              Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = topIconTint)
            }
            Text(
              text = "${uiState.document.iconEmoji} ${uiState.title.ifBlank { "Untitled Page" }}",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color = topIconTint,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
            if (uiState.isEditing) {
              IconButton(onClick = viewModel::undo, enabled = uiState.canUndo) {
                Icon(
                  Icons.AutoMirrored.Rounded.Undo,
                  contentDescription = "Undo",
                  tint = if (uiState.canUndo) topIconTint else topDisabledTint,
                )
              }
              IconButton(onClick = viewModel::redo, enabled = uiState.canRedo) {
                Icon(
                  Icons.AutoMirrored.Rounded.Redo,
                  contentDescription = "Redo",
                  tint = if (uiState.canRedo) topIconTint else topDisabledTint,
                )
              }
            }

            // View / Edit Pill Toggle
            Surface(
              shape = RoundedCornerShape(50),
              color = if (uiState.isEditing) Color(0xFF0EA5E9) else Color(0xFF22D3EE).copy(alpha = 0.16f),
              border = BorderStroke(1.dp, if (uiState.isEditing) Color(0xFF38BDF8) else palette.linkColor.copy(alpha = 0.5f)),
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(50))
                .clickable { viewModel.setEditing(!uiState.isEditing) }
                .testTag("rich_page_edit_toggle"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = if (uiState.isEditing) Icons.Outlined.Visibility else Icons.Outlined.Edit,
                  contentDescription = null,
                  tint = if (uiState.isEditing) Color.White else palette.linkColor,
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text = if (uiState.isEditing) "View" else "Edit",
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = FontWeight.SemiBold,
                  color = if (uiState.isEditing) Color.White else palette.linkColor,
                )
              }
            }

            IconButton(
              onClick = {
                viewModel.flushSaveImmediately()
                showShareSheet = true
              },
              modifier = Modifier.testTag("rich_page_share_button"),
            ) {
              Icon(Icons.Outlined.Share, contentDescription = "Share & Export", tint = topIconTint)
            }

            Box {
              IconButton(onClick = { showOverflowMenu = true }) {
                Icon(Icons.Outlined.MoreVert, contentDescription = "Page options", tint = topIconTint)
              }
              DropdownMenu(expanded = showOverflowMenu, onDismissRequest = { showOverflowMenu = false }) {
                DropdownMenuItem(
                  text = { Text("Cover, Icon & Theme") },
                  leadingIcon = { Icon(Icons.Outlined.Palette, contentDescription = null) },
                  onClick = { showOverflowMenu = false; showAppearanceSheet = true },
                )
                DropdownMenuItem(
                  text = { Text("NoteAI Assistant") },
                  leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null) },
                  onClick = { showOverflowMenu = false; showAiSheet = true },
                )
                DropdownMenuItem(
                  text = { Text("View as Mind Map") },
                  leadingIcon = { Icon(Icons.Outlined.AccountTree, contentDescription = null, tint = Color(0xFF22D3EE)) },
                  onClick = { showOverflowMenu = false; viewModel.viewPageAsMindMap() },
                )
                DropdownMenuItem(
                  text = { Text("AI Generate Mind Map") },
                  leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Color(0xFFA78BFA)) },
                  onClick = { showOverflowMenu = false; viewModel.aiGenerateMindMap() },
                )
                DropdownMenuItem(
                  text = { Text("Generate Infographic") },
                  leadingIcon = { Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Color(0xFF22D3EE)) },
                  onClick = { showOverflowMenu = false; showInfographicStudio = true },
                  modifier = Modifier.testTag("rich_menu_generate_infographic"),
                )
                DropdownMenuItem(
                  text = { Text("Share & Export") },
                  leadingIcon = { Icon(Icons.Outlined.Share, contentDescription = null) },
                  onClick = {
                    showOverflowMenu = false
                    viewModel.flushSaveImmediately()
                    showShareSheet = true
                  },
                )
                HorizontalDivider()
                DropdownMenuItem(
                  text = { Text("Move to Recycle Bin", color = MaterialTheme.colorScheme.error) },
                  leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                  onClick = { showOverflowMenu = false; showDeleteDialog = true },
                )
              }
            }
          }
        }

        // Scrollable Rich Formatting Toolbar (Edit Mode)
        AnimatedVisibility(visible = uiState.isEditing) {
          val activeStyle = uiState.activeStyle
          val activeAlign = uiState.focusedBlock?.textAlign ?: RichTextAlign.LEFT
          Column {
            RichFormattingToolbar(
              focusedType = uiState.focusedBlock?.type,
              defaultFontStyle = uiState.document.defaultFontStyle,
              activeStyle = activeStyle,
              activeAlign = activeAlign,
              hasSelectedText = uiState.hasSelectedText,
              palette = palette,
              onSelectBlockType = { type ->
                val targetId = uiState.focusedBlockId
                if (targetId != null) viewModel.turnBlockInto(targetId, type)
                else viewModel.addBlock(type)
              },
              onToggleFlag = { flag ->
                val appliedToSelection = viewModel.toggleSpanFlag(flag)
                if (!appliedToSelection && uiState.focusedBlock?.text.isNullOrEmpty()) {
                  scope.launch { snackbarHostState.showSnackbar("Style armed for newly typed text.") }
                }
              },
              onCycleFontSize = {
                val cur = activeStyle.fontSizeSp
                val next = when {
                  cur == null -> 18f
                  cur < 20f -> 22f
                  else -> null
                }
                viewModel.applyFontSize(next)
              },
              onCycleFontStyle = {
                val next = when (uiState.document.defaultFontStyle) {
                  RichPageFontStyle.SANS -> RichPageFontStyle.SERIF
                  RichPageFontStyle.SERIF -> RichPageFontStyle.MONO
                  RichPageFontStyle.MONO -> RichPageFontStyle.SANS
                }
                viewModel.setDefaultFontStyle(next)
              },
              onToggleTextColorRow = {
                showTextColorRow = !showTextColorRow
                showHighlightRow = false
              },
              onToggleHighlightRow = {
                showHighlightRow = !showHighlightRow
                showTextColorRow = false
              },
              onSelectAlign = viewModel::setBlockTextAlign,
              onOpenHyperlink = {
                val focused = uiState.focusedBlock
                val targetBlockId = focused?.id
                val preserved = focused?.let { uiState.effectiveSelectionRange(it) }
                val snapStart = preserved?.first ?: uiState.activeSelectionStart
                val snapEnd = preserved?.second ?: uiState.activeSelectionEnd
                editingLinkSpan = null
                linkSnapshot = if (targetBlockId != null) Triple(targetBlockId, snapStart, snapEnd) else null
                showHyperlinkDialog = true
              },
              onOpenAddBlock = { showBlockMenu = true },
            )
            AnimatedVisibility(visible = showTextColorRow) {
              ColorSwatchStrip(
                label = "Text",
                colors = RichTextColorPresets,
                palette = palette,
                onPick = { viewModel.applyTextColor(it); showTextColorRow = false },
              )
            }
            AnimatedVisibility(visible = showHighlightRow) {
              ColorSwatchStrip(
                label = "Highlight",
                colors = RichHighlightPresets,
                palette = palette,
                onPick = { viewModel.applyHighlightColor(it); showHighlightRow = false },
              )
            }
          }
        }

        // Inline Voice Recording Bar when recording an AUDIO block
        AnimatedVisibility(visible = isRecordingAudio) {
          Surface(
            color = Color(0xFF1F1226),
            border = BorderStroke(1.dp, Color(0xFFFB7185).copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp),
            shape = RoundedCornerShape(14.dp),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(Color(0xFFFB7185)))
              Text(
                text = "Recording ${AudioRecorderHelper.formatDuration(recordingElapsedMs)}",
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
              )
              TextButton(onClick = { audioRecorder.stopAndDiscard(); isRecordingAudio = false }) {
                Text("Cancel", color = Color(0xFFFDA4AF))
              }
              Surface(
                shape = RoundedCornerShape(10.dp),
                color = Color(0xFF10B981),
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable {
                  isRecordingAudio = false
                  val saved = audioRecorder.stopAndSave()
                  if (saved != null) {
                    viewModel.addBlock(
                      type = RichBlockType.AUDIO,
                      mediaPath = saved.file.absolutePath,
                      mediaTitle = "Voice Note",
                      mediaDurationMs = saved.durationMs,
                    )
                  }
                },
              ) {
                Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Outlined.Stop, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                  Spacer(Modifier.width(4.dp))
                  Text("Save", color = Color.White, fontWeight = FontWeight.SemiBold)
                }
              }
            }
          }
        }

        if (uiState.isLoading) {
          Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = palette.linkColor)
          }
        } else {
          LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(bottom = 84.dp),
          ) {
            // Cover Banner
            item(key = "cover_banner") {
              if (uiState.document.coverType != "NONE") {
                Box(modifier = Modifier.fillMaxWidth().height(138.dp)) {
                  when (uiState.document.coverType) {
                    "IMAGE" -> {
                      val bmp = coverBitmap
                      if (bmp != null) {
                        Image(
                          bitmap = bmp.asImageBitmap(),
                          contentDescription = "Page cover",
                          contentScale = ContentScale.Crop,
                          modifier = Modifier.fillMaxSize(),
                        )
                      } else {
                        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF1E293B)))
                      }
                    }
                    else -> {
                      val preset = RichCoverBannerPresets.firstOrNull { it.key == uiState.document.coverValue }
                        ?: RichCoverBannerPresets.first()
                      Box(
                        modifier = Modifier.fillMaxSize().background(
                          Brush.horizontalGradient(
                            listOf(
                              RichPageJsonHelper.parseHexColorSafe(preset.startHex),
                              RichPageJsonHelper.parseHexColorSafe(preset.endHex),
                            )
                          )
                        ),
                      )
                    }
                  }
                  if (uiState.isEditing) {
                    Row(
                      modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp),
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Black.copy(alpha = 0.62f),
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { showAppearanceSheet = true },
                      ) {
                        Text("Change cover", color = Color.White, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                      }
                      Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Black.copy(alpha = 0.62f),
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { viewModel.removeCover() },
                      ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Remove cover", tint = Color.White, modifier = Modifier.padding(5.dp).size(15.dp))
                      }
                    }
                  }
                }
              }
            }

            // Breadcrumbs + Icon + Editable Title
            item(key = "page_header") {
              Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                if (uiState.breadcrumbs.isNotEmpty()) {
                  Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    uiState.breadcrumbs.forEach { crumb ->
                      Text(
                        text = crumb.title,
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.linkColor,
                        modifier = Modifier
                          .clip(RoundedCornerShape(6.dp))
                          .clickable { onNavigateToNote(crumb.noteId) }
                          .padding(horizontal = 4.dp, vertical = 2.dp),
                      )
                      Icon(
                        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = palette.textSecondary,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                    Text(
                      text = uiState.title.ifBlank { "Untitled Page" },
                      style = MaterialTheme.typography.labelMedium,
                      color = palette.textSecondary,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }

                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.cardBg,
                    border = BorderStroke(1.dp, palette.border),
                    modifier = Modifier
                      .minimumInteractiveComponentSize()
                      .clip(RoundedCornerShape(14.dp))
                      .clickable(enabled = uiState.isEditing) { showAppearanceSheet = true },
                  ) {
                    Text(
                      text = uiState.document.iconEmoji,
                      fontSize = 28.sp,
                      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                  }

                  if (uiState.isEditing) {
                    BasicTextField(
                      value = uiState.title,
                      onValueChange = viewModel::updateTitle,
                      textStyle = TextStyle(
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                        fontFamily = uiState.document.defaultFontStyle.toFontFamily(),
                      ),
                      cursorBrush = SolidColor(palette.linkColor),
                      modifier = Modifier.weight(1f).testTag("rich_page_title_input"),
                      decorationBox = { inner ->
                        Box {
                          if (uiState.title.isEmpty()) {
                            Text("Untitled Page", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = palette.textSecondary.copy(alpha = 0.5f))
                          }
                          inner()
                        }
                      },
                    )
                  } else {
                    Text(
                      text = uiState.title.ifBlank { "Untitled Page" },
                      style = MaterialTheme.typography.headlineMedium,
                      fontWeight = FontWeight.Bold,
                      color = palette.textPrimary,
                      fontFamily = uiState.document.defaultFontStyle.toFontFamily(),
                      modifier = Modifier.weight(1f),
                    )
                  }
                }
              }
            }

            // Blocks List
            var runningNum = 0
            itemsIndexed(visibleBlocks, key = { _, b -> b.id }) { idx, block ->
              val currentNum = if (block.type == RichBlockType.NUMBERED) ++runningNum else { runningNum = 0; 0 }
              Box(modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)) {
                RichBlockRow(
                  block = block,
                  document = uiState.document,
                  numberedIndex = currentNum,
                  isEditing = uiState.isEditing,
                  isFocused = uiState.focusedBlockId == block.id,
                  palette = palette,
                  onFocus = { viewModel.focusBlock(block.id) },
                  onSelectionChange = { s, e -> viewModel.updateSelection(block.id, s, e) },
                  onTextChange = { text, s, e -> viewModel.updateBlockText(block.id, text, s, e) },
                  onToggleChecked = { viewModel.toggleTodoChecked(block.id) },
                  onToggleExpanded = { viewModel.toggleBlockExpanded(block.id) },
                  onUpdateTable = { viewModel.updateTableData(block.id, it) },
                  onUpdateMcq = { mcq, rec -> viewModel.updateMcqData(block.id, mcq, rec) },
                  onUpdateCardGrid = { viewModel.updateCardGridData(block.id, it) },
                  onUpdateStyledBox = { viewModel.updateStyledBoxData(block.id, it) },
                  onUpdateMatrix = { viewModel.updateMatrixData(block.id, it) },
                  onUpdateStepFlow = { viewModel.updateStepFlowData(block.id, it) },
                  onUpdateMindMap = { viewModel.updateMindMapData(block.id, it) },
                  onOpenBlockMenu = { activeActionBlock = block },
                  onClickNoteLink = { targetId ->
                    val target = uiState.allNotesById[targetId]
                    when {
                      target == null || target.isTrashed -> {
                        scope.launch { snackbarHostState.showSnackbar("Linked note was moved or deleted.") }
                      }
                      target.isLocked && !uiState.isLocked -> {
                        scope.launch { snackbarHostState.showSnackbar("This note is protected in Secret Vault.") }
                      }
                      else -> {
                        runCatching {
                          viewModel.flushSaveImmediately()
                          onNavigateToNote(targetId)
                        }.onFailure {
                          scope.launch { snackbarHostState.showSnackbar("Could not open linked note.") }
                        }
                      }
                    }
                  },
                  onClickUrlLink = { url ->
                    val errorMsg = RichLinkHelper.openExternalUrlSafely(context, url)
                    if (errorMsg != null) {
                      scope.launch { snackbarHostState.showSnackbar(errorMsg) }
                    }
                  },
                  onEditLink = { span ->
                    editingLinkSpan = span
                    linkSnapshot = Triple(block.id, span.start, span.end)
                    showHyperlinkDialog = true
                  },
                  onRemoveLink = { span -> viewModel.removeHyperlink(block.id, span) },
                  onJumpToBlockId = { targetBlockId ->
                    val targetIdx = visibleBlocks.indexOfFirst { it.id == targetBlockId }
                    if (targetIdx >= 0) {
                      scope.launch { listState.animateScrollToItem(targetIdx + 2) }
                    }
                  },
                  onPlayVideo = { vBlock ->
                    val path = vBlock.mediaPath ?: return@RichBlockRow
                    activeVideo = CanvasVideoItem(
                      id = vBlock.id,
                      videoPathOrUri = path,
                      isContentUri = vBlock.isContentUri,
                      displayName = vBlock.mediaTitle.ifBlank { "Video" },
                      durationMs = vBlock.mediaDurationMs,
                    )
                  },
                  onExpandImage = { imgBlock -> expandedImageBlock = imgBlock },
                  onExpandMindMap = { mmBlock -> expandedMindMapBlockId = mmBlock.id },
                  onOpenPdf = { pdfBlock ->
                    val path = pdfBlock.mediaPath ?: return@RichBlockRow
                    openPdfExternally(context, path)
                  },
                  pendingCursorJump =
                    if (uiState.pendingCursorJump?.first == block.id) uiState.pendingCursorJump?.second else null,
                  onConsumeCursorJump = { viewModel.consumePendingCursorJump(block.id) },
                )
              }
            }

            // + Add Block Button (Edit Mode)
            if (uiState.isEditing) {
              item(key = "add_block_cta") {
                OutlinedButton(
                  onClick = { showBlockMenu = true },
                  modifier = Modifier
                    .padding(horizontal = 18.dp, vertical = 10.dp)
                    .fillMaxWidth()
                    .testTag("rich_page_add_block_button"),
                  shape = RoundedCornerShape(14.dp),
                ) {
                  Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Add Block (Heading, Toggle, Table, MCQ, Media...)")
                }
              }
            }

            // Sub-Pages Section
            item(key = "subpages_section") {
              Column(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                HorizontalDivider(color = palette.border)
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Sub-pages",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = palette.textPrimary,
                  )
                  TextButton(onClick = { showCreateSubPage = true }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Sub-page")
                  }
                }
                if (uiState.childPages.isEmpty()) {
                  Text(
                    text = "Break long chapters into nested sub-pages.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                  )
                } else {
                  uiState.childPages.forEach { child ->
                    Surface(
                      shape = RoundedCornerShape(12.dp),
                      color = palette.cardBg,
                      border = BorderStroke(1.dp, palette.border),
                      modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                          viewModel.flushSaveImmediately()
                          onNavigateToNote(child.id)
                        },
                    ) {
                      Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                      ) {
                        Icon(Icons.Outlined.Description, contentDescription = null, tint = palette.linkColor, modifier = Modifier.size(18.dp))
                        Text(
                          text = child.title.ifBlank { "Untitled Sub-page" },
                          style = MaterialTheme.typography.bodyMedium,
                          fontWeight = FontWeight.Medium,
                          color = palette.textPrimary,
                          modifier = Modifier.weight(1f),
                        )
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = palette.textSecondary)
                      }
                    }
                  }
                }
              }
            }

            // Metadata Footer
            item(key = "metadata_footer") {
              val formattedDate = remember(uiState.updatedAt) {
                DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(uiState.updatedAt))
              }
              Text(
                text = "${uiState.wordCount} words  •  ${uiState.charCount} characters  •  Edited $formattedDate",
                style = MaterialTheme.typography.labelSmall,
                color = palette.textSecondary,
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 18.dp, vertical = 10.dp)
                  .navigationBarsPadding(),
              )
            }
          }
        }
      }
    }
  }

  // ---- Modals & Sheets ----
  if (showBlockMenu) {
    RichPageBlockMenuSheet(
      onSelectType = { type ->
        showBlockMenu = false
        when (type) {
          RichBlockType.IMAGE -> blockImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          RichBlockType.VIDEO -> blockVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
          RichBlockType.PDF -> blockPdfPicker.launch(arrayOf("application/pdf"))
          RichBlockType.AUDIO -> {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
            if (granted) {
              if (audioRecorder.startRecording(isVaulted = uiState.isLocked)) {
                isRecordingAudio = true
                recordingElapsedMs = 0L
              }
            } else {
              recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
          }
          RichBlockType.MIND_MAP -> showMindMapModePicker = true
          else -> viewModel.addBlock(type)
        }
      },
      onDismiss = { showBlockMenu = false },
    )
  }

  if (showMindMapModePicker) {
    androidx.compose.material3.AlertDialog(
      onDismissRequest = { showMindMapModePicker = false },
      title = { Text("Choose Diagram Mode") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedButton(
            onClick = {
              showMindMapModePicker = false
              viewModel.addMindMapBlock(com.example.data.model.MindMapLayoutMode.MIND_MAP_RADIAL)
            },
            modifier = Modifier.fillMaxWidth().testTag("mindmap_mode_radial"),
          ) { Text("Radial Mind Map") }
          OutlinedButton(
            onClick = {
              showMindMapModePicker = false
              viewModel.addMindMapBlock(com.example.data.model.MindMapLayoutMode.MIND_MAP_LR)
            },
            modifier = Modifier.fillMaxWidth().testTag("mindmap_mode_lr"),
          ) { Text("Left-to-Right Mind Map") }
          OutlinedButton(
            onClick = {
              showMindMapModePicker = false
              viewModel.addMindMapBlock(com.example.data.model.MindMapLayoutMode.FLOWCHART_TB)
            },
            modifier = Modifier.fillMaxWidth().testTag("mindmap_mode_flowchart"),
          ) { Text("Top-to-Bottom Flowchart") }
          TextButton(
            onClick = {
              showMindMapModePicker = false
              viewModel.viewPageAsMindMap()
            },
            modifier = Modifier.fillMaxWidth(),
          ) { Text("Auto-build from Page Headings & Bullets") }
        }
      },
      confirmButton = {
        TextButton(onClick = { showMindMapModePicker = false }) { Text("Cancel") }
      },
    )
  }

  uiState.previewMindMapData?.let { previewData ->
    androidx.compose.ui.window.Dialog(
      onDismissRequest = { viewModel.dismissMindMapPreview() },
      properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .padding(14.dp),
        shape = RoundedCornerShape(22.dp),
        color = if (palette.isDark) Color(0xFF0C1528) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, Color(0xFF22D3EE).copy(alpha = 0.45f)),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = if (uiState.isGeneratingMindMap) "Generating with NoteAI Assistant…" else "Mind Map Preview",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
              )
              Text(
                text = "Original page text stays untouched",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            if (uiState.isGeneratingMindMap) {
              CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = Color(0xFF22D3EE))
            }
            IconButton(onClick = { viewModel.dismissMindMapPreview() }) {
              Icon(Icons.Rounded.Close, contentDescription = "Close preview")
            }
          }
          uiState.mindMapAiError?.let { err ->
            Text(err, style = MaterialTheme.typography.bodySmall, color = Color(0xFFF59E0B))
          }
          com.example.ui.mindmap.InteractiveMindMapViewport(
            data = previewData,
            isEditing = true,
            viewportHeight = 360.dp,
            onUpdate = viewModel::updatePreviewMindMap,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
          ) {
            TextButton(onClick = { viewModel.aiGenerateMindMap(previewData.layoutMode) }) {
              Text("AI Refine")
            }
            androidx.compose.material3.Button(
              onClick = {
                viewModel.insertPreviewMindMapAsBlock()
                scope.launch { snackbarHostState.showSnackbar("Inserted Mind Map block into page.") }
              },
              modifier = Modifier.testTag("insert_mindmap_preview_btn"),
            ) {
              Text("Insert as Block")
            }
          }
        }
      }
    }
  }

  activeActionBlock?.let { block ->
    val idx = uiState.document.blocks.indexOfFirst { it.id == block.id }
    BlockActionsSheet(
      block = block,
      canMoveUp = idx > 0,
      canMoveDown = idx in 0 until uiState.document.blocks.lastIndex,
      onTurnInto = { viewModel.turnBlockInto(block.id, it) },
      onConvertToSubPage = {
        viewModel.convertBlockToSubPage(
          blockId = block.id,
          onDone = { _, title ->
            scope.launch { snackbarHostState.showSnackbar("Created sub-page \"$title\"") }
          },
          onError = { msg ->
            scope.launch { snackbarHostState.showSnackbar(msg) }
          },
        )
      },
      onSetColor = { viewModel.setBlockAccentColor(block.id, it) },
      onDuplicate = { viewModel.duplicateBlock(block.id) },
      onMoveUp = { viewModel.moveBlockUp(block.id) },
      onMoveDown = { viewModel.moveBlockDown(block.id) },
      onAskAi = {
        showAiSheet = true
        viewModel.askAi("Explain or expand this block clearly.", block = block)
      },
      onCopyLink = {
        val linkRef = "noteai://page/${uiState.noteId}#${block.id}"
        copyToClipboard(context, "Block Link", linkRef)
        scope.launch { snackbarHostState.showSnackbar("Copied link to block.") }
      },
      onDelete = { viewModel.deleteBlock(block.id) },
      onDismiss = { activeActionBlock = null },
    )
  }

  if (showHyperlinkDialog) {
    val snap = linkSnapshot
    val spanToEdit = editingLinkSpan
    val snapBlock = snap?.let { (bid, _, _) -> uiState.document.blocks.firstOrNull { it.id == bid } }
    val selectedPreview =
      if (snapBlock != null && spanToEdit != null) {
        RichSpanEngine.safeSubstring(snapBlock.text, spanToEdit.start, spanToEdit.end)
      } else if (snapBlock != null && snap != null) {
        RichSpanEngine.safeSubstring(snapBlock.text, snap.second, snap.third)
      } else {
        ""
      }

    HyperlinkDialog(
      linkableNotes = uiState.linkableNotes,
      initialDisplayText = selectedPreview,
      initialUrl = spanToEdit?.linkUrl.orEmpty(),
      initialTab = if (spanToEdit?.linkUrl != null) 1 else 0,
      onLinkNote = { target, display ->
        val capturedSnap = linkSnapshot
        val capturedSpan = editingLinkSpan
        showHyperlinkDialog = false
        editingLinkSpan = null
        linkSnapshot = null
        scope.launch {
          try {
            val blockId = capturedSnap?.first ?: viewModel.addBlock(RichBlockType.TEXT)
            val s = capturedSpan?.start ?: capturedSnap?.second ?: 0
            val e = capturedSpan?.end ?: capturedSnap?.third ?: 0
            val ok = viewModel.applyHyperlink(
              blockId = blockId,
              start = s,
              end = e,
              displayTextOverride = display.ifBlank { target.title },
              linkNoteId = target.id,
              linkUrl = null,
            )
            if (!ok) {
              snackbarHostState.showSnackbar("Could not insert link. Please try again.")
            }
          } catch (_: Exception) {
            snackbarHostState.showSnackbar("Could not insert link. Please try again.")
          }
        }
      },
      onLinkUrl = { url, display ->
        val capturedSnap = linkSnapshot
        val capturedSpan = editingLinkSpan
        showHyperlinkDialog = false
        editingLinkSpan = null
        linkSnapshot = null
        scope.launch {
          try {
            val blockId = capturedSnap?.first ?: viewModel.addBlock(RichBlockType.TEXT)
            val s = capturedSpan?.start ?: capturedSnap?.second ?: 0
            val e = capturedSpan?.end ?: capturedSnap?.third ?: 0
            val ok = viewModel.applyHyperlink(
              blockId = blockId,
              start = s,
              end = e,
              displayTextOverride = display.ifBlank { url },
              linkNoteId = null,
              linkUrl = url,
            )
            if (!ok) {
              snackbarHostState.showSnackbar("Please enter a valid URL.")
            }
          } catch (_: Exception) {
            snackbarHostState.showSnackbar("Could not insert link. Please try again.")
          }
        }
      },
      onDismiss = {
        showHyperlinkDialog = false
        editingLinkSpan = null
        linkSnapshot = null
      },
    )
  }

  if (showAppearanceSheet) {
    RichPageAppearanceSheet(
      document = uiState.document,
      onSelectEmoji = viewModel::setIconEmoji,
      onSelectCoverPreset = viewModel::setCoverGradient,
      onPickCoverImage = {
        showAppearanceSheet = false
        coverImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
      },
      onRemoveCover = viewModel::removeCover,
      onSelectTheme = viewModel::setTheme,
      onPickCustomBgImage = {
        showAppearanceSheet = false
        customBgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
      },
      onSelectFontStyle = viewModel::setDefaultFontStyle,
      onDismiss = { showAppearanceSheet = false },
    )
  }

  if (showShareSheet) {
    ShareExportSheet(
      content = ShareableContent.RichPageContent(
        noteId = uiState.noteId,
        displayTitle = uiState.title.ifBlank { "Untitled Page" },
        document = uiState.document,
        tags = uiState.tags,
        updatedAt = uiState.updatedAt,
        coverColor = uiState.coverColor,
        isLocked = uiState.isVaultProtected || uiState.isLocked,
      ),
      onDismiss = { showShareSheet = false },
      onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
    )
  }

  if (showAiSheet) {
    RichPageAiSheet(
      title = uiState.aiTitle,
      isLoading = uiState.isAiLoading,
      responseText = uiState.aiResponse,
      isError = uiState.aiError,
      isAiConfigured = viewModel.isAiConfigured,
      onQuickPrompt = { prompt ->
        val block = uiState.aiContextBlockId?.let { id -> uiState.document.blocks.firstOrNull { it.id == id } }
        viewModel.askAi(prompt, block = block)
      },
      onInsertAsBlock = {
        viewModel.insertAiResponseAsBlock()
        showAiSheet = false
      },
      onCopy = { text ->
        copyToClipboard(context, "AI Response", text)
        scope.launch { snackbarHostState.showSnackbar("Copied to clipboard.") }
      },
      onGenerateInfographic = {
        showAiSheet = false
        showInfographicStudio = true
      },
      onDismiss = {
        showAiSheet = false
        viewModel.dismissAiSheet()
      },
    )
  }

  if (showInfographicStudio) {
    InfographicStudioDialog(
      noteId = uiState.noteId,
      noteTitle = uiState.title.ifBlank { "Untitled Page" },
      noteText = RichPageJsonHelper.buildPlainText(uiState.document),
      isLockedNote = uiState.isLocked || uiState.isVaultProtected,
      preferredLanguageName = viewModel.languageName,
      geminiAiService = viewModel.aiService,
      noteRepository = viewModel.repository,
      onOpenRichPage = { newId ->
        showInfographicStudio = false
        onNavigateToNote(newId)
      },
      onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
      onDismiss = { showInfographicStudio = false },
    )
  }

  if (uiState.pendingVaultMindMapLayout != null) {
    androidx.compose.material3.AlertDialog(
      onDismissRequest = viewModel::dismissVaultMindMapAi,
      title = { Text("Locked Note Privacy Check") },
      text = {
        Text(
          "This page is inside your Secret Vault. Allow sending its text to Gemini AI to generate a Mind Map?",
        )
      },
      confirmButton = {
        androidx.compose.material3.Button(
          onClick = viewModel::confirmVaultMindMapAi,
          modifier = Modifier.testTag("vault_mindmap_confirm_btn"),
        ) {
          Text("Send & Generate")
        }
      },
      dismissButton = {
        TextButton(
          onClick = viewModel::dismissVaultMindMapAi,
          modifier = Modifier.testTag("vault_mindmap_cancel_btn"),
        ) {
          Text("Cancel")
        }
      },
    )
  }

  if (showCreateSubPage) {
    CreateSubPageDialog(
      onCreate = { subTitle ->
        showCreateSubPage = false
        viewModel.createSubPage(subTitle) { newId ->
          onNavigateToNote(newId)
        }
      },
      onDismiss = { showCreateSubPage = false },
    )
  }

  if (showDeleteDialog) {
    DeleteRichPageDialog(
      pageTitle = uiState.title,
      onConfirm = {
        showDeleteDialog = false
        viewModel.deleteCurrentPage { onNavigateBack() }
      },
      onDismiss = { showDeleteDialog = false },
    )
  }

  activeVideo?.let { video ->
    RichPageFullScreenVideoDialog(
      video = video,
      onDismiss = { activeVideo = null },
    )
  }

  expandedImageBlock?.let { imgBlock ->
    RichPageFullScreenImageDialog(
      block = imgBlock,
      onDismiss = { expandedImageBlock = null },
      onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
    )
  }

  expandedMindMapBlockId?.let { mmBlockId ->
    val liveBlock = uiState.document.blocks.firstOrNull { it.id == mmBlockId }
    if (liveBlock != null) {
      RichPageFullScreenMindMapDialog(
        data = liveBlock.mindMap ?: com.example.data.model.MindMapEngine.defaultMindMap(),
        isEditing = uiState.isEditing,
        onUpdate = { updated -> viewModel.updateMindMapData(mmBlockId, updated) },
        onDismiss = { expandedMindMapBlockId = null },
      )
    } else {
      expandedMindMapBlockId = null
    }
  }
}

@Composable
private fun RichFormattingToolbar(
  focusedType: RichBlockType?,
  defaultFontStyle: RichPageFontStyle,
  activeStyle: RichSpanStyle,
  activeAlign: RichTextAlign,
  hasSelectedText: Boolean,
  palette: RichPagePalette,
  onSelectBlockType: (RichBlockType) -> Unit,
  onToggleFlag: (String) -> Unit,
  onCycleFontSize: () -> Unit,
  onCycleFontStyle: () -> Unit,
  onToggleTextColorRow: () -> Unit,
  onToggleHighlightRow: () -> Unit,
  onSelectAlign: (RichTextAlign) -> Unit,
  onOpenHyperlink: () -> Unit,
  onOpenAddBlock: () -> Unit,
) {
  val barBg = if (palette.isDark) Color(0xFF0F182D) else Color(0xFFF8FAFC)
  val iconTint = if (palette.isDark) Color.White else Color(0xFF0F172A)
  val activeBg = palette.linkColor.copy(alpha = if (palette.isDark) 0.28f else 0.20f)

  Surface(
    color = barBg,
    border = BorderStroke(0.8.dp, palette.border),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState())
        .padding(horizontal = 8.dp, vertical = 4.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      // + Block pill
      Surface(
        shape = RoundedCornerShape(10.dp),
        color = palette.linkColor.copy(alpha = 0.2f),
        border = BorderStroke(1.dp, palette.linkColor.copy(alpha = 0.55f)),
        modifier = Modifier
          .minimumInteractiveComponentSize()
          .clip(RoundedCornerShape(10.dp))
          .clickable(onClick = onOpenAddBlock),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Icon(Icons.Rounded.Add, contentDescription = null, tint = palette.linkColor, modifier = Modifier.size(16.dp))
          Text("Block", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = palette.linkColor)
        }
      }

      if (hasSelectedText) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = Color(0xFF8B5CF6).copy(alpha = 0.24f),
          border = BorderStroke(0.8.dp, Color(0xFFA78BFA).copy(alpha = 0.55f)),
          modifier = Modifier.padding(horizontal = 3.dp),
        ) {
          Text(
            text = "Sel",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = if (palette.isDark) Color(0xFFDDD6FE) else Color(0xFF6D28D9),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
          )
        }
      }

      // B I U S inline styles with live active highlight
      ToolbarToggleIcon(
        active = activeStyle.bold,
        activeBg = activeBg,
        activeTint = palette.linkColor,
        inactiveTint = iconTint,
        contentDescription = "Bold",
        icon = Icons.Outlined.FormatBold,
        onClick = { onToggleFlag("bold") },
      )
      ToolbarToggleIcon(
        active = activeStyle.italic,
        activeBg = activeBg,
        activeTint = palette.linkColor,
        inactiveTint = iconTint,
        contentDescription = "Italic",
        icon = Icons.Outlined.FormatItalic,
        onClick = { onToggleFlag("italic") },
      )
      ToolbarToggleIcon(
        active = activeStyle.underline,
        activeBg = activeBg,
        activeTint = palette.linkColor,
        inactiveTint = iconTint,
        contentDescription = "Underline",
        icon = Icons.Outlined.FormatUnderlined,
        onClick = { onToggleFlag("underline") },
      )
      ToolbarToggleIcon(
        active = activeStyle.strikethrough,
        activeBg = activeBg,
        activeTint = palette.linkColor,
        inactiveTint = iconTint,
        contentDescription = "Strikethrough",
        icon = Icons.Outlined.FormatStrikethrough,
        onClick = { onToggleFlag("strike") },
      )

      // Subtle divider
      Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(20.dp).background(palette.border))

      // Color & Highlight
      ToolbarToggleIcon(
        active = !activeStyle.textColorHex.isNullOrBlank(),
        activeBg = activeBg,
        activeTint = palette.linkColor,
        inactiveTint = iconTint,
        contentDescription = "Text color",
        icon = Icons.Outlined.FormatColorText,
        onClick = onToggleTextColorRow,
      )
      ToolbarToggleIcon(
        active = !activeStyle.highlightColorHex.isNullOrBlank(),
        activeBg = activeBg,
        activeTint = palette.linkColor,
        inactiveTint = iconTint,
        contentDescription = "Highlight color",
        icon = Icons.Outlined.Highlight,
        onClick = onToggleHighlightRow,
      )

      Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(20.dp).background(palette.border))

      // Text Alignment (Left, Center, Right, Justify)
      ToolbarToggleIcon(
        active = activeAlign == RichTextAlign.LEFT,
        activeBg = activeBg,
        activeTint = palette.linkColor,
        inactiveTint = iconTint,
        contentDescription = "Align left",
        icon = Icons.Outlined.FormatAlignLeft,
        onClick = { onSelectAlign(RichTextAlign.LEFT) },
      )
      ToolbarToggleIcon(
        active = activeAlign == RichTextAlign.CENTER,
        activeBg = activeBg,
        activeTint = palette.linkColor,
        inactiveTint = iconTint,
        contentDescription = "Align center",
        icon = Icons.Outlined.FormatAlignCenter,
        onClick = { onSelectAlign(RichTextAlign.CENTER) },
      )
      ToolbarToggleIcon(
        active = activeAlign == RichTextAlign.RIGHT,
        activeBg = activeBg,
        activeTint = palette.linkColor,
        inactiveTint = iconTint,
        contentDescription = "Align right",
        icon = Icons.Outlined.FormatAlignRight,
        onClick = { onSelectAlign(RichTextAlign.RIGHT) },
      )
      ToolbarToggleIcon(
        active = activeAlign == RichTextAlign.JUSTIFY,
        activeBg = activeBg,
        activeTint = palette.linkColor,
        inactiveTint = iconTint,
        contentDescription = "Justify",
        icon = Icons.Outlined.FormatAlignJustify,
        onClick = { onSelectAlign(RichTextAlign.JUSTIFY) },
      )

      Box(Modifier.padding(horizontal = 4.dp).width(1.dp).height(20.dp).background(palette.border))

      // Hyperlink
      ToolbarToggleIcon(
        active = activeStyle.hasLink,
        activeBg = activeBg,
        activeTint = palette.linkColor,
        inactiveTint = palette.linkColor,
        contentDescription = "Insert hyperlink",
        icon = Icons.Outlined.Link,
        onClick = onOpenHyperlink,
      )

      TextButton(onClick = onCycleFontSize) {
        Text("A±", color = iconTint, fontWeight = FontWeight.Bold)
      }
      TextButton(onClick = onCycleFontStyle) {
        Text(defaultFontStyle.displayName, color = palette.linkColor, fontWeight = FontWeight.SemiBold)
      }

      // Heading quick switcher
      listOf(
        "P" to RichBlockType.TEXT,
        "H1" to RichBlockType.H1,
        "H2" to RichBlockType.H2,
        "H3" to RichBlockType.H3,
        "H4" to RichBlockType.H4,
      ).forEach { (label, type) ->
        val active = focusedType == type
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = if (active) Color(0xFF0EA5E9).copy(alpha = 0.28f) else Color.Transparent,
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable { onSelectBlockType(type) },
        ) {
          Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (active) palette.linkColor else iconTint,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun ToolbarToggleIcon(
  active: Boolean,
  activeBg: Color,
  activeTint: Color,
  inactiveTint: Color,
  contentDescription: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  onClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(9.dp),
    color = if (active) activeBg else Color.Transparent,
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(9.dp))
      .clickable(onClick = onClick),
  ) {
    Box(modifier = Modifier.size(38.dp), contentAlignment = Alignment.Center) {
      Icon(
        imageVector = icon,
        contentDescription = contentDescription,
        tint = if (active) activeTint else inactiveTint,
        modifier = Modifier.size(20.dp),
      )
    }
  }
}

@Composable
private fun ColorSwatchStrip(
  label: String,
  colors: List<String>,
  palette: RichPagePalette,
  onPick: (String?) -> Unit,
) {
  Surface(color = palette.cardBg, border = BorderStroke(0.5.dp, palette.border), modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textSecondary)
      TextButton(onClick = { onPick(null) }) { Text("Clear") }
      colors.forEach { hex ->
        val swatch = RichPageJsonHelper.parseHexColorSafe(hex)
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(26.dp)
            .clip(CircleShape)
            .background(swatch)
            .border(1.5.dp, palette.textPrimary.copy(alpha = 0.4f), CircleShape)
            .clickable { onPick(hex) },
        )
      }
    }
  }
}

private fun paletteForTheme(theme: RichPageTheme): RichPagePalette =
  when (theme) {
    RichPageTheme.DARK_GLASS, RichPageTheme.CUSTOM_IMAGE -> RichPagePalette(
      bg = Color(0xFF070D1B),
      cardBg = Color(0xFF101B33).copy(alpha = 0.85f),
      textPrimary = Color(0xFFF1F5F9),
      textSecondary = Color(0xFF94A3B8),
      border = Color.White.copy(alpha = 0.14f),
      linkColor = Color(0xFF22D3EE),
      isDark = true,
    )
    RichPageTheme.LIGHT_WHITE -> RichPagePalette(
      bg = Color(0xFFFFFFFF),
      cardBg = Color(0xFFF8FAFC),
      textPrimary = Color(0xFF0F172A),
      textSecondary = Color(0xFF64748B),
      border = Color(0xFFCBD5E1),
      linkColor = Color(0xFF0284C7),
      isDark = false,
    )
    RichPageTheme.WARM_CREAM -> RichPagePalette(
      bg = Color(0xFFFAF3E0),
      cardBg = Color(0xFFF3E7CB),
      textPrimary = Color(0xFF2E2218),
      textSecondary = Color(0xFF7A6550),
      border = Color(0xFFDCC9A3),
      linkColor = Color(0xFF0369A1),
      isDark = false,
    )
    RichPageTheme.SOFT_PASTEL -> RichPagePalette(
      bg = Color(0xFFF3EEFF),
      cardBg = Color(0xFFE7DFFE),
      textPrimary = Color(0xFF1E1B4B),
      textSecondary = Color(0xFF5B5690),
      border = Color(0xFFC4B5FD),
      linkColor = Color(0xFF6D28D9),
      isDark = false,
    )
  }

private fun copyToClipboard(context: Context, label: String, text: String) {
  val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
  cm.setPrimaryClip(ClipData.newPlainText(label, text))
}

// External URL launches now route through RichLinkHelper.openExternalUrlSafely(...)

private fun openPdfExternally(context: Context, absolutePath: String) {
  runCatching {
    val file = File(absolutePath)
    if (!file.exists()) return
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_VIEW).apply {
      setDataAndType(uri, "application/pdf")
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(intent)
  }
}

package com.example.ui.canvas

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.NoteAudioEntity
import com.example.data.media.AudioRecorderHelper
import com.example.data.media.NoteImageHelper
import com.example.data.media.RecordedAudioResult
import com.example.data.model.AppLanguage
import com.example.data.model.ChecklistItem
import com.example.data.model.NoteItem
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.theme.LocalNoteAiVisuals
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteTextChecklistPanel(
  bodyText: String,
  checklist: List<ChecklistItem>,
  autoMoveCompleted: Boolean,
  imagePaths: List<String>,
  isExtractingOcr: Boolean,
  otherNotes: List<NoteItem>,
  isEditing: Boolean = true,
  audioClips: List<NoteAudioEntity> = emptyList(),
  audioClipLabels: Map<String, String> = emptyMap(),
  isVaultedNote: Boolean = false,
  preferredPlaybackSpeed: Float = 1.0f,
  appLanguageCode: String = "en",
  dictationLanguageCode: String? = null,
  isAiConfigured: Boolean = false,
  transcribingAudioId: String? = null,
  summarizingAudioId: String? = null,
  audioError: String? = null,
  onPlaybackSpeedChange: (Float) -> Unit = {},
  onDictationLanguageChange: (String) -> Unit = {},
  onAudioRecorded: (RecordedAudioResult) -> Unit = {},
  onRenameAudio: (String, String) -> Unit = { _, _ -> },
  onTranscribeAudio: (NoteAudioEntity) -> Unit = {},
  onSummarizeAudio: ((NoteAudioEntity) -> Unit)? = null,
  onAppendTranscript: (String) -> Unit = {},
  onDeleteAudio: (NoteAudioEntity) -> Unit = {},
  onClearAudioError: () -> Unit = {},
  onBodyTextChange: (String) -> Unit,
  onToggleChecklistItem: (String, Boolean) -> Unit,
  onAddChecklistItem: (String) -> Unit,
  onRemoveChecklistItem: (String) -> Unit,
  onToggleAutoMoveCompleted: (Boolean) -> Unit,
  onImageAdded: (String) -> Unit,
  onImageRemoved: (String) -> Unit,
  onExtractOcrFromImage: (String) -> Unit,
  onJumpToNote: (String) -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val visuals = LocalNoteAiVisuals.current
  val scope = rememberCoroutineScope()
  var newTaskText by remember { mutableStateOf("") }
  var showLinkMenu by remember { mutableStateOf(false) }
  var showDictationLangMenu by remember { mutableStateOf(false) }

  // Voice Note recording & playback state
  val recorder = remember(context) { AudioRecorderHelper(context) }
  var isRecording by remember { mutableStateOf(false) }
  var isPaused by remember { mutableStateOf(false) }
  var elapsedMs by remember { mutableLongStateOf(0L) }
  var localAudioError by remember { mutableStateOf<String?>(null) }
  var showSpeedDialog by remember { mutableStateOf(false) }
  var renamingClip by remember { mutableStateOf<NoteAudioEntity?>(null) }
  var pendingDeleteClip by remember { mutableStateOf<NoteAudioEntity?>(null) }

  val playerController =
    rememberVoiceNotePlayerController(
      preferredSpeed = preferredPlaybackSpeed,
      onPersistSpeed = onPlaybackSpeedChange,
      onMessage = onShowMessage,
    )

  val activeDictationLang =
    remember(dictationLanguageCode, appLanguageCode) {
      resolveDictationLanguage(dictationLanguageCode, appLanguageCode)
    }

  // Safely save an active recording if the user taps Done / enters View Mode
  LaunchedEffect(isEditing) {
    if (!isEditing && isRecording) {
      val saved = recorder.stopAndSave()
      isRecording = false
      isPaused = false
      elapsedMs = 0L
      if (saved != null) {
        onAudioRecorded(saved)
        onShowMessage(context.getString(R.string.voice_note_saved_msg))
      }
    }
  }

  fun beginRecording() {
    playerController.stop()
    localAudioError = null
    val ok = recorder.startRecording(isVaulted = isVaultedNote)
    if (ok) {
      isRecording = true
      isPaused = false
      elapsedMs = 0L
    } else {
      localAudioError = context.getString(R.string.voice_note_start_failed)
    }
  }

  val micPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        beginRecording()
      } else {
        localAudioError = context.getString(R.string.voice_note_mic_permission)
      }
    }

  var amplitudeSamples by remember { mutableStateOf<List<Float>>(emptyList()) }

  LaunchedEffect(isRecording, isPaused) {
    while (isRecording && !isPaused) {
      elapsedMs = recorder.currentElapsedMs()
      amplitudeSamples = (amplitudeSamples + recorder.currentAmplitudeNormalized()).takeLast(28)
      delay(120L)
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      if (isRecording) recorder.stopAndDiscard()
    }
  }

  val photoPicker = rememberLauncherForActivityResult(
    ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      scope.launch {
        val saved = NoteImageHelper.importImageFromUri(context, uri)
        if (saved != null) {
          onImageAdded(saved.absolutePath)
        } else {
          onShowMessage("Could not import image.")
        }
      }
    }
  }

  val dictationLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.StartActivityForResult()
  ) { result ->
    if (result.resultCode == Activity.RESULT_OK) {
      val spoken = result.data
        ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        ?.firstOrNull()
        ?.trim()
      if (!spoken.isNullOrEmpty()) {
        val next = if (bodyText.isBlank()) spoken else "$bodyText\n$spoken"
        onBodyTextChange(next)
      }
    }
  }

  val orderedChecklist = remember(checklist, autoMoveCompleted) {
    if (autoMoveCompleted) checklist.sortedBy { it.isChecked } else checklist
  }

  val defaultClipTitle = stringResource(R.string.voice_note_default_title)
  val dictationLangDesc = stringResource(R.string.voice_dictate_language)

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 36.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Quick Tools Row (shown ONLY in Edit Mode for distraction-free reading in View Mode)
    AnimatedVisibility(
      visible = isEditing,
      enter = expandVertically() + fadeIn(),
      exit = shrinkVertically() + fadeOut(),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        FilterChip(
          selected = isRecording,
          onClick = {
            if (isRecording) {
              val saved = recorder.stopAndSave()
              isRecording = false
              isPaused = false
              elapsedMs = 0L
              if (saved != null) {
                onAudioRecorded(saved)
                onShowMessage(context.getString(R.string.voice_note_saved_msg))
              } else {
                localAudioError = context.getString(R.string.voice_note_too_short)
              }
            } else {
              val granted =
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                  PackageManager.PERMISSION_GRANTED
              if (granted) beginRecording()
              else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.GraphicEq,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
          },
          label = {
            Text(
              text =
                if (isRecording) stringResource(R.string.voice_note_stop_save)
                else stringResource(R.string.voice_note_action),
              maxLines = 1,
            )
          },
          colors =
            FilterChipDefaults.filterChipColors(
              selectedContainerColor = Color(0xFFFB7185).copy(alpha = 0.22f),
              selectedLabelColor = if (visuals.isDark) Color(0xFFFDA4AF) else Color(0xFFBE123C),
              selectedLeadingIconColor = if (visuals.isDark) Color(0xFFFDA4AF) else Color(0xFFBE123C),
            ),
          modifier = Modifier.testTag("editor_voice_note_chip"),
        )

        FilterChip(
          selected = false,
          onClick = {
            val promptText = context.getString(R.string.voice_dictate_prompt_lang, activeDictationLang.nativeName)
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
              putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
              putExtra(RecognizerIntent.EXTRA_LANGUAGE, activeDictationLang.speechLocale)
              putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, activeDictationLang.speechLocale)
              putExtra(RecognizerIntent.EXTRA_PROMPT, promptText)
            }
            runCatching { dictationLauncher.launch(intent) }
              .onFailure { onShowMessage(context.getString(R.string.voice_dictate_unavailable)) }
          },
          leadingIcon = { Icon(Icons.Outlined.Mic, contentDescription = null, modifier = Modifier.size(16.dp)) },
          label = { Text(stringResource(R.string.voice_dictate), maxLines = 1) },
          modifier = Modifier.testTag("editor_dictate_chip"),
        )

        // Compact multilingual dictation language selector (English + all 22 Eighth Schedule languages)
        Box {
          FilterChip(
            selected = true,
            onClick = { showDictationLangMenu = true },
            leadingIcon = {
              Icon(
                imageVector = Icons.Outlined.Translate,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
              )
            },
            label = { Text(activeDictationLang.shortLabel, maxLines = 1) },
            colors =
              FilterChipDefaults.filterChipColors(
                selectedContainerColor =
                  if (visuals.isDark) Color(0xFF0EA5E9).copy(alpha = 0.18f)
                  else MaterialTheme.colorScheme.secondaryContainer,
                selectedLabelColor =
                  if (visuals.isDark) Color(0xFF67E8F9)
                  else MaterialTheme.colorScheme.onSecondaryContainer,
                selectedLeadingIconColor =
                  if (visuals.isDark) Color(0xFF67E8F9)
                  else MaterialTheme.colorScheme.onSecondaryContainer,
              ),
            modifier =
              Modifier
                .semantics { contentDescription = "$dictationLangDesc: ${activeDictationLang.displayPair}" }
                .testTag("editor_dictation_lang_chip"),
          )
          DropdownMenu(
            expanded = showDictationLangMenu,
            onDismissRequest = { showDictationLangMenu = false },
            modifier = Modifier.heightIn(max = 360.dp),
          ) {
            AppLanguage.entries.forEach { lang ->
              val selected = lang == activeDictationLang
              DropdownMenuItem(
                text = {
                  Text(
                    text = lang.displayPair,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                leadingIcon = {
                  if (selected) {
                    Icon(
                      imageVector = Icons.Outlined.Check,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                },
                onClick = {
                  showDictationLangMenu = false
                  onDictationLanguageChange(lang.speechLocale)
                },
                modifier = Modifier.testTag("dictation_lang_${lang.code}"),
              )
            }
          }
        }

        Box {
          FilterChip(
            selected = false,
            onClick = { showLinkMenu = true },
            leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text(stringResource(R.string.insert_note_link), maxLines = 1) },
          )
          DropdownMenu(expanded = showLinkMenu, onDismissRequest = { showLinkMenu = false }) {
            if (otherNotes.isEmpty()) {
              DropdownMenuItem(
                text = { Text(stringResource(R.string.no_other_notes_to_link)) },
                onClick = { showLinkMenu = false },
              )
            } else {
              otherNotes.take(15).forEach { target ->
                DropdownMenuItem(
                  text = { Text(target.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                  onClick = {
                    showLinkMenu = false
                    val token = "[[${target.title}]]"
                    val next = if (bodyText.isBlank()) token else "$bodyText $token"
                    onBodyTextChange(next)
                  },
                )
              }
            }
          }
        }

        FilterChip(
          selected = false,
          onClick = {
            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
          },
          leadingIcon = { Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp)) },
          label = { Text(stringResource(R.string.attach_image), maxLines = 1) },
        )
      }
    }

    // Inline Glassmorphic Voice Recorder Bar
    AnimatedVisibility(
      visible = isEditing && isRecording,
      enter = expandVertically() + fadeIn(),
      exit = shrinkVertically() + fadeOut(),
    ) {
      VoiceRecordingGlassBar(
        isPaused = isPaused,
        elapsedMs = elapsedMs,
        isVaulted = isVaultedNote,
        amplitudeSamples = amplitudeSamples,
        onPauseResume = {
          if (isPaused) {
            if (recorder.resumeRecording()) isPaused = false
          } else {
            if (recorder.pauseRecording()) isPaused = true
          }
        },
        onStopAndSave = {
          val saved = recorder.stopAndSave()
          isRecording = false
          isPaused = false
          elapsedMs = 0L
          if (saved != null) {
            onAudioRecorded(saved)
            onShowMessage(context.getString(R.string.voice_note_saved_msg))
          } else {
            localAudioError = context.getString(R.string.voice_note_too_short)
          }
        },
        onCancel = {
          recorder.stopAndDiscard()
          isRecording = false
          isPaused = false
          elapsedMs = 0L
        },
      )
    }

    // Audio permission / recording / AI transcription error banners
    localAudioError?.let { msg ->
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = msg,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = { localAudioError = null }) {
            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_cancel), modifier = Modifier.size(16.dp))
          }
        }
      }
    }

    audioError?.let { msg ->
      Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = msg,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.weight(1f),
          )
          TextButton(onClick = onClearAudioError) {
            Text(stringResource(android.R.string.ok))
          }
        }
      }
    }

    // Body Text Card: selectable read-only text in View Mode, full OutlinedTextField in Edit Mode
    GlassSurfaceCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
      if (isEditing) {
        OutlinedTextField(
          value = bodyText,
          onValueChange = onBodyTextChange,
          placeholder = { Text(stringResource(R.string.note_text_placeholder)) },
          minLines = 6,
          shape = RoundedCornerShape(16.dp),
          modifier = Modifier.fillMaxWidth().padding(10.dp).testTag("note_body_text_input"),
        )
      } else {
        SelectionContainer {
          Text(
            text =
              if (bodyText.isBlank()) stringResource(R.string.editor_empty_read_hint)
              else bodyText,
            style = MaterialTheme.typography.bodyLarge,
            color =
              if (bodyText.isBlank()) MaterialTheme.colorScheme.onSurfaceVariant
              else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.fillMaxWidth().padding(18.dp).testTag("note_body_read_text"),
          )
        }
      }
    }

    // Attached Voice Notes Player Cards (playable in View Mode, full actions in Edit Mode)
    if (audioClips.isNotEmpty()) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.GraphicEq,
              contentDescription = null,
              tint = if (visuals.isDark) Color(0xFF22D3EE) else MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = "${stringResource(R.string.voice_note_section_title)} (${audioClips.size})",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
          Surface(
            modifier =
              Modifier
                .clip(RoundedCornerShape(50))
                .clickable { showSpeedDialog = true },
            shape = RoundedCornerShape(50),
            color = if (visuals.isDark) Color(0xFF17233D) else MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(0.9.dp, Color(0xFF22D3EE).copy(alpha = 0.4f)),
          ) {
            Text(
              text = formatPlaybackSpeed(playerController.playbackSpeed),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }

        audioClips.forEachIndexed { index, clip ->
          val customTitle = audioClipLabels[clip.id]?.takeIf { it.isNotBlank() }
          val resolvedTitle = customTitle ?: "$defaultClipTitle ${index + 1}"
          val clipVaulted = isVaultedNote || File(clip.filePath).name.startsWith("vault_audio_")
          VoiceNotePlayerCard(
            clip = clip,
            displayTitle = resolvedTitle,
            isVaulted = clipVaulted,
            playerController = playerController,
            isAiConfigured = isAiConfigured,
            isTranscribing = transcribingAudioId == clip.id,
            transcribeEnabled = transcribingAudioId == null,
            onOpenSpeedControls = { showSpeedDialog = true },
            onRequestRename = { renamingClip = clip },
            onTranscribeClick = { onTranscribeAudio(clip) },
            onSummarizeClick = onSummarizeAudio?.let { cb -> { cb(clip) } },
            isSummarizing = summarizingAudioId == clip.id,
            onAppendTranscript = onAppendTranscript,
            onDeleteClick = {
              if (playerController.activeClipId == clip.id) playerController.stop()
              pendingDeleteClip = clip
            },
            isReadOnly = !isEditing,
          )
        }
      }
    }

    // Clickable [[Note Title]] jump chips detected inside text
    val linkedMatches = remember(bodyText, otherNotes) {
      otherNotes.filter { bodyText.contains("[[${it.title}]]", ignoreCase = true) }
    }
    if (linkedMatches.isNotEmpty()) {
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        linkedMatches.forEach { target ->
          Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            modifier = Modifier.clip(RoundedCornerShape(50)).clickable { onJumpToNote(target.id) },
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
              Text(target.title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
          }
        }
      }
    }

    // Interactive Checklist Card (always toggleable; add/delete/sort controls shown only in Edit Mode)
    if (isEditing || checklist.isNotEmpty()) {
      GlassSurfaceCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(stringResource(R.string.checklist_title), style = MaterialTheme.typography.titleMedium)
            if (isEditing) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.checklist_auto_sort), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Switch(checked = autoMoveCompleted, onCheckedChange = onToggleAutoMoveCompleted)
              }
            }
          }

          orderedChecklist.forEach { item ->
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
              Checkbox(
                checked = item.isChecked,
                onCheckedChange = { checked -> onToggleChecklistItem(item.id, checked) },
              )
              Text(
                text = item.text,
                style = MaterialTheme.typography.bodyMedium,
                textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                color = if (item.isChecked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
              )
              if (isEditing) {
                IconButton(onClick = { onRemoveChecklistItem(item.id) }) {
                  Icon(Icons.Outlined.Close, contentDescription = "Remove task", modifier = Modifier.size(18.dp))
                }
              }
            }
          }

          if (isEditing) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedTextField(
                value = newTaskText,
                onValueChange = { newTaskText = it },
                placeholder = { Text(stringResource(R.string.checklist_add_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f).testTag("note_checklist_input"),
              )
              IconButton(
                onClick = {
                  val clean = newTaskText.trim()
                  if (clean.isNotEmpty()) {
                    onAddChecklistItem(clean)
                    newTaskText = ""
                  }
                },
                modifier = Modifier.testTag("note_checklist_add_btn"),
              ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add task", tint = MaterialTheme.colorScheme.primary)
              }
            }
          }
        }
      }
    }

    // Attached Images & OCR Card (clean viewer in View Mode; remove/OCR in Edit Mode)
    if (imagePaths.isNotEmpty()) {
      GlassSurfaceCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(stringResource(R.string.attached_images_title), style = MaterialTheme.typography.titleMedium)
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            imagePaths.forEach { path ->
              var bmp by remember(path) { mutableStateOf<Bitmap?>(null) }
              LaunchedEffect(path) { bmp = NoteImageHelper.loadThumbnail(path, 360) }
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Box(modifier = Modifier.size(120.dp).clip(RoundedCornerShape(14.dp))) {
                  bmp?.let {
                    Image(
                      bitmap = it.asImageBitmap(),
                      contentDescription = "Attached photo",
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize(),
                    )
                  }
                  if (isEditing) {
                    Surface(
                      shape = CircleShape,
                      color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                      modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                    ) {
                      IconButton(onClick = { onImageRemoved(path) }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Remove photo", modifier = Modifier.size(16.dp))
                      }
                    }
                  }
                }
                if (isEditing) {
                  TextButton(
                    enabled = !isExtractingOcr,
                    onClick = { onExtractOcrFromImage(path) },
                  ) {
                    if (isExtractingOcr) {
                      CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                      Icon(Icons.Outlined.DocumentScanner, contentDescription = null, modifier = Modifier.size(15.dp))
                    }
                    Spacer(Modifier.size(4.dp))
                    Text(stringResource(R.string.extract_ocr))
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  // Playback Speed Control Panel (presets + custom 0.5x..2.0x slider)
  if (showSpeedDialog) {
    val unsupportedSpeedMsg = stringResource(R.string.voice_note_speed_unsupported)
    PlaybackSpeedDialog(
      currentSpeed = playerController.playbackSpeed,
      onSpeedSelected = { newSpeed ->
        playerController.updateSpeed(newSpeed, unsupportedSpeedMsg)
      },
      onDismiss = { showSpeedDialog = false },
    )
  }

  // Optional Clip Rename Dialog
  renamingClip?.let { clip ->
    val initial = audioClipLabels[clip.id].orEmpty()
    VoiceNoteRenameDialog(
      initialTitle = initial,
      onDismiss = { renamingClip = null },
      onSave = { newTitle ->
        onRenameAudio(clip.id, newTitle)
        renamingClip = null
      },
    )
  }

  // Delete Voice Note Confirmation Dialog
  pendingDeleteClip?.let { clip ->
    AlertDialog(
      onDismissRequest = { pendingDeleteClip = null },
      title = { Text(stringResource(R.string.voice_note_delete_title)) },
      text = { Text(stringResource(R.string.voice_note_delete_body)) },
      confirmButton = {
        TextButton(
          onClick = {
            onDeleteAudio(clip)
            pendingDeleteClip = null
          },
          modifier = Modifier.testTag("confirm_delete_audio_button"),
        ) {
          Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteClip = null }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }
}

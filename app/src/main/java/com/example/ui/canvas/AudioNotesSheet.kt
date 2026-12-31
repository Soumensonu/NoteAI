package com.example.ui.canvas

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.NoteAudioEntity
import com.example.data.media.AudioRecorderHelper
import com.example.data.media.RecordedAudioResult
import com.example.ui.theme.LocalNoteAiVisuals
import java.io.File
import kotlinx.coroutines.delay

/**
 * Audio Notes bottom sheet (used from Ink mode overflow menu) reusing the shared dark
 * glassmorphic VoiceRecordingGlassBar, VoiceNotePlayerCard, PlaybackSpeedDialog, and
 * VoiceNoteRenameDialog with natural-pitch playback speed controls and EN/BN/HI strings.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioNotesSheet(
  noteTitle: String,
  audioClips: List<NoteAudioEntity>,
  audioClipLabels: Map<String, String> = emptyMap(),
  isVaultedNote: Boolean = false,
  preferredPlaybackSpeed: Float = 1.0f,
  isAiConfigured: Boolean,
  transcribingAudioId: String?,
  errorMessage: String?,
  onPlaybackSpeedChange: (Float) -> Unit = {},
  onAudioRecorded: (RecordedAudioResult) -> Unit,
  onRenameAudio: (String, String) -> Unit = { _, _ -> },
  onTranscribeAudio: (NoteAudioEntity) -> Unit,
  onSummarizeAudio: ((NoteAudioEntity) -> Unit)? = null,
  summarizingAudioId: String? = null,
  onAppendTranscriptToNote: (String) -> Unit,
  onDeleteAudio: (NoteAudioEntity) -> Unit,
  onClearError: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val visuals = LocalNoteAiVisuals.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val recorder = remember(context) { AudioRecorderHelper(context) }

  var isRecording by remember { mutableStateOf(false) }
  var isPaused by remember { mutableStateOf(false) }
  var elapsedMs by remember { mutableLongStateOf(0L) }
  var amplitudeSamples by remember { mutableStateOf<List<Float>>(emptyList()) }
  var localErrorMsg by remember { mutableStateOf<String?>(null) }
  var showSpeedDialog by remember { mutableStateOf(false) }
  var renamingClip by remember { mutableStateOf<NoteAudioEntity?>(null) }
  var pendingDeleteAudio by remember { mutableStateOf<NoteAudioEntity?>(null) }

  val playerController =
    rememberVoiceNotePlayerController(
      preferredSpeed = preferredPlaybackSpeed,
      onPersistSpeed = onPlaybackSpeedChange,
      onMessage = { msg -> localErrorMsg = msg },
    )

  fun startRecordingFlow() {
    playerController.stop()
    localErrorMsg = null
    val ok = recorder.startRecording(isVaulted = isVaultedNote)
    if (ok) {
      isRecording = true
      isPaused = false
      elapsedMs = 0L
      amplitudeSamples = emptyList()
    } else {
      localErrorMsg = context.getString(R.string.voice_note_start_failed)
    }
  }

  val micPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        startRecordingFlow()
      } else {
        localErrorMsg = context.getString(R.string.voice_note_mic_permission)
      }
    }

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

  val defaultClipTitle = stringResource(R.string.voice_note_default_title)

  ModalBottomSheet(
    onDismissRequest = {
      if (isRecording) recorder.stopAndDiscard()
      playerController.stop()
      onDismiss()
    },
    sheetState = sheetState,
    containerColor = if (visuals.isDark) Color(0xFF0C1426) else MaterialTheme.colorScheme.surface,
    contentColor = MaterialTheme.colorScheme.onSurface,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Header row with title & record button
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          modifier = Modifier.weight(1f),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                  Brush.linearGradient(
                    listOf(Color(0xFF22D3EE).copy(alpha = 0.24f), Color(0xFF8B5CF6).copy(alpha = 0.24f))
                  )
                ),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.GraphicEq,
              contentDescription = null,
              tint = if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.primary,
            )
          }
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.voice_note_section_title),
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = noteTitle,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        if (!isRecording) {
          Button(
            onClick = {
              val hasPermission =
                ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                  PackageManager.PERMISSION_GRANTED
              if (hasPermission) startRecordingFlow()
              else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            shape = RoundedCornerShape(14.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
            modifier = Modifier.testTag("audio_record_button"),
          ) {
            Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.voice_note_record))
          }
        }
      }

      // Live Recording Glass Bar
      AnimatedVisibility(
        visible = isRecording,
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
            if (saved != null) onAudioRecorded(saved)
            else localErrorMsg = context.getString(R.string.voice_note_too_short)
          },
          onCancel = {
            recorder.stopAndDiscard()
            isRecording = false
            isPaused = false
            elapsedMs = 0L
          },
        )
      }

      localErrorMsg?.let { msg ->
        Surface(
          shape = RoundedCornerShape(12.dp),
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
            IconButton(onClick = { localErrorMsg = null }) {
              Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.action_cancel), modifier = Modifier.size(16.dp))
            }
          }
        }
      }

      errorMessage?.let { msg ->
        Surface(
          shape = RoundedCornerShape(12.dp),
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
            TextButton(onClick = onClearError) {
              Text(stringResource(android.R.string.ok))
            }
          }
        }
      }

      if (audioClips.isEmpty()) {
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = if (visuals.isDark) Color(0xFF101A30).copy(alpha = 0.72f) else MaterialTheme.colorScheme.surfaceContainerLow,
          border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = stringResource(R.string.voice_note_empty_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(18.dp),
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          itemsIndexed(audioClips, key = { _, item -> item.id }) { index, clip ->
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
              onAppendTranscript = onAppendTranscriptToNote,
              onDeleteClick = {
                if (playerController.activeClipId == clip.id) playerController.stop()
                pendingDeleteAudio = clip
              },
            )
          }
        }
      }
    }
  }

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

  pendingDeleteAudio?.let { clip ->
    AlertDialog(
      onDismissRequest = { pendingDeleteAudio = null },
      title = { Text(stringResource(R.string.voice_note_delete_title)) },
      text = { Text(stringResource(R.string.voice_note_delete_body)) },
      confirmButton = {
        TextButton(
          onClick = {
            onDeleteAudio(clip)
            pendingDeleteAudio = null
          },
          modifier = Modifier.testTag("confirm_delete_audio_button"),
        ) {
          Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteAudio = null }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }
}

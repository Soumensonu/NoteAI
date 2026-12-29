package com.example.ui.canvas

import android.Manifest
import android.content.pm.PackageManager
import android.media.MediaPlayer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.local.NoteAudioEntity
import com.example.data.media.AudioRecorderHelper
import com.example.data.media.RecordedAudioResult
import java.io.File
import kotlinx.coroutines.delay

/**
 * Audio Notes bottom sheet with runtime RECORD_AUDIO permission request,
 * MediaRecorder (M4A/AAC), live elapsed timer, Pause/Stop, MediaPlayer playback
 * with seek slider, Delete confirmation, Gemini Transcription, and one-tap
 * "Append to Searchable Note Text".
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AudioNotesSheet(
  noteTitle: String,
  audioClips: List<NoteAudioEntity>,
  isAiConfigured: Boolean,
  transcribingAudioId: String?,
  errorMessage: String?,
  onAudioRecorded: (RecordedAudioResult) -> Unit,
  onTranscribeAudio: (NoteAudioEntity) -> Unit,
  onAppendTranscriptToNote: (String) -> Unit,
  onDeleteAudio: (NoteAudioEntity) -> Unit,
  onClearError: () -> Unit,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val recorder = remember(context) { AudioRecorderHelper(context) }

  var isRecording by remember { mutableStateOf(false) }
  var isPaused by remember { mutableStateOf(false) }
  var elapsedMs by remember { mutableLongStateOf(0L) }
  var permissionDeniedMsg by remember { mutableStateOf<String?>(null) }

  var activePlayer by remember { mutableStateOf<MediaPlayer?>(null) }
  var playingAudioId by remember { mutableStateOf<String?>(null) }
  var isPlayingNow by remember { mutableStateOf(false) }
  var playbackPositionMs by remember { mutableIntStateOf(0) }
  var playbackDurationMs by remember { mutableIntStateOf(1) }

  var pendingDeleteAudio by remember { mutableStateOf<NoteAudioEntity?>(null) }

  fun stopPlayback() {
    try {
      activePlayer?.stop()
    } catch (_: Exception) {
    }
    try {
      activePlayer?.release()
    } catch (_: Exception) {
    }
    activePlayer = null
    playingAudioId = null
    isPlayingNow = false
    playbackPositionMs = 0
  }

  fun startRecordingFlow() {
    stopPlayback()
    permissionDeniedMsg = null
    val ok = recorder.startRecording()
    if (ok) {
      isRecording = true
      isPaused = false
      elapsedMs = 0L
    } else {
      permissionDeniedMsg = "Could not start microphone recording on this device."
    }
  }

  val micPermissionLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
      if (granted) {
        startRecordingFlow()
      } else {
        permissionDeniedMsg = "Microphone permission is needed to record voice notes."
      }
    }

  LaunchedEffect(isRecording, isPaused) {
    while (isRecording && !isPaused) {
      elapsedMs = recorder.currentElapsedMs()
      delay(200L)
    }
  }

  LaunchedEffect(playingAudioId, isPlayingNow) {
    while (playingAudioId != null && isPlayingNow) {
      val mp = activePlayer
      if (mp != null) {
        try {
          playbackPositionMs = mp.currentPosition
          if (!mp.isPlaying) {
            isPlayingNow = false
          }
        } catch (_: Exception) {
          isPlayingNow = false
        }
      }
      delay(250L)
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      if (isRecording) recorder.stopAndDiscard()
      stopPlayback()
    }
  }

  fun togglePlay(clip: NoteAudioEntity) {
    if (playingAudioId == clip.id && activePlayer != null) {
      val mp = activePlayer ?: return
      if (mp.isPlaying) {
        mp.pause()
        isPlayingNow = false
      } else {
        mp.start()
        isPlayingNow = true
      }
      return
    }

    stopPlayback()
    val file = File(clip.filePath)
    if (!file.exists()) {
      permissionDeniedMsg = "Audio file is missing from device storage."
      return
    }

    try {
      val mp =
        MediaPlayer().apply {
          setDataSource(file.absolutePath)
          prepare()
          setOnCompletionListener {
            isPlayingNow = false
            playbackPositionMs = duration
          }
          start()
        }
      activePlayer = mp
      playingAudioId = clip.id
      playbackDurationMs = mp.duration.coerceAtLeast(1)
      playbackPositionMs = 0
      isPlayingNow = true
    } catch (_: Exception) {
      stopPlayback()
      permissionDeniedMsg = "Could not play this audio clip."
    }
  }

  ModalBottomSheet(
    onDismissRequest = {
      if (isRecording) recorder.stopAndDiscard()
      stopPlayback()
      onDismiss()
    },
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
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
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Audio Notes", style = MaterialTheme.typography.headlineSmall)
          Text(
            text = "Voice recordings for \"$noteTitle\"",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Recorder Control Card
      Surface(
        shape = RoundedCornerShape(18.dp),
        color =
          if (isRecording) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
          else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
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
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Box(
                modifier =
                  Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                      if (isRecording) MaterialTheme.colorScheme.error.copy(alpha = 0.18f)
                      else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Outlined.Mic,
                  contentDescription = null,
                  tint =
                    if (isRecording) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary,
                )
              }
              Column {
                Text(
                  text =
                    when {
                      isRecording && isPaused -> "Paused"
                      isRecording -> "Recording…"
                      else -> "Ready to record"
                    },
                  style = MaterialTheme.typography.titleSmall,
                )
                Text(
                  text = AudioRecorderHelper.formatDuration(elapsedMs),
                  style = MaterialTheme.typography.labelMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                modifier = Modifier.testTag("audio_record_button"),
              ) {
                Icon(Icons.Outlined.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                Text(" Record")
              }
            } else {
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                  onClick = {
                    if (isPaused) {
                      if (recorder.resumeRecording()) isPaused = false
                    } else {
                      if (recorder.pauseRecording()) isPaused = true
                    }
                  },
                  modifier = Modifier.testTag("audio_pause_resume_button"),
                ) {
                  Icon(
                    imageVector = if (isPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                    contentDescription = if (isPaused) "Resume recording" else "Pause recording",
                    modifier = Modifier.size(18.dp),
                  )
                }
                Button(
                  onClick = {
                    val saved = recorder.stopAndSave()
                    isRecording = false
                    isPaused = false
                    elapsedMs = 0L
                    if (saved != null) onAudioRecorded(saved)
                    else permissionDeniedMsg = "Recording was too short or failed to save."
                  },
                  colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                  modifier = Modifier.testTag("audio_stop_button"),
                ) {
                  Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                  Text(" Stop")
                }
              }
            }
          }
        }
      }

      permissionDeniedMsg?.let { msg ->
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = msg,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(12.dp),
          )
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
            TextButton(onClick = onClearError) { Text("OK") }
          }
        }
      }

      if (audioClips.isEmpty()) {
        Text(
          text = "No voice clips attached yet. Record a quick memo and transcribe it with Gemini.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(vertical = 8.dp),
        )
      } else {
        LazyColumn(
          modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          items(audioClips, key = { it.id }) { clip ->
            val isThisPlaying = playingAudioId == clip.id && isPlayingNow
            val isThisSelected = playingAudioId == clip.id
            val isTranscribing = transcribingAudioId == clip.id

            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
              modifier = Modifier.fillMaxWidth(),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  IconButton(
                    onClick = { togglePlay(clip) },
                    modifier = Modifier.testTag("audio_play_${clip.id}"),
                  ) {
                    Icon(
                      imageVector = if (isThisPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                      contentDescription = if (isThisPlaying) "Pause" else "Play",
                      tint = MaterialTheme.colorScheme.primary,
                    )
                  }
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = "Voice Note (${AudioRecorderHelper.formatDuration(clip.durationMs)})",
                      style = MaterialTheme.typography.titleSmall,
                    )
                    if (isThisSelected) {
                      Slider(
                        value = playbackPositionMs.toFloat().coerceIn(0f, playbackDurationMs.toFloat()),
                        onValueChange = { value ->
                          playbackPositionMs = value.toInt()
                          activePlayer?.seekTo(playbackPositionMs)
                        },
                        valueRange = 0f..playbackDurationMs.toFloat(),
                      )
                    }
                  }
                  IconButton(
                    onClick = {
                      if (playingAudioId == clip.id) stopPlayback()
                      pendingDeleteAudio = clip
                    },
                    modifier = Modifier.testTag("audio_delete_${clip.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.DeleteOutline,
                      contentDescription = "Delete recording",
                      tint = MaterialTheme.colorScheme.error,
                    )
                  }
                }

                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  OutlinedButton(
                    onClick = { onTranscribeAudio(clip) },
                    enabled = !isTranscribing && transcribingAudioId == null && isAiConfigured,
                    modifier = Modifier.testTag("audio_transcribe_${clip.id}"),
                  ) {
                    if (isTranscribing) {
                      CircularProgressIndicator(
                        modifier = Modifier.size(14.dp).padding(end = 4.dp),
                        strokeWidth = 2.dp,
                      )
                    } else {
                      Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                      )
                    }
                    Text(if (isTranscribing) " Transcribing…" else " Transcribe with Gemini")
                  }

                  if (clip.transcript.isNotBlank()) {
                    TextButton(
                      onClick = { onAppendTranscriptToNote(clip.transcript) },
                      modifier = Modifier.testTag("audio_append_ocr_${clip.id}"),
                    ) {
                      Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                      Text(" Append to Note Text")
                    }
                  }
                }

                if (!isAiConfigured && clip.transcript.isBlank()) {
                  Text(
                    text = "Add your Gemini API key in Settings → Gemini AI to transcribe.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }

                if (clip.transcript.isNotBlank()) {
                  Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                  ) {
                    Text(
                      text = clip.transcript,
                      style = MaterialTheme.typography.bodySmall,
                      modifier = Modifier.padding(10.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  pendingDeleteAudio?.let { clip ->
    AlertDialog(
      onDismissRequest = { pendingDeleteAudio = null },
      title = { Text("Delete audio clip?") },
      text = {
        Text("Permanently remove this voice recording and its transcript from this device?")
      },
      confirmButton = {
        TextButton(
          onClick = {
            onDeleteAudio(clip)
            pendingDeleteAudio = null
          },
          modifier = Modifier.testTag("confirm_delete_audio_button"),
        ) {
          Text("Delete", color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteAudio = null }) { Text("Cancel") }
      },
    )
  }
}

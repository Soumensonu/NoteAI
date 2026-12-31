package com.example.ui.canvas

import android.media.MediaPlayer
import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.NoteAudioEntity
import com.example.data.media.AudioRecorderHelper
import com.example.ui.theme.LocalNoteAiVisuals
import java.io.File
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * Resolves the active multilingual Voice Typing (Dictation) language across English and all
 * 22 Eighth Schedule Indian languages, returning the matching BCP-47 speech tag.
 */
fun resolveDictationLanguage(savedLocaleOrCode: String?, appLanguageCode: String): com.example.data.model.AppLanguage =
  com.example.data.model.AppLanguage.resolveSpeechLocale(savedLocaleOrCode, appLanguageCode)

val PlaybackSpeedPresets: List<Float> = listOf(0.75f, 1.0f, 1.10f, 1.25f, 1.50f, 1.75f, 2.0f)

fun formatPlaybackSpeed(speed: Float): String {
  val rounded = ((speed * 100f).roundToInt()) / 100f
  return when {
    abs(rounded - 1.0f) < 0.005f -> "1.0x"
    abs(rounded - 1.5f) < 0.005f -> "1.5x"
    abs(rounded - 2.0f) < 0.005f -> "2.0x"
    abs(rounded - 0.5f) < 0.005f -> "0.5x"
    else -> String.format(Locale.US, "%.2fx", rounded)
  }
}

/**
 * Reusable controller managing single active MediaPlayer playback, seek tracking,
 * natural pitch-preserving speed control, and safe cleanup.
 */
class VoiceNotePlayerController(
  initialSpeed: Float,
  private val onPersistSpeed: (Float) -> Unit,
  private val onMessage: (String) -> Unit,
) {
  var activeClipId by mutableStateOf<String?>(null)
    private set
  var isPlaying by mutableStateOf(false)
    private set
  var positionMs by mutableIntStateOf(0)
    private set
  var durationMs by mutableIntStateOf(1)
    private set
  var playbackSpeed by mutableFloatStateOf(initialSpeed.coerceIn(0.5f, 2.0f))
    private set

  private var player: MediaPlayer? = null

  fun syncPreferredSpeed(speed: Float) {
    val clamped = speed.coerceIn(0.5f, 2.0f)
    if (abs(playbackSpeed - clamped) >= 0.005f) {
      playbackSpeed = clamped
      applySpeedIfPlaying()
    }
  }

  fun updateSpeed(newSpeed: Float, unsupportedMessage: String) {
    val stepped = ((newSpeed.coerceIn(0.5f, 2.0f) / 0.05f).roundToInt() * 0.05f).coerceIn(0.5f, 2.0f)
    playbackSpeed = stepped
    onPersistSpeed(stepped)

    // Only mutate MediaPlayer.playbackParams immediately if actively playing.
    // On several Android OEM builds, assigning playbackParams while paused auto-starts playback.
    val mp = player
    if (mp != null && isPlaying) {
      val ok = applySpeedSafe(mp, stepped)
      if (!ok) onMessage(unsupportedMessage)
    }
  }

  fun togglePlay(
    clip: NoteAudioEntity,
    missingMessage: String,
    playFailedMessage: String,
  ) {
    if (activeClipId == clip.id && player != null) {
      val mp = player ?: return
      try {
        if (mp.isPlaying) {
          mp.pause()
          isPlaying = false
        } else {
          if (positionMs >= durationMs - 150) {
            mp.seekTo(0)
            positionMs = 0
          }
          mp.start()
          applySpeedSafe(mp, playbackSpeed)
          isPlaying = true
        }
      } catch (_: Exception) {
        stop()
        onMessage(playFailedMessage)
      }
      return
    }

    stop()
    val file = File(clip.filePath)
    if (!file.exists() || !file.isFile) {
      onMessage(missingMessage)
      return
    }

    try {
      val mp =
        MediaPlayer().apply {
          setDataSource(file.absolutePath)
          prepare()
          setOnCompletionListener {
            this@VoiceNotePlayerController.isPlaying = false
            this@VoiceNotePlayerController.positionMs = duration
          }
          start()
        }
      applySpeedSafe(mp, playbackSpeed)
      player = mp
      activeClipId = clip.id
      durationMs = mp.duration.coerceAtLeast(clip.durationMs.toInt().coerceAtLeast(1))
      positionMs = 0
      isPlaying = true
    } catch (_: Exception) {
      stop()
      onMessage(playFailedMessage)
    }
  }

  fun seekTo(clipId: String, targetMs: Int) {
    if (activeClipId == clipId) {
      positionMs = targetMs.coerceIn(0, durationMs)
      try {
        player?.seekTo(positionMs)
      } catch (_: Exception) {
      }
    }
  }

  fun tickProgress() {
    val mp = player ?: return
    if (!isPlaying) return
    try {
      positionMs = mp.currentPosition.coerceIn(0, durationMs)
      if (!mp.isPlaying) {
        isPlaying = false
      }
    } catch (_: Exception) {
      isPlaying = false
    }
  }

  fun stop() {
    val mp = player
    player = null
    activeClipId = null
    isPlaying = false
    positionMs = 0
    if (mp != null) {
      try {
        mp.stop()
      } catch (_: Exception) {
      }
      try {
        mp.release()
      } catch (_: Exception) {
      }
    }
  }

  private fun applySpeedIfPlaying() {
    val mp = player
    if (mp != null && isPlaying) {
      applySpeedSafe(mp, playbackSpeed)
    }
  }

  private fun applySpeedSafe(mp: MediaPlayer, speed: Float): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return false
    return try {
      val params = mp.playbackParams
      params.speed = speed.coerceIn(0.5f, 2.0f)
      params.pitch = 1.0f // Keep natural pitch (no chipmunk effect)
      mp.playbackParams = params
      true
    } catch (_: Exception) {
      false
    }
  }
}

@Composable
fun rememberVoiceNotePlayerController(
  preferredSpeed: Float,
  onPersistSpeed: (Float) -> Unit,
  onMessage: (String) -> Unit,
): VoiceNotePlayerController {
  val controller = remember {
    VoiceNotePlayerController(
      initialSpeed = preferredSpeed,
      onPersistSpeed = onPersistSpeed,
      onMessage = onMessage,
    )
  }

  LaunchedEffect(preferredSpeed) {
    controller.syncPreferredSpeed(preferredSpeed)
  }

  LaunchedEffect(controller.activeClipId, controller.isPlaying) {
    while (controller.activeClipId != null && controller.isPlaying) {
      controller.tickProgress()
      delay(160L)
    }
  }

  DisposableEffect(Unit) {
    onDispose { controller.stop() }
  }

  return controller
}

/**
 * Clean dark glassmorphic recording bar with live elapsed timer, Pause/Resume, Stop & Save, and Cancel.
 */
@Composable
fun VoiceRecordingGlassBar(
  isPaused: Boolean,
  elapsedMs: Long,
  isVaulted: Boolean,
  amplitudeSamples: List<Float> = emptyList(),
  onPauseResume: () -> Unit,
  onStopAndSave: () -> Unit,
  onCancel: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val visuals = LocalNoteAiVisuals.current
  val pulseTransition = rememberInfiniteTransition(label = "voice_rec_pulse")
  val pulseAlpha by pulseTransition.animateFloat(
    initialValue = 0.45f,
    targetValue = 1.0f,
    animationSpec = infiniteRepeatable(tween(750, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "pulse_dot_alpha",
  )

  val shape = RoundedCornerShape(20.dp)
  val borderBrush =
    Brush.linearGradient(
      if (isPaused) listOf(Color(0xFF38BDF8).copy(alpha = 0.5f), Color(0xFF8B5CF6).copy(alpha = 0.4f))
      else listOf(Color(0xFFFB7185).copy(alpha = 0.72f), Color(0xFF22D3EE).copy(alpha = 0.55f))
    )

  Surface(
    modifier = modifier.fillMaxWidth().testTag("voice_recording_bar"),
    shape = shape,
    color = if (visuals.isDark) Color(0xFF0E172C).copy(alpha = 0.96f) else MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor = MaterialTheme.colorScheme.onSurface,
    border = BorderStroke(1.2.dp, borderBrush),
    shadowElevation = 6.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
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
          modifier = Modifier.weight(1f),
        ) {
          Box(
            modifier =
              Modifier
                .size(12.dp)
                .alpha(if (isPaused) 0.6f else pulseAlpha)
                .clip(CircleShape)
                .background(if (isPaused) Color(0xFFFBBF24) else Color(0xFFFB7185)),
          )
          Icon(
            imageVector = Icons.Rounded.GraphicEq,
            contentDescription = null,
            tint = if (isPaused) Color(0xFFFBBF24) else Color(0xFF22D3EE),
            modifier = Modifier.size(20.dp),
          )
          Column {
            Text(
              text =
                stringResource(if (isPaused) R.string.voice_note_paused else R.string.voice_note_recording),
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (isVaulted) {
              Text(
                text = stringResource(R.string.voice_note_vault_badge),
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFFFD166),
              )
            }
          }
        }
        Surface(
          shape = RoundedCornerShape(50),
          color = if (visuals.isDark) Color(0xFF172542) else MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, Color(0xFF22D3EE).copy(alpha = 0.35f)),
        ) {
          Text(
            text = AudioRecorderHelper.formatDuration(elapsedMs),
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
          )
        }
      }

      // Live Audio Waveform Visualizer (cyan-to-violet vertical bars driven by real mic amplitude)
      val bars = remember(amplitudeSamples) {
        if (amplitudeSamples.isEmpty()) List(28) { 0.14f }
        else amplitudeSamples.takeLast(28).let { tail ->
          if (tail.size < 28) List(28 - tail.size) { 0.10f } + tail else tail
        }
      }
      androidx.compose.foundation.Canvas(
        modifier = Modifier
          .fillMaxWidth()
          .height(34.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(if (visuals.isDark) Color(0xFF0A1120) else Color(0xFFE0F2FE).copy(alpha = 0.6f))
          .padding(horizontal = 8.dp, vertical = 4.dp)
          .testTag("voice_live_waveform"),
      ) {
        val count = bars.size
        val step = size.width / count.toFloat()
        val barWidth = (step * 0.56f).coerceAtLeast(3f)
        val midY = size.height / 2f
        val barBrush = Brush.verticalGradient(listOf(Color(0xFF22D3EE), Color(0xFF8B5CF6)))
        bars.forEachIndexed { idx, rawAmp ->
          val amp = if (isPaused) rawAmp * 0.45f else rawAmp
          val barH = (size.height * amp.coerceIn(0.10f, 1f)).coerceAtLeast(4f)
          val x = idx * step + (step - barWidth) / 2f
          drawRoundRect(
            brush = barBrush,
            topLeft = androidx.compose.ui.geometry.Offset(x, midY - barH / 2f),
            size = androidx.compose.ui.geometry.Size(barWidth, barH),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f, barWidth / 2f),
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        TextButton(
          onClick = onCancel,
          modifier = Modifier.testTag("voice_record_cancel_btn"),
        ) {
          Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text(stringResource(R.string.voice_note_cancel))
        }

        Spacer(Modifier.weight(1f))

        Surface(
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(14.dp))
              .clickable(onClick = onPauseResume)
              .testTag("voice_record_pause_resume_btn"),
          shape = RoundedCornerShape(14.dp),
          color = if (visuals.isDark) Color(0xFF18243E) else MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
              contentDescription = null,
              tint = if (visuals.isDark) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = stringResource(if (isPaused) R.string.voice_note_resume else R.string.voice_note_pause),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
            )
          }
        }

        Surface(
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(14.dp))
              .clickable(onClick = onStopAndSave)
              .testTag("voice_record_stop_save_btn"),
          shape = RoundedCornerShape(14.dp),
          color = Color.Transparent,
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
        ) {
          Row(
            modifier =
              Modifier
                .background(Brush.horizontalGradient(listOf(Color(0xFF0EA5E9), Color(0xFF7C3AED))))
                .padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Stop,
              contentDescription = null,
              tint = Color.White,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = stringResource(R.string.voice_note_stop_save),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = Color.White,
              maxLines = 1,
            )
          }
        }
      }
    }
  }
}

/**
 * Compact dark glassmorphic player card for a single attached Voice Note.
 * Carefully structured for narrow phone screens with zero overlapping controls.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceNotePlayerCard(
  clip: NoteAudioEntity,
  displayTitle: String,
  isVaulted: Boolean,
  playerController: VoiceNotePlayerController,
  isAiConfigured: Boolean,
  isTranscribing: Boolean,
  transcribeEnabled: Boolean,
  onOpenSpeedControls: () -> Unit,
  onRequestRename: () -> Unit,
  onTranscribeClick: () -> Unit,
  onSummarizeClick: (() -> Unit)? = null,
  isSummarizing: Boolean = false,
  onAppendTranscript: (String) -> Unit,
  onDeleteClick: () -> Unit,
  isReadOnly: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val visuals = LocalNoteAiVisuals.current
  val isSelected = playerController.activeClipId == clip.id
  val isPlaying = isSelected && playerController.isPlaying
  val totalMs = if (isSelected) playerController.durationMs.toLong() else clip.durationMs.coerceAtLeast(1000L)
  val currentMs = if (isSelected) playerController.positionMs.toLong() else 0L
  val cyan = Color(0xFF22D3EE)
  val violet = Color(0xFF8B5CF6)

  val speedLabel = formatPlaybackSpeed(playerController.playbackSpeed)
  val isCustomSpeed = abs(playerController.playbackSpeed - 1.0f) >= 0.005f

  Surface(
    modifier = modifier.fillMaxWidth().testTag("voice_note_card_${clip.id}"),
    shape = RoundedCornerShape(18.dp),
    color = if (visuals.isDark) Color(0xFF101A30).copy(alpha = 0.94f) else MaterialTheme.colorScheme.surfaceContainerLow,
    contentColor = MaterialTheme.colorScheme.onSurface,
    border =
      BorderStroke(
        width = if (isPlaying) 1.2.dp else 0.9.dp,
        brush =
          if (isPlaying) Brush.linearGradient(listOf(cyan.copy(alpha = 0.72f), violet.copy(alpha = 0.72f)))
          else Brush.linearGradient(listOf(visuals.glassBorderTop, visuals.glassBorderBottom)),
      ),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(start = 8.dp, end = 6.dp, top = 8.dp, bottom = 10.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      // Row 1: Play/Pause | Title + Duration | Speed Pill | Delete
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        IconButton(
          onClick = {
            playerController.togglePlay(
              clip = clip,
              missingMessage = context.getString(R.string.voice_note_missing_file),
              playFailedMessage = context.getString(R.string.voice_note_play_failed),
            )
          },
          modifier = Modifier.testTag("audio_play_${clip.id}"),
        ) {
          Box(
            modifier =
              Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(
                  if (isPlaying) Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF7C3AED)))
                  else Brush.linearGradient(listOf(cyan.copy(alpha = 0.22f), violet.copy(alpha = 0.22f)))
                )
                .border(1.dp, cyan.copy(alpha = 0.45f), CircleShape),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = if (isPlaying) stringResource(R.string.voice_note_pause) else "Play",
              tint = if (isPlaying) Color.White else if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(20.dp),
            )
          }
        }

        Column(
          modifier =
            Modifier
              .weight(1f)
              .clip(RoundedCornerShape(8.dp))
              .then(if (!isReadOnly) Modifier.clickable(onClick = onRequestRename) else Modifier)
              .padding(vertical = 2.dp),
          verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
          Text(
            text = displayTitle,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${AudioRecorderHelper.formatDuration(currentMs)} / ${AudioRecorderHelper.formatDuration(totalMs)}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
          )
        }

        // Compact Playback Speed Pill Chip
        Surface(
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(50))
              .clickable(onClick = onOpenSpeedControls)
              .testTag("audio_speed_chip_${clip.id}"),
          shape = RoundedCornerShape(50),
          color =
            if (isCustomSpeed) Color(0xFF0EA5E9).copy(alpha = 0.24f)
            else if (visuals.isDark) Color(0xFF17233D)
            else MaterialTheme.colorScheme.surface,
          border =
            BorderStroke(
              width = 1.dp,
              brush =
                if (isCustomSpeed) Brush.linearGradient(listOf(cyan, violet))
                else Brush.linearGradient(listOf(visuals.glassBorderTop, visuals.glassBorderBottom)),
            ),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Text(
              text = speedLabel,
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = if (isCustomSpeed && visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
            )
          }
        }

        if (!isReadOnly) {
          IconButton(
            onClick = onDeleteClick,
            modifier = Modifier.testTag("audio_delete_${clip.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.DeleteOutline,
              contentDescription = stringResource(R.string.action_delete),
              tint = MaterialTheme.colorScheme.error,
              modifier = Modifier.size(19.dp),
            )
          }
        }
      }

      // Row 2: Full-width Seekbar Slider
      Slider(
        value = currentMs.toFloat().coerceIn(0f, totalMs.toFloat().coerceAtLeast(1f)),
        onValueChange = { target ->
          if (!isSelected) {
            // Prime playback position gracefully only when already loaded
            playerController.togglePlay(
              clip = clip,
              missingMessage = context.getString(R.string.voice_note_missing_file),
              playFailedMessage = context.getString(R.string.voice_note_play_failed),
            )
          }
          playerController.seekTo(clip.id, target.toInt())
        },
        valueRange = 0f..totalMs.toFloat().coerceAtLeast(1f),
        colors =
          SliderDefaults.colors(
            thumbColor = if (visuals.isDark) cyan else MaterialTheme.colorScheme.primary,
            activeTrackColor = if (visuals.isDark) cyan else MaterialTheme.colorScheme.primary,
            inactiveTrackColor =
              if (visuals.isDark) Color.White.copy(alpha = 0.16f)
              else MaterialTheme.colorScheme.outlineVariant,
          ),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
      )

      // Row 3: Action Chips (Rename, Transcribe with AI, Append to Note, Vault Badge)
      if (!isReadOnly || isVaulted) {
        FlowRow(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          if (!isReadOnly) {
            Surface(
              modifier =
                Modifier
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(50))
                  .clickable(onClick = onRequestRename)
                  .testTag("audio_rename_${clip.id}"),
              shape = RoundedCornerShape(50),
              color = if (visuals.isDark) Color(0xFF17233D) else MaterialTheme.colorScheme.surface,
              border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.voice_note_rename), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
              }
            }

            Surface(
              modifier =
                Modifier
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(50))
                  .clickable(enabled = transcribeEnabled && isAiConfigured, onClick = onTranscribeClick)
                  .testTag("audio_transcribe_${clip.id}"),
              shape = RoundedCornerShape(50),
              color =
                if (isAiConfigured) violet.copy(alpha = if (visuals.isDark) 0.24f else 0.12f)
                else if (visuals.isDark) Color(0xFF161F33) else MaterialTheme.colorScheme.surfaceVariant,
              border =
                BorderStroke(
                  0.9.dp,
                  if (isAiConfigured) violet.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                if (isTranscribing) {
                  CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp, color = violet)
                } else {
                  Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = if (isAiConfigured) if (visuals.isDark) Color(0xFFC4B5FD) else violet else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Text(
                  text = stringResource(if (isTranscribing) R.string.voice_note_transcribing else R.string.voice_note_transcribe_ai),
                  style = MaterialTheme.typography.labelMedium,
                  color = if (isAiConfigured) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            if (onSummarizeClick != null) {
              Surface(
                modifier =
                  Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable(enabled = !isSummarizing && isAiConfigured, onClick = onSummarizeClick)
                    .testTag("audio_summarize_${clip.id}"),
                shape = RoundedCornerShape(50),
                color =
                  if (isAiConfigured) cyan.copy(alpha = if (visuals.isDark) 0.22f else 0.14f)
                  else MaterialTheme.colorScheme.surfaceVariant,
                border =
                  BorderStroke(
                    0.9.dp,
                    if (isAiConfigured) cyan.copy(alpha = 0.60f) else MaterialTheme.colorScheme.outlineVariant,
                  ),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  if (isSummarizing) {
                    CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp, color = cyan)
                  } else {
                    Icon(
                      imageVector = Icons.Outlined.AutoAwesome,
                      contentDescription = null,
                      modifier = Modifier.size(14.dp),
                      tint = if (isAiConfigured) cyan else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Text(
                    text = if (isSummarizing) "Summarizing…" else "Summarize & Action Items",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (isAiConfigured) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
            }

            if (clip.transcript.isNotBlank()) {
              Surface(
                modifier =
                  Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable { onAppendTranscript(clip.transcript) }
                    .testTag("audio_append_ocr_${clip.id}"),
                shape = RoundedCornerShape(50),
                color = cyan.copy(alpha = if (visuals.isDark) 0.18f else 0.12f),
                border = BorderStroke(0.9.dp, cyan.copy(alpha = 0.45f)),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp), tint = cyan)
                  Text(stringResource(R.string.voice_note_append_text), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                }
              }
            }
          }

          if (isVaulted) {
            Surface(
              shape = RoundedCornerShape(50),
              color = Color(0xFFFFD166).copy(alpha = 0.14f),
              border = BorderStroke(0.8.dp, Color(0xFFFFD166).copy(alpha = 0.45f)),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(12.dp), tint = Color(0xFFFFD166))
                Text(stringResource(R.string.voice_note_vault_badge), style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFD166))
              }
            }
          }
        }
      }

      if (!isAiConfigured && clip.transcript.isBlank()) {
        Text(
          text = stringResource(R.string.voice_note_ai_hint),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.padding(horizontal = 8.dp),
        )
      }

      if (clip.transcript.isNotBlank()) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (visuals.isDark) Color(0xFF0A1121) else MaterialTheme.colorScheme.surface,
          border = BorderStroke(0.9.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
        ) {
          Text(
            text = clip.transcript,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(10.dp),
          )
        }
      }
    }
  }
}

/**
 * Sleek dark glassmorphic Playback Speed control panel with quick presets & custom 0.5x–2.0x slider.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlaybackSpeedDialog(
  currentSpeed: Float,
  onSpeedSelected: (Float) -> Unit,
  onDismiss: () -> Unit,
) {
  val visuals = LocalNoteAiVisuals.current
  val cyan = Color(0xFF22D3EE)
  val violet = Color(0xFF8B5CF6)
  val steppedSpeed = ((currentSpeed.coerceIn(0.5f, 2.0f) / 0.05f).roundToInt() * 0.05f).coerceIn(0.5f, 2.0f)

  val borderBrush =
    if (visuals.isDark) {
      Brush.linearGradient(listOf(cyan.copy(alpha = 0.6f), violet.copy(alpha = 0.6f), Color.White.copy(alpha = 0.14f)))
    } else {
      Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), MaterialTheme.colorScheme.outlineVariant))
    }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp)
          .testTag("playback_speed_dialog"),
      shape = RoundedCornerShape(26.dp),
      color = if (visuals.isDark) Color(0xFF0E172B) else MaterialTheme.colorScheme.surface,
      contentColor = MaterialTheme.colorScheme.onSurface,
      border = BorderStroke(1.2.dp, borderBrush),
      shadowElevation = 16.dp,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Outlined.Speed, contentDescription = null, tint = if (visuals.isDark) cyan else MaterialTheme.colorScheme.primary)
            Text(
              text = stringResource(R.string.voice_note_speed_title),
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }

          Surface(
            shape = RoundedCornerShape(50),
            color = Color.Transparent,
            border = BorderStroke(1.dp, Brush.linearGradient(listOf(cyan, violet))),
          ) {
            Box(
              modifier =
                Modifier
                  .background(Brush.horizontalGradient(listOf(Color(0xFF0EA5E9).copy(alpha = 0.25f), violet.copy(alpha = 0.25f))))
                  .padding(horizontal = 12.dp, vertical = 5.dp),
            ) {
              Text(
                text = formatPlaybackSpeed(steppedSpeed),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.primary,
              )
            }
          }
        }

        // Quick Preset Chips
        FlowRow(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          PlaybackSpeedPresets.forEach { preset ->
            val isSelected = abs(steppedSpeed - preset) < 0.01f
            Surface(
              modifier =
                Modifier
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(50))
                  .clickable { onSpeedSelected(preset) }
                  .testTag("speed_preset_${formatPlaybackSpeed(preset)}"),
              shape = RoundedCornerShape(50),
              color = Color.Transparent,
              border =
                BorderStroke(
                  width = if (isSelected) 1.4.dp else 0.9.dp,
                  brush =
                    if (isSelected) Brush.linearGradient(listOf(cyan, violet))
                    else Brush.linearGradient(listOf(visuals.glassBorderTop, visuals.glassBorderBottom)),
                ),
            ) {
              Box(
                modifier =
                  Modifier
                    .background(
                      if (isSelected) Brush.horizontalGradient(listOf(Color(0xFF0EA5E9), Color(0xFF7C3AED)))
                      else Brush.horizontalGradient(
                        listOf(
                          if (visuals.isDark) Color(0xFF15213B) else MaterialTheme.colorScheme.surfaceContainerLow,
                          if (visuals.isDark) Color(0xFF15213B) else MaterialTheme.colorScheme.surfaceContainerLow,
                        )
                      )
                    )
                    .padding(horizontal = 14.dp, vertical = 8.dp),
              ) {
                Text(
                  text = formatPlaybackSpeed(preset),
                  style = MaterialTheme.typography.labelLarge,
                  fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                  color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }

        // Custom Slider (0.5x to 2.0x in exact 0.05x steps -> 29 inner stops)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text("0.5x", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
              text = formatPlaybackSpeed(steppedSpeed),
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = if (visuals.isDark) cyan else MaterialTheme.colorScheme.primary,
            )
            Text("2.0x", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Slider(
            value = steppedSpeed,
            onValueChange = { raw ->
              val snapped = ((raw / 0.05f).roundToInt() * 0.05f).coerceIn(0.5f, 2.0f)
              onSpeedSelected(snapped)
            },
            valueRange = 0.5f..2.0f,
            steps = 29,
            colors =
              SliderDefaults.colors(
                thumbColor = if (visuals.isDark) cyan else MaterialTheme.colorScheme.primary,
                activeTrackColor = if (visuals.isDark) cyan else MaterialTheme.colorScheme.primary,
                inactiveTrackColor = if (visuals.isDark) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.outlineVariant,
              ),
            modifier = Modifier.fillMaxWidth().testTag("playback_speed_slider"),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          TextButton(
            onClick = { onSpeedSelected(1.0f) },
            modifier = Modifier.testTag("playback_speed_reset_btn"),
          ) {
            Text(stringResource(R.string.voice_note_speed_reset))
          }
          Button(
            onClick = onDismiss,
            shape = RoundedCornerShape(14.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
          ) {
            Text("Done")
          }
        }
      }
    }
  }
}

@Composable
fun VoiceNoteRenameDialog(
  initialTitle: String,
  onDismiss: () -> Unit,
  onSave: (String) -> Unit,
) {
  val visuals = LocalNoteAiVisuals.current
  var draft by remember(initialTitle) { mutableStateOf(initialTitle) }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(24.dp),
    containerColor = if (visuals.isDark) Color(0xFF0E172B) else MaterialTheme.colorScheme.surface,
    titleContentColor = MaterialTheme.colorScheme.onSurface,
    textContentColor = MaterialTheme.colorScheme.onSurface,
    title = { Text(stringResource(R.string.voice_note_rename_title)) },
    text = {
      OutlinedTextField(
        value = draft,
        onValueChange = { draft = it },
        label = { Text(stringResource(R.string.voice_note_rename_hint)) },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth().testTag("voice_note_rename_input"),
      )
    },
    confirmButton = {
      Button(
        onClick = { onSave(draft.trim()) },
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.testTag("voice_note_rename_save"),
      ) {
        Text(stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

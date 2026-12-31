package com.example.data.media

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Base64
import java.io.File
import java.util.UUID

data class RecordedAudioResult(
  val file: File,
  val durationMs: Long,
)

/**
 * Manages M4A/AAC voice recordings stored safely inside app-internal storage (`filesDir/audio_notes/`).
 * Requires zero legacy storage permissions; callers must request `RECORD_AUDIO` at runtime first.
 */
class AudioRecorderHelper(private val context: Context) {

  private var recorder: MediaRecorder? = null
  private var activeFile: File? = null
  private var startedAtMs: Long = 0L
  private var accumulatedMs: Long = 0L
  private var isPausedState: Boolean = false

  fun startRecording(isVaulted: Boolean = false): Boolean {
    stopAndDiscard()
    return try {
      val dir = getAudioNotesDir(context)
      val prefix = if (isVaulted) "vault_audio_" else "audio_"
      val outFile = File(dir, "$prefix${UUID.randomUUID()}.m4a")
      val mr =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
          MediaRecorder(context)
        } else {
          @Suppress("DEPRECATION")
          MediaRecorder()
        }
      mr.apply {
        setAudioSource(MediaRecorder.AudioSource.MIC)
        setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        setAudioEncodingBitRate(64_000)
        setAudioSamplingRate(22_050)
        setOutputFile(outFile.absolutePath)
        prepare()
        start()
      }
      recorder = mr
      activeFile = outFile
      startedAtMs = System.currentTimeMillis()
      accumulatedMs = 0L
      isPausedState = false
      true
    } catch (_: Exception) {
      stopAndDiscard()
      false
    }
  }

  fun pauseRecording(): Boolean {
    val mr = recorder ?: return false
    if (isPausedState) return true
    return try {
      mr.pause()
      accumulatedMs += (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
      isPausedState = true
      true
    } catch (_: Exception) {
      false
    }
  }

  fun resumeRecording(): Boolean {
    val mr = recorder ?: return false
    if (!isPausedState) return true
    return try {
      mr.resume()
      startedAtMs = System.currentTimeMillis()
      isPausedState = false
      true
    } catch (_: Exception) {
      false
    }
  }

  fun currentElapsedMs(): Long {
    if (recorder == null) return 0L
    return if (isPausedState) accumulatedMs
    else accumulatedMs + (System.currentTimeMillis() - startedAtMs).coerceAtLeast(0L)
  }

  /**
   * Returns a normalized live microphone level (0.08f..1.0f) for smooth waveform bars.
   */
  fun currentAmplitudeNormalized(): Float {
    val mr = recorder ?: return 0.08f
    if (isPausedState) return 0.08f
    return try {
      val raw = mr.maxAmplitude.toFloat()
      (raw / 18_000f).coerceIn(0.08f, 1f)
    } catch (_: Exception) {
      0.12f
    }
  }

  fun stopAndSave(): RecordedAudioResult? {
    val mr = recorder ?: return null
    val file = activeFile ?: return null
    val duration = currentElapsedMs().coerceAtLeast(500L)
    recorder = null
    activeFile = null
    isPausedState = false
    accumulatedMs = 0L

    return try {
      mr.stop()
      mr.release()
      if (file.exists() && file.length() > 0L) {
        RecordedAudioResult(file = file, durationMs = duration)
      } else {
        file.delete()
        null
      }
    } catch (_: Exception) {
      try {
        mr.release()
      } catch (_: Exception) {
      }
      file.delete()
      null
    }
  }

  fun stopAndDiscard() {
    val mr = recorder
    val file = activeFile
    recorder = null
    activeFile = null
    isPausedState = false
    accumulatedMs = 0L
    if (mr != null) {
      try {
        mr.stop()
      } catch (_: Exception) {
      }
      try {
        mr.release()
      } catch (_: Exception) {
      }
    }
    file?.delete()
  }

  companion object {
    const val AUDIO_NOTES_DIR = "audio_notes"
    const val MAX_TRANSCRIBE_BYTES = 18L * 1024L * 1024L // 18 MB safe limit for inline base64

    fun getAudioNotesDir(context: Context): File =
      File(context.filesDir, AUDIO_NOTES_DIR).apply { if (!exists()) mkdirs() }

    /**
     * Reads an audio clip into Base64 for Gemini inline audio transcription.
     * Returns null if missing or exceeds [MAX_TRANSCRIBE_BYTES].
     */
    fun encodeAudioFileBase64(filePath: String): Pair<String?, String?> {
      val file = File(filePath)
      if (!file.exists() || !file.isFile) {
        return null to "Audio file could not be found on this device."
      }
      val sizeBytes = file.length()
      if (sizeBytes <= 0L) {
        return null to "Audio recording appears empty."
      }
      if (sizeBytes > MAX_TRANSCRIBE_BYTES) {
        val mb = String.format(java.util.Locale.US, "%.1f", sizeBytes / (1024.0 * 1024.0))
        return null to "Recording is $mb MB, which exceeds the 18 MB limit for inline Gemini transcription."
      }
      return try {
        val bytes = file.readBytes()
        Base64.encodeToString(bytes, Base64.NO_WRAP) to null
      } catch (_: Exception) {
        null to "Failed to read audio recording for transcription."
      }
    }

    fun formatDuration(ms: Long): String {
      val totalSec = (ms / 1000L).coerceAtLeast(0L)
      val mins = totalSec / 60L
      val secs = totalSec % 60L
      return String.format(java.util.Locale.US, "%02d:%02d", mins, secs)
    }
  }
}

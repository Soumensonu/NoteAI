package com.example.data.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ImportedCanvasVideo(
  val pathOrUri: String,
  val isContentUri: Boolean,
  val displayName: String,
  val durationMs: Long,
)

/**
 * Safely imports videos from the zero-permission Android Photo Picker:
 * - Copies compact videos (<= 40 MB) into `filesDir/note_videos/` for offline durability.
 * - For larger videos, takes persistent read URI permission so we never crash or bloat storage.
 */
object NoteVideoHelper {
  private const val MAX_INTERNAL_COPY_BYTES = 40L * 1024L * 1024L

  fun getNoteVideosDir(context: Context): File {
    val dir = File(context.filesDir, "note_videos")
    if (!dir.exists()) dir.mkdirs()
    return dir
  }

  suspend fun importVideoFromUri(context: Context, uri: Uri): ImportedCanvasVideo? =
    withContext(Dispatchers.IO) {
      try {
        val (displayName, sizeBytes) = queryMeta(context, uri)
        val durationMs = extractDuration(context, uri, isContentUri = true)

        val shouldCopy = sizeBytes in 1..MAX_INTERNAL_COPY_BYTES
        if (shouldCopy) {
          val ext = displayName.substringAfterLast('.', "mp4").lowercase().take(5).ifBlank { "mp4" }
          val dest = File(getNoteVideosDir(context), "vid_${UUID.randomUUID()}.$ext")
          val copiedOk =
            runCatching {
              context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                  input.copyTo(output, bufferSize = 64 * 1024)
                }
              } != null
            }.getOrDefault(false)
          if (copiedOk && dest.exists() && dest.length() > 0L) {
            return@withContext ImportedCanvasVideo(
              pathOrUri = dest.absolutePath,
              isContentUri = false,
              displayName = displayName,
              durationMs = if (durationMs > 0L) durationMs else extractDuration(context, Uri.fromFile(dest), isContentUri = false),
            )
          } else {
            dest.delete()
          }
        }

        // Large video or copy fallback: take persistable read permission safely
        runCatching {
          context.contentResolver.takePersistableUriPermission(
            uri,
            Intent.FLAG_GRANT_READ_URI_PERMISSION,
          )
        }
        ImportedCanvasVideo(
          pathOrUri = uri.toString(),
          isContentUri = true,
          displayName = displayName,
          durationMs = durationMs,
        )
      } catch (_: Exception) {
        null
      }
    }

  suspend fun loadVideoThumbnail(
    context: Context,
    pathOrUri: String,
    isContentUri: Boolean,
  ): Bitmap? =
    withContext(Dispatchers.IO) {
      val retriever = MediaMetadataRetriever()
      try {
        if (isContentUri) {
          retriever.setDataSource(context, Uri.parse(pathOrUri))
        } else {
          val f = File(pathOrUri)
          if (!f.exists() || !f.isFile) return@withContext null
          retriever.setDataSource(pathOrUri)
        }
        retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
          ?: retriever.frameAtTime
      } catch (_: Exception) {
        null
      } finally {
        runCatching { retriever.release() }
      }
    }

  fun deleteVideoIfInternal(pathOrUri: String, isContentUri: Boolean) {
    if (isContentUri) return
    runCatching {
      val file = File(pathOrUri)
      if (file.exists()) file.delete()
    }
  }

  fun formatDuration(durationMs: Long): String {
    if (durationMs <= 0L) return "0:00"
    val totalSec = durationMs / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val hours = mins / 60L
    return if (hours > 0) {
      String.format(java.util.Locale.US, "%d:%02d:%02d", hours, mins % 60L, secs)
    } else {
      String.format(java.util.Locale.US, "%d:%02d", mins, secs)
    }
  }

  private fun queryMeta(context: Context, uri: Uri): Pair<String, Long> {
    var name = "Video Clip"
    var size = -1L
    runCatching {
      context.contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
        null,
        null,
        null,
      )?.use { cursor ->
        if (cursor.moveToFirst()) {
          val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
          val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
          if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
            name = cursor.getString(nameIdx)?.take(40).orEmpty().ifBlank { "Video Clip" }
          }
          if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
            size = cursor.getLong(sizeIdx)
          }
        }
      }
    }
    return name to size
  }

  private fun extractDuration(context: Context, uri: Uri, isContentUri: Boolean): Long {
    val retriever = MediaMetadataRetriever()
    return try {
      if (isContentUri) {
        retriever.setDataSource(context, uri)
      } else {
        retriever.setDataSource(uri.path)
      }
      retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    } catch (_: Exception) {
      0L
    } finally {
      runCatching { retriever.release() }
    }
  }
}

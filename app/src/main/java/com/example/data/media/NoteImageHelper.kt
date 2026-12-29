package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Stores zero-permission Photo Picker images safely inside `filesDir/note_images/`
 * and provides downsampled bitmaps / JPEG bytes for thumbnails and Gemini OCR.
 */
object NoteImageHelper {

  fun getNoteImagesDir(context: Context): File {
    val dir = File(context.filesDir, "note_images")
    if (!dir.exists()) dir.mkdirs()
    return dir
  }

  suspend fun importImageFromUri(context: Context, uri: Uri): File? =
    withContext(Dispatchers.IO) {
      try {
        val dir = getNoteImagesDir(context)
        val dest = File(dir, "img_${UUID.randomUUID()}.jpg")
        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
          ?: return@withContext null
        val decoded = decodeSampledBitmap(rawBytes, maxDim = 1600) ?: return@withContext null
        FileOutputStream(dest).use { out ->
          decoded.compress(Bitmap.CompressFormat.JPEG, 86, out)
        }
        decoded.recycle()
        dest
      } catch (_: Exception) {
        null
      }
    }

  suspend fun loadThumbnail(path: String, maxDim: Int = 512): Bitmap? =
    withContext(Dispatchers.IO) {
      try {
        val file = File(path)
        if (!file.exists() || !file.isFile) return@withContext null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, bounds)
        val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeFile(path, opts)
      } catch (_: Exception) {
        null
      }
    }

  suspend fun loadJpegBytesForOcr(path: String, maxDim: Int = 1280): ByteArray? =
    withContext(Dispatchers.IO) {
      val bmp = loadThumbnail(path, maxDim) ?: return@withContext null
      try {
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
        out.toByteArray()
      } finally {
        bmp.recycle()
      }
    }

  fun deleteImageFile(path: String) {
    runCatching {
      val f = File(path)
      if (f.exists()) f.delete()
    }
  }

  private fun decodeSampledBitmap(bytes: ByteArray, maxDim: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    val sample = computeInSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
  }

  private fun computeInSampleSize(width: Int, height: Int, maxDim: Int): Int {
    var sample = 1
    var w = width
    var h = height
    while (w > maxDim || h > maxDim) {
      w /= 2
      h /= 2
      sample *= 2
    }
    return sample.coerceAtLeast(1)
  }
}

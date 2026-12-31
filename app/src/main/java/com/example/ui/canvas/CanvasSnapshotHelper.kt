package com.example.ui.canvas

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.util.Base64
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withSave
import androidx.ink.brush.TextureBitmapStore
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Renders vector ink strokes onto a downscaled offscreen [Bitmap] with a crisp archival
 * paper background, encodes to JPEG Base64 in memory for multimodal Gemini Vision OCR,
 * and recycles the temporary bitmap immediately to keep RAM usage minimal.
 */
object CanvasSnapshotHelper {
  private const val MAX_DIMENSION_PX = 1152
  private const val JPEG_QUALITY = 82
  private const val PAPER_BG_COLOR = 0xFFFFFDF8.toInt()
  private const val DEFAULT_PADDING_PX = 48f

  suspend fun renderToJpegBase64(
    strokes: List<Stroke>,
    textureStore: TextureBitmapStore,
    canvasWidthPx: Int = 1080,
    canvasHeightPx: Int = 1600,
  ): String? =
    withContext(Dispatchers.IO) {
      if (strokes.isEmpty()) return@withContext null

      // Compute tight content bounds so handwriting fills the snapshot legibly
      var minX = Float.POSITIVE_INFINITY
      var minY = Float.POSITIVE_INFINITY
      var maxX = Float.NEGATIVE_INFINITY
      var maxY = Float.NEGATIVE_INFINITY

      for (stroke in strokes) {
        val box = stroke.shape.computeBoundingBox() ?: continue
        minX = min(minX, box.xMin)
        minY = min(minY, box.yMin)
        maxX = max(maxX, box.xMax)
        maxY = max(maxY, box.yMax)
      }

      val hasValidBounds =
        minX.isFinite() && minY.isFinite() && maxX.isFinite() && maxY.isFinite() &&
          maxX > minX && maxY > minY

      val srcLeft = if (hasValidBounds) (minX - DEFAULT_PADDING_PX).coerceAtLeast(0f) else 0f
      val srcTop = if (hasValidBounds) (minY - DEFAULT_PADDING_PX).coerceAtLeast(0f) else 0f
      val srcWidth =
        if (hasValidBounds) (maxX - srcLeft + DEFAULT_PADDING_PX).coerceAtLeast(240f)
        else canvasWidthPx.coerceAtLeast(240).toFloat()
      val srcHeight =
        if (hasValidBounds) (maxY - srcTop + DEFAULT_PADDING_PX).coerceAtLeast(240f)
        else canvasHeightPx.coerceAtLeast(240).toFloat()

      val longestSide = max(srcWidth, srcHeight)
      val scale =
        if (longestSide > MAX_DIMENSION_PX) {
          MAX_DIMENSION_PX / longestSide
        } else {
          min(1.5f, MAX_DIMENSION_PX / longestSide).coerceAtMost(1f)
        }

      val outWidth = (srcWidth * scale).toInt().coerceIn(200, MAX_DIMENSION_PX)
      val outHeight = (srcHeight * scale).toInt().coerceIn(200, MAX_DIMENSION_PX)

      var bitmap: Bitmap? = null
      try {
        bitmap = createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(PAPER_BG_COLOR)

        val transform =
          Matrix().apply {
            postTranslate(-srcLeft, -srcTop)
            postScale(scale, scale)
          }

        val renderer = CanvasStrokeRenderer.create(textureStore = textureStore)
        for (stroke in strokes) {
          canvas.withSave {
            renderer.draw(
              canvas = this,
              stroke = stroke,
              strokeToScreenTransform = transform,
            )
          }
        }

        ByteArrayOutputStream().use { stream ->
          bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)
          Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
        }
      } catch (_: Exception) {
        null
      } finally {
        bitmap?.recycle()
      }
    }

  /**
   * Crops a specific region (e.g. from Lasso "Circle AI") combining both an optional PDF page
   * bitmap and vector ink strokes onto a crisp white background for Gemini Vision explanation.
   */
  suspend fun renderRegionToJpegBase64(
    region: android.graphics.RectF,
    strokes: List<Stroke>,
    pdfPageBitmap: Bitmap?,
    textureStore: TextureBitmapStore,
    canvasWidthPx: Float,
    canvasHeightPx: Float,
  ): String? =
    withContext(Dispatchers.IO) {
      val pad = 28f
      val srcLeft = (region.left - pad).coerceAtLeast(0f)
      val srcTop = (region.top - pad).coerceAtLeast(0f)
      val srcRight = (region.right + pad).coerceAtMost(canvasWidthPx.coerceAtLeast(region.right + pad))
      val srcBottom = (region.bottom + pad).coerceAtMost(canvasHeightPx.coerceAtLeast(region.bottom + pad))
      val srcWidth = (srcRight - srcLeft).coerceAtLeast(120f)
      val srcHeight = (srcBottom - srcTop).coerceAtLeast(120f)

      val longestSide = max(srcWidth, srcHeight)
      val scale = (MAX_DIMENSION_PX / longestSide).coerceIn(0.6f, 1.8f)
      val outWidth = (srcWidth * scale).toInt().coerceIn(180, MAX_DIMENSION_PX)
      val outHeight = (srcHeight * scale).toInt().coerceIn(180, MAX_DIMENSION_PX)

      var bitmap: Bitmap? = null
      try {
        bitmap = createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.WHITE)

        // Draw matching PDF slice scaled identically to fit-inside layout
        if (pdfPageBitmap != null && !pdfPageBitmap.isRecycled && canvasWidthPx > 0f && canvasHeightPx > 0f) {
          val bmpW = pdfPageBitmap.width.toFloat()
          val bmpH = pdfPageBitmap.height.toFloat()
          val fitScale = min(canvasWidthPx / bmpW, canvasHeightPx / bmpH)
          val drawW = bmpW * fitScale
          val drawH = bmpH * fitScale
          val offsetX = (canvasWidthPx - drawW) / 2f
          val offsetY = (canvasHeightPx - drawH) / 2f

          val dstRect = android.graphics.RectF(
            (offsetX - srcLeft) * scale,
            (offsetY - srcTop) * scale,
            (offsetX + drawW - srcLeft) * scale,
            (offsetY + drawH - srcTop) * scale,
          )
          canvas.drawBitmap(pdfPageBitmap, null, dstRect, null)
        }

        // Draw vector ink strokes transformed into the cropped viewport
        if (strokes.isNotEmpty()) {
          val transform = Matrix().apply {
            postTranslate(-srcLeft, -srcTop)
            postScale(scale, scale)
          }
          val renderer = CanvasStrokeRenderer.create(textureStore = textureStore)
          for (stroke in strokes) {
            canvas.withSave {
              renderer.draw(
                canvas = this,
                stroke = stroke,
                strokeToScreenTransform = transform,
              )
            }
          }
        }

        ByteArrayOutputStream().use { stream ->
          bitmap.compress(Bitmap.CompressFormat.JPEG, 86, stream)
          Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
        }
      } catch (_: Exception) {
        null
      } finally {
        bitmap?.recycle()
      }
    }
}

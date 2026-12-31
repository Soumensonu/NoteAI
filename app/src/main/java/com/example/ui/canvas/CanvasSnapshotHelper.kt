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

  /**
   * Renders strictly the selected bounding box region into a crisp [Bitmap] suitable for
   * both PNG export (`Save as Image`) and Gemini Vision OCR (`Convert to Text`).
   * Renders strokes, shapes, text boxes, images, and tables within the region.
   */
  suspend fun renderSelectionBitmap(
    region: android.graphics.RectF,
    strokes: List<Stroke>,
    shapes: List<com.example.data.model.CanvasShapeItem>,
    textBoxes: List<com.example.data.model.CanvasTextBoxItem>,
    images: List<com.example.data.model.CanvasImageItem>,
    tables: List<com.example.data.model.CanvasTableItem>,
    textureStore: TextureBitmapStore,
    transparentBackground: Boolean,
    isDarkTheme: Boolean,
    paddingPx: Float = 28f,
    maxDimensionPx: Int = 1600,
  ): Bitmap? =
    withContext(Dispatchers.IO) {
      val srcLeft = (region.left - paddingPx).coerceAtLeast(0f)
      val srcTop = (region.top - paddingPx).coerceAtLeast(0f)
      val srcWidth = (region.width() + paddingPx * 2f).coerceAtLeast(100f)
      val srcHeight = (region.height() + paddingPx * 2f).coerceAtLeast(100f)

      val longestSide = max(srcWidth, srcHeight)
      val scale =
        if (longestSide > maxDimensionPx) maxDimensionPx / longestSide
        else min(2.0f, maxDimensionPx / longestSide).coerceAtLeast(1f)
      val outWidth = (srcWidth * scale).toInt().coerceIn(96, maxDimensionPx)
      val outHeight = (srcHeight * scale).toInt().coerceIn(96, maxDimensionPx)

      try {
        val bitmap = createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        if (!transparentBackground) {
          canvas.drawColor(if (isDarkTheme) 0xFF0B1325.toInt() else PAPER_BG_COLOR)
        }

        // 1. Canvas images
        images.forEach { img ->
          runCatching {
            val file = java.io.File(img.imagePath)
            if (file.exists()) {
              val decoded = android.graphics.BitmapFactory.decodeFile(file.absolutePath)
              if (decoded != null) {
                val dst = android.graphics.RectF(
                  (img.x - srcLeft) * scale,
                  (img.y - srcTop) * scale,
                  (img.x + img.width - srcLeft) * scale,
                  (img.y + img.height - srcTop) * scale,
                )
                canvas.drawBitmap(decoded, null, dst, null)
                decoded.recycle()
              }
            }
          }
        }

        // 2. Editable tables
        tables.forEach { table ->
          val left = (table.x - srcLeft) * scale
          val top = (table.y - srcTop) * scale
          val w = table.width * scale
          val h = table.height * scale
          val rows = table.rows.coerceAtLeast(1)
          val cols = table.cols.coerceAtLeast(1)
          val cellW = w / cols
          val cellH = h / rows
          val borderPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = runCatching { android.graphics.Color.parseColor(table.borderColorHex) }.getOrDefault(0xFF0EA5E9.toInt())
            style = android.graphics.Paint.Style.STROKE
            strokeWidth = (1.5f * scale).coerceAtLeast(1.5f)
          }
          val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = if (!transparentBackground && isDarkTheme) android.graphics.Color.WHITE else 0xFF0F172A.toInt()
            textSize = (13f * scale).coerceAtLeast(14f)
          }
          canvas.drawRect(left, top, left + w, top + h, borderPaint)
          for (r in 0 until rows) {
            val ry = top + r * cellH
            if (r > 0) canvas.drawLine(left, ry, left + w, ry, borderPaint)
            for (c in 0 until cols) {
              val cx = left + c * cellW
              if (r == 0 && c > 0) canvas.drawLine(cx, top, cx, top + h, borderPaint)
              val value = table.cells.getOrNull(r)?.getOrNull(c).orEmpty()
              if (value.isNotBlank()) {
                canvas.drawText(value.take(28), cx + 8f * scale, ry + cellH * 0.62f, textPaint)
              }
            }
          }
        }

        // 3. Vector & infographic shapes (shared renderer for parity with Canvas)
        shapes.forEach { shape ->
          val left = (shape.x - srcLeft) * scale
          val top = (shape.y - srcTop) * scale
          CanvasInfographicShapes.drawCanvasShapeAndroid(
            canvas = canvas,
            shape = shape,
            left = left,
            top = top,
            width = shape.width * scale,
            height = shape.height * scale,
            scale = scale,
            isDarkTheme = isDarkTheme,
          )
        }

        // 4. Text boxes (via StaticLayout for crisp Indic / multiline script rendering)
        textBoxes.forEach { tb ->
          if (tb.text.isBlank()) return@forEach
          val textPaint = android.text.TextPaint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = runCatching { android.graphics.Color.parseColor(tb.colorHex) }.getOrDefault(0xFF0F172A.toInt())
            textSize = (tb.fontSizeSp * scale * 1.4f).coerceAtLeast(16f)
            isFakeBoldText = tb.isBold
          }
          val boxW = (tb.width * scale).toInt().coerceAtLeast(48)
          val layout = android.text.StaticLayout.Builder
            .obtain(tb.text, 0, tb.text.length, textPaint, boxW)
            .build()
          canvas.withSave {
            translate((tb.x - srcLeft) * scale, (tb.y - srcTop) * scale)
            layout.draw(this)
          }
        }

        // 5. Vector ink strokes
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

        bitmap
      } catch (_: Exception) {
        null
      }
    }

  /**
   * Encodes the selected region onto a high-contrast background as JPEG Base64 for Gemini Vision OCR.
   */
  suspend fun renderSelectionToJpegBase64(
    region: android.graphics.RectF,
    strokes: List<Stroke>,
    shapes: List<com.example.data.model.CanvasShapeItem>,
    textBoxes: List<com.example.data.model.CanvasTextBoxItem>,
    images: List<com.example.data.model.CanvasImageItem>,
    tables: List<com.example.data.model.CanvasTableItem>,
    textureStore: TextureBitmapStore,
    isDarkTheme: Boolean,
  ): String? =
    withContext(Dispatchers.IO) {
      val bitmap = renderSelectionBitmap(
        region = region,
        strokes = strokes,
        shapes = shapes,
        textBoxes = textBoxes,
        images = images,
        tables = tables,
        textureStore = textureStore,
        transparentBackground = false,
        isDarkTheme = isDarkTheme,
        paddingPx = 32f,
        maxDimensionPx = MAX_DIMENSION_PX,
      ) ?: return@withContext null
      try {
        ByteArrayOutputStream().use { stream ->
          bitmap.compress(Bitmap.CompressFormat.JPEG, 88, stream)
          Base64.encodeToString(stream.toByteArray(), Base64.NO_WRAP)
        }
      } catch (_: Exception) {
        null
      } finally {
        bitmap.recycle()
      }
    }

  /**
   * Writes a PNG selection bitmap into the existing Share & Export `cache/exports/` directory
   * covered by `FileProvider` (`res/xml/file_paths.xml`).
   */
  suspend fun writePngToShareCache(
    context: android.content.Context,
    bitmap: Bitmap,
    prefix: String = "noteai_selection",
  ): java.io.File? =
    withContext(Dispatchers.IO) {
      runCatching {
        val dir = java.io.File(context.cacheDir, "exports").apply { mkdirs() }
        val file = java.io.File(dir, "${prefix}_${System.currentTimeMillis()}.png")
        java.io.FileOutputStream(file).use { out ->
          bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
          out.flush()
        }
        file
      }.getOrNull()
    }

  /**
   * Saves a PNG bitmap to the device Gallery using zero-permission `MediaStore` on Android 10+.
   */
  suspend fun saveBitmapToGallery(
    context: android.content.Context,
    bitmap: Bitmap,
    displayName: String = "NoteAI_${System.currentTimeMillis()}.png",
  ): Result<android.net.Uri> =
    withContext(Dispatchers.IO) {
      runCatching {
        if (android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.Q) {
          throw UnsupportedOperationException("Direct Gallery save requires Android 10 or newer. Use Share PNG instead.")
        }
        val resolver = context.contentResolver
        val values = android.content.ContentValues().apply {
          put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, displayName)
          put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
          put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "${android.os.Environment.DIRECTORY_PICTURES}/NoteAI")
          put(android.provider.MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
          ?: throw IllegalStateException("Could not create Gallery entry.")
        try {
          resolver.openOutputStream(uri)?.use { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
              throw IllegalStateException("PNG compression failed.")
            }
          } ?: throw IllegalStateException("Could not open Gallery output stream.")
          values.clear()
          values.put(android.provider.MediaStore.Images.Media.IS_PENDING, 0)
          resolver.update(uri, values, null, null)
          uri
        } catch (e: Exception) {
          resolver.delete(uri, null, null)
          throw e
        }
      }
    }
}

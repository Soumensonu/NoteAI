package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.core.content.FileProvider
import androidx.core.graphics.withSave
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import com.example.data.local.NoteTapeEntity
import com.example.data.model.PaperTemplate
import com.example.ui.canvas.AppTextureBitmapStore
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ExportPageData(
  val pageIndex: Int,
  val strokes: List<Stroke>,
  val tapes: List<NoteTapeEntity>,
)

/**
 * Handles SAF PDF import into app-private storage, built-in [PdfRenderer] page rasterization,
 * and built-in [PdfDocument] clean vector PDF export with [CanvasStrokeRenderer].
 */
object PdfDocumentHelper {

  private const val IMPORTED_PDF_DIR = "imported_pdfs"
  private const val EXPORTED_PDF_DIR = "exported_pdfs"

  fun getImportedPdfDir(context: Context): File =
    File(context.filesDir, IMPORTED_PDF_DIR).apply { if (!exists()) mkdirs() }

  fun getExportedPdfCacheDir(context: Context): File =
    File(context.cacheDir, EXPORTED_PDF_DIR).apply { if (!exists()) mkdirs() }

  suspend fun importPdfFromUri(context: Context, uri: Uri): File? =
    withContext(Dispatchers.IO) {
      try {
        val dir = getImportedPdfDir(context)
        val target = File(dir, "pdf_${UUID.randomUUID()}.pdf")
        context.contentResolver.openInputStream(uri)?.use { input ->
          FileOutputStream(target).use { output ->
            input.copyTo(output, bufferSize = 8192)
          }
        } ?: return@withContext null

        if (target.length() <= 0L) {
          target.delete()
          return@withContext null
        }

        // Verify the copied file is a readable PDF before returning
        val pages = getPdfPageCount(target.absolutePath)
        if (pages <= 0) {
          target.delete()
          return@withContext null
        }
        target
      } catch (_: Exception) {
        null
      }
    }

  fun getPdfPageCount(filePath: String?): Int {
    if (filePath.isNullOrBlank()) return 0
    val file = File(filePath)
    if (!file.exists() || !file.isFile) return 0
    var pfd: ParcelFileDescriptor? = null
    var renderer: PdfRenderer? = null
    return try {
      pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
      renderer = PdfRenderer(pfd)
      renderer.pageCount
    } catch (_: Exception) {
      0
    } finally {
      try {
        renderer?.close()
      } catch (_: Exception) {
      }
      try {
        pfd?.close()
      } catch (_: Exception) {
      }
    }
  }

  suspend fun renderPdfPageToBitmap(
    filePath: String?,
    pageIndex: Int,
    maxDimensionPx: Int = 1440,
  ): Bitmap? =
    withContext(Dispatchers.IO) {
      if (filePath.isNullOrBlank()) return@withContext null
      val file = File(filePath)
      if (!file.exists() || !file.isFile) return@withContext null
      var pfd: ParcelFileDescriptor? = null
      var renderer: PdfRenderer? = null
      var page: PdfRenderer.Page? = null
      try {
        pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        renderer = PdfRenderer(pfd)
        if (pageIndex < 0 || pageIndex >= renderer.pageCount) return@withContext null
        page = renderer.openPage(pageIndex)

        val srcW = max(1, page.width)
        val srcH = max(1, page.height)
        val scale = maxDimensionPx.toFloat() / max(srcW, srcH).toFloat()
        val dstW = max(1, (srcW * scale).roundToInt())
        val dstH = max(1, (srcH * scale).roundToInt())

        val bitmap = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
        bitmap
      } catch (_: Exception) {
        null
      } finally {
        try {
          page?.close()
        } catch (_: Exception) {
        }
        try {
          renderer?.close()
        } catch (_: Exception) {
        }
        try {
          pfd?.close()
        } catch (_: Exception) {
        }
      }
    }

  suspend fun exportNoteToPdfStream(
    template: PaperTemplate,
    pdfFilePath: String?,
    pages: List<ExportPageData>,
    referenceCanvasWidth: Float,
    referenceCanvasHeight: Float,
    includeUnrevealedTapes: Boolean,
    includeRevealedTapes: Boolean,
    textureStore: AppTextureBitmapStore,
    outputStream: OutputStream,
  ): Boolean =
    withContext(Dispatchers.IO) {
      val document = PdfDocument()
      val strokeRenderer = CanvasStrokeRenderer.create(textureStore)
      val sourcePdfFile = pdfFilePath?.let { File(it) }?.takeIf { it.exists() && it.isFile }
      var sourcePfd: ParcelFileDescriptor? = null
      var sourceRenderer: PdfRenderer? = null

      try {
        if (sourcePdfFile != null) {
          sourcePfd = ParcelFileDescriptor.open(sourcePdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
          sourceRenderer = PdfRenderer(sourcePfd)
        }

        val pageWidthPt = 595 // A4 width in PDF points
        val pageHeightPt = 842 // A4 height in PDF points

        val exportList = pages.ifEmpty { listOf(ExportPageData(0, emptyList(), emptyList())) }

        exportList.forEachIndexed { docIdx, pageData ->
          val pageInfo = PdfDocument.PageInfo.Builder(pageWidthPt, pageHeightPt, docIdx + 1).create()
          val outPage = document.startPage(pageInfo)
          val canvas = outPage.canvas

          // 1. Background: imported PDF page or archival paper template
          val renderedBg =
            if (sourceRenderer != null && pageData.pageIndex in 0 until sourceRenderer.pageCount) {
              val srcPage = sourceRenderer.openPage(pageData.pageIndex)
              try {
                val bmp = Bitmap.createBitmap(pageWidthPt * 2, pageHeightPt * 2, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                bmp
              } finally {
                srcPage.close()
              }
            } else {
              null
            }

          if (renderedBg != null) {
            val dest = RectF(0f, 0f, pageWidthPt.toFloat(), pageHeightPt.toFloat())
            canvas.drawBitmap(renderedBg, null, dest, null)
            renderedBg.recycle()
          } else {
            drawPaperTemplate(canvas, template, pageWidthPt.toFloat(), pageHeightPt.toFloat())
          }

          // Compute clean uniform mapping from screen canvas coordinates to PDF points
          val srcW = referenceCanvasWidth.coerceAtLeast(360f)
          val srcH = referenceCanvasHeight.coerceAtLeast(640f)
          val scale = min(pageWidthPt / srcW, pageHeightPt / srcH)
          val offsetX = (pageWidthPt - srcW * scale) / 2f
          val offsetY = (pageHeightPt - srcH * scale) / 2f

          // 2. Vector ink strokes via CanvasStrokeRenderer
          if (pageData.strokes.isNotEmpty()) {
            val matrix = Matrix().apply {
              postScale(scale, scale)
              postTranslate(offsetX, offsetY)
            }
            pageData.strokes.forEach { stroke ->
              canvas.withSave {
                strokeRenderer.draw(
                  canvas = this,
                  stroke = stroke,
                  strokeToScreenTransform = matrix,
                )
              }
            }
          }

          // 3. Optional Active Recall Tape strips
          if (pageData.tapes.isNotEmpty()) {
            val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
              style = Paint.Style.STROKE
              strokeWidth = 1.5f
            }
            pageData.tapes.forEach { tape ->
              val shouldDraw =
                if (tape.isRevealed) includeRevealedTapes else includeUnrevealedTapes
              if (!shouldDraw) return@forEach

              val color = parseColorSafe(tape.colorHex)
              val left = offsetX + tape.left * scale
              val top = offsetY + tape.top * scale
              val right = offsetX + tape.right * scale
              val bottom = offsetY + tape.bottom * scale
              val rect = RectF(left, top, right, bottom)
              val radius = 8f

              if (tape.isRevealed) {
                fillPaint.color = Color.argb(40, Color.red(color), Color.green(color), Color.blue(color))
                borderPaint.color = Color.argb(120, Color.red(color), Color.green(color), Color.blue(color))
                canvas.drawRoundRect(rect, radius, radius, fillPaint)
                canvas.drawRoundRect(rect, radius, radius, borderPaint)
              } else {
                fillPaint.color = Color.argb(242, Color.red(color), Color.green(color), Color.blue(color))
                borderPaint.color = Color.argb(255, Color.red(color), Color.green(color), Color.blue(color))
                canvas.drawRoundRect(rect, radius, radius, fillPaint)
                canvas.drawRoundRect(rect, radius, radius, borderPaint)
              }
            }
          }

          document.finishPage(outPage)
        }

        document.writeTo(outputStream)
        outputStream.flush()
        true
      } catch (_: Exception) {
        false
      } finally {
        try {
          document.close()
        } catch (_: Exception) {
        }
        try {
          sourceRenderer?.close()
        } catch (_: Exception) {
        }
        try {
          sourcePfd?.close()
        } catch (_: Exception) {
        }
      }
    }

  fun createShareablePdfUri(context: Context, file: File): Uri =
    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

  private fun drawPaperTemplate(
    canvas: Canvas,
    template: PaperTemplate,
    width: Float,
    height: Float,
  ) {
    canvas.drawColor(Color.parseColor("#FFFDF8"))
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    when (template) {
      PaperTemplate.BLANK -> Unit
      PaperTemplate.RULED -> {
        paint.color = Color.parseColor("#DCE3EC")
        paint.strokeWidth = 0.8f
        var y = 64f
        while (y < height) {
          canvas.drawLine(0f, y, width, y, paint)
          y += 24f
        }
        paint.color = Color.parseColor("#E9C2C2")
        paint.strokeWidth = 1f
        canvas.drawLine(46f, 0f, 46f, height, paint)
      }
      PaperTemplate.GRID -> {
        paint.strokeWidth = 0.6f
        val step = 18f
        var x = 0f
        var col = 0
        while (x <= width) {
          paint.color = if (col % 4 == 0) Color.parseColor("#D4DCE7") else Color.parseColor("#E8EDF3")
          canvas.drawLine(x, 0f, x, height, paint)
          x += step
          col++
        }
        var y = 0f
        var row = 0
        while (y <= height) {
          paint.color = if (row % 4 == 0) Color.parseColor("#D4DCE7") else Color.parseColor("#E8EDF3")
          canvas.drawLine(0f, y, width, y, paint)
          y += step
          row++
        }
      }
      PaperTemplate.DOT_GRID -> {
        paint.color = Color.parseColor("#C2CCDB")
        paint.style = Paint.Style.FILL
        val step = 20f
        var y = step
        while (y < height) {
          var x = step
          while (x < width) {
            canvas.drawCircle(x, y, 1.1f, paint)
            x += step
          }
          y += step
        }
      }
    }
  }

  private fun parseColorSafe(hex: String): Int =
    try {
      Color.parseColor(hex)
    } catch (_: Exception) {
      Color.parseColor("#3F51B5")
    }
}

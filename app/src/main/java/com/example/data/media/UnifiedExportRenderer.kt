package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.text.style.UnderlineSpan
import androidx.core.graphics.withSave
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import com.example.data.model.CanvasShapeKind
import com.example.data.model.PaperTemplate
import com.example.data.model.RichBlockType
import com.example.data.model.RichLinkHelper
import com.example.data.model.RichMcqData
import com.example.data.model.RichPageJsonHelper
import com.example.data.model.RichPageTheme
import com.example.data.model.RichSpanStyle
import com.example.data.model.RichTextAlign
import com.example.ui.canvas.AppTextureBitmapStore
import com.example.ui.canvas.CanvasInfographicShapes
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Renders any [ShareableContent] to crisp PNG or multi-page A4 PDF using Android's built-in
 * Canvas / StaticLayout (native Bengali & Indian script shaping) and PdfDocument API.
 * Also supports direct PrintManager print preview with zero external libraries.
 */
object UnifiedExportRenderer {

  private const val A4_WIDTH_PT = 595
  private const val A4_HEIGHT_PT = 842
  private const val A4_MARGIN_X = 40f
  private const val A4_MARGIN_TOP = 42f
  private const val A4_MARGIN_BOTTOM = 44f
  private const val PNG_WIDTH_PX = 1080
  private const val PNG_MAX_HEIGHT_PX = 12000

  private data class RenderPalette(
    val bg: Int,
    val cardBg: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val border: Int,
    val accent: Int,
    val link: Int,
    val calloutBg: Int,
    val codeBg: Int,
    val tableHeaderBg: Int,
    val correctGreen: Int,
  )

  private fun lightPalette() = RenderPalette(
    bg = Color.parseColor("#FFFFFF"),
    cardBg = Color.parseColor("#F8FAFC"),
    textPrimary = Color.parseColor("#0F172A"),
    textSecondary = Color.parseColor("#475569"),
    border = Color.parseColor("#CBD5E1"),
    accent = Color.parseColor("#0EA5E9"),
    link = Color.parseColor("#0284C7"),
    calloutBg = Color.parseColor("#E0F2FE"),
    codeBg = Color.parseColor("#F1F5F9"),
    tableHeaderBg = Color.parseColor("#DBEAFE"),
    correctGreen = Color.parseColor("#059669"),
  )

  private fun darkPalette() = RenderPalette(
    bg = Color.parseColor("#0A1120"),
    cardBg = Color.parseColor("#111D35"),
    textPrimary = Color.parseColor("#F1F5F9"),
    textSecondary = Color.parseColor("#94A3B8"),
    border = Color.parseColor("#334155"),
    accent = Color.parseColor("#22D3EE"),
    link = Color.parseColor("#38BDF8"),
    calloutBg = Color.parseColor("#0F2A44"),
    codeBg = Color.parseColor("#070C18"),
    tableHeaderBg = Color.parseColor("#163254"),
    correctGreen = Color.parseColor("#34D399"),
  )

  private fun paletteFor(content: ShareableContent, preferDark: Boolean): RenderPalette =
    when (content) {
      is ShareableContent.RichPageContent -> when (content.document.theme) {
        RichPageTheme.LIGHT_WHITE, RichPageTheme.WARM_CREAM, RichPageTheme.SOFT_PASTEL -> lightPalette()
        RichPageTheme.DARK_GLASS, RichPageTheme.CUSTOM_IMAGE -> if (preferDark) darkPalette() else lightPalette()
      }
      else -> if (preferDark) darkPalette() else lightPalette()
    }

  private fun backgroundForRichPage(content: ShareableContent.RichPageContent, fallback: RenderPalette): Int =
    when (content.document.theme) {
      RichPageTheme.WARM_CREAM -> Color.parseColor("#FAF3E0")
      RichPageTheme.SOFT_PASTEL -> Color.parseColor("#EEF6FF")
      RichPageTheme.LIGHT_WHITE -> Color.WHITE
      RichPageTheme.DARK_GLASS, RichPageTheme.CUSTOM_IMAGE -> fallback.bg
    }

  // ---- Public API: Generate PNG File ----
  suspend fun renderToPngFile(
    context: Context,
    content: ShareableContent,
    includeAnswers: Boolean,
    isDarkTheme: Boolean,
  ): File? = withContext(Dispatchers.IO) {
    try {
      UnifiedExportFormatters.cleanupOldExports(context)
      val bitmap = when (content) {
        is ShareableContent.InkCanvasContent -> renderInkCanvasBitmap(context, content, 1080, 1920)
        is ShareableContent.StickyNoteContent -> renderStickyNoteBitmap(content, isDarkTheme)
        else -> renderDocumentPngBitmap(content, includeAnswers, isDarkTheme)
      } ?: return@withContext null

      val safeName = UnifiedExportFormatters.sanitizeFileName(content.displayTitle)
      val file = File(UnifiedExportFormatters.getExportsDir(context), "${safeName}.png")
      FileOutputStream(file).use { out ->
        bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
      }
      bitmap.recycle()
      file
    } catch (_: Exception) {
      null
    }
  }

  // ---- Public API: Generate Multi-Page A4 PDF File ----
  suspend fun renderToPdfFile(
    context: Context,
    content: ShareableContent,
    includeAnswers: Boolean,
  ): File? = withContext(Dispatchers.IO) {
    val pdf = PdfDocument()
    try {
      UnifiedExportFormatters.cleanupOldExports(context)
      if (content is ShareableContent.InkCanvasContent) {
        val pageInfo = PdfDocument.PageInfo.Builder(A4_WIDTH_PT, A4_HEIGHT_PT, 1).create()
        val page = pdf.startPage(pageInfo)
        drawInkCanvasInto(context, page.canvas, content, A4_WIDTH_PT.toFloat(), A4_HEIGHT_PT.toFloat())
        pdf.finishPage(page)
      } else {
        // Always crisp light archival background for A4 PDF printing/reading
        val pal = lightPalette()
        val contentWidth = (A4_WIDTH_PT - A4_MARGIN_X * 2).toInt()
        val maxY = A4_HEIGHT_PT - A4_MARGIN_BOTTOM
        val items = buildRenderItems(content, includeAnswers, pal, scale = 1f, width = contentWidth)

        val pagesCountHolder = mutableListOf<PdfDocument.Page>()
        var pageNum = 1
        var currentPage = pdf.startPage(PdfDocument.PageInfo.Builder(A4_WIDTH_PT, A4_HEIGHT_PT, pageNum).create())
        var y = A4_MARGIN_TOP
        currentPage.canvas.drawColor(Color.WHITE)

        fun startNewPage() {
          drawFooter(currentPage.canvas, pageNum, A4_WIDTH_PT.toFloat(), A4_HEIGHT_PT.toFloat(), pal)
          pdf.finishPage(currentPage)
          pagesCountHolder.add(currentPage)
          pageNum++
          currentPage = pdf.startPage(PdfDocument.PageInfo.Builder(A4_WIDTH_PT, A4_HEIGHT_PT, pageNum).create())
          currentPage.canvas.drawColor(Color.WHITE)
          y = A4_MARGIN_TOP
        }

        items.forEach { item ->
          val h = item.height()
          if (y + h > maxY && y > A4_MARGIN_TOP + 20f) {
            startNewPage()
          }
          item.draw(currentPage.canvas, A4_MARGIN_X, y)
          y += h + item.gapAfter
        }

        drawFooter(currentPage.canvas, pageNum, A4_WIDTH_PT.toFloat(), A4_HEIGHT_PT.toFloat(), pal)
        pdf.finishPage(currentPage)
      }

      val safeName = UnifiedExportFormatters.sanitizeFileName(content.displayTitle)
      val file = File(UnifiedExportFormatters.getExportsDir(context), "${safeName}.pdf")
      FileOutputStream(file).use { out ->
        pdf.writeTo(out)
      }
      file
    } catch (_: Exception) {
      null
    } finally {
      runCatching { pdf.close() }
    }
  }

  // ---- Public API: Android PrintManager Preview ----
  fun printPdfFile(
    context: Context,
    jobName: String,
    pdfFile: File,
  ): Boolean {
    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return false
    val adapter = object : PrintDocumentAdapter() {
      override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback,
        extras: Bundle?,
      ) {
        if (cancellationSignal?.isCanceled == true) {
          callback.onLayoutCancelled()
          return
        }
        val info = PrintDocumentInfo.Builder(pdfFile.name)
          .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
          .build()
        callback.onLayoutFinished(info, true)
      }

      override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor?,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback,
      ) {
        if (destination == null) {
          callback.onWriteFailed("Destination unavailable")
          return
        }
        try {
          FileInputStream(pdfFile).use { input ->
            FileOutputStream(destination.fileDescriptor).use { output ->
              input.copyTo(output)
            }
          }
          callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (ex: Exception) {
          callback.onWriteFailed(ex.message ?: "Print failed")
        }
      }
    }
    printManager.print(jobName.ifBlank { "NoteAI Document" }, adapter, PrintAttributes.Builder().build())
    return true
  }

  // ---- Document Vertical PNG Renderer ----
  private fun renderDocumentPngBitmap(
    content: ShareableContent,
    includeAnswers: Boolean,
    isDarkTheme: Boolean,
  ): Bitmap? {
    val pal = paletteFor(content, isDarkTheme)
    val bgColor = if (content is ShareableContent.RichPageContent) backgroundForRichPage(content, pal) else pal.bg
    val padX = 64f
    val padY = 64f
    val contentWidth = (PNG_WIDTH_PX - padX * 2).toInt()
    val items = buildRenderItems(content, includeAnswers, pal, scale = 1.9f, width = contentWidth)
    val rawHeight = (padY * 2 + items.sumOf { (it.height() + it.gapAfter).toDouble() }).toInt()
    val totalHeight = rawHeight.coerceIn(480, PNG_MAX_HEIGHT_PX)

    val bitmap = Bitmap.createBitmap(PNG_WIDTH_PX, totalHeight, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    canvas.drawColor(bgColor)

    // Subtle cyan-to-violet top accent ribbon
    val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      shader = android.graphics.LinearGradient(
        0f, 0f, PNG_WIDTH_PX.toFloat(), 0f,
        Color.parseColor("#22D3EE"), Color.parseColor("#8B5CF6"),
        android.graphics.Shader.TileMode.CLAMP,
      )
    }
    canvas.drawRect(0f, 0f, PNG_WIDTH_PX.toFloat(), 10f, barPaint)

    var y = padY
    for (item in items) {
      if (y > totalHeight - 24f) break
      item.draw(canvas, padX, y)
      y += item.height() + item.gapAfter
    }
    return bitmap
  }

  // ---- Sticky Note Card PNG Renderer ----
  private fun renderStickyNoteBitmap(content: ShareableContent.StickyNoteContent, isDark: Boolean): Bitmap {
    val w = 960
    val pad = 64f
    val innerW = (w - pad * 2).toInt()
    val accentColor = content.item.color.accentHex.toInt()
    val cardBg = if (isDark) content.item.color.darkHex.toInt() else content.item.color.lightHex.toInt()
    val primary = if (isDark) Color.parseColor("#F8FAFC") else Color.parseColor("#0F172A")
    val secondary = if (isDark) Color.parseColor("#CBD5E1") else Color.parseColor("#334155")

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = primary
      textSize = 44f
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = primary
      textSize = 31f
    }
    val checkPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = secondary
      textSize = 29f
    }

    val titleLayout = makeStaticLayout(content.displayTitle, titlePaint, innerW)
    val bodyLayout = if (content.item.content.isNotBlank()) makeStaticLayout(content.item.content.trim(), bodyPaint, innerW) else null
    val checklistLayouts = content.checklist.map { item ->
      val mark = if (item.isChecked) "☑ " else "☐ "
      makeStaticLayout("$mark${item.text}", checkPaint, innerW)
    }

    val h = (
      pad * 2 + 24f + titleLayout.height +
        (bodyLayout?.let { it.height + 28f } ?: 0f) +
        checklistLayouts.sumOf { (it.height + 14f).toDouble() }.toFloat() + 24f
      ).toInt().coerceIn(480, 4096)

    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    canvas.drawColor(if (isDark) Color.parseColor("#0A1120") else Color.parseColor("#F1F5F9"))

    val cardRect = RectF(24f, 24f, w - 24f, h - 24f)
    canvas.drawRoundRect(cardRect, 42f, 42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBg })
    canvas.drawRoundRect(
      cardRect, 42f, 42f,
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 4f
        color = accentColor
      },
    )
    canvas.drawRoundRect(
      RectF(pad, 48f, pad + 110f, 62f),
      8f, 8f,
      Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accentColor },
    )

    var y = pad + 26f
    canvas.withSave { translate(pad, y); titleLayout.draw(this) }
    y += titleLayout.height + 24f
    bodyLayout?.let {
      canvas.withSave { translate(pad, y); it.draw(this) }
      y += it.height + 24f
    }
    checklistLayouts.forEach { l ->
      canvas.withSave { translate(pad, y); l.draw(this) }
      y += l.height + 12f
    }
    return bmp
  }

  // ---- Ink Canvas PNG & PDF Renderer ----
  private fun renderInkCanvasBitmap(
    context: Context,
    content: ShareableContent.InkCanvasContent,
    outW: Int,
    outH: Int,
  ): Bitmap {
    val bmp = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    drawInkCanvasInto(context, canvas, content, outW.toFloat(), outH.toFloat())
    return bmp
  }

  private fun drawInkCanvasInto(
    context: Context,
    canvas: Canvas,
    content: ShareableContent.InkCanvasContent,
    outW: Float,
    outH: Float,
  ) {
    val bgBitmap = content.pdfPageBitmap?.takeIf { !it.isRecycled }
    if (bgBitmap != null) {
      canvas.drawColor(Color.WHITE)
      val fit = min(outW / bgBitmap.width.toFloat(), outH / bgBitmap.height.toFloat())
      val dw = bgBitmap.width * fit
      val dh = bgBitmap.height * fit
      val dx = (outW - dw) / 2f
      val dy = (outH - dh) / 2f
      canvas.drawBitmap(bgBitmap, null, RectF(dx, dy, dx + dw, dy + dh), null)
    } else {
      drawPaperTemplate(canvas, content.template, outW, outH)
    }

    val srcW = content.canvasWidthPx.coerceAtLeast(360f)
    val srcH = content.canvasHeightPx.coerceAtLeast(640f)
    val scale = min(outW / srcW, outH / srcH)
    val ox = (outW - srcW * scale) / 2f
    val oy = (outH - srcH * scale) / 2f

    // 1. Behind-ink images
    content.images.filter { it.behindInk }.forEach { img ->
      drawCanvasImage(canvas, img.imagePath, ox + img.x * scale, oy + img.y * scale, img.width * scale, img.height * scale)
    }

    // 2. Vector & infographic shapes
    content.shapes.forEach { shape ->
      val l = ox + shape.x * scale
      val t = oy + shape.y * scale
      CanvasInfographicShapes.drawCanvasShapeAndroid(
        canvas = canvas,
        shape = shape,
        left = l,
        top = t,
        width = shape.width * scale,
        height = shape.height * scale,
        scale = scale,
        isDarkTheme = false,
      )
    }

    // 3. Vector Ink Strokes
    if (content.strokes.isNotEmpty()) {
      val store = content.textureStore ?: AppTextureBitmapStore()
      val strokeRenderer = CanvasStrokeRenderer.create(store)
      val matrix = Matrix().apply {
        postScale(scale, scale)
        postTranslate(ox, oy)
      }
      content.strokes.forEach { stroke ->
        canvas.withSave {
          strokeRenderer.draw(canvas = this, stroke = stroke, strokeToScreenTransform = matrix)
        }
      }
    }

    // 4. Foreground images
    content.images.filter { !it.behindInk }.forEach { img ->
      drawCanvasImage(canvas, img.imagePath, ox + img.x * scale, oy + img.y * scale, img.width * scale, img.height * scale)
    }

    // 5. Recall tapes
    content.tapes.forEach { tape ->
      val color = parseColorSafe(tape.colorHex, Color.parseColor("#3F51B5"))
      val rf = RectF(ox + tape.left * scale, oy + tape.top * scale, ox + tape.right * scale, oy + tape.bottom * scale)
      val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        alpha = if (tape.isRevealed) 45 else 240
      }
      canvas.drawRoundRect(rf, 6f, 6f, p)
    }

    // 6. Floating text boxes
    content.textBoxes.forEach { tb ->
      if (tb.text.isBlank()) return@forEach
      val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = parseColorSafe(tb.colorHex, Color.parseColor("#0F172A"))
        textSize = (tb.fontSizeSp * scale * 2.2f).coerceAtLeast(10f)
        typeface = if (tb.isBold) Typeface.create(Typeface.DEFAULT, Typeface.BOLD) else Typeface.DEFAULT
      }
      val l = ox + tb.x * scale
      val t = oy + tb.y * scale
      val boxW = (tb.width * scale).toInt().coerceAtLeast(40)
      if (tb.isHighlighted) {
        val hp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = parseColorSafe(tb.highlightColorHex, Color.parseColor("#FEF08A"))
          alpha = 200
        }
        canvas.drawRoundRect(RectF(l - 4f, t - 2f, l + boxW + 4f, t + (tb.height * scale)), 6f, 6f, hp)
      }
      val layout = makeStaticLayout(tb.text, tp, boxW)
      canvas.withSave { translate(l, t); layout.draw(this) }
    }

    // 7. Canvas tables
    content.tables.forEach { tbl ->
      val rows = tbl.normalizedCells()
      val l = ox + tbl.x * scale
      val t = oy + tbl.y * scale
      val tw = (tbl.width * scale).coerceAtLeast(60f)
      val colW = tw / rows.first().size
      val rowH = ((tbl.height * scale) / rows.size).coerceAtLeast(18f)
      val borderP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = parseColorSafe(tbl.borderColorHex, Color.parseColor("#64748B"))
        style = Paint.Style.STROKE
        strokeWidth = 1f
      }
      val headerP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = parseColorSafe(tbl.headerColorHex, Color.parseColor("#E0F2FE"))
        style = Paint.Style.FILL
      }
      val cellTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = parseColorSafe(tbl.textColorHex, Color.parseColor("#0F172A"))
        textSize = (11f * scale * 1.4f).coerceIn(8f, 22f)
      }
      rows.forEachIndexed { rIdx, row ->
        val ry = t + rIdx * rowH
        if (rIdx == 0 && tbl.hasHeaderRow) {
          canvas.drawRect(l, ry, l + tw, ry + rowH, headerP)
        }
        row.forEachIndexed { cIdx, cell ->
          val cx = l + cIdx * colW
          canvas.drawRect(cx, ry, cx + colW, ry + rowH, borderP)
          if (cell.isNotBlank()) {
            val cl = makeStaticLayout(cell, cellTp, (colW - 6f).toInt().coerceAtLeast(16))
            canvas.withSave { translate(cx + 3f, ry + 3f); cl.draw(this) }
          }
        }
      }
    }
  }

  private fun drawCanvasImage(canvas: Canvas, path: String, l: Float, t: Float, w: Float, h: Float) {
    val file = File(path)
    if (!file.exists()) return
    runCatching {
      val bmp = BitmapFactory.decodeFile(path) ?: return
      canvas.drawBitmap(bmp, null, RectF(l, t, l + w, t + h), null)
      bmp.recycle()
    }
  }

  // ---- Block-Based Drawable Layout Builder for Rich Page / Simple Note / Quiz ----
  private abstract class RenderItem(val gapAfter: Float = 8f) {
    abstract fun height(): Float
    abstract fun draw(canvas: Canvas, x: Float, y: Float)
  }

  private fun buildRenderItems(
    content: ShareableContent,
    includeAnswers: Boolean,
    pal: RenderPalette,
    scale: Float,
    width: Int,
  ): List<RenderItem> {
    val out = mutableListOf<RenderItem>()

    fun addText(
      text: CharSequence,
      sizeSp: Float,
      color: Int = pal.textPrimary,
      bold: Boolean = false,
      italic: Boolean = false,
      mono: Boolean = false,
      align: RichTextAlign = RichTextAlign.LEFT,
      gap: Float = 8f * scale,
      boxBg: Int? = null,
      leftBarColor: Int? = null,
      indent: Float = 0f,
    ) {
      val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = sizeSp * scale
        val style = when {
          bold && italic -> Typeface.BOLD_ITALIC
          bold -> Typeface.BOLD
          italic -> Typeface.ITALIC
          else -> Typeface.NORMAL
        }
        val base = if (mono) Typeface.MONOSPACE else Typeface.DEFAULT
        typeface = Typeface.create(base, style)
      }
      val pad = if (boxBg != null) 10f * scale else 0f
      val barOffset = if (leftBarColor != null) 12f * scale else 0f
      val availW = (width - indent - pad * 2 - barOffset).toInt().coerceAtLeast(60)
      val layout = makeStaticLayout(text, tp, availW, align)
      out.add(
        object : RenderItem(gap) {
          override fun height(): Float = layout.height + pad * 2
          override fun draw(canvas: Canvas, x: Float, y: Float) {
            if (boxBg != null) {
              canvas.drawRoundRect(
                RectF(x + indent, y, x + width.toFloat(), y + height()),
                8f * scale, 8f * scale,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = boxBg },
              )
            }
            if (leftBarColor != null) {
              canvas.drawRoundRect(
                RectF(x + indent, y + 2f, x + indent + 3.5f * scale, y + height() - 2f),
                2f, 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = leftBarColor },
              )
            }
            canvas.withSave {
              translate(x + indent + pad + barOffset, y + pad)
              layout.draw(this)
            }
          }
        },
      )
    }

    fun addDivider() {
      out.add(
        object : RenderItem(10f * scale) {
          override fun height(): Float = 10f * scale
          override fun draw(canvas: Canvas, x: Float, y: Float) {
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
              color = pal.border
              strokeWidth = max(1f, 0.8f * scale)
            }
            canvas.drawLine(x, y + height() / 2f, x + width, y + height() / 2f, p)
          }
        },
      )
    }

    fun addTable(rows: List<List<String>>, hasHeader: Boolean) {
      if (rows.isEmpty()) return
      val colCount = rows.first().size.coerceAtLeast(1)
      val colW = width.toFloat() / colCount
      val cellPad = 5f * scale
      val cellTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = pal.textPrimary
        textSize = 10f * scale
      }
      val rowHeights = rows.map { row ->
        row.maxOfOrNull { cell ->
          makeStaticLayout(cell, cellTp, (colW - cellPad * 2).toInt().coerceAtLeast(20)).height
        }?.plus(cellPad * 2) ?: (20f * scale)
      }
      val totalH = rowHeights.sum()
      out.add(
        object : RenderItem(12f * scale) {
          override fun height(): Float = totalH
          override fun draw(canvas: Canvas, x: Float, y: Float) {
            val borderP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
              color = pal.border
              style = Paint.Style.STROKE
              strokeWidth = max(0.8f, 0.6f * scale)
            }
            var ry = y
            rows.forEachIndexed { rIdx, row ->
              val rh = rowHeights[rIdx]
              if (rIdx == 0 && hasHeader) {
                canvas.drawRect(
                  x, ry, x + width, ry + rh,
                  Paint(Paint.ANTI_ALIAS_FLAG).apply { color = pal.tableHeaderBg },
                )
              }
              row.forEachIndexed { cIdx, cell ->
                val cx = x + cIdx * colW
                canvas.drawRect(cx, ry, cx + colW, ry + rh, borderP)
                val tp = if (rIdx == 0 && hasHeader) TextPaint(cellTp).apply {
                  typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                } else cellTp
                val cl = makeStaticLayout(cell, tp, (colW - cellPad * 2).toInt().coerceAtLeast(20))
                canvas.withSave { translate(cx + cellPad, ry + cellPad); cl.draw(this) }
              }
              ry += rh
            }
          }
        },
      )
    }

    fun addMcq(mcq: RichMcqData, num: Int? = null) {
      val lines = SpannableStringBuilder()
      val qPrefix = if (num != null) "Q$num. " else "Q: "
      val qStart = lines.length
      lines.append(qPrefix).append(mcq.question)
      lines.setSpan(StyleSpan(Typeface.BOLD), qStart, lines.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      lines.append("\n")
      mcq.normalizedOptions().forEachIndexed { i, opt ->
        val isCorrect = includeAnswers && i == mcq.correctIndex
        val s = lines.length
        lines.append("   ${'A' + i}. $opt")
        if (isCorrect) {
          lines.append("  ✓")
          lines.setSpan(ForegroundColorSpan(pal.correctGreen), s, lines.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
          lines.setSpan(StyleSpan(Typeface.BOLD), s, lines.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        lines.append("\n")
      }
      if (includeAnswers && mcq.explanation.isNotBlank()) {
        val es = lines.length
        lines.append("Explanation: ${mcq.explanation}")
        lines.setSpan(ForegroundColorSpan(pal.accent), es, lines.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        lines.setSpan(StyleSpan(Typeface.ITALIC), es, lines.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      }
      addText(
        text = lines.toString().trimEnd().let { lines.subSequence(0, it.length) },
        sizeSp = 10.5f,
        boxBg = pal.cardBg,
        leftBarColor = pal.accent,
        gap = 10f * scale,
      )
    }

    fun addImage(path: String?) {
      if (path.isNullOrBlank()) return
      val file = File(path)
      if (!file.exists()) return
      val bmp = runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, opts)
        var sample = 1
        while (opts.outWidth / sample > 1080) sample *= 2
        BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
      }.getOrNull() ?: return
      val maxImgW = width.toFloat()
      val maxImgH = 280f * scale
      val fit = min(maxImgW / bmp.width.toFloat(), maxImgH / bmp.height.toFloat())
      val dw = bmp.width * fit
      val dh = bmp.height * fit
      out.add(
        object : RenderItem(12f * scale) {
          override fun height(): Float = dh
          override fun draw(canvas: Canvas, x: Float, y: Float) {
            if (!bmp.isRecycled) {
              canvas.drawBitmap(bmp, null, RectF(x, y, x + dw, y + dh), null)
            }
          }
        },
      )
    }

    when (content) {
      is ShareableContent.RichPageContent -> {
        addText("${content.document.iconEmoji} ${content.displayTitle}", 20f, bold = true, gap = 6f * scale)
        if (content.tags.isNotEmpty()) {
          addText(content.tags.joinToString("  ") { "#$it" }, 9.5f, color = pal.accent, gap = 6f * scale)
        }
        addDivider()
        var numIdx = 1
        content.document.blocks.forEach { block ->
          if (block.type != RichBlockType.NUMBERED) numIdx = 1
          val spanned = buildSpannable(block.text, block.spans, pal)
          when (block.type) {
            RichBlockType.H1, RichBlockType.TOGGLE_H1 -> addText(spanned, 17f, bold = true, align = block.textAlign, gap = 8f * scale)
            RichBlockType.H2, RichBlockType.TOGGLE_H2 -> addText(spanned, 14.5f, bold = true, align = block.textAlign, gap = 7f * scale)
            RichBlockType.H3, RichBlockType.TOGGLE_H3 -> addText(spanned, 12.5f, bold = true, align = block.textAlign, gap = 6f * scale)
            RichBlockType.H4 -> addText(spanned, 11.5f, bold = true, align = block.textAlign, gap = 5f * scale)
            RichBlockType.BULLET -> {
              val b = SpannableStringBuilder("• ").append(spanned)
              addText(b, 11f, align = block.textAlign, indent = 10f * scale, gap = 5f * scale)
            }
            RichBlockType.NUMBERED -> {
              val b = SpannableStringBuilder("${numIdx++}. ").append(spanned)
              addText(b, 11f, align = block.textAlign, indent = 10f * scale, gap = 5f * scale)
            }
            RichBlockType.TODO -> {
              val b = SpannableStringBuilder(if (block.isChecked) "☑ " else "☐ ").append(spanned)
              addText(b, 11f, color = if (block.isChecked) pal.textSecondary else pal.textPrimary, indent = 6f * scale, gap = 5f * scale)
            }
            RichBlockType.TOGGLE -> addText(SpannableStringBuilder("▸ ").append(spanned), 11f, bold = true, gap = 6f * scale)
            RichBlockType.CALLOUT -> addText(SpannableStringBuilder("💡 ").append(spanned), 10.5f, boxBg = pal.calloutBg, leftBarColor = pal.accent, gap = 10f * scale)
            RichBlockType.QUOTE -> addText(spanned, 11f, color = pal.textSecondary, italic = true, leftBarColor = Color.parseColor("#8B5CF6"), gap = 9f * scale)
            RichBlockType.CODE -> addText(block.text, 9.5f, mono = true, boxBg = pal.codeBg, gap = 10f * scale)
            RichBlockType.DIVIDER -> addDivider()
            RichBlockType.TABLE -> block.table?.let { addTable(it.normalizedCells(), it.hasHeaderRow) }
            RichBlockType.MCQ -> block.mcq?.let { addMcq(it) }
            RichBlockType.IMAGE -> addImage(block.mediaPath)
            RichBlockType.VIDEO -> addText("🎬 Video: ${block.mediaTitle.ifBlank { "Clip" }}", 10f, color = pal.textSecondary)
            RichBlockType.AUDIO -> addText("🎙 Audio: ${block.mediaTitle.ifBlank { "Voice Note" }}", 10f, color = pal.textSecondary)
            RichBlockType.PDF -> addText("📎 PDF: ${block.mediaTitle.ifBlank { "Document" }}", 10f, color = pal.textSecondary)
            RichBlockType.TOC -> {
              val hs = RichPageJsonHelper.headingsForToc(content.document)
              if (hs.isNotEmpty()) {
                val tocText = "Table of Contents\n" + hs.joinToString("\n") { "• ${it.text.ifBlank { it.type.label }}" }
                addText(tocText, 10f, boxBg = pal.cardBg, leftBarColor = pal.accent)
              }
            }
            RichBlockType.CARD_GRID -> {
              val grid = block.cardGrid ?: return@forEach
              val isDarkPal = pal.bg != Color.WHITE
              val h = VisualBlockCanvasRenderer.measureCardGrid(grid, width, scale)
              out.add(
                object : RenderItem(12f * scale) {
                  override fun height(): Float = h
                  override fun draw(canvas: Canvas, x: Float, y: Float) {
                    VisualBlockCanvasRenderer.drawCardGrid(canvas, x, y, width, scale, grid, isDarkPal, pal.textPrimary, pal.textSecondary)
                  }
                },
              )
            }
            RichBlockType.STYLED_BOX -> {
              val box = block.styledBox ?: return@forEach
              val isDarkPal = pal.bg != Color.WHITE
              val h = VisualBlockCanvasRenderer.measureStyledBox(box, width, scale)
              out.add(
                object : RenderItem(12f * scale) {
                  override fun height(): Float = h
                  override fun draw(canvas: Canvas, x: Float, y: Float) {
                    VisualBlockCanvasRenderer.drawStyledBox(canvas, x, y, width, scale, box, isDarkPal, pal.textPrimary, pal.textSecondary)
                  }
                },
              )
            }
            RichBlockType.MATRIX_2X2 -> {
              val mx = block.matrix ?: return@forEach
              val isDarkPal = pal.bg != Color.WHITE
              val h = VisualBlockCanvasRenderer.measureMatrix2x2(mx, width, scale)
              out.add(
                object : RenderItem(12f * scale) {
                  override fun height(): Float = h
                  override fun draw(canvas: Canvas, x: Float, y: Float) {
                    VisualBlockCanvasRenderer.drawMatrix2x2(canvas, x, y, width, scale, mx, isDarkPal, pal.textPrimary)
                  }
                },
              )
            }
            RichBlockType.STEP_FLOW -> {
              val sf = block.stepFlow ?: return@forEach
              val isDarkPal = pal.bg != Color.WHITE
              val h = VisualBlockCanvasRenderer.measureStepFlow(sf, width, scale)
              out.add(
                object : RenderItem(12f * scale) {
                  override fun height(): Float = h
                  override fun draw(canvas: Canvas, x: Float, y: Float) {
                    VisualBlockCanvasRenderer.drawStepFlow(canvas, x, y, width, scale, sf, isDarkPal, pal.textPrimary, pal.textSecondary)
                  }
                },
              )
            }
            RichBlockType.MIND_MAP -> {
              val mm = block.mindMap ?: return@forEach
              val isDarkPal = pal.bg != Color.WHITE
              val h = MindMapCanvasRenderer.measureHeight(mm, width, scale)
              out.add(
                object : RenderItem(12f * scale) {
                  override fun height(): Float = h
                  override fun draw(canvas: Canvas, x: Float, y: Float) {
                    MindMapCanvasRenderer.draw(canvas, x, y, width, scale, mm, isDarkPal, pal.textPrimary, pal.textSecondary)
                  }
                },
              )
            }
            RichBlockType.TEXT -> {
              if (block.text.isNotBlank()) addText(spanned, 11f, align = block.textAlign, gap = 7f * scale)
            }
          }
        }
      }

      is ShareableContent.SimpleNoteContent -> {
        addText(content.displayTitle, 19f, bold = true, gap = 6f * scale)
        if (content.tags.isNotEmpty()) addText(content.tags.joinToString("  ") { "#$it" }, 9.5f, color = pal.accent)
        addDivider()
        if (content.bodyText.isNotBlank()) {
          addText(buildSpannable(content.bodyText, content.bodySpans, pal), 11f, align = content.bodyTextAlign, gap = 10f * scale)
        }
        if (content.checklist.isNotEmpty()) {
          addText("Checklist", 13f, bold = true, gap = 5f * scale)
          content.checklist.forEach { item ->
            addText("${if (item.isChecked) "☑" else "☐"} ${item.text}", 11f, indent = 6f * scale, gap = 4f * scale)
          }
        }
        if (content.ocrText.isNotBlank()) {
          addText("Extracted Text", 13f, bold = true, gap = 4f * scale)
          addText(content.ocrText, 10.5f, color = pal.textSecondary, boxBg = pal.cardBg)
        }
        content.audioTranscripts.forEachIndexed { idx, t ->
          addText("Audio Transcript #${idx + 1}", 12f, bold = true, gap = 4f * scale)
          addText(t, 10.5f, boxBg = pal.cardBg)
        }
        content.imagePaths.forEach { addImage(it) }
      }

      is ShareableContent.StudyKitQuizContent -> {
        addText(content.displayTitle, 19f, bold = true, gap = 4f * scale)
        if (content.subtitle.isNotBlank()) addText(content.subtitle, 10f, color = pal.textSecondary)
        if (content.mcqs.isNotEmpty() && !includeAnswers) {
          addText("Question Paper Only — Answers Hidden", 9.5f, color = pal.accent, italic = true)
        }
        addDivider()
        if (content.mcqs.isNotEmpty()) {
          content.mcqs.forEachIndexed { idx, mcq -> addMcq(mcq, idx + 1) }
        } else if (content.markdownContent.isNotBlank()) {
          addText(content.markdownContent, 11f, gap = 8f * scale)
        }
      }

      is ShareableContent.StickyNoteContent -> {
        addText(content.displayTitle, 18f, bold = true, gap = 6f * scale)
        addDivider()
        if (content.item.content.isNotBlank()) addText(content.item.content, 11.5f, boxBg = pal.calloutBg, leftBarColor = pal.accent)
        content.checklist.forEach { item ->
          addText("${if (item.isChecked) "☑" else "☐"} ${item.text}", 11f, gap = 4f * scale)
        }
      }

      is ShareableContent.InkCanvasContent -> {
        addText(content.displayTitle, 18f, bold = true)
        addDivider()
        content.textBoxes.forEach { if (it.text.isNotBlank()) addText(it.text, 11f) }
        content.tables.forEach { addTable(it.normalizedCells(), it.hasHeaderRow) }
        if (content.bodyText.isNotBlank()) addText(content.bodyText, 11f)
      }
    }

    return out
  }

  private fun buildSpannable(
    text: String,
    spans: List<RichSpanStyle>,
    pal: RenderPalette,
  ): CharSequence {
    if (text.isEmpty() || spans.isEmpty()) return text
    val ssb = SpannableStringBuilder()
    val len = text.length
    val sorted = spans.mapNotNull { it.normalized(len) }.sortedBy { it.start }
    var cursor = 0
    for (sp in sorted) {
      if (sp.start < cursor) continue
      ssb.append(text.substring(cursor, sp.start))
      val outStart = ssb.length
      val chunk = text.substring(sp.start, sp.end)
      ssb.append(chunk)
      val outEnd = ssb.length
      if (sp.bold && sp.italic) ssb.setSpan(StyleSpan(Typeface.BOLD_ITALIC), outStart, outEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      else if (sp.bold) ssb.setSpan(StyleSpan(Typeface.BOLD), outStart, outEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      else if (sp.italic) ssb.setSpan(StyleSpan(Typeface.ITALIC), outStart, outEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      val extUrl = sp.linkUrl?.let { RichLinkHelper.normalizeUrl(it) }
      if (sp.underline || extUrl != null) ssb.setSpan(UnderlineSpan(), outStart, outEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      if (sp.strikethrough) ssb.setSpan(StrikethroughSpan(), outStart, outEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      if (sp.fontSizeSp != null) ssb.setSpan(RelativeSizeSpan((sp.fontSizeSp / 15f).coerceIn(0.75f, 1.8f)), outStart, outEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      if (sp.fontStyle?.name == "MONO") ssb.setSpan(TypefaceSpan("monospace"), outStart, outEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      if (sp.fontStyle?.name == "SERIF") ssb.setSpan(TypefaceSpan("serif"), outStart, outEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      if (!sp.highlightColorHex.isNullOrBlank()) {
        val bg = parseColorSafe(sp.highlightColorHex, Color.YELLOW)
        ssb.setSpan(BackgroundColorSpan(Color.argb(115, Color.red(bg), Color.green(bg), Color.blue(bg))), outStart, outEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      }
      if (extUrl != null) {
        ssb.setSpan(ForegroundColorSpan(pal.link), outStart, outEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        // External URL appended cleanly so PDF viewers auto-detect and make it clickable;
        // internal note IDs stay clean plain text (never leaked!).
        if (!chunk.contains(extUrl, ignoreCase = true)) {
          val urlStart = ssb.length
          ssb.append(" ($extUrl)")
          ssb.setSpan(ForegroundColorSpan(pal.link), urlStart + 1, ssb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
          ssb.setSpan(RelativeSizeSpan(0.86f), urlStart, ssb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
      } else if (!sp.textColorHex.isNullOrBlank()) {
        ssb.setSpan(ForegroundColorSpan(parseColorSafe(sp.textColorHex, pal.textPrimary)), outStart, outEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
      }
      cursor = sp.end
    }
    if (cursor < len) ssb.append(text.substring(cursor))
    return ssb
  }

  private fun makeStaticLayout(
    text: CharSequence,
    paint: TextPaint,
    width: Int,
    align: RichTextAlign = RichTextAlign.LEFT,
  ): StaticLayout {
    val la = when (align) {
      RichTextAlign.CENTER -> Layout.Alignment.ALIGN_CENTER
      RichTextAlign.RIGHT -> Layout.Alignment.ALIGN_OPPOSITE
      RichTextAlign.JUSTIFY, RichTextAlign.LEFT -> Layout.Alignment.ALIGN_NORMAL
    }
    return StaticLayout.Builder
      .obtain(text, 0, text.length, paint, width.coerceAtLeast(16))
      .setAlignment(la)
      .setLineSpacing(2f, 1.15f)
      .setIncludePad(true)
      .build()
  }

  private fun drawFooter(canvas: Canvas, pageNum: Int, w: Float, h: Float, pal: RenderPalette) {
    val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = pal.textSecondary
      textSize = 8.5f
      textAlign = Paint.Align.CENTER
    }
    canvas.drawText("NoteAI • Page $pageNum", w / 2f, h - 18f, p)
  }

  private fun drawPaperTemplate(canvas: Canvas, template: PaperTemplate, w: Float, h: Float) {
    canvas.drawColor(Color.parseColor("#FFFDF8"))
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    when (template) {
      PaperTemplate.BLANK -> Unit
      PaperTemplate.RULED -> {
        p.color = Color.parseColor("#DCE3EC")
        p.strokeWidth = 1f
        var y = 64f
        while (y < h) { canvas.drawLine(0f, y, w, y, p); y += 30f }
        p.color = Color.parseColor("#E9C2C2")
        canvas.drawLine(52f, 0f, 52f, h, p)
      }
      PaperTemplate.GRID -> {
        p.strokeWidth = 0.8f
        p.color = Color.parseColor("#E2E8F0")
        var x = 0f
        while (x <= w) { canvas.drawLine(x, 0f, x, h, p); x += 28f }
        var y = 0f
        while (y <= h) { canvas.drawLine(0f, y, w, y, p); y += 28f }
      }
      PaperTemplate.DOT_GRID -> {
        p.color = Color.parseColor("#C2CCDB")
        p.style = Paint.Style.FILL
        var y = 28f
        while (y < h) {
          var x = 28f
          while (x < w) { canvas.drawCircle(x, y, 1.5f, p); x += 28f }
          y += 28f
        }
      }
    }
  }

  private fun parseColorSafe(hex: String?, fallback: Int): Int {
    if (hex.isNullOrBlank()) return fallback
    return try { Color.parseColor(hex) } catch (_: Exception) { fallback }
  }
}

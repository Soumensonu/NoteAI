package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.graphics.createBitmap
import androidx.core.graphics.withSave
import com.example.data.model.InfographicColorTheme
import com.example.data.model.InfographicData
import com.example.data.model.InfographicTemplate
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Lightweight native Android Canvas PNG renderer for all 4 AI Infographic Templates.
 * Produces crisp 1080px-wide vertical infographics ready for Share & Export Suite / FileProvider.
 */
object InfographicPngRenderer {

  private const val EXPORT_WIDTH = 1080
  private const val MAX_SAFE_EXPORT_HEIGHT = 6400

  private data class MeasuredCard(
    val titleSl: StaticLayout,
    val bodySl: StaticLayout,
    val height: Float,
  )

  private data class MeasuredHierarchyRow(
    val verbSl: StaticLayout,
    val titleSl: StaticLayout,
    val bodySl: StaticLayout,
    val height: Float,
    val boxWidth: Float,
    val sideX: Float,
    val sideWidth: Float,
  )

  private data class MeasuredMatrixCell(
    val labelWidth: Float,
    val titleSl: StaticLayout?,
    val bodySl: StaticLayout?,
    val height: Float,
  )

  private fun parseC(hex: String, fallback: Int): Int =
    try { Color.parseColor(hex) } catch (_: Exception) { fallback }

  private fun withAlpha(color: Int, alpha: Float): Int =
    Color.argb((alpha.coerceIn(0f, 1f) * 255).toInt(), Color.red(color), Color.green(color), Color.blue(color))

  private fun staticLayout(
    text: CharSequence,
    paint: TextPaint,
    width: Int,
    align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
  ): StaticLayout =
    StaticLayout.Builder
      .obtain(text, 0, text.length, paint, width.coerceAtLeast(24))
      .setAlignment(align)
      .setLineSpacing(5f, 1.22f)
      .setIncludePad(true)
      .build()

  private fun measureCard(
    card: com.example.data.model.InfographicCardItem,
    colW: Float,
    titleTp: TextPaint,
    bodyTp: TextPaint,
    minHeight: Float,
  ): MeasuredCard {
    val contentW = (colW - 44f).toInt().coerceAtLeast(24)
    val tSl = staticLayout("${card.emoji} ${card.title}", titleTp, contentW)
    val bSl = staticLayout(card.bullets.joinToString("\n") { "• $it" }, bodyTp, contentW)
    val h = (78f + tSl.height + 14f + bSl.height + 28f).coerceAtLeast(minHeight)
    return MeasuredCard(titleSl = tSl, bodySl = bSl, height = h)
  }

  suspend fun renderAndSharePng(
    context: Context,
    data: InfographicData,
  ): Result<File> = withContext(Dispatchers.IO) {
    runCatching {
      UnifiedExportFormatters.cleanupOldExports(context)
      val bitmap = renderBitmap(data)
      try {
        val safeName = UnifiedExportFormatters.sanitizeFileName("${data.title}_infographic")
        val file = File(UnifiedExportFormatters.getExportsDir(context), "${safeName}.png")
        FileOutputStream(file).use { out ->
          bitmap.compress(Bitmap.CompressFormat.PNG, 96, out)
        }
        file
      } finally {
        bitmap.recycle()
      }
    }
  }

  fun renderBitmap(data: InfographicData): Bitmap {
    val theme = data.colorTheme
    val bg = parseC(theme.bgHex, Color.parseColor("#070F1F"))
    val surface = parseC(theme.surfaceHex, Color.parseColor("#101D36"))
    val p1 = parseC(theme.primaryHex, Color.parseColor("#06B6D4"))
    val p2 = parseC(theme.secondaryHex, Color.parseColor("#8B5CF6"))
    val p3 = parseC(theme.accent3Hex, Color.parseColor("#10B981"))
    val p4 = parseC(theme.accent4Hex, Color.parseColor("#F43F5E"))
    val textMain = parseC(theme.textHex, Color.WHITE)
    val textSub = parseC(theme.subTextHex, Color.LTGRAY)
    val accents = listOf(p1, p2, p3, p4)
    val cards = data.normalizedCards()

    val w = EXPORT_WIDTH
    val pad = 56f
    val innerW = w - pad * 2f

    val titleTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = textMain; textSize = 52f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val subTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = textSub; textSize = 26f }
    val titleSl = staticLayout(data.title, titleTp, innerW.toInt(), Layout.Alignment.ALIGN_CENTER)
    val subSl = staticLayout(data.subtitle, subTp, innerW.toInt(), Layout.Alignment.ALIGN_CENTER)
    val headerH = 72f + titleSl.height + 16f + subSl.height + 46f
    val footerH = if (data.showWatermark && data.watermarkText.isNotBlank()) 104f else 56f

    // Shared card text paints used for BOTH measurement and rendering
    val cardTitleTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = textMain; textSize = 27f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val cardBodyTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = textSub; textSize = 21f }

    // Pre-measure template layouts dynamically so titles/bullets (and Indic scripts) never clip
    val colGap = 28f
    val colW = (innerW - colGap) / 2f
    val hexR = 90f

    var measuredNeonCards: List<MeasuredCard> = emptyList()
    var neonRowHeights: List<Float> = emptyList()

    var measuredBentoCards: List<MeasuredCard> = emptyList()
    var bentoRowHeights: List<Float> = emptyList()

    var measuredHierarchyRows: List<MeasuredHierarchyRow> = emptyList()
    val hierarchyArrowGap = 36f

    var measuredMatrixCells: List<MeasuredMatrixCell> = emptyList()
    var matrixRowHeights: List<Float> = emptyList()

    val bodyH: Float = when (data.template) {
      InfographicTemplate.DARK_NEON_CARDS -> {
        measuredNeonCards = cards.map { measureCard(it, colW, cardTitleTp, cardBodyTp, minHeight = 256f) }
        val rowCount = (measuredNeonCards.size + 1) / 2
        neonRowHeights = (0 until rowCount).map { r ->
          val left = measuredNeonCards[r * 2].height
          val right = measuredNeonCards.getOrNull(r * 2 + 1)?.height ?: 0f
          max(left, right)
        }
        val rowGap = 32f
        val rowsSum = neonRowHeights.sum() + (rowCount - 1).coerceAtLeast(0) * rowGap
        (hexR * 2f + 42f) + rowsSum + 36f
      }
      InfographicTemplate.BENTO_CHEAT_SHEET -> {
        measuredBentoCards = cards.map { measureCard(it, colW, cardTitleTp, cardBodyTp, minHeight = 308f) }
        val rowCount = (measuredBentoCards.size + 1) / 2
        bentoRowHeights = (0 until rowCount).map { r ->
          val left = measuredBentoCards[r * 2].height
          val right = measuredBentoCards.getOrNull(r * 2 + 1)?.height ?: 0f
          max(left, right)
        }
        val rowGap = 28f
        bentoRowHeights.sum() + (rowCount - 1).coerceAtLeast(0) * rowGap + 32f
      }
      InfographicTemplate.HIERARCHY_3D -> {
        val revCards = cards.reversed()
        val verbTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 26f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val stTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = textMain; textSize = 26f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val sbTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = textSub; textSize = 21f }
        val ovalH = 36f
        measuredHierarchyRows = revCards.mapIndexed { idx, card ->
          val shrink = idx * 24f
          val bw = (innerW * 0.56f - shrink).coerceAtLeast(320f)
          val sx = pad + bw + 28f
          val sw = (w - pad - sx).coerceAtLeast(220f)
          val vSl = staticLayout("${card.emoji} ${card.verbTag.ifBlank { card.badge }}", verbTp, (bw - 28f).toInt(), Layout.Alignment.ALIGN_CENTER)
          val stSl = staticLayout(card.title, stTp, sw.toInt())
          val sbSl = staticLayout(card.bullets.joinToString("\n") { "• $it" }, sbTp, sw.toInt())
          val cylMinH = (ovalH * 1.4f + vSl.height + 36f).coerceAtLeast(148f)
          val sideH = 18f + stSl.height + 10f + sbSl.height + 24f
          MeasuredHierarchyRow(
            verbSl = vSl,
            titleSl = stSl,
            bodySl = sbSl,
            height = max(cylMinH, sideH),
            boxWidth = bw,
            sideX = sx,
            sideWidth = sw,
          )
        }
        measuredHierarchyRows.sumOf { it.height.toDouble() }.toFloat() +
          (measuredHierarchyRows.size - 1).coerceAtLeast(0) * hierarchyArrowGap + 32f
      }
      InfographicTemplate.MATRIX_2X2 -> {
        val labels = data.normalizedMatrixLabels()
        val lblTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 23f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val tTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = textMain; textSize = 30f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val bTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = textSub; textSize = 24f }
        val cellContentW = (colW - 44f).toInt().coerceAtLeast(24)
        measuredMatrixCells = (0 until 4).map { i ->
          val card = cards.getOrNull(i)
          val lblW = (lblTp.measureText(labels[i].take(18)) + 44f).coerceIn(198f, colW - 44f)
          if (card != null) {
            val tSl = staticLayout("${card.emoji} ${card.title}", tTp, cellContentW)
            val bSl = staticLayout(card.bullets.joinToString("\n") { "• $it" }, bTp, cellContentW)
            val h = (98f + tSl.height + 18f + bSl.height + 32f).coerceAtLeast(416f)
            MeasuredMatrixCell(labelWidth = lblW, titleSl = tSl, bodySl = bSl, height = h)
          } else {
            MeasuredMatrixCell(labelWidth = lblW, titleSl = null, bodySl = null, height = 416f)
          }
        }
        val row0H = max(measuredMatrixCells[0].height, measuredMatrixCells[1].height)
        val row1H = max(measuredMatrixCells[2].height, measuredMatrixCells[3].height)
        matrixRowHeights = listOf(row0H, row1H)
        row0H + colGap + row1H + 36f
      }
    }

    val requiredH = kotlin.math.ceil((headerH + bodyH + footerH).toDouble()).toInt()
    val totalH = requiredH.coerceIn(1080, MAX_SAFE_EXPORT_HEIGHT)
    val bmp = createBitmap(w, totalH, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)

    // Background + subtle gradient glow
    c.drawColor(bg)
    c.drawCircle(w * 0.15f, 160f, 340f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(p1, if (theme.isDark) 0.14f else 0.08f) })
    c.drawCircle(w * 0.85f, totalH * 0.72f, 380f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(p2, if (theme.isDark) 0.14f else 0.07f) })

    // Top accent bar
    c.drawRect(0f, 0f, w.toFloat(), 14f, Paint().apply {
      shader = LinearGradient(0f, 0f, w.toFloat(), 0f, p1, p2, Shader.TileMode.CLAMP)
    })

    // Header Title + Subtitle
    var cursorY = 72f
    c.withSave {
      translate(pad, cursorY)
      titleSl.draw(this)
    }
    cursorY += titleSl.height + 16f
    c.withSave {
      translate(pad, cursorY)
      subSl.draw(this)
    }
    cursorY += subSl.height + 46f

    // Template Bodies
    when (data.template) {
      InfographicTemplate.DARK_NEON_CARDS -> {
        val cx = w / 2f
        val hexCy = cursorY + 86f
        val hexPath = Path()
        for (i in 0 until 6) {
          val rad = (60 * i - 30) * PI / 180.0
          val px = cx + (hexR * cos(rad)).toFloat()
          val py = hexCy + (hexR * sin(rad)).toFloat()
          if (i == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
        }
        hexPath.close()
        c.drawPath(hexPath, Paint(Paint.ANTI_ALIAS_FLAG).apply {
          shader = LinearGradient(cx - hexR, hexCy - hexR, cx + hexR, hexCy + hexR, p1, p2, Shader.TileMode.CLAMP)
        })
        val badgeTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 26f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        val badgeSl = staticLayout("${cards.size}\nIDEAS", badgeTp, 120, Layout.Alignment.ALIGN_CENTER)
        c.withSave { translate(cx - 60f, hexCy - badgeSl.height / 2f); badgeSl.draw(this) }

        val rowGap = 32f
        val dashedP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = withAlpha(p1, 0.55f)
          style = Paint.Style.STROKE
          strokeWidth = 3f
          pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f)
        }
        var rowY = hexCy + hexR + 46f
        neonRowHeights.forEachIndexed { row, rowH ->
          for (col in 0..1) {
            val idx = row * 2 + col
            val card = cards.getOrNull(idx) ?: continue
            val mc = measuredNeonCards[idx]
            val x = pad + col * (colW + colGap)
            val accent = accents[idx % accents.size]
            if (row == 0) {
              c.drawLine(cx, hexCy + hexR, x + colW / 2f, rowY, dashedP)
            }
            val rf = RectF(x, rowY, x + colW, rowY + rowH)
            c.drawRoundRect(rf, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
              shader = LinearGradient(x, rowY, x + colW, rowY + rowH, withAlpha(accent, if (theme.isDark) 0.25f else 0.12f), surface, Shader.TileMode.CLAMP)
            })
            c.drawRoundRect(rf, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
              color = accent
              style = Paint.Style.STROKE
              strokeWidth = 3f
            })
            drawCardContent(c, x, rowY, colW, card, mc, accent)
          }
          rowY += rowH + rowGap
        }
      }

      InfographicTemplate.BENTO_CHEAT_SHEET -> {
        val rowGap = 28f
        var rowY = cursorY
        bentoRowHeights.forEachIndexed { row, rowH ->
          for (col in 0..1) {
            val idx = row * 2 + col
            val card = cards.getOrNull(idx) ?: continue
            val mc = measuredBentoCards[idx]
            val x = pad + col * (colW + colGap)
            val accent = accents[idx % accents.size]
            c.drawRoundRect(RectF(x, rowY + 6f, x + colW, rowY + rowH + 6f), 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(42, 0, 0, 0) })
            c.drawRoundRect(RectF(x, rowY, x + colW, rowY + rowH), 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surface })
            c.drawRoundRect(RectF(x, rowY, x + colW, rowY + rowH), 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(accent, 0.55f); style = Paint.Style.STROKE; strokeWidth = 2.5f })
            drawCardContent(c, x, rowY, colW, card, mc, accent)
          }
          rowY += rowH + rowGap
        }
      }

      InfographicTemplate.HIERARCHY_3D -> {
        val revCards = cards.reversed()
        val ovalH = 36f
        var y = cursorY
        measuredHierarchyRows.forEachIndexed { idx, mr ->
          val origIdx = cards.size - 1 - idx
          val accent = accents[origIdx % accents.size]
          val bw = mr.boxWidth
          val bh = mr.height
          val x = pad

          // Cylinder body
          val bp = Path().apply {
            moveTo(x, y + ovalH / 2f)
            lineTo(x, y + bh - ovalH / 2f)
            arcTo(RectF(x, y + bh - ovalH, x + bw, y + bh), 180f, -180f, false)
            lineTo(x + bw, y + ovalH / 2f)
            close()
          }
          c.drawOval(
            RectF(x + 2f, y + bh - ovalH + 5f, x + bw + 2f, y + bh + 5f),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(61, 0, 0, 0) },
          )
          c.drawPath(bp, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(x, y, x + bw, y, accent, p2, Shader.TileMode.CLAMP)
          })
          c.drawOval(RectF(x, y, x + bw, y + ovalH), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(Color.WHITE, 0.25f) })
          c.drawOval(RectF(x, y, x + bw, y + ovalH), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 1.5f; alpha = 115 })

          c.withSave { translate(x + 14f, y + ovalH * 0.7f + (bh - ovalH - mr.verbSl.height) / 2f); mr.verbSl.draw(this) }

          // Side summary card
          c.withSave { translate(mr.sideX, y + 18f); mr.titleSl.draw(this) }
          c.withSave { translate(mr.sideX, y + 28f + mr.titleSl.height); mr.bodySl.draw(this) }

          // Upward arrow between stacks
          if (idx < revCards.lastIndex) {
            val ax = x + bw / 2f
            val ayTop = y + bh + 6f
            val ayBot = y + bh + hierarchyArrowGap - 6f
            val ap = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(textMain, 0.55f); strokeWidth = 4f; strokeCap = Paint.Cap.ROUND }
            c.drawLine(ax, ayBot, ax, ayTop, ap)
            c.drawLine(ax, ayTop, ax - 12f, ayTop + 14f, ap)
            c.drawLine(ax, ayTop, ax + 12f, ayTop + 14f, ap)
          }
          y += bh + hierarchyArrowGap
        }
      }

      InfographicTemplate.MATRIX_2X2 -> {
        val gap = colGap
        val qw = colW
        val labels = data.normalizedMatrixLabels()
        val lblTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 23f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
        var rowY = cursorY
        for (row in 0..1) {
          val qh = matrixRowHeights[row]
          for (col in 0..1) {
            val i = row * 2 + col
            val x = pad + col * (qw + gap)
            val accent = accents[i % accents.size]
            val mc = measuredMatrixCells[i]
            val rf = RectF(x, rowY, x + qw, rowY + qh)
            c.drawRoundRect(rf, 30f, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surface })
            c.drawRoundRect(rf, 30f, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; style = Paint.Style.STROKE; strokeWidth = 4f })
            c.drawRoundRect(RectF(x + 22f, rowY + 22f, x + 22f + mc.labelWidth, rowY + 72f), 25f, 25f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
            c.drawText(labels[i].take(18), x + 42f, rowY + 55f, lblTp)
            if (mc.titleSl != null && mc.bodySl != null) {
              c.withSave { translate(x + 22f, rowY + 98f); mc.titleSl.draw(this) }
              c.withSave { translate(x + 22f, rowY + 116f + mc.titleSl.height); mc.bodySl.draw(this) }
            }
          }
          rowY += qh + gap
        }
      }
    }

    // Footer watermark
    if (data.showWatermark && data.watermarkText.isNotBlank()) {
      val wmTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = withAlpha(textSub, 0.85f)
        textSize = 22f
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
      val wmSl = staticLayout(data.watermarkText, wmTp, innerW.toInt(), Layout.Alignment.ALIGN_CENTER)
      c.withSave { translate(pad, totalH - wmSl.height - 32f); wmSl.draw(this) }
    }

    return bmp
  }

  private fun drawCardContent(
    c: Canvas,
    x: Float,
    y: Float,
    w: Float,
    card: com.example.data.model.InfographicCardItem,
    mc: MeasuredCard,
    accent: Int,
  ) {
    val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
    val badgeTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 18f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val badgeText = card.badge.take(18)
    val bw = (badgeTp.measureText(badgeText) + 34f).coerceIn(108f, (w - 44f).coerceAtLeast(108f))
    c.drawRoundRect(RectF(x + 22f, y + 22f, x + 22f + bw, y + 60f), 19f, 19f, badgePaint)
    c.drawText(badgeText, x + 39f, y + 47f, badgeTp)

    c.withSave { translate(x + 22f, y + 78f); mc.titleSl.draw(this) }
    c.withSave { translate(x + 22f, y + 92f + mc.titleSl.height); mc.bodySl.draw(this) }
  }
}

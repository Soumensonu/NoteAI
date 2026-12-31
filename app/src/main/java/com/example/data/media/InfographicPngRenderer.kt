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
      .setLineSpacing(4f, 1.18f)
      .setIncludePad(false)
      .build()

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

    // Measure height dynamically based on template
    val titleTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = textMain; textSize = 52f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val subTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = textSub; textSize = 26f }
    val titleSl = staticLayout(data.title, titleTp, innerW.toInt(), Layout.Alignment.ALIGN_CENTER)
    val subSl = staticLayout(data.subtitle, subTp, innerW.toInt(), Layout.Alignment.ALIGN_CENTER)
    val headerH = 90f + titleSl.height + subSl.height + 44f
    val footerH = if (data.showWatermark && data.watermarkText.isNotBlank()) 96f else 48f

    val bodyH = when (data.template) {
      InfographicTemplate.DARK_NEON_CARDS -> 190f + ((cards.size + 1) / 2) * 290f + 40f
      InfographicTemplate.BENTO_CHEAT_SHEET -> {
        val rows = (cards.size + 1) / 2
        rows * 310f + (rows - 1).coerceAtLeast(0) * 28f + 40f
      }
      InfographicTemplate.HIERARCHY_3D -> cards.size * 188f + 60f
      InfographicTemplate.MATRIX_2X2 -> 920f
    }

    val totalH = (headerH + bodyH + footerH).toInt().coerceIn(1080, 3200)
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
        val hexR = 90f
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

        val gridTop = hexCy + hexR + 46f
        val colGap = 28f
        val colW = (innerW - colGap) / 2f
        val dashedP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = withAlpha(p1, 0.55f)
          style = Paint.Style.STROKE
          strokeWidth = 3f
          pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f)
        }
        cards.forEachIndexed { idx, card ->
          val row = idx / 2
          val col = idx % 2
          val x = pad + col * (colW + colGap)
          val y = gridTop + row * 288f
          val cardH = 256f
          val accent = accents[idx % accents.size]
          if (row == 0) {
            c.drawLine(cx, hexCy + hexR, x + colW / 2f, y, dashedP)
          }
          val rf = RectF(x, y, x + colW, y + cardH)
          c.drawRoundRect(rf, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(x, y, x + colW, y + cardH, withAlpha(accent, if (theme.isDark) 0.25f else 0.12f), surface, Shader.TileMode.CLAMP)
          })
          c.drawRoundRect(rf, 36f, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            style = Paint.Style.STROKE
            strokeWidth = 3f
          })
          drawCardContent(c, x, y, colW, cardH, card, accent, textMain, textSub)
        }
      }

      InfographicTemplate.BENTO_CHEAT_SHEET -> {
        val colGap = 28f
        val colW = (innerW - colGap) / 2f
        cards.forEachIndexed { idx, card ->
          val row = idx / 2
          val col = idx % 2
          val x = pad + col * (colW + colGap)
          val y = cursorY + row * 336f
          val cardH = 308f
          val accent = accents[idx % accents.size]
          c.drawRoundRect(RectF(x, y + 6f, x + colW, y + cardH + 6f), 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(42, 0, 0, 0) })
          c.drawRoundRect(RectF(x, y, x + colW, y + cardH), 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surface })
          c.drawRoundRect(RectF(x, y, x + colW, y + cardH), 28f, 28f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(accent, 0.55f); style = Paint.Style.STROKE; strokeWidth = 2.5f })
          drawCardContent(c, x, y, colW, cardH, card, accent, textMain, textSub)
        }
      }

      InfographicTemplate.HIERARCHY_3D -> {
        val revCards = cards.reversed()
        revCards.forEachIndexed { idx, card ->
          val origIdx = cards.size - 1 - idx
          val accent = accents[origIdx % accents.size]
          val shrink = idx * 24f
          val bw = (innerW * 0.56f - shrink).coerceAtLeast(320f)
          val x = pad
          val y = cursorY + idx * 184f
          val bh = 148f
          val ovalH = 36f

          // Cylinder body
          val bp = Path().apply {
            moveTo(x, y + ovalH / 2f)
            lineTo(x, y + bh - ovalH / 2f)
            arcTo(RectF(x, y + bh - ovalH, x + bw, y + bh), 180f, -180f, false)
            lineTo(x + bw, y + ovalH / 2f)
            close()
          }
          c.drawPath(bp, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(x, y, x + bw, y, accent, p2, Shader.TileMode.CLAMP)
          })
          c.drawOval(RectF(x, y, x + bw, y + ovalH), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(Color.WHITE, 0.25f) })
          c.drawOval(RectF(x, y, x + bw, y + ovalH), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; style = Paint.Style.STROKE; strokeWidth = 1.5f; alpha = 100 })

          val verbTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 26f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
          val vSl = staticLayout("${card.emoji} ${card.verbTag.ifBlank { card.badge }}", verbTp, (bw - 28f).toInt(), Layout.Alignment.ALIGN_CENTER)
          c.withSave { translate(x + 14f, y + ovalH * 0.7f + (bh - ovalH - vSl.height) / 2f); vSl.draw(this) }

          // Side summary card
          val sx = x + bw + 28f
          val sw = (w - pad - sx).coerceAtLeast(220f)
          val stTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = textMain; textSize = 26f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
          val sbTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = textSub; textSize = 21f }
          val stSl = staticLayout(card.title, stTp, sw.toInt())
          val sbSl = staticLayout(card.bullets.joinToString("\n") { "• $it" }, sbTp, sw.toInt())
          c.withSave { translate(sx, y + 18f); stSl.draw(this) }
          c.withSave { translate(sx, y + 26f + stSl.height); sbSl.draw(this) }

          // Upward arrow between stacks
          if (idx < revCards.lastIndex) {
            val ax = x + bw / 2f
            val ayTop = y + bh + 6f
            val ayBot = y + 178f
            val ap = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(textMain, 0.55f); strokeWidth = 4f; strokeCap = Paint.Cap.ROUND }
            c.drawLine(ax, ayBot, ax, ayTop, ap)
            c.drawLine(ax, ayTop, ax - 12f, ayTop + 14f, ap)
            c.drawLine(ax, ayTop, ax + 12f, ayTop + 14f, ap)
          }
        }
      }

      InfographicTemplate.MATRIX_2X2 -> {
        val gap = 28f
        val qw = (innerW - gap) / 2f
        val qh = 416f
        val labels = data.normalizedMatrixLabels()
        for (i in 0 until 4) {
          val row = i / 2
          val col = i % 2
          val x = pad + col * (qw + gap)
          val y = cursorY + row * (qh + gap)
          val accent = accents[i % accents.size]
          val card = cards.getOrNull(i)
          val rf = RectF(x, y, x + qw, y + qh)
          c.drawRoundRect(rf, 30f, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = surface })
          c.drawRoundRect(rf, 30f, 30f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent; style = Paint.Style.STROKE; strokeWidth = 4f })
          c.drawRoundRect(RectF(x + 22f, y + 22f, x + 220f, y + 72f), 25f, 25f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
          val lblTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 23f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
          c.drawText(labels[i].take(12), x + 42f, y + 55f, lblTp)
          if (card != null) {
            val tTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = textMain; textSize = 30f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
            val bTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = textSub; textSize = 24f }
            val tSl = staticLayout("${card.emoji} ${card.title}", tTp, (qw - 44f).toInt())
            val bSl = staticLayout(card.bullets.joinToString("\n") { "• $it" }, bTp, (qw - 44f).toInt())
            c.withSave { translate(x + 22f, y + 98f); tSl.draw(this) }
            c.withSave { translate(x + 22f, y + 116f + tSl.height); bSl.draw(this) }
          }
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
      c.withSave { translate(pad, totalH - 64f); wmSl.draw(this) }
    }

    return bmp
  }

  private fun drawCardContent(
    c: Canvas,
    x: Float,
    y: Float,
    w: Float,
    h: Float,
    card: com.example.data.model.InfographicCardItem,
    accent: Int,
    textMain: Int,
    textSub: Int,
  ) {
    val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
    val badgeTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 18f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val bw = max(108f, badgeTp.measureText(card.badge) + 34f)
    c.drawRoundRect(RectF(x + 22f, y + 22f, x + 22f + bw, y + 60f), 19f, 19f, badgePaint)
    c.drawText(card.badge.take(16), x + 39f, y + 47f, badgeTp)

    val titleTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = textMain; textSize = 27f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val bodyTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = textSub; textSize = 21f }
    val tSl = staticLayout("${card.emoji} ${card.title}", titleTp, (w - 44f).toInt())
    val bSl = staticLayout(card.bullets.joinToString("\n") { "• $it" }, bodyTp, (w - 44f).toInt())
    c.withSave { translate(x + 22f, y + 78f); tSl.draw(this) }
    c.withSave { translate(x + 22f, y + 92f + tSl.height); bSl.draw(this) }
  }
}

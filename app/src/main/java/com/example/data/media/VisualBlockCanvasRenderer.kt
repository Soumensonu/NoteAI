package com.example.data.media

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
import androidx.core.graphics.withSave
import com.example.data.model.RichCardGridData
import com.example.data.model.RichMatrixData
import com.example.data.model.RichStepFlowData
import com.example.data.model.RichStyledBoxData
import com.example.data.model.StepFlowStyle
import com.example.data.model.VisualBoxBorderStyle
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Native Android Canvas + StaticLayout renderers for Visual Infographic & Card Blocks
 * used across PNG Image export, multi-page A4 PDF export, and PrintManager preview.
 */
object VisualBlockCanvasRenderer {

  private fun parseColorSafe(hex: String?, fallback: Int): Int {
    if (hex.isNullOrBlank()) return fallback
    return try { Color.parseColor(hex) } catch (_: Exception) { fallback }
  }

  private fun withAlpha(color: Int, alphaFraction: Float): Int {
    val a = (alphaFraction.coerceIn(0f, 1f) * 255).toInt()
    return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
  }

  private fun darken(color: Int, factor: Float): Int =
    Color.rgb(
      (Color.red(color) * factor).toInt().coerceIn(0, 255),
      (Color.green(color) * factor).toInt().coerceIn(0, 255),
      (Color.blue(color) * factor).toInt().coerceIn(0, 255),
    )

  private fun lighten(color: Int, factor: Float): Int =
    Color.rgb(
      (Color.red(color) + (255 - Color.red(color)) * factor).toInt().coerceIn(0, 255),
      (Color.green(color) + (255 - Color.green(color)) * factor).toInt().coerceIn(0, 255),
      (Color.blue(color) + (255 - Color.blue(color)) * factor).toInt().coerceIn(0, 255),
    )

  private fun luminance(color: Int): Double =
    (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255.0

  private fun staticLayout(
    text: CharSequence,
    paint: TextPaint,
    width: Int,
    align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
  ): StaticLayout =
    StaticLayout.Builder
      .obtain(text, 0, text.length, paint, width.coerceAtLeast(16))
      .setAlignment(align)
      .setLineSpacing(1.5f, 1.15f)
      .setIncludePad(true)
      .build()

  fun measureCardGrid(
    data: RichCardGridData,
    width: Int,
    scale: Float,
  ): Float {
    val cols = data.normalizedColumns()
    val gap = 8f * scale
    val colW = ((width - gap * (cols - 1)) / cols).toInt().coerceAtLeast(40)
    val pad = 9f * scale
    val innerW = (colW - pad * 2).toInt().coerceAtLeast(24)
    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10.5f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f * scale }
    val rows = data.cards.chunked(cols)
    var total = 0f
    rows.forEachIndexed { rIdx, rowCards ->
      val rowH = rowCards.maxOfOrNull { card ->
        val badgeH = 16f * scale
        val tH = if (card.title.isNotBlank()) staticLayout(card.title, titlePaint, innerW).height.toFloat() else 0f
        val bH = if (card.body.isNotBlank()) staticLayout(card.body, bodyPaint, innerW).height.toFloat() else 0f
        pad * 2 + badgeH + tH + bH + 8f * scale
      } ?: (40f * scale)
      total += rowH
      if (rIdx < rows.lastIndex) total += gap
    }
    return total.coerceAtLeast(40f * scale)
  }

  fun drawCardGrid(
    canvas: Canvas,
    x: Float,
    y: Float,
    width: Int,
    scale: Float,
    data: RichCardGridData,
    isDark: Boolean,
    primaryText: Int,
    secondaryText: Int,
  ) {
    val cols = data.normalizedColumns()
    val gap = 8f * scale
    val colW = (width - gap * (cols - 1)) / cols
    val pad = 9f * scale
    val innerW = (colW - pad * 2).toInt().coerceAtLeast(24)
    val cardBg = if (isDark) Color.parseColor("#0F1A30") else Color.WHITE
    val badgeTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 7.5f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val titleTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryText; textSize = 10.5f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val bodyTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = secondaryText; textSize = 9f * scale }

    val rows = data.cards.chunked(cols)
    var ry = y
    rows.forEach { rowCards ->
      val rowH = rowCards.maxOfOrNull { card ->
        val tH = if (card.title.isNotBlank()) staticLayout(card.title, titleTp, innerW).height.toFloat() else 0f
        val bH = if (card.body.isNotBlank()) staticLayout(card.body, bodyTp, innerW).height.toFloat() else 0f
        pad * 2 + 16f * scale + tH + bH + 8f * scale
      } ?: (40f * scale)

      rowCards.forEachIndexed { cIdx, card ->
        val accent = parseColorSafe(card.accentHex, Color.parseColor("#0EA5E9"))
        val cx = x + cIdx * (colW + gap)
        val rect = RectF(cx, ry, cx + colW, ry + rowH)
        canvas.drawRoundRect(rect, 10f * scale, 10f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBg })
        canvas.drawRoundRect(rect, 10f * scale, 10f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(accent, 0.12f) })
        canvas.drawRoundRect(
          rect, 10f * scale, 10f * scale,
          Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = max(1f, 1.0f * scale); color = withAlpha(accent, 0.6f) },
        )

        val badgeLabel = "${card.emoji} ${card.badge.ifBlank { "CARD" }}".trim()
        badgeTp.color = if (isDark) lighten(accent, 0.45f) else darken(accent, 0.65f)
        val badgeW = min(colW - pad * 2, badgeTp.measureText(badgeLabel) + 12f * scale)
        val badgeRect = RectF(cx + pad, ry + pad, cx + pad + badgeW, ry + pad + 14f * scale)
        canvas.drawRoundRect(badgeRect, 7f * scale, 7f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(accent, 0.22f) })
        canvas.drawText(badgeLabel, badgeRect.left + 6f * scale, badgeRect.bottom - 4f * scale, badgeTp)

        var ty = badgeRect.bottom + 5f * scale
        if (card.title.isNotBlank()) {
          val tl = staticLayout(card.title, titleTp, innerW)
          canvas.withSave { translate(cx + pad, ty); tl.draw(this) }
          ty += tl.height + 3f * scale
        }
        if (card.body.isNotBlank()) {
          val bl = staticLayout(card.body, bodyTp, innerW)
          canvas.withSave { translate(cx + pad, ty); bl.draw(this) }
        }
      }
      ry += rowH + gap
    }
  }

  fun measureStyledBox(
    data: RichStyledBoxData,
    width: Int,
    scale: Float,
  ): Float {
    val pad = 12f * scale
    val innerW = (width - pad * 2).toInt().coerceAtLeast(40)
    val titleTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val bodyTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f * scale }
    val titleStr = "${data.emoji} ${data.title}".trim()
    val tH = if (titleStr.isNotBlank()) staticLayout(titleStr, titleTp, innerW).height.toFloat() else 0f
    val bH = if (data.body.isNotBlank()) staticLayout(data.body, bodyTp, innerW).height.toFloat() else 0f
    val extra3d = if (data.depth3dEnabled || data.borderStyle == VisualBoxBorderStyle.ELEVATED_3D) 6f * scale else 0f
    return pad * 2 + tH + bH + 8f * scale + extra3d
  }

  fun drawStyledBox(
    canvas: Canvas,
    x: Float,
    y: Float,
    width: Int,
    scale: Float,
    data: RichStyledBoxData,
    isDark: Boolean,
    primaryText: Int,
    secondaryText: Int,
  ) {
    val preset = data.gradientPreset
    val startC = parseColorSafe(preset.startHex, Color.parseColor("#06B6D4"))
    val endC = parseColorSafe(preset.endHex, Color.parseColor("#8B5CF6"))
    val accent = parseColorSafe(preset.accentHex, Color.parseColor("#22D3EE"))
    val r = data.cornerRadiusDp.coerceIn(8f, 26f) * 0.72f * scale
    val use3d = data.depth3dEnabled || data.borderStyle == VisualBoxBorderStyle.ELEVATED_3D
    val extra3d = if (use3d) 6f * scale else 0f
    val totalH = measureStyledBox(data, width, scale) - extra3d
    val rect = RectF(x, y, x + width, y + totalH)

    if (use3d) {
      canvas.drawRoundRect(
        RectF(x, y + 5f * scale, x + width, y + totalH + 5f * scale),
        r, r,
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(darken(startC, 0.35f), if (isDark) 0.6f else 0.25f) },
      )
    }

    val softBg = parseColorSafe(if (isDark) preset.darkBgHex else preset.lightBgHex, if (isDark) Color.parseColor("#0C223A") else Color.parseColor("#ECFEFF"))
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    when (data.borderStyle) {
      VisualBoxBorderStyle.GRADIENT -> fillPaint.shader = LinearGradient(rect.left, rect.top, rect.right, rect.bottom, startC, endC, Shader.TileMode.CLAMP)
      VisualBoxBorderStyle.ELEVATED_3D -> fillPaint.shader = LinearGradient(rect.left, rect.top, rect.left, rect.bottom, if (isDark) lighten(softBg, 0.14f) else Color.WHITE, softBg, Shader.TileMode.CLAMP)
      else -> fillPaint.color = softBg
    }
    canvas.drawRoundRect(rect, r, r, fillPaint)

    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      style = Paint.Style.STROKE
      strokeWidth = max(1.2f, 1.6f * scale)
      when (data.borderStyle) {
        VisualBoxBorderStyle.DASHED -> {
          color = accent
          pathEffect = DashPathEffect(floatArrayOf(8f * scale, 5f * scale), 0f)
        }
        VisualBoxBorderStyle.GRADIENT -> color = withAlpha(Color.WHITE, 0.32f)
        VisualBoxBorderStyle.ELEVATED_3D -> color = withAlpha(accent, 0.65f)
        VisualBoxBorderStyle.SOLID -> color = withAlpha(accent, 0.78f)
      }
    }
    canvas.drawRoundRect(rect, r, r, borderPaint)

    val isGradientFill = data.borderStyle == VisualBoxBorderStyle.GRADIENT
    val tColor = if (isGradientFill) Color.WHITE else primaryText
    val bColor = if (isGradientFill) withAlpha(Color.WHITE, 0.90f) else secondaryText
    val pad = 12f * scale
    val innerW = (width - pad * 2).toInt().coerceAtLeast(40)
    val titleTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = tColor; textSize = 12f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val bodyTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = bColor; textSize = 10f * scale }

    var ty = y + pad
    val titleStr = "${data.emoji} ${data.title}".trim()
    if (titleStr.isNotBlank()) {
      val tl = staticLayout(titleStr, titleTp, innerW)
      canvas.withSave { translate(x + pad, ty); tl.draw(this) }
      ty += tl.height + 4f * scale
    }
    if (data.body.isNotBlank()) {
      val bl = staticLayout(data.body, bodyTp, innerW)
      canvas.withSave { translate(x + pad, ty); bl.draw(this) }
    }
  }

  fun measureMatrix2x2(
    data: RichMatrixData,
    width: Int,
    scale: Float,
  ): Float {
    val gap = 7f * scale
    val cellW = ((width - gap) / 2f).toInt().coerceAtLeast(40)
    val pad = 9f * scale
    val innerW = (cellW - pad * 2).toInt().coerceAtLeast(24)
    val bodyTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 9f * scale }
    val titleTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11.5f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val titleH = if (data.title.isNotBlank()) staticLayout(data.title, titleTp, width).height + 6f * scale else 0f
    val qs = data.normalizedQuadrants()
    val r0H = maxOf(
      staticLayout(qs[0].body, bodyTp, innerW).height,
      staticLayout(qs[1].body, bodyTp, innerW).height,
    ) + pad * 2 + 20f * scale
    val r1H = maxOf(
      staticLayout(qs[2].body, bodyTp, innerW).height,
      staticLayout(qs[3].body, bodyTp, innerW).height,
    ) + pad * 2 + 20f * scale
    return titleH + r0H + gap + r1H
  }

  fun drawMatrix2x2(
    canvas: Canvas,
    x: Float,
    y: Float,
    width: Int,
    scale: Float,
    data: RichMatrixData,
    isDark: Boolean,
    primaryText: Int,
  ) {
    val gap = 7f * scale
    val cellW = (width - gap) / 2f
    val pad = 9f * scale
    val innerW = (cellW - pad * 2).toInt().coerceAtLeast(24)
    val titleTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryText; textSize = 11.5f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val labelTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 8.5f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val bodyTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryText; textSize = 9f * scale }
    val cardBg = if (isDark) Color.parseColor("#0F192E") else Color.WHITE

    var ry = y
    if (data.title.isNotBlank()) {
      val tl = staticLayout(data.title, titleTp, width)
      canvas.withSave { translate(x, ry); tl.draw(this) }
      ry += tl.height + 6f * scale
    }

    val qs = data.normalizedQuadrants()
    listOf(0 to 1, 2 to 3).forEach { (li, ri) ->
      val rowH = maxOf(
        staticLayout(qs[li].body, bodyTp, innerW).height,
        staticLayout(qs[ri].body, bodyTp, innerW).height,
      ) + pad * 2 + 20f * scale

      listOf(li to 0, ri to 1).forEach { (idx, colIdx) ->
        val q = qs[idx]
        val accent = parseColorSafe(q.accentHex, Color.parseColor("#0EA5E9"))
        val cx = x + colIdx * (cellW + gap)
        val rect = RectF(cx, ry, cx + cellW, ry + rowH)
        canvas.drawRoundRect(rect, 9f * scale, 9f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBg })
        canvas.drawRoundRect(rect, 9f * scale, 9f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(accent, if (isDark) 0.14f else 0.09f) })
        canvas.drawRoundRect(rect, 9f * scale, 9f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = max(1f, 1.0f * scale); color = withAlpha(accent, 0.6f) })
        canvas.drawRoundRect(RectF(cx, ry, cx + cellW, ry + 3.5f * scale), 3f * scale, 3f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })

        labelTp.color = if (isDark) lighten(accent, 0.45f) else darken(accent, 0.65f)
        canvas.drawText(q.label.ifBlank { "QUADRANT" }, cx + pad, ry + pad + 10f * scale, labelTp)
        if (q.body.isNotBlank()) {
          val bl = staticLayout(q.body, bodyTp, innerW)
          canvas.withSave { translate(cx + pad, ry + pad + 16f * scale); bl.draw(this) }
        }
      }
      ry += rowH + gap
    }
  }

  fun measureStepFlow(
    data: RichStepFlowData,
    width: Int,
    scale: Float,
  ): Float {
    val titleTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 11.5f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val titleH = if (data.title.isNotBlank()) staticLayout(data.title, titleTp, width).height + 8f * scale else 0f
    val sTitleTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 10f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val sBodyTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 8.8f * scale }

    if (data.style == StepFlowStyle.CYLINDER_3D) {
      val innerW = (width * 0.68f).toInt().coerceAtLeast(40)
      val sum = data.steps.sumOf { s ->
        val th = staticLayout(s.title, sTitleTp, innerW).height
        val bh = if (s.body.isNotBlank()) staticLayout(s.body, sBodyTp, innerW).height else 0
        (maxOf(42f * scale, th + bh + 22f * scale) - 4f * scale).toDouble()
      }.toFloat()
      return titleH + sum + 6f * scale
    } else {
      val cardW = (width - 38f * scale).toInt().coerceAtLeast(40)
      val pad = 8f * scale
      val connector = 16f * scale
      var total = titleH
      data.steps.forEachIndexed { idx, s ->
        val th = staticLayout(s.title, sTitleTp, (cardW - pad * 2).toInt().coerceAtLeast(24)).height
        val bh = if (s.body.isNotBlank()) staticLayout(s.body, sBodyTp, (cardW - pad * 2).toInt().coerceAtLeast(24)).height else 0
        total += maxOf(34f * scale, pad * 2 + th + bh + 3f * scale)
        if (idx < data.steps.lastIndex) total += connector
      }
      return total
    }
  }

  fun drawStepFlow(
    canvas: Canvas,
    x: Float,
    y: Float,
    width: Int,
    scale: Float,
    data: RichStepFlowData,
    isDark: Boolean,
    primaryText: Int,
    secondaryText: Int,
  ) {
    val titleTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryText; textSize = 11.5f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val sTitleTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = primaryText; textSize = 10f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD) }
    val sBodyTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = secondaryText; textSize = 8.8f * scale }
    val badgeTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 9f * scale; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); textAlign = Paint.Align.CENTER }

    var ry = y
    if (data.title.isNotBlank()) {
      val tl = staticLayout(data.title, titleTp, width)
      canvas.withSave { translate(x, ry); tl.draw(this) }
      ry += tl.height + 8f * scale
    }

    if (data.style == StepFlowStyle.CYLINDER_3D) {
      data.steps.forEachIndexed { idx, s ->
        val accent = parseColorSafe(s.accentHex, Color.parseColor("#0EA5E9"))
        val frac = (0.76f + (idx.toFloat() / data.steps.lastIndex.coerceAtLeast(1)) * 0.24f).coerceIn(0.76f, 1f)
        val w = width * frac
        val left = x + (width - w) / 2f
        val innerW = (w - 28f * scale).toInt().coerceAtLeast(40)
        val th = staticLayout(s.title, sTitleTp, innerW).height
        val bh = if (s.body.isNotBlank()) staticLayout(s.body, sBodyTp, innerW).height else 0
        val h = maxOf(42f * scale, th + bh + 22f * scale)
        val ovalH = 10f * scale
        val bodyPath = Path().apply {
          moveTo(left, ry + ovalH / 2f)
          lineTo(left, ry + h - ovalH / 2f)
          arcTo(RectF(left, ry + h - ovalH, left + w, ry + h), 180f, -180f, false)
          lineTo(left + w, ry + ovalH / 2f)
          close()
        }
        canvas.drawPath(
          bodyPath,
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(left, ry, left + w, ry, darken(accent, 0.7f), accent, Shader.TileMode.CLAMP)
          },
        )
        canvas.drawOval(
          RectF(left, ry, left + w, ry + ovalH),
          Paint(Paint.ANTI_ALIAS_FLAG).apply { color = lighten(accent, 0.28f) },
        )
        val txtC = if (luminance(accent) > 0.62) Color.parseColor("#0F172A") else Color.WHITE
        val tp1 = TextPaint(sTitleTp).apply { color = txtC }
        val tp2 = TextPaint(sBodyTp).apply { color = withAlpha(txtC, 0.9f) }
        val labelLine = "${s.label}  ${s.title}".trim()
        val l1 = staticLayout(labelLine, tp1, innerW)
        canvas.withSave { translate(left + 14f * scale, ry + ovalH + 2f * scale); l1.draw(this) }
        if (s.body.isNotBlank()) {
          val l2 = staticLayout(s.body, tp2, innerW)
          canvas.withSave { translate(left + 14f * scale, ry + ovalH + 2f * scale + l1.height); l2.draw(this) }
        }
        ry += h - 4f * scale
      }
      return
    }

    val hexColW = 30f * scale
    val cardX = x + hexColW + 8f * scale
    val cardW = width - hexColW - 8f * scale
    val pad = 8f * scale
    val innerW = (cardW - pad * 2).toInt().coerceAtLeast(24)
    val cardBg = if (isDark) Color.parseColor("#0F1B33") else Color.WHITE
    val connector = 16f * scale

    data.steps.forEachIndexed { idx, s ->
      val accent = parseColorSafe(s.accentHex, Color.parseColor("#0EA5E9"))
      val tl = staticLayout(s.title, sTitleTp, innerW)
      val bl = if (s.body.isNotBlank()) staticLayout(s.body, sBodyTp, innerW) else null
      val rowH = maxOf(34f * scale, pad * 2 + tl.height + (bl?.height ?: 0) + 3f * scale)

      // Hexagon badge
      val cx = x + hexColW / 2f
      val cy = ry + rowH / 2f
      val r = 13.5f * scale
      val hex = Path()
      for (i in 0 until 6) {
        val rad = Math.toRadians((60 * i - 30).toDouble())
        val hx = cx + r * cos(rad).toFloat()
        val hy = cy + r * sin(rad).toFloat()
        if (i == 0) hex.moveTo(hx, hy) else hex.lineTo(hx, hy)
      }
      hex.close()
      canvas.drawPath(hex, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
      canvas.drawText(s.label.ifBlank { "${idx + 1}" }, cx, cy + 3.2f * scale, badgeTp)

      // Pill card
      val rect = RectF(cardX, ry, cardX + cardW, ry + rowH)
      canvas.drawRoundRect(rect, 11f * scale, 11f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBg })
      canvas.drawRoundRect(rect, 11f * scale, 11f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(accent, if (isDark) 0.12f else 0.06f) })
      canvas.drawRoundRect(rect, 11f * scale, 11f * scale, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = max(1f, 1.0f * scale); color = withAlpha(accent, 0.55f) })
      canvas.withSave { translate(cardX + pad, ry + pad); tl.draw(this) }
      bl?.let { canvas.withSave { translate(cardX + pad, ry + pad + tl.height + 2f * scale); it.draw(this) } }

      if (idx < data.steps.lastIndex) {
        val nextAccent = parseColorSafe(data.steps[idx + 1].accentHex, Color.parseColor("#8B5CF6"))
        val topY = ry + rowH
        val botY = topY + connector
        canvas.drawLine(
          cx, topY + 2f * scale, cx, botY - 4f * scale,
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accent
            strokeWidth = max(1.2f, 1.4f * scale)
            pathEffect = DashPathEffect(floatArrayOf(4f * scale, 3f * scale), 0f)
          },
        )
        val arrow = Path().apply {
          moveTo(cx - 3.5f * scale, botY - 6f * scale)
          lineTo(cx, botY - 1.5f * scale)
          lineTo(cx + 3.5f * scale, botY - 6f * scale)
        }
        canvas.drawPath(arrow, Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = max(1.2f, 1.4f * scale); color = nextAccent })
      }
      ry += rowH + if (idx < data.steps.lastIndex) connector else 0f
    }
  }
}

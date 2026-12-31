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
import com.example.data.model.MindMapData
import com.example.data.model.MindMapEdgeStyle
import com.example.data.model.MindMapEngine
import com.example.data.model.MindMapNode
import com.example.data.model.MindMapNodeType
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Native Android Canvas renderer for Interactive Mind Map & Flowchart blocks
 * used in PNG Image export, multi-page A4 PDF export, and PrintManager preview.
 */
object MindMapCanvasRenderer {

  private fun parseColor(hex: String, fallback: Int): Int =
    try { Color.parseColor(hex) } catch (_: Exception) { fallback }

  private fun nodeSize(type: MindMapNodeType): Pair<Float, Float> = when (type) {
    MindMapNodeType.CENTRAL -> 152f to 58f
    MindMapNodeType.DECISION -> 128f to 74f
    MindMapNodeType.TERMINAL -> 128f to 48f
    MindMapNodeType.PROCESS -> 136f to 52f
    MindMapNodeType.BRANCH -> 132f to 48f
  }

  fun measureHeight(data: MindMapData, width: Int, scale: Float): Float {
    val (nodes, _) = MindMapEngine.visibleGraph(data)
    if (nodes.isEmpty()) return 140f * scale
    var minX = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    nodes.forEach { n ->
      val (nw, nh) = nodeSize(n.nodeType)
      minX = min(minX, n.x - nw / 2f)
      maxX = max(maxX, n.x + nw / 2f)
      minY = min(minY, n.y - nh / 2f)
      maxY = max(maxY, n.y + nh / 2f)
    }
    val gw = (maxX - minX + 48f).coerceAtLeast(180f)
    val gh = (maxY - minY + 48f).coerceAtLeast(120f)
    val fitScale = min(width / gw, 1.3f * scale)
    return (gh * fitScale + 36f * scale).coerceIn(180f * scale, 420f * scale)
  }

  fun draw(
    canvas: Canvas,
    x: Float,
    y: Float,
    width: Int,
    scale: Float,
    data: MindMapData,
    isDark: Boolean,
    primaryText: Int,
    secondaryText: Int,
  ) {
    val boxH = measureHeight(data, width, scale)
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = if (isDark) Color.parseColor("#0B1528") else Color.parseColor("#F8FAFC")
      style = Paint.Style.FILL
    }
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = if (isDark) Color.parseColor("#1E3A5F") else Color.parseColor("#CBD5E1")
      style = Paint.Style.STROKE
      strokeWidth = 1.2f * scale
    }
    val container = RectF(x, y, x + width, y + boxH)
    canvas.drawRoundRect(container, 14f * scale, 14f * scale, bgPaint)
    canvas.drawRoundRect(container, 14f * scale, 14f * scale, borderPaint)

    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
      color = primaryText
      textSize = 10.5f * scale
      typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawText("${data.title} • ${data.layoutMode.label}", x + 12f * scale, y + 18f * scale, titlePaint)

    val (nodes, edges) = MindMapEngine.visibleGraph(data)
    if (nodes.isEmpty()) return

    var minX = Float.POSITIVE_INFINITY
    var maxX = Float.NEGATIVE_INFINITY
    var minY = Float.POSITIVE_INFINITY
    var maxY = Float.NEGATIVE_INFINITY
    nodes.forEach { n ->
      val (nw, nh) = nodeSize(n.nodeType)
      minX = min(minX, n.x - nw / 2f)
      maxX = max(maxX, n.x + nw / 2f)
      minY = min(minY, n.y - nh / 2f)
      maxY = max(maxY, n.y + nh / 2f)
    }
    val pad = 28f
    val gw = (maxX - minX + pad * 2f).coerceAtLeast(180f)
    val gh = (maxY - minY + pad * 2f).coerceAtLeast(120f)
    val innerTop = y + 26f * scale
    val innerH = (boxH - 34f * scale).coerceAtLeast(80f)
    val innerW = (width - 16f * scale).coerceAtLeast(100f)
    val fit = min(innerW / gw, innerH / gh)
    val offsetX = x + width / 2f - ((minX + maxX) / 2f) * fit
    val offsetY = innerTop + innerH / 2f - ((minY + maxY) / 2f) * fit

    val byId = nodes.associateBy { it.id }

    fun toScreenX(gx: Float) = offsetX + gx * fit
    fun toScreenY(gy: Float) = offsetY + gy * fit

    canvas.withSave {
      clipRect(x + 2f, innerTop, x + width - 2f, y + boxH - 2f)

      // Edges
      edges.forEach { edge ->
        val from = byId[edge.fromId] ?: return@forEach
        val to = byId[edge.toId] ?: return@forEach
        val sx = toScreenX(from.x)
        val sy = toScreenY(from.y)
        val ex = toScreenX(to.x)
        val ey = toScreenY(to.y)
        val edgeColor = parseColor(to.colorPreset.accentHex, Color.parseColor("#0EA5E9"))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = edgeColor
          style = Paint.Style.STROKE
          strokeWidth = (2.2f * fit).coerceIn(1.2f, 4f)
          strokeCap = Paint.Cap.ROUND
          if (edge.style == MindMapEdgeStyle.DASHED) {
            pathEffect = DashPathEffect(floatArrayOf(6f * fit, 5f * fit), 0f)
          }
        }
        if (edge.style == MindMapEdgeStyle.CURVED_BEZIER) {
          val cx1 = (sx + ex) / 2f
          val path = Path().apply {
            moveTo(sx, sy)
            cubicTo(cx1, sy, cx1, ey, ex, ey)
          }
          drawPath(path, p)
        } else {
          drawLine(sx, sy, ex, ey, p)
          val mx = (sx + ex) / 2f
          val my = (sy + ey) / 2f
          val ang = atan2((ey - sy).toDouble(), (ex - sx).toDouble())
          val head = (8f * fit).coerceIn(5f, 12f)
          val hp = Paint(p).apply { pathEffect = null }
          drawLine(mx, my, (mx - head * cos(ang - 0.5)).toFloat(), (my - head * sin(ang - 0.5)).toFloat(), hp)
          drawLine(mx, my, (mx - head * cos(ang + 0.5)).toFloat(), (my - head * sin(ang + 0.5)).toFloat(), hp)
        }
        if (edge.label.isNotBlank()) {
          val mx = (sx + ex) / 2f
          val my = (sy + ey) / 2f
          val lblTp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryText
            textSize = (8.5f * fit).coerceIn(7f, 14f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
          }
          val tw = lblTp.measureText(edge.label)
          val pill = RectF(mx - tw / 2f - 4f, my - 8f, mx + tw / 2f + 4f, my + 8f)
          drawRoundRect(pill, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (isDark) Color.parseColor("#0F172A") else Color.WHITE })
          drawText(edge.label, mx - tw / 2f, my + 3f, lblTp)
        }
      }

      // Nodes
      nodes.forEach { node ->
        val (nw, nh) = nodeSize(node.nodeType)
        val w = nw * fit
        val h = nh * fit
        val cx = toScreenX(node.x)
        val cy = toScreenY(node.y)
        val l = cx - w / 2f
        val t = cy - h / 2f
        val r = cx + w / 2f
        val b = cy + h / 2f
        val startC = parseColor(node.colorPreset.startHex, Color.parseColor("#06B6D4"))
        val endC = parseColor(node.colorPreset.endHex, Color.parseColor("#8B5CF6"))
        val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          shader = LinearGradient(l, t, r, b, startC, endC, Shader.TileMode.CLAMP)
          style = Paint.Style.FILL
        }
        val shadowP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.argb(40, 0, 0, 0)
          style = Paint.Style.FILL
        }
        when (node.nodeType) {
          MindMapNodeType.DECISION -> {
            val dPath = Path().apply { moveTo(cx, t); lineTo(r, cy); lineTo(cx, b); lineTo(l, cy); close() }
            drawPath(dPath, fillP)
          }
          MindMapNodeType.TERMINAL -> {
            drawRoundRect(RectF(l, t + 2f, r, b + 2f), h / 2f, h / 2f, shadowP)
            drawRoundRect(RectF(l, t, r, b), h / 2f, h / 2f, fillP)
          }
          MindMapNodeType.PROCESS -> {
            val rad = 7f * fit
            drawRoundRect(RectF(l, t + 2f, r, b + 2f), rad, rad, shadowP)
            drawRoundRect(RectF(l, t, r, b), rad, rad, fillP)
          }
          MindMapNodeType.CENTRAL, MindMapNodeType.BRANCH -> {
            val rad = if (node.nodeType == MindMapNodeType.CENTRAL) 16f * fit else 12f * fit
            drawRoundRect(RectF(l, t + 2f, r, b + 2f), rad, rad, shadowP)
            drawRoundRect(RectF(l, t, r, b), rad, rad, fillP)
          }
        }
        val textP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
          color = Color.WHITE
          textSize = ((if (node.nodeType == MindMapNodeType.CENTRAL) 11.5f else 10f) * fit).coerceIn(7f, 18f)
          typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val label = node.label.ifBlank { node.nodeType.label }
        val sl = StaticLayout.Builder.obtain(label, 0, label.length, textP, (w - 10f).toInt().coerceAtLeast(16))
          .setAlignment(Layout.Alignment.ALIGN_CENTER)
          .setIncludePad(false)
          .build()
        withSave {
          translate(cx - sl.width / 2f, cy - sl.height / 2f)
          sl.draw(this)
        }
      }
    }
  }
}

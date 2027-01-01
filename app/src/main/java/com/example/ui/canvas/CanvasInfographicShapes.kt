package com.example.ui.canvas

import android.graphics.Canvas as AndroidCanvas
import android.graphics.Color as AndroidColor
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path as AndroidPath
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.withSave
import com.example.data.model.CanvasShapeItem
import com.example.data.model.CanvasShapeKind
import com.example.data.model.ConnectorArrowMode
import com.example.data.model.ShapeBorderStyle
import com.example.data.model.ShapeFillStyle
import com.example.data.model.ShapeGradientPreset
import com.example.ui.components.parseHexColor
import com.example.ui.theme.LocalNoteAiVisuals
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

object CanvasInfographicShapes {

  fun defaultShapeForKind(
    kind: CanvasShapeKind,
    strokeColorHex: String,
    strokeWidthDp: Float,
    legacyFilled: Boolean,
  ): CanvasShapeItem {
    val fill = when (kind) {
      CanvasShapeKind.GRADIENT_BOX,
      CanvasShapeKind.PILL_CARD,
      CanvasShapeKind.BOX_3D,
      CanvasShapeKind.CYLINDER_3D,
      CanvasShapeKind.HEXAGON,
      CanvasShapeKind.MM_CENTRAL,
      CanvasShapeKind.MM_BRANCH,
      CanvasShapeKind.MM_PROCESS,
      CanvasShapeKind.MM_DECISION,
      CanvasShapeKind.MM_TERMINAL -> ShapeFillStyle.GRADIENT
      CanvasShapeKind.DASHED_BOX,
      CanvasShapeKind.DASHED_CIRCLE -> ShapeFillStyle.TRANSPARENT
      CanvasShapeKind.LINE,
      CanvasShapeKind.ARROW,
      CanvasShapeKind.CURVED_CONNECTOR,
      CanvasShapeKind.DOTTED_CONNECTOR -> ShapeFillStyle.TRANSPARENT
      else -> if (legacyFilled) ShapeFillStyle.SOLID else ShapeFillStyle.TRANSPARENT
    }
    val border = when (kind) {
      CanvasShapeKind.DASHED_BOX,
      CanvasShapeKind.DASHED_CIRCLE,
      CanvasShapeKind.DOTTED_CONNECTOR -> ShapeBorderStyle.DASHED
      CanvasShapeKind.GRADIENT_BOX,
      CanvasShapeKind.PILL_CARD,
      CanvasShapeKind.MM_CENTRAL,
      CanvasShapeKind.MM_BRANCH,
      CanvasShapeKind.MM_PROCESS,
      CanvasShapeKind.MM_DECISION,
      CanvasShapeKind.MM_TERMINAL -> ShapeBorderStyle.NONE
      else -> ShapeBorderStyle.SOLID
    }
    val is3d = kind == CanvasShapeKind.BOX_3D || kind == CanvasShapeKind.CYLINDER_3D || kind == CanvasShapeKind.HEXAGON || kind.isMindMapStamp
    val arrowMode = when (kind) {
      CanvasShapeKind.LINE, CanvasShapeKind.DOTTED_CONNECTOR -> ConnectorArrowMode.NONE
      else -> ConnectorArrowMode.END
    }
    val radius = when (kind) {
      CanvasShapeKind.PILL_CARD, CanvasShapeKind.MM_TERMINAL -> 40f
      CanvasShapeKind.GRADIENT_BOX, CanvasShapeKind.BOX_3D, CanvasShapeKind.DASHED_BOX, CanvasShapeKind.MM_CENTRAL -> 18f
      CanvasShapeKind.MM_BRANCH -> 14f
      CanvasShapeKind.MM_PROCESS -> 8f
      else -> 12f
    }
    val preset = when (kind) {
      CanvasShapeKind.MM_CENTRAL -> ShapeGradientPreset.CYAN_VIOLET
      CanvasShapeKind.MM_BRANCH -> ShapeGradientPreset.EMERALD_TEAL
      CanvasShapeKind.MM_PROCESS -> ShapeGradientPreset.CYAN_VIOLET
      CanvasShapeKind.MM_DECISION -> ShapeGradientPreset.AMBER_ORANGE
      CanvasShapeKind.MM_TERMINAL -> ShapeGradientPreset.ROSE_PURPLE
      else -> ShapeGradientPreset.CYAN_VIOLET
    }
    val defaultLabel = when (kind) {
      CanvasShapeKind.MM_CENTRAL -> "Central Idea"
      CanvasShapeKind.MM_BRANCH -> "Branch"
      CanvasShapeKind.MM_PROCESS -> "Process"
      CanvasShapeKind.MM_DECISION -> "Decision?"
      CanvasShapeKind.MM_TERMINAL -> "Start / End"
      else -> ""
    }
    return CanvasShapeItem(
      kind = kind,
      strokeColorHex = strokeColorHex,
      strokeWidthDp = strokeWidthDp,
      isFilled = fill != ShapeFillStyle.TRANSPARENT,
      fillColorHex = strokeColorHex,
      fillStyle = fill,
      borderStyle = border,
      gradientPreset = preset,
      depth3dEnabled = is3d,
      cornerRadiusDp = radius,
      labelText = defaultLabel,
      arrowMode = arrowMode,
    )
  }

  /**
   * Finds the nearest edge midpoint of any non-connector shape for smart connector snapping.
   */
  fun snapConnectorEndpoint(
    point: Offset,
    shapes: List<CanvasShapeItem>,
    thresholdPx: Float = 44f,
  ): Offset? {
    var best: Offset? = null
    var bestDist = thresholdPx
    for (s in shapes) {
      if (s.isConnector) continue
      val anchors = listOf(
        Offset(s.x + s.width / 2f, s.y), // Top
        Offset(s.x + s.width / 2f, s.y + s.height), // Bottom
        Offset(s.x, s.y + s.height / 2f), // Left
        Offset(s.x + s.width, s.y + s.height / 2f), // Right
      )
      for (a in anchors) {
        val d = hypot(point.x - a.x, point.y - a.y)
        if (d <= bestDist) {
          bestDist = d
          best = a
        }
      }
    }
    return best
  }

  /**
   * Accurate proximity hit-test for shapes and connectors.
   * Thin straight/dotted/curved connectors use true segment or quadratic-Bezier distance
   * so empty bounding-box corners never steal taps from nearby objects.
   */
  fun isPointNearCanvasShape(
    px: Float,
    py: Float,
    shape: CanvasShapeItem,
    tolerance: Float = 36f,
  ): Boolean {
    val w = shape.width.coerceAtLeast(8f)
    val h = shape.height.coerceAtLeast(8f)
    val left = shape.x
    val top = shape.y
    val right = left + w
    val bottom = top + h

    if (!shape.isConnector) {
      val pad = tolerance.coerceIn(16f, 28f)
      return px >= left - pad && px <= right + pad && py >= top - pad && py <= bottom + pad
    }

    val sx = if (shape.reversedX) right else left
    val sy = if (shape.reversedY) bottom else top
    val ex = if (shape.reversedX) left else right
    val ey = if (shape.reversedY) top else bottom

    if (shape.kind == CanvasShapeKind.CURVED_CONNECTOR) {
      val ctrlX = (sx + ex) / 2f
      val ctrlY = min(sy, ey) - max(40f, h * 0.42f)
      val steps = 20
      var prevX = sx
      var prevY = sy
      for (i in 1..steps) {
        val t = i.toFloat() / steps
        val u = 1f - t
        val qx = u * u * sx + 2f * u * t * ctrlX + t * t * ex
        val qy = u * u * sy + 2f * u * t * ctrlY + t * t * ey
        if (pointToSegmentDistance(px, py, prevX, prevY, qx, qy) <= tolerance) {
          return true
        }
        prevX = qx
        prevY = qy
      }
      return false
    }

    return pointToSegmentDistance(px, py, sx, sy, ex, ey) <= tolerance
  }

  private fun pointToSegmentDistance(
    px: Float,
    py: Float,
    ax: Float,
    ay: Float,
    bx: Float,
    by: Float,
  ): Float {
    val dx = bx - ax
    val dy = by - ay
    val lenSq = dx * dx + dy * dy
    if (lenSq <= 0.0001f) return hypot(px - ax, py - ay)
    val t = (((px - ax) * dx + (py - ay) * dy) / lenSq).coerceIn(0f, 1f)
    return hypot(px - (ax + t * dx), py - (ay + t * dy))
  }

  fun labelTextColorFor(shape: CanvasShapeItem, isDarkTheme: Boolean): Color {
    val fill = shape.resolvedFillStyle()
    return when (fill) {
      ShapeFillStyle.GRADIENT -> Color.White
      ShapeFillStyle.SOLID -> {
        val c = parseHexColor(shape.fillColorHex)
        if (c.luminance() > 0.62f) Color(0xFF0F172A) else Color.White
      }
      ShapeFillStyle.TRANSPARENT -> if (isDarkTheme) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    }
  }

  private fun darken(color: Color, factor: Float): Color =
    Color(
      red = (color.red * factor).coerceIn(0f, 1f),
      green = (color.green * factor).coerceIn(0f, 1f),
      blue = (color.blue * factor).coerceIn(0f, 1f),
      alpha = color.alpha,
    )

  private fun lighten(color: Color, factor: Float): Color =
    Color(
      red = (color.red + (1f - color.red) * factor).coerceIn(0f, 1f),
      green = (color.green + (1f - color.green) * factor).coerceIn(0f, 1f),
      blue = (color.blue + (1f - color.blue) * factor).coerceIn(0f, 1f),
      alpha = color.alpha,
    )

  private fun parseAndroidColor(hex: String?, fallback: Int): Int =
    try {
      if (hex.isNullOrBlank()) fallback else AndroidColor.parseColor(hex)
    } catch (_: Exception) {
      fallback
    }

  private fun darkenInt(c: Int, f: Float): Int =
    AndroidColor.rgb(
      (AndroidColor.red(c) * f).toInt().coerceIn(0, 255),
      (AndroidColor.green(c) * f).toInt().coerceIn(0, 255),
      (AndroidColor.blue(c) * f).toInt().coerceIn(0, 255),
    )

  private fun lightenInt(c: Int, f: Float): Int =
    AndroidColor.rgb(
      (AndroidColor.red(c) + (255 - AndroidColor.red(c)) * f).toInt().coerceIn(0, 255),
      (AndroidColor.green(c) + (255 - AndroidColor.green(c)) * f).toInt().coerceIn(0, 255),
      (AndroidColor.blue(c) + (255 - AndroidColor.blue(c)) * f).toInt().coerceIn(0, 255),
    )

  // ---- Pure Jetpack Compose Vector Shape & Connector Renderer ----
  fun DrawScope.drawInfographicShape(shape: CanvasShapeItem) {
    val strokeColor = parseHexColor(shape.strokeColorHex)
    val startGrad = parseHexColor(shape.gradientPreset.startHex)
    val endGrad = parseHexColor(shape.gradientPreset.endHex)
    val fillMode = shape.resolvedFillStyle()
    val borderMode = shape.resolvedBorderStyle()
    val strokePx = shape.strokeWidthDp.dp.toPx().coerceAtLeast(2f)
    val dashEffect = if (borderMode == ShapeBorderStyle.DASHED) {
      PathEffect.dashPathEffect(floatArrayOf(strokePx * 4.5f, strokePx * 3f), 0f)
    } else null
    val strokeStyle = DrawStroke(
      width = strokePx,
      cap = StrokeCap.Round,
      join = StrokeJoin.Round,
      pathEffect = dashEffect,
    )

    val left = shape.x
    val top = shape.y
    val w = shape.width.coerceAtLeast(10f)
    val h = shape.height.coerceAtLeast(10f)
    val right = left + w
    val bottom = top + h
    val cx = left + w / 2f
    val cy = top + h / 2f

    val fillBrush: Brush? = when (fillMode) {
      ShapeFillStyle.GRADIENT -> Brush.linearGradient(
        colors = listOf(startGrad, endGrad),
        start = Offset(left, top),
        end = Offset(right, bottom),
      )
      ShapeFillStyle.SOLID -> androidx.compose.ui.graphics.SolidColor(
        if (shape.kind.isInfographic) parseHexColor(shape.fillColorHex).copy(alpha = 0.92f)
        else parseHexColor(shape.fillColorHex).copy(alpha = 0.25f)
      )
      ShapeFillStyle.TRANSPARENT -> null
    }

    val use3d = shape.depth3dEnabled || shape.kind == CanvasShapeKind.BOX_3D || shape.kind.isMindMapStamp
    val cornerPx = if (shape.kind == CanvasShapeKind.PILL_CARD || shape.kind == CanvasShapeKind.MM_TERMINAL) min(w, h) / 2f
    else shape.cornerRadiusDp.dp.toPx().coerceIn(0f, min(w, h) / 2f)

    // Connectors
    if (shape.isConnector) {
      val start = Offset(if (shape.reversedX) right else left, if (shape.reversedY) bottom else top)
      val end = Offset(if (shape.reversedX) left else right, if (shape.reversedY) top else bottom)
      val headLen = (strokePx * 4.5f).coerceIn(18f, 48f)

      fun drawArrowHead(tip: Offset, from: Offset) {
        val ang = atan2(tip.y - from.y, tip.x - from.x)
        val spread = 0.48f
        val p1 = Offset(tip.x - headLen * cos(ang - spread), tip.y - headLen * sin(ang - spread))
        val p2 = Offset(tip.x - headLen * cos(ang + spread), tip.y - headLen * sin(ang + spread))
        drawLine(strokeColor, tip, p1, strokePx, StrokeCap.Round)
        drawLine(strokeColor, tip, p2, strokePx, StrokeCap.Round)
      }

      if (shape.kind == CanvasShapeKind.CURVED_CONNECTOR) {
        val ctrl = Offset((start.x + end.x) / 2f, min(start.y, end.y) - max(40f, h * 0.42f))
        val path = Path().apply {
          moveTo(start.x, start.y)
          quadraticTo(ctrl.x, ctrl.y, end.x, end.y)
        }
        drawPath(path, strokeColor, style = strokeStyle)
        if (shape.arrowMode == ConnectorArrowMode.END || shape.arrowMode == ConnectorArrowMode.BOTH) {
          drawArrowHead(end, ctrl)
        }
        if (shape.arrowMode == ConnectorArrowMode.START || shape.arrowMode == ConnectorArrowMode.BOTH) {
          drawArrowHead(start, ctrl)
        }
      } else {
        val connectorEffect = if (shape.kind == CanvasShapeKind.DOTTED_CONNECTOR) {
          PathEffect.dashPathEffect(floatArrayOf(strokePx * 2.2f, strokePx * 3.2f), 0f)
        } else dashEffect
        drawLine(
          color = strokeColor,
          start = start,
          end = end,
          strokeWidth = strokePx,
          cap = StrokeCap.Round,
          pathEffect = connectorEffect,
        )
        val wantEnd = shape.kind == CanvasShapeKind.ARROW || shape.arrowMode == ConnectorArrowMode.END || shape.arrowMode == ConnectorArrowMode.BOTH
        val wantStart = shape.arrowMode == ConnectorArrowMode.START || shape.arrowMode == ConnectorArrowMode.BOTH
        if (wantEnd && shape.arrowMode != ConnectorArrowMode.NONE) drawArrowHead(end, start)
        if (wantStart) drawArrowHead(start, end)
      }
      return
    }

    // 3D Cylinder
    if (shape.kind == CanvasShapeKind.CYLINDER_3D) {
      val ovalH = (h * 0.24f).coerceIn(18f, 52f)
      val bodyColor = if (fillMode == ShapeFillStyle.GRADIENT) startGrad else strokeColor
      val bodyPath = Path().apply {
        moveTo(left, top + ovalH / 2f)
        lineTo(left, bottom - ovalH / 2f)
        arcTo(Rect(left, bottom - ovalH, right, bottom), 180f, -180f, false)
        lineTo(right, top + ovalH / 2f)
        close()
      }
      if (use3d) {
        drawOval(
          color = Color.Black.copy(alpha = 0.24f),
          topLeft = Offset(left + 4f, bottom - ovalH + 10f),
          size = Size(w, ovalH),
        )
      }
      drawPath(
        path = bodyPath,
        brush = Brush.horizontalGradient(listOf(darken(bodyColor, 0.72f), endGrad, darken(bodyColor, 0.68f)), startX = left, endX = right),
      )
      drawOval(
        brush = Brush.horizontalGradient(listOf(lighten(bodyColor, 0.25f), lighten(endGrad, 0.35f), lighten(bodyColor, 0.2f)), startX = left, endX = right),
        topLeft = Offset(left, top),
        size = Size(w, ovalH),
      )
      if (borderMode != ShapeBorderStyle.NONE) {
        drawOval(Color.White.copy(alpha = 0.45f), Offset(left, top), Size(w, ovalH), style = DrawStroke(width = 1.5.dp.toPx()))
      }
      return
    }

    // Hexagon / Badge Node
    if (shape.kind == CanvasShapeKind.HEXAGON) {
      val hexPath = Path()
      val rx = w / 2f
      val ry = h / 2f
      for (i in 0 until 6) {
        val rad = (60 * i - 30) * PI / 180.0
        val px = cx + (rx * cos(rad)).toFloat()
        val py = cy + (ry * sin(rad)).toFloat()
        if (i == 0) hexPath.moveTo(px, py) else hexPath.lineTo(px, py)
      }
      hexPath.close()
      if (use3d) {
        val shadowPath = Path().apply {
          addPath(hexPath, Offset(0f, 8.dp.toPx()))
        }
        drawPath(shadowPath, Color.Black.copy(alpha = 0.25f))
      }
      fillBrush?.let { drawPath(hexPath, it) }
      if (borderMode != ShapeBorderStyle.NONE) {
        drawPath(hexPath, if (fillMode == ShapeFillStyle.GRADIENT) Color.White.copy(alpha = 0.45f) else strokeColor, style = strokeStyle)
      }
      return
    }

    // Boxes, Pills, Rects & Mind Map rectangular/pill nodes
    if (shape.kind == CanvasShapeKind.RECTANGLE ||
      shape.kind == CanvasShapeKind.GRADIENT_BOX ||
      shape.kind == CanvasShapeKind.PILL_CARD ||
      shape.kind == CanvasShapeKind.DASHED_BOX ||
      shape.kind == CanvasShapeKind.BOX_3D ||
      shape.kind == CanvasShapeKind.MM_CENTRAL ||
      shape.kind == CanvasShapeKind.MM_BRANCH ||
      shape.kind == CanvasShapeKind.MM_PROCESS ||
      shape.kind == CanvasShapeKind.MM_TERMINAL
    ) {
      val cr = CornerRadius(cornerPx, cornerPx)
      if (use3d) {
        drawRoundRect(
          color = Color.Black.copy(alpha = 0.24f),
          topLeft = Offset(left + 2.dp.toPx(), top + 8.dp.toPx()),
          size = Size(w, h),
          cornerRadius = cr,
        )
        drawRoundRect(
          color = darken(startGrad, 0.45f).copy(alpha = 0.35f),
          topLeft = Offset(left, top + 4.dp.toPx()),
          size = Size(w, h),
          cornerRadius = cr,
        )
      }
      fillBrush?.let {
        drawRoundRect(brush = it, topLeft = Offset(left, top), size = Size(w, h), cornerRadius = cr)
      }
      if (use3d || fillMode == ShapeFillStyle.GRADIENT) {
        // Subtle top specular highlight
        drawRoundRect(
          brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
            startY = top,
            endY = top + h * 0.45f,
          ),
          topLeft = Offset(left, top),
          size = Size(w, h),
          cornerRadius = cr,
        )
      }
      if (borderMode != ShapeBorderStyle.NONE) {
        val bc = if (shape.kind == CanvasShapeKind.BOX_3D) Color.White.copy(alpha = 0.65f) else strokeColor
        drawRoundRect(bc, Offset(left, top), Size(w, h), cr, style = strokeStyle)
      }
      return
    }

    // Oval / Dashed Circle
    if (shape.kind == CanvasShapeKind.OVAL || shape.kind == CanvasShapeKind.DASHED_CIRCLE) {
      if (use3d) {
        drawOval(Color.Black.copy(alpha = 0.22f), Offset(left, top + 7.dp.toPx()), Size(w, h))
      }
      fillBrush?.let { drawOval(brush = it, topLeft = Offset(left, top), size = Size(w, h)) }
      if (borderMode != ShapeBorderStyle.NONE) {
        drawOval(strokeColor, Offset(left, top), Size(w, h), style = strokeStyle)
      }
      return
    }

    // Triangle, Diamond, Star
    val path = when (shape.kind) {
      CanvasShapeKind.TRIANGLE -> Path().apply {
        moveTo(cx, top); lineTo(right, bottom); lineTo(left, bottom); close()
      }
      CanvasShapeKind.DIAMOND, CanvasShapeKind.MM_DECISION -> Path().apply {
        moveTo(cx, top); lineTo(right, cy); lineTo(cx, bottom); lineTo(left, cy); close()
      }
      CanvasShapeKind.STAR -> Path().apply {
        for (i in 0 until 10) {
          val factor = if (i % 2 == 0) 1f else 0.44f
          val theta = (-90.0 + i * 36.0) * PI / 180.0
          val px = cx + (w / 2f * factor * cos(theta)).toFloat()
          val py = cy + (h / 2f * factor * sin(theta)).toFloat()
          if (i == 0) moveTo(px, py) else lineTo(px, py)
        }
        close()
      }
      else -> return
    }
    fillBrush?.let { drawPath(path, it) }
    if (borderMode != ShapeBorderStyle.NONE) {
      drawPath(path, strokeColor, style = strokeStyle)
    }
  }

  // ---- Shared Android Canvas Renderer (Save as Image + PNG + PDF Exports) ----
  fun drawCanvasShapeAndroid(
    canvas: AndroidCanvas,
    shape: CanvasShapeItem,
    left: Float,
    top: Float,
    width: Float,
    height: Float,
    scale: Float,
    isDarkTheme: Boolean = false,
  ) {
    val w = width.coerceAtLeast(8f)
    val h = height.coerceAtLeast(8f)
    val right = left + w
    val bottom = top + h
    val cx = left + w / 2f
    val cy = top + h / 2f

    val strokeColor = parseAndroidColor(shape.strokeColorHex, AndroidColor.parseColor("#0EA5E9"))
    val startGrad = parseAndroidColor(shape.gradientPreset.startHex, AndroidColor.parseColor("#06B6D4"))
    val endGrad = parseAndroidColor(shape.gradientPreset.endHex, AndroidColor.parseColor("#8B5CF6"))
    val fillMode = shape.resolvedFillStyle()
    val borderMode = shape.resolvedBorderStyle()
    val strokeW = (shape.strokeWidthDp * scale * 2.1f).coerceAtLeast(1.8f)

    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
      color = strokeColor
      style = Paint.Style.STROKE
      strokeWidth = strokeW
      strokeCap = Paint.Cap.ROUND
      strokeJoin = Paint.Join.ROUND
      if (borderMode == ShapeBorderStyle.DASHED) {
        pathEffect = DashPathEffect(floatArrayOf(strokeW * 4f, strokeW * 2.8f), 0f)
      }
    }

    val fillPaint: Paint? = when (fillMode) {
      ShapeFillStyle.GRADIENT -> Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        shader = LinearGradient(left, top, right, bottom, startGrad, endGrad, Shader.TileMode.CLAMP)
      }
      ShapeFillStyle.SOLID -> Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = parseAndroidColor(shape.fillColorHex, strokeColor)
        alpha = if (shape.kind.isInfographic) 235 else 65
      }
      ShapeFillStyle.TRANSPARENT -> null
    }

    val use3d = shape.depth3dEnabled || shape.kind == CanvasShapeKind.BOX_3D || shape.kind.isMindMapStamp
    val corner = if (shape.kind == CanvasShapeKind.PILL_CARD || shape.kind == CanvasShapeKind.MM_TERMINAL) min(w, h) / 2f
    else (shape.cornerRadiusDp * scale * 1.4f).coerceIn(0f, min(w, h) / 2f)

    if (shape.isConnector) {
      val sx = if (shape.reversedX) right else left
      val sy = if (shape.reversedY) bottom else top
      val ex = if (shape.reversedX) left else right
      val ey = if (shape.reversedY) top else bottom
      val head = (strokeW * 4f).coerceIn(10f, 32f)
      fun headAt(tx: Float, ty: Float, fx: Float, fy: Float) {
        val ang = atan2((ty - fy).toDouble(), (tx - fx).toDouble())
        val hp = Paint(strokePaint).apply { pathEffect = null }
        canvas.drawLine(tx, ty, (tx - head * cos(ang - 0.5)).toFloat(), (ty - head * sin(ang - 0.5)).toFloat(), hp)
        canvas.drawLine(tx, ty, (tx - head * cos(ang + 0.5)).toFloat(), (ty - head * sin(ang + 0.5)).toFloat(), hp)
      }
      if (shape.kind == CanvasShapeKind.CURVED_CONNECTOR) {
        val ctrlX = (sx + ex) / 2f
        val ctrlY = min(sy, ey) - max(24f * scale, h * 0.42f)
        val p = AndroidPath().apply { moveTo(sx, sy); quadTo(ctrlX, ctrlY, ex, ey) }
        canvas.drawPath(p, strokePaint)
        if (shape.arrowMode == ConnectorArrowMode.END || shape.arrowMode == ConnectorArrowMode.BOTH) headAt(ex, ey, ctrlX, ctrlY)
        if (shape.arrowMode == ConnectorArrowMode.START || shape.arrowMode == ConnectorArrowMode.BOTH) headAt(sx, sy, ctrlX, ctrlY)
      } else {
        if (shape.kind == CanvasShapeKind.DOTTED_CONNECTOR) {
          strokePaint.pathEffect = DashPathEffect(floatArrayOf(strokeW * 2f, strokeW * 3f), 0f)
        }
        canvas.drawLine(sx, sy, ex, ey, strokePaint)
        val wantEnd = shape.kind == CanvasShapeKind.ARROW || shape.arrowMode == ConnectorArrowMode.END || shape.arrowMode == ConnectorArrowMode.BOTH
        val wantStart = shape.arrowMode == ConnectorArrowMode.START || shape.arrowMode == ConnectorArrowMode.BOTH
        if (wantEnd && shape.arrowMode != ConnectorArrowMode.NONE) headAt(ex, ey, sx, sy)
        if (wantStart) headAt(sx, sy, ex, ey)
      }
      return
    }

    when (shape.kind) {
      CanvasShapeKind.CYLINDER_3D -> {
        val ovalH = (h * 0.24f).coerceIn(14f * scale, 40f * scale)
        val bodyC = if (fillMode == ShapeFillStyle.GRADIENT) startGrad else strokeColor
        if (use3d) {
          canvas.drawOval(
            RectF(left + 2f * scale, bottom - ovalH + 5f * scale, right + 2f * scale, bottom + 5f * scale),
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.argb(61, 0, 0, 0) },
          )
        }
        val bp = AndroidPath().apply {
          moveTo(left, top + ovalH / 2f)
          lineTo(left, bottom - ovalH / 2f)
          arcTo(RectF(left, bottom - ovalH, right, bottom), 180f, -180f, false)
          lineTo(right, top + ovalH / 2f)
          close()
        }
        canvas.drawPath(
          bp,
          Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(left, top, right, top, darkenInt(bodyC, 0.72f), endGrad, Shader.TileMode.CLAMP)
          },
        )
        canvas.drawOval(RectF(left, top, right, top + ovalH), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = lightenInt(bodyC, 0.28f) })
        if (borderMode != ShapeBorderStyle.NONE) {
          canvas.drawOval(
            RectF(left, top, right, top + ovalH),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
              color = AndroidColor.argb(115, 255, 255, 255)
              style = Paint.Style.STROKE
              strokeWidth = (1.5f * scale).coerceAtLeast(1.5f)
            },
          )
        }
      }
      CanvasShapeKind.HEXAGON -> {
        val p = AndroidPath()
        for (i in 0 until 6) {
          val rad = (60 * i - 30) * PI / 180.0
          val px = cx + (w / 2f * cos(rad)).toFloat()
          val py = cy + (h / 2f * sin(rad)).toFloat()
          if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
        }
        p.close()
        fillPaint?.let { canvas.drawPath(p, it) }
        if (borderMode != ShapeBorderStyle.NONE) canvas.drawPath(p, strokePaint)
      }
      CanvasShapeKind.RECTANGLE, CanvasShapeKind.GRADIENT_BOX, CanvasShapeKind.PILL_CARD,
      CanvasShapeKind.DASHED_BOX, CanvasShapeKind.BOX_3D,
      CanvasShapeKind.MM_CENTRAL, CanvasShapeKind.MM_BRANCH,
      CanvasShapeKind.MM_PROCESS, CanvasShapeKind.MM_TERMINAL -> {
        val rf = RectF(left, top, right, bottom)
        if (use3d) {
          canvas.drawRoundRect(RectF(left + 2f * scale, top + 6f * scale, right + 2f * scale, bottom + 6f * scale), corner, corner, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = AndroidColor.argb(60, 0, 0, 0) })
        }
        fillPaint?.let { canvas.drawRoundRect(rf, corner, corner, it) }
        if (borderMode != ShapeBorderStyle.NONE) canvas.drawRoundRect(rf, corner, corner, strokePaint)
      }
      CanvasShapeKind.OVAL, CanvasShapeKind.DASHED_CIRCLE -> {
        val rf = RectF(left, top, right, bottom)
        fillPaint?.let { canvas.drawOval(rf, it) }
        if (borderMode != ShapeBorderStyle.NONE) canvas.drawOval(rf, strokePaint)
      }
      CanvasShapeKind.TRIANGLE -> {
        val p = AndroidPath().apply { moveTo(cx, top); lineTo(right, bottom); lineTo(left, bottom); close() }
        fillPaint?.let { canvas.drawPath(p, it) }
        if (borderMode != ShapeBorderStyle.NONE) canvas.drawPath(p, strokePaint)
      }
      CanvasShapeKind.DIAMOND, CanvasShapeKind.MM_DECISION -> {
        val p = AndroidPath().apply { moveTo(cx, top); lineTo(right, cy); lineTo(cx, bottom); lineTo(left, cy); close() }
        fillPaint?.let { canvas.drawPath(p, it) }
        if (borderMode != ShapeBorderStyle.NONE) canvas.drawPath(p, strokePaint)
      }
      CanvasShapeKind.STAR -> {
        val p = AndroidPath()
        for (i in 0 until 10) {
          val mult = if (i % 2 == 0) 1f else 0.44f
          val rad = (-90.0 + i * 36.0) * PI / 180.0
          val px = cx + (w / 2f * mult * cos(rad)).toFloat()
          val py = cy + (h / 2f * mult * sin(rad)).toFloat()
          if (i == 0) p.moveTo(px, py) else p.lineTo(px, py)
        }
        p.close()
        fillPaint?.let { canvas.drawPath(p, it) }
        if (borderMode != ShapeBorderStyle.NONE) canvas.drawPath(p, strokePaint)
      }
      else -> Unit
    }

    // Centered label text
    if (shape.labelText.isNotBlank()) {
      val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = when (fillMode) {
          ShapeFillStyle.GRADIENT, ShapeFillStyle.SOLID -> AndroidColor.WHITE
          ShapeFillStyle.TRANSPARENT -> if (isDarkTheme) AndroidColor.parseColor("#F8FAFC") else AndroidColor.parseColor("#0F172A")
        }
        textSize = (13f * scale * 1.4f).coerceIn(10f, 34f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
      }
      val availW = (w - 16f * scale).toInt().coerceAtLeast(24)
      val sl = StaticLayout.Builder
        .obtain(shape.labelText, 0, shape.labelText.length, tp, availW)
        .setAlignment(Layout.Alignment.ALIGN_CENTER)
        .setIncludePad(false)
        .build()
      canvas.withSave {
        translate(left + (w - availW) / 2f, cy - sl.height / 2f)
        sl.draw(this)
      }
    }
  }
}

/**
 * Compact glassmorphic Bottom Sheet to customize Fill, Gradient Presets, Border Style,
 * Stroke Width, 3D Depth, Corner Radius, Arrowheads, and Label Text for any selected shape.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShapeStyleEditorSheet(
  shape: CanvasShapeItem,
  onUpdate: (CanvasShapeItem) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val isDark = LocalNoteAiVisuals.current.isDark
  val currentFill = shape.resolvedFillStyle()
  val currentBorder = shape.resolvedBorderStyle()

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = if (isDark) Color(0xFF0C1528) else MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .padding(bottom = 26.dp)
        .testTag("shape_style_editor_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Icon(Icons.Outlined.Tune, contentDescription = null, tint = Color(0xFF22D3EE))
          Text(
            text = "Style • ${shape.kind.displayName}",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Outlined.Close, contentDescription = "Close style editor")
        }
      }

      if (shape.supportsLabel) {
        OutlinedTextField(
          value = shape.labelText,
          onValueChange = { onUpdate(shape.copy(labelText = it.take(80))) },
          label = { Text("Label text inside shape") },
          placeholder = { Text("e.g., Step 1, Key Rule") },
          singleLine = false,
          maxLines = 3,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("shape_label_input"),
        )

        // Fill Style
        Text("Fill Style", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ShapeFillStyle.entries.forEach { st ->
            FilterChip(
              selected = currentFill == st,
              onClick = { onUpdate(shape.copy(fillStyle = st, isFilled = st != ShapeFillStyle.TRANSPARENT)) },
              label = { Text(st.label) },
            )
          }
        }

        // Gradient Presets
        if (currentFill == ShapeFillStyle.GRADIENT || shape.kind == CanvasShapeKind.CYLINDER_3D) {
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            ShapeGradientPreset.entries.forEach { p ->
              val selected = shape.gradientPreset == p
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                  .clip(RoundedCornerShape(12.dp))
                  .clickable { onUpdate(shape.copy(gradientPreset = p, fillStyle = ShapeFillStyle.GRADIENT, isFilled = true)) }
                  .padding(4.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(width = 56.dp, height = 30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(parseHexColor(p.startHex), parseHexColor(p.endHex))))
                    .border(if (selected) 2.5.dp else 1.dp, if (selected) Color(0xFF22D3EE) else Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp)),
                )
                Text(p.label.substringBefore("–"), fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
          }
        }
      }

      // Border Style
      Text("Border Style", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        ShapeBorderStyle.entries.forEach { bs ->
          FilterChip(
            selected = currentBorder == bs,
            onClick = { onUpdate(shape.copy(borderStyle = bs)) },
            label = { Text(bs.label) },
          )
        }
      }

      // Arrowheads for Connectors
      if (shape.isConnector) {
        Text("Arrow Heads", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ConnectorArrowMode.entries.forEach { am ->
            FilterChip(
              selected = shape.arrowMode == am,
              onClick = { onUpdate(shape.copy(arrowMode = am)) },
              label = { Text(am.label) },
            )
          }
        }
      }

      // Stroke Width
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Stroke ${shape.strokeWidthDp.roundToInt()}dp", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(74.dp))
        Slider(
          value = shape.strokeWidthDp,
          onValueChange = { onUpdate(shape.copy(strokeWidthDp = it)) },
          valueRange = 1.5f..10f,
          colors = SliderDefaults.colors(thumbColor = Color(0xFF22D3EE), activeTrackColor = Color(0xFF0EA5E9)),
          modifier = Modifier.weight(1f),
        )
      }

      // Corner Radius (for boxes)
      if (shape.kind in setOf(CanvasShapeKind.RECTANGLE, CanvasShapeKind.GRADIENT_BOX, CanvasShapeKind.DASHED_BOX, CanvasShapeKind.BOX_3D, CanvasShapeKind.PILL_CARD)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Text("Corners ${shape.cornerRadiusDp.roundToInt()}dp", style = MaterialTheme.typography.labelSmall, modifier = Modifier.width(74.dp))
          Slider(
            value = shape.cornerRadiusDp,
            onValueChange = { onUpdate(shape.copy(cornerRadiusDp = it)) },
            valueRange = 0f..40f,
            colors = SliderDefaults.colors(thumbColor = Color(0xFF8B5CF6), activeTrackColor = Color(0xFF8B5CF6)),
            modifier = Modifier.weight(1f),
          )
        }
      }

      // 3D Depth Toggle
      if (shape.supportsLabel) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text("3D Depth Shadow & Highlight", style = MaterialTheme.typography.bodyMedium)
          Switch(
            checked = shape.depth3dEnabled,
            onCheckedChange = { onUpdate(shape.copy(depth3dEnabled = it)) },
          )
        }
      }
    }
  }
}

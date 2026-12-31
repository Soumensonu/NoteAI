package com.example.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.ink.brush.Brush as InkBrush
import androidx.ink.brush.InputToolType
import androidx.ink.brush.compose.composeColor
import androidx.ink.brush.compose.createWithComposeColor
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import com.example.data.model.PaperTemplate
import com.example.ui.components.parseHexColor
import com.example.ui.theme.LocalNoteAiVisuals
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// ─────────────────────────────────────────────────────────────────────────────
// 1. Virtual Ruler Tool (1-finger drag, 2-finger twist rotate, edge snapping)
// ─────────────────────────────────────────────────────────────────────────────

data class RulerState(
  val centerX: Float = 520f,
  val centerY: Float = 860f,
  val angleDeg: Float = 0f,
  val halfLengthPx: Float = 440f,
  val halfThicknessPx: Float = 66f,
) {
  /**
   * If [pt] lies within [snapMarginPx] of either long edge of the ruler, returns
   * the point projected orthogonally onto that edge. Otherwise returns null.
   */
  fun snapToEdge(pt: Offset, snapMarginPx: Float = 56f): Offset? {
    val rad = angleDeg * (PI / 180.0)
    val ux = cos(rad).toFloat()
    val uy = sin(rad).toFloat()
    val nx = -uy
    val ny = ux
    val dx = pt.x - centerX
    val dy = pt.y - centerY
    val along = dx * ux + dy * uy
    val perp = dx * nx + dy * ny
    if (abs(along) > halfLengthPx + 36f) return null
    val distTop = abs(perp + halfThicknessPx)
    val distBottom = abs(perp - halfThicknessPx)
    val targetPerp = when {
      distTop <= snapMarginPx && distTop <= distBottom -> -halfThicknessPx
      distBottom <= snapMarginPx -> halfThicknessPx
      else -> return null
    }
    return Offset(
      x = centerX + ux * along.coerceIn(-halfLengthPx, halfLengthPx) + nx * targetPerp,
      y = centerY + uy * along.coerceIn(-halfLengthPx, halfLengthPx) + ny * targetPerp,
    )
  }

  /**
   * Projects [pt] onto the locked ruler edge identified by [edgeSign] (-1 = top edge, +1 = bottom edge).
   */
  fun projectOntoLockedEdge(pt: Offset, edgeSign: Float): Offset {
    val rad = angleDeg * (PI / 180.0)
    val ux = cos(rad).toFloat()
    val uy = sin(rad).toFloat()
    val nx = -uy
    val ny = ux
    val dx = pt.x - centerX
    val dy = pt.y - centerY
    val along = (dx * ux + dy * uy).coerceIn(-halfLengthPx, halfLengthPx)
    return Offset(
      x = centerX + ux * along + nx * (halfThicknessPx * edgeSign),
      y = centerY + uy * along + ny * (halfThicknessPx * edgeSign),
    )
  }

  fun edgeSignFor(pt: Offset): Float {
    val rad = angleDeg * (PI / 180.0)
    val nx = -sin(rad).toFloat()
    val ny = cos(rad).toFloat()
    val perp = (pt.x - centerX) * nx + (pt.y - centerY) * ny
    return if (perp < 0f) -1f else 1f
  }
}

private val RulerSnapAngles = listOf(0f, 45f, 90f, 135f)

@Composable
fun VirtualRulerOverlay(
  ruler: RulerState,
  onRulerChange: (RulerState) -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val currentRuler by rememberUpdatedState(ruler)
  val currentOnChange by rememberUpdatedState(onRulerChange)

  val widthDp = with(density) { (ruler.halfLengthPx * 2f).toDp() }
  val heightDp = with(density) { (ruler.halfThicknessPx * 2f).toDp() }

  Box(modifier = modifier.fillMaxSize()) {
    Box(
      modifier =
        Modifier
          .offset {
            IntOffset(
              (ruler.centerX - ruler.halfLengthPx).roundToInt(),
              (ruler.centerY - ruler.halfThicknessPx).roundToInt(),
            )
          }
          .size(width = widthDp, height = heightDp)
          .graphicsLayer { rotationZ = ruler.angleDeg }
          .clip(RoundedCornerShape(10.dp))
          .background(
            Brush.verticalGradient(
              listOf(
                Color(0xFF0F172A).copy(alpha = 0.72f),
                Color(0xFF1E293B).copy(alpha = 0.62f),
                Color(0xFF0F172A).copy(alpha = 0.72f),
              ),
            ),
          )
          .border(
            width = 1.5.dp,
            brush = Brush.horizontalGradient(listOf(Color(0xFF22D3EE), Color(0xFF8B5CF6))),
            shape = RoundedCornerShape(10.dp),
          )
          .pointerInput(Unit) {
            detectTransformGestures { _, pan, _, rotation ->
              val prev = currentRuler
              // Rotate pan vector from ruler-local frame back into screen frame
              val rad = prev.angleDeg * (PI / 180.0)
              val cosA = cos(rad).toFloat()
              val sinA = sin(rad).toFloat()
              val worldPanX = pan.x * cosA - pan.y * sinA
              val worldPanY = pan.x * sinA + pan.y * cosA
              var nextAngle = (prev.angleDeg + rotation) % 360f
              if (nextAngle < 0f) nextAngle += 360f
              // Magnetic snap within ±2.8° of cardinal/45° angles
              for (snap in listOf(0f, 45f, 90f, 135f, 180f, 225f, 270f, 315f, 360f)) {
                if (abs(nextAngle - snap) < 2.8f) {
                  nextAngle = snap % 360f
                  break
                }
              }
              currentOnChange(
                prev.copy(
                  centerX = prev.centerX + worldPanX,
                  centerY = prev.centerY + worldPanY,
                  angleDeg = nextAngle,
                ),
              )
            }
          }
          .testTag("virtual_ruler_overlay"),
    ) {
      // Millimeter / centimeter ruler ticks along both edges
      Canvas(modifier = Modifier.fillMaxSize()) {
        val majorStep = 28.dp.toPx()
        val minorStep = majorStep / 4f
        var x = minorStep
        var idx = 1
        while (x < size.width - 4f) {
          val isMajor = idx % 4 == 0
          val tickLen = if (isMajor) 14.dp.toPx() else 7.dp.toPx()
          val color = if (isMajor) Color(0xFF67E8F9) else Color.White.copy(alpha = 0.55f)
          drawLine(color, Offset(x, 0f), Offset(x, tickLen), strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx())
          drawLine(color, Offset(x, size.height), Offset(x, size.height - tickLen), strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx())
          x += minorStep
          idx++
        }
      }

      // Center Angle Readout Chip (tap to snap-cycle 0° / 45° / 90° / 135°)
      Row(
        modifier = Modifier.align(Alignment.Center),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(50),
          color = Color(0xFF0F172A).copy(alpha = 0.88f),
          border = BorderStroke(1.dp, Color(0xFF22D3EE).copy(alpha = 0.6f)),
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(50))
              .clickable {
                val cur = currentRuler.angleDeg
                val next = RulerSnapAngles.firstOrNull { it > cur + 2f } ?: 0f
                currentOnChange(currentRuler.copy(angleDeg = next))
              }
              .testTag("ruler_angle_chip"),
        ) {
          val shownAngle = ((ruler.angleDeg.roundToInt() % 180) + 180) % 180
          Text(
            text = "${shownAngle}°",
            color = Color(0xFF67E8F9),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
          )
        }
        IconButton(
          onClick = onClose,
          modifier = Modifier.clip(CircleShape).background(Color(0xFF0F172A).copy(alpha = 0.8f)).testTag("ruler_close_button"),
        ) {
          Icon(Icons.Outlined.Close, contentDescription = "Hide ruler", tint = Color.White, modifier = Modifier.size(16.dp))
        }
      }
    }
  }
}

/**
 * Transparent edge-snapping helper overlay when the Virtual Ruler is active:
 * allows dragging straight lines snapped precisely to either edge of the ruler
 * and emits genuine Jetpack Ink [Stroke] objects into the note's Undo/Redo stack.
 */
@Composable
fun RulerEdgeSnapDrawer(
  ruler: RulerState,
  currentBrush: InkBrush,
  onStrokeFinished: (Stroke) -> Unit,
  modifier: Modifier = Modifier,
) {
  var snapStart by remember { mutableStateOf<Offset?>(null) }
  var snapEnd by remember { mutableStateOf<Offset?>(null) }
  var lockedSign by remember { mutableStateOf(1f) }
  val curRuler by rememberUpdatedState(ruler)
  val curBrush by rememberUpdatedState(currentBrush)
  val curOnFinish by rememberUpdatedState(onStrokeFinished)

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .pointerInput(Unit) {
          detectDragGestures(
            onDragStart = { pos ->
              val snapped = curRuler.snapToEdge(pos, snapMarginPx = 68f)
              if (snapped != null) {
                lockedSign = curRuler.edgeSignFor(pos)
                snapStart = snapped
                snapEnd = snapped
              }
            },
            onDrag = { change, _ ->
              val s = snapStart ?: return@detectDragGestures
              snapEnd = curRuler.projectOntoLockedEdge(change.position, lockedSign)
              change.consume()
            },
            onDragEnd = {
              val s = snapStart
              val e = snapEnd
              snapStart = null
              snapEnd = null
              if (s != null && e != null && (e - s).getDistance() > 8f) {
                val stroke = buildStraightInkStroke(s, e, curBrush)
                if (stroke != null) curOnFinish(stroke)
              }
            },
            onDragCancel = {
              snapStart = null
              snapEnd = null
            },
          )
        },
  ) {
    val s = snapStart
    val e = snapEnd
    if (s != null && e != null) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        drawLine(
          color = Color(curBrush.colorLong),
          start = s,
          end = e,
          strokeWidth = curBrush.size.coerceAtLeast(2f),
          cap = StrokeCap.Round,
        )
      }
    }
  }
}

internal fun buildStraightInkStroke(start: Offset, end: Offset, brush: InkBrush): Stroke? {
  return runCatching {
    val batch = MutableStrokeInputBatch()
    val steps = 16
    for (i in 0..steps) {
      val frac = i.toFloat() / steps.toFloat()
      val x = start.x + (end.x - start.x) * frac
      val y = start.y + (end.y - start.y) * frac
      batch.add(InputToolType.STYLUS, x, y, i * 16L)
    }
    Stroke(brush = brush, inputs = batch)
  }.getOrNull()
}

internal fun strokeBounds(stroke: Stroke): Rect? {
  val count = stroke.inputs.size
  if (count <= 0) return null
  val scratch = StrokeInput()
  var minX = Float.POSITIVE_INFINITY
  var minY = Float.POSITIVE_INFINITY
  var maxX = Float.NEGATIVE_INFINITY
  var maxY = Float.NEGATIVE_INFINITY
  for (i in 0 until count) {
    stroke.inputs.populate(i, scratch)
    if (scratch.x < minX) minX = scratch.x
    if (scratch.y < minY) minY = scratch.y
    if (scratch.x > maxX) maxX = scratch.x
    if (scratch.y > maxY) maxY = scratch.y
  }
  return if (minX.isFinite() && minY.isFinite()) Rect(minX, minY, maxX, maxY) else null
}

internal fun transformInkStroke(
  stroke: Stroke,
  dx: Float,
  dy: Float,
  pivotX: Float = 0f,
  pivotY: Float = 0f,
  scale: Float = 1f,
): Stroke? = runCatching {
  val scratch = StrokeInput()
  val batch = MutableStrokeInputBatch()
  for (i in 0 until stroke.inputs.size) {
    stroke.inputs.populate(i, scratch)
    val nx = pivotX + (scratch.x - pivotX) * scale + dx
    val ny = pivotY + (scratch.y - pivotY) * scale + dy
    batch.add(scratch.toolType, nx, ny, scratch.elapsedTimeMillis)
  }
  val newSize = (stroke.brush.size * scale).coerceIn(0.8f, 48f)
  val newBrush = stroke.brush.copy(size = newSize)
  Stroke(brush = newBrush, inputs = batch)
}.getOrNull()

internal fun recolorInkStroke(stroke: Stroke, hexColor: String): Stroke {
  val newColor = parseHexColor(hexColor)
  val newBrush = InkBrush.createWithComposeColor(
    family = stroke.brush.family,
    color = newColor.copy(alpha = stroke.brush.composeColor.alpha),
    size = stroke.brush.size,
    epsilon = stroke.brush.epsilon,
  )
  return Stroke(brush = newBrush, inputs = stroke.inputs)
}

// ─────────────────────────────────────────────────────────────────────────────
// 2. Unified Selection Tool (Freehand Lasso, Box, Polygon, Tap) + Actions
// ─────────────────────────────────────────────────────────────────────────────

enum class SelectionMode(
  val displayName: String,
  val shortLabel: String,
) {
  FREEHAND("Freehand Lasso", "Freehand"),
  RECTANGLE("Rectangle Select", "Box"),
  POLYGON("Polygon Select", "Polygon"),
  TAP("Tap Select", "Tap"),
}

data class LassoSelectionState(
  val strokeIndices: Set<Int> = emptySet(),
  val shapeIds: Set<String> = emptySet(),
  val textBoxIds: Set<String> = emptySet(),
  val imageIds: Set<String> = emptySet(),
  val tableIds: Set<String> = emptySet(),
  val bounds: Rect? = null,
) {
  val isEmpty: Boolean
    get() = strokeIndices.isEmpty() && shapeIds.isEmpty() && textBoxIds.isEmpty() && imageIds.isEmpty() && tableIds.isEmpty()

  val hasSelectionOrBounds: Boolean
    get() = !isEmpty || bounds != null

  val totalCount: Int
    get() = strokeIndices.size + shapeIds.size + textBoxIds.size + imageIds.size + tableIds.size
}

fun pointInPolygon(point: Offset, polygon: List<Offset>): Boolean {
  if (polygon.size < 3) return false
  var inside = false
  var j = polygon.lastIndex
  for (i in polygon.indices) {
    val xi = polygon[i].x
    val yi = polygon[i].y
    val xj = polygon[j].x
    val yj = polygon[j].y
    val intersects = ((yi > point.y) != (yj > point.y)) &&
      (point.x < (xj - xi) * (point.y - yi) / ((yj - yi).takeIf { abs(it) > 0.0001f } ?: 0.0001f) + xi)
    if (intersects) inside = !inside
    j = i
  }
  return inside
}

internal fun strokeIntersectsPolygon(stroke: Stroke, polygon: List<Offset>): Boolean {
  if (polygon.size < 3) return false
  val count = stroke.inputs.size
  if (count <= 0) return false
  val scratch = StrokeInput()
  val step = (count / 24).coerceAtLeast(1)
  var i = 0
  while (i < count) {
    stroke.inputs.populate(i, scratch)
    if (pointInPolygon(Offset(scratch.x, scratch.y), polygon)) return true
    i += step
  }
  stroke.inputs.populate(count - 1, scratch)
  return pointInPolygon(Offset(scratch.x, scratch.y), polygon)
}

internal fun distanceToStroke(point: Offset, stroke: Stroke): Float {
  val count = stroke.inputs.size
  if (count <= 0) return Float.POSITIVE_INFINITY
  val scratch = StrokeInput()
  stroke.inputs.populate(0, scratch)
  var prevX = scratch.x
  var prevY = scratch.y
  if (count == 1) return hypot(point.x - prevX, point.y - prevY)
  var best = Float.POSITIVE_INFINITY
  for (i in 1 until count) {
    stroke.inputs.populate(i, scratch)
    val d = distancePointToSegment(point.x, point.y, prevX, prevY, scratch.x, scratch.y)
    if (d < best) best = d
    prevX = scratch.x
    prevY = scratch.y
  }
  return best
}

private fun distancePointToSegment(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
  val dx = bx - ax
  val dy = by - ay
  val lenSq = dx * dx + dy * dy
  if (lenSq < 1e-4f) return hypot(px - ax, py - ay)
  val t = (((px - ax) * dx + (py - ay) * dy) / lenSq).coerceIn(0f, 1f)
  val projX = ax + t * dx
  val projY = ay + t * dy
  return hypot(px - projX, py - projY)
}

internal fun rotateInkStroke(
  stroke: Stroke,
  pivotX: Float,
  pivotY: Float,
  deltaRadians: Float,
): Stroke? = runCatching {
  val count = stroke.inputs.size
  if (count <= 0) return stroke
  val cosA = cos(deltaRadians)
  val sinA = sin(deltaRadians)
  val scratch = StrokeInput()
  val batch = MutableStrokeInputBatch()
  for (i in 0 until count) {
    stroke.inputs.populate(i, scratch)
    val rx = scratch.x - pivotX
    val ry = scratch.y - pivotY
    val nx = pivotX + rx * cosA - ry * sinA
    val ny = pivotY + rx * sinA + ry * cosA
    batch.add(scratch.toolType, nx, ny, scratch.elapsedTimeMillis)
  }
  Stroke(brush = stroke.brush, inputs = batch)
}.getOrNull()

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LassoSelectionOverlay(
  selection: LassoSelectionState,
  selectionMode: SelectionMode = SelectionMode.FREEHAND,
  isTapMultiSelect: Boolean = false,
  paperTemplate: PaperTemplate = PaperTemplate.BLANK,
  snapToGridEnabled: Boolean = false,
  angleSnapEnabled: Boolean = false,
  onLassoLoopComplete: (List<Offset>) -> Unit,
  onRectSelectComplete: (Rect) -> Unit = { rect ->
    onLassoLoopComplete(
      listOf(
        Offset(rect.left, rect.top),
        Offset(rect.right, rect.top),
        Offset(rect.right, rect.bottom),
        Offset(rect.left, rect.bottom),
      )
    )
  },
  onTapSelect: (Offset, Boolean) -> Unit = { _, _ -> },
  onMoveSelection: (dx: Float, dy: Float, commit: Boolean) -> Unit,
  onResizeSelection: (scaleFactor: Float, commit: Boolean) -> Unit,
  onRotateSelection: (deltaDegrees: Float, commit: Boolean) -> Unit = { _, _ -> },
  onDuplicateSelection: () -> Unit,
  onRecolorSelection: (String) -> Unit,
  onDeleteSelection: () -> Unit,
  onClearSelection: () -> Unit,
  onAskCircleAi: () -> Unit = {},
  onConvertToText: () -> Unit = {},
  onSaveAsImage: () -> Unit = {},
  onStyleSelectedShape: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  var loopPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
  var rectStart by remember { mutableStateOf<Offset?>(null) }
  var rectCurrent by remember { mutableStateOf<Offset?>(null) }
  var polygonPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
  var showColorRow by remember { mutableStateOf(false) }
  var dragAccum by remember { mutableStateOf(Offset.Zero) }
  var lastRotateAngle by remember { mutableFloatStateOf(0f) }
  var cumulativeRotateDeg by remember { mutableFloatStateOf(0f) }
  var activeSnapGuide by remember { mutableStateOf<CanvasSelectionSnapHelper.SnapGuide?>(null) }
  var tooltipHint by remember { mutableStateOf<String?>(null) }
  var tooltipNonce by remember { mutableLongStateOf(0L) }

  val density = LocalDensity.current
  val haptics = LocalHapticFeedback.current
  val isDark = LocalNoteAiVisuals.current.isDark
  val gridSpec = remember(paperTemplate, density, snapToGridEnabled) {
    if (snapToGridEnabled) CanvasSelectionSnapHelper.gridSpecFor(paperTemplate, density) else null
  }

  val curOnLoop by rememberUpdatedState(onLassoLoopComplete)
  val curOnRect by rememberUpdatedState(onRectSelectComplete)
  val curOnTap by rememberUpdatedState(onTapSelect)
  val curMultiSelect by rememberUpdatedState(isTapMultiSelect)
  val curGridSpec by rememberUpdatedState(gridSpec)
  val curAngleSnap by rememberUpdatedState(angleSnapEnabled)

  // High-contrast dashed border backing tuned for both Light paper and Dark glass themes
  val contrastBackingColor = if (isDark) Color.White.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.30f)
  val primaryCyan = Color(0xFF06B6D4)
  val brightCyan = Color(0xFF22D3EE)
  val violet = Color(0xFF8B5CF6)
  val selectionGradient = remember(isDark) {
    if (isDark) Brush.horizontalGradient(listOf(brightCyan, violet))
    else Brush.horizontalGradient(listOf(Color(0xFF0284C7), Color(0xFF7C3AED)))
  }

  // Clear in-progress draft when switching selection modes
  LaunchedEffect(selectionMode) {
    loopPoints = emptyList()
    rectStart = null
    rectCurrent = null
    polygonPoints = emptyList()
    activeSnapGuide = null
    showColorRow = false
  }

  LaunchedEffect(tooltipNonce) {
    if (tooltipHint != null) {
      kotlinx.coroutines.delay(1500L)
      tooltipHint = null
    }
  }

  val closeVertexRadiusPx = with(density) { 30.dp.toPx() }

  Box(modifier = modifier.fillMaxSize()) {
    // Primary selection gesture capture surface matching the active mode
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .testTag("lasso_overlay")
          .pointerInput(selectionMode, selection.isEmpty, isTapMultiSelect) {
            when (selectionMode) {
              SelectionMode.FREEHAND -> {
                detectDragGestures(
                  onDragStart = { pos ->
                    showColorRow = false
                    if (!selection.isEmpty && selection.bounds?.contains(pos) == false) {
                      onClearSelection()
                    }
                    loopPoints = listOf(pos)
                  },
                  onDrag = { change, _ ->
                    loopPoints = loopPoints + change.position
                    change.consume()
                  },
                  onDragEnd = {
                    val pts = loopPoints
                    loopPoints = emptyList()
                    if (pts.size >= 4) curOnLoop(pts)
                  },
                  onDragCancel = { loopPoints = emptyList() },
                )
              }

              SelectionMode.RECTANGLE -> {
                detectDragGestures(
                  onDragStart = { pos ->
                    showColorRow = false
                    if (!selection.isEmpty && selection.bounds?.contains(pos) == false) {
                      onClearSelection()
                    }
                    val (snappedStart, guide) = CanvasSelectionSnapHelper.snapPointToGrid(pos, curGridSpec)
                    activeSnapGuide = guide
                    rectStart = snappedStart
                    rectCurrent = snappedStart
                  },
                  onDrag = { change, _ ->
                    val (snappedEnd, guide) = CanvasSelectionSnapHelper.snapPointToGrid(change.position, curGridSpec)
                    activeSnapGuide = guide
                    rectCurrent = snappedEnd
                    change.consume()
                  },
                  onDragEnd = {
                    val s = rectStart
                    val e = rectCurrent
                    rectStart = null
                    rectCurrent = null
                    activeSnapGuide = null
                    if (s != null && e != null) {
                      val left = min(s.x, e.x)
                      val top = min(s.y, e.y)
                      val right = max(s.x, e.x)
                      val bottom = max(s.y, e.y)
                      if (right - left >= 12f || bottom - top >= 12f) {
                        curOnRect(Rect(left, top, right, bottom))
                      }
                    }
                  },
                  onDragCancel = {
                    rectStart = null
                    rectCurrent = null
                    activeSnapGuide = null
                  },
                )
              }

              SelectionMode.POLYGON -> {
                detectTapGestures { pos ->
                  showColorRow = false
                  if (polygonPoints.isEmpty() && !selection.isEmpty && selection.bounds?.contains(pos) == false) {
                    onClearSelection()
                  }
                  if (polygonPoints.size >= 3) {
                    val first = polygonPoints.first()
                    if (hypot(pos.x - first.x, pos.y - first.y) <= closeVertexRadiusPx) {
                      val closed = polygonPoints
                      polygonPoints = emptyList()
                      activeSnapGuide = null
                      haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      curOnLoop(closed)
                      return@detectTapGestures
                    }
                  }
                  var nextPoint = pos
                  var guide: CanvasSelectionSnapHelper.SnapGuide? = null
                  if (curAngleSnap && polygonPoints.isNotEmpty()) {
                    val (anglePt, snappedDeg) = CanvasSelectionSnapHelper.snapEdgeAngle(polygonPoints.last(), nextPoint)
                    if (snappedDeg != null) {
                      nextPoint = anglePt
                      guide = CanvasSelectionSnapHelper.SnapGuide(angleDegLabel = snappedDeg)
                    }
                  }
                  if (curGridSpec != null) {
                    val (gridPt, gridGuide) = CanvasSelectionSnapHelper.snapPointToGrid(nextPoint, curGridSpec)
                    if (gridGuide != null) {
                      nextPoint = gridPt
                      guide = CanvasSelectionSnapHelper.SnapGuide(
                        verticalX = gridGuide.verticalX,
                        horizontalY = gridGuide.horizontalY,
                        angleDegLabel = guide?.angleDegLabel,
                      )
                    }
                  }
                  activeSnapGuide = guide
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  polygonPoints = polygonPoints + nextPoint
                }
              }

              SelectionMode.TAP -> {
                // Single-tap selects individual item immediately; dragging draws a quick selection box fallback
                awaitEachGesture {
                  val down = awaitFirstDown(requireUnconsumed = false)
                  showColorRow = false
                  val startPos = down.position
                  var lastPos = startPos
                  var isDragging = false
                  while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                      change.consume()
                      break
                    }
                    val moveDist = hypot(change.position.x - startPos.x, change.position.y - startPos.y)
                    if (!isDragging && moveDist > 18f) {
                      isDragging = true
                      if (!selection.isEmpty && !curMultiSelect && selection.bounds?.contains(startPos) == false) {
                        onClearSelection()
                      }
                      rectStart = startPos
                    }
                    if (isDragging) {
                      lastPos = change.position
                      rectCurrent = lastPos
                      change.consume()
                    }
                  }
                  if (isDragging) {
                    val left = min(startPos.x, lastPos.x)
                    val top = min(startPos.y, lastPos.y)
                    val right = max(startPos.x, lastPos.x)
                    val bottom = max(startPos.y, lastPos.y)
                    rectStart = null
                    rectCurrent = null
                    if (right - left >= 16f || bottom - top >= 16f) {
                      curOnRect(Rect(left, top, right, bottom))
                    }
                  } else {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    curOnTap(startPos, curMultiSelect)
                  }
                }
              }
            }
          },
    )

    // 1. Freehand Lasso preview path
    if (loopPoints.size >= 2) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val path = Path().apply {
          moveTo(loopPoints.first().x, loopPoints.first().y)
          loopPoints.drop(1).forEach { lineTo(it.x, it.y) }
          close()
        }
        drawPath(path, color = brightCyan.copy(alpha = if (isDark) 0.14f else 0.11f))
        drawPath(
          path,
          color = contrastBackingColor,
          style = DrawStroke(width = 4.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 10f))),
        )
        drawPath(
          path,
          brush = selectionGradient,
          style = DrawStroke(width = 2.4.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 10f))),
        )
      }
    }

    // 2. Rectangle / Box Select sharp-edged preview with corner handles
    val rStart = rectStart
    val rEnd = rectCurrent
    if (rStart != null && rEnd != null) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val left = min(rStart.x, rEnd.x)
        val top = min(rStart.y, rEnd.y)
        val width = abs(rEnd.x - rStart.x)
        val height = abs(rEnd.y - rStart.y)
        val topLeft = Offset(left, top)
        val rectSize = Size(width, height)
        drawRect(color = primaryCyan.copy(alpha = if (isDark) 0.14f else 0.10f), topLeft = topLeft, size = rectSize)
        drawRect(
          color = contrastBackingColor,
          topLeft = topLeft,
          size = rectSize,
          style = DrawStroke(width = 4.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f))),
        )
        drawRect(
          brush = selectionGradient,
          topLeft = topLeft,
          size = rectSize,
          style = DrawStroke(width = 2.2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 8f))),
        )
        // Sharp corner handles
        val handleR = 4.5.dp.toPx()
        listOf(
          Offset(left, top),
          Offset(left + width, top),
          Offset(left, top + height),
          Offset(left + width, top + height),
        ).forEach { corner ->
          drawCircle(color = Color.White, radius = handleR + 1.5.dp.toPx(), center = corner)
          drawCircle(color = primaryCyan, radius = handleR, center = corner)
        }
      }
    }

    // 3. Polygon Select (Sharp Corner) vertices + straight preview lines
    if (polygonPoints.isNotEmpty()) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        if (polygonPoints.size >= 2) {
          val path = Path().apply {
            moveTo(polygonPoints.first().x, polygonPoints.first().y)
            polygonPoints.drop(1).forEach { lineTo(it.x, it.y) }
            if (polygonPoints.size >= 3) close()
          }
          if (polygonPoints.size >= 3) {
            drawPath(path, color = primaryCyan.copy(alpha = if (isDark) 0.13f else 0.09f))
          }
          // Solid straight edges between placed vertices
          for (i in 0 until polygonPoints.size - 1) {
            drawLine(
              color = contrastBackingColor,
              start = polygonPoints[i],
              end = polygonPoints[i + 1],
              strokeWidth = 4.dp.toPx(),
              cap = StrokeCap.Round,
            )
            drawLine(
              brush = selectionGradient,
              start = polygonPoints[i],
              end = polygonPoints[i + 1],
              strokeWidth = 2.4.dp.toPx(),
              cap = StrokeCap.Round,
            )
          }
          // Dashed closing line from last vertex back to first
          if (polygonPoints.size >= 3) {
            drawLine(
              color = brightCyan.copy(alpha = 0.85f),
              start = polygonPoints.last(),
              end = polygonPoints.first(),
              strokeWidth = 2.dp.toPx(),
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
            )
          }
        }
        // Crisp corner vertex nodes
        polygonPoints.forEachIndexed { idx, pt ->
          val isFirst = idx == 0
          val outerR = if (isFirst && polygonPoints.size >= 3) 9.dp.toPx() else 5.5.dp.toPx()
          if (isFirst && polygonPoints.size >= 3) {
            drawCircle(color = brightCyan.copy(alpha = 0.28f), radius = 16.dp.toPx(), center = pt)
          }
          drawCircle(color = Color.White, radius = outerR, center = pt)
          drawCircle(
            color = if (isFirst) Color(0xFF0EA5E9) else violet,
            radius = (outerR - 2.dp.toPx()).coerceAtLeast(2.dp.toPx()),
            center = pt,
          )
        }
      }

      // Compact Polygon Controls Pill (Undo Point, Close, Clear)
      Surface(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 74.dp)
          .testTag("polygon_controls_pill"),
        shape = RoundedCornerShape(50),
        color = if (isDark) Color(0xFF0B1325).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, selectionGradient),
        shadowElevation = 10.dp,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
          Text(
            text = "${polygonPoints.size} pts",
            color = if (isDark) Color(0xFF67E8F9) else Color(0xFF0284C7),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 6.dp, end = 4.dp),
          )
          IconButton(
            onClick = {
              polygonPoints = polygonPoints.dropLast(1)
            },
            modifier = Modifier.testTag("polygon_undo_point_btn"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.Undo,
              contentDescription = "Undo Point",
              tint = if (isDark) Color.White else Color(0xFF0F172A),
              modifier = Modifier.size(18.dp),
            )
          }
          if (polygonPoints.size >= 3) {
            Surface(
              shape = RoundedCornerShape(50),
              color = Color.Transparent,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(Color(0xFF0EA5E9), violet)))
                .clickable {
                  val closed = polygonPoints
                  polygonPoints = emptyList()
                  curOnLoop(closed)
                }
                .testTag("polygon_close_btn"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Check,
                  contentDescription = null,
                  tint = Color.White,
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text = "Close",
                  color = Color.White,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
          IconButton(
            onClick = { polygonPoints = emptyList() },
            modifier = Modifier.testTag("polygon_clear_btn"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Close,
              contentDescription = "Clear polygon",
              tint = if (isDark) Color.White.copy(alpha = 0.78f) else Color(0xFF475569),
              modifier = Modifier.size(17.dp),
            )
          }
        }
      }
    }

    // Snap to Grid / Angle Snap subtle cyan guide lines & readout pill
    val guide = activeSnapGuide
    if (guide != null && guide.hasAny) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
        guide.verticalX?.let { vx ->
          drawLine(
            color = brightCyan.copy(alpha = 0.72f),
            start = Offset(vx, 0f),
            end = Offset(vx, size.height),
            strokeWidth = 1.4.dp.toPx(),
            pathEffect = dash,
          )
        }
        guide.horizontalY?.let { hy ->
          drawLine(
            color = brightCyan.copy(alpha = 0.72f),
            start = Offset(0f, hy),
            end = Offset(size.width, hy),
            strokeWidth = 1.4.dp.toPx(),
            pathEffect = dash,
          )
        }
      }
      guide.angleDegLabel?.let { deg ->
        Surface(
          modifier = Modifier.align(Alignment.TopEnd).padding(top = 78.dp, end = 16.dp),
          shape = RoundedCornerShape(50),
          color = Color(0xFF0B1325).copy(alpha = 0.92f),
          border = BorderStroke(1.dp, brightCyan.copy(alpha = 0.7f)),
          shadowElevation = 6.dp,
        ) {
          Text(
            text = "Snap $deg°",
            color = Color(0xFF67E8F9),
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
          )
        }
      }
    }

    // Active selection dashed bounding box & floating action bar (shared by ALL 4 modes)
    val b = selection.bounds
    if (selection.hasSelectionOrBounds && b != null) {
      val pad = 14f
      val boxLeft = b.left - pad + dragAccum.x
      val boxTop = b.top - pad + dragAccum.y
      val boxW = (b.width + pad * 2f).coerceAtLeast(80f)
      val boxH = (b.height + pad * 2f).coerceAtLeast(64f)
      val centerX = boxLeft + boxW / 2f
      val centerY = boxTop + boxH / 2f

      Canvas(modifier = Modifier.fillMaxSize()) {
        val topLeft = Offset(boxLeft, boxTop)
        val rectSize = Size(boxW, boxH)
        drawRect(
          color = primaryCyan.copy(alpha = if (isDark) 0.10f else 0.08f),
          topLeft = topLeft,
          size = rectSize,
        )
        // Contrast halo stroke for high visibility in both Light & Dark themes
        drawRect(
          color = contrastBackingColor,
          topLeft = topLeft,
          size = rectSize,
          style = DrawStroke(width = 3.8.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 9f))),
        )
        drawRect(
          brush = selectionGradient,
          topLeft = topLeft,
          size = rectSize,
          style = DrawStroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 9f))),
        )
        // Subtle sharp corner brackets
        val handleR = 4.dp.toPx()
        listOf(
          Offset(boxLeft, boxTop),
          Offset(boxLeft + boxW, boxTop),
          Offset(boxLeft, boxTop + boxH),
        ).forEach { corner ->
          drawCircle(color = Color.White, radius = handleR + 1.2.dp.toPx(), center = corner)
          drawCircle(color = primaryCyan, radius = handleR, center = corner)
        }
        // Thin stem connecting top-center to rotate knob
        if (!selection.isEmpty) {
          drawLine(
            color = brightCyan,
            start = Offset(centerX, boxTop),
            end = Offset(centerX, boxTop - 24.dp.toPx()),
            strokeWidth = 1.6.dp.toPx(),
          )
        }
      }

      // Draggable selection interior (Move)
      Box(
        modifier =
          Modifier
            .offset { IntOffset(boxLeft.roundToInt(), boxTop.roundToInt()) }
            .size(width = with(density) { boxW.toDp() }, height = with(density) { boxH.toDp() })
            .pointerInput(selection, snapToGridEnabled, paperTemplate) {
              detectDragGestures(
                onDragStart = {
                  dragAccum = Offset.Zero
                  activeSnapGuide = null
                },
                onDrag = { change, drag ->
                  change.consume()
                  dragAccum += drag
                  val liveRect = Rect(boxLeft, boxTop, boxLeft + boxW, boxTop + boxH)
                  val (_, g) = CanvasSelectionSnapHelper.snapRectDeltaToGrid(liveRect, curGridSpec)
                  activeSnapGuide = g
                  onMoveSelection(drag.x, drag.y, false)
                },
                onDragEnd = {
                  val liveRect = Rect(boxLeft, boxTop, boxLeft + boxW, boxTop + boxH)
                  val (snapDelta, _) = CanvasSelectionSnapHelper.snapRectDeltaToGrid(liveRect, curGridSpec)
                  if (snapDelta != Offset.Zero) {
                    onMoveSelection(snapDelta.x, snapDelta.y, false)
                  }
                  dragAccum = Offset.Zero
                  activeSnapGuide = null
                  onMoveSelection(0f, 0f, true)
                },
                onDragCancel = {
                  dragAccum = Offset.Zero
                  activeSnapGuide = null
                },
              )
            },
      ) {
        // Bottom-right Resize handle
        Box(
          modifier =
            Modifier
              .align(Alignment.BottomEnd)
              .offset(x = 8.dp, y = 8.dp)
              .minimumInteractiveComponentSize()
              .size(26.dp)
              .clip(CircleShape)
              .background(violet)
              .border(2.dp, Color.White, CircleShape)
              .semantics { contentDescription = "Resize selection" }
              .pointerInput(selection) {
                detectDragGestures(
                  onDrag = { change, drag ->
                    change.consume()
                    val delta = (drag.x + drag.y) / (boxW + boxH).coerceAtLeast(160f)
                    val factor = (1f + delta * 1.4f).coerceIn(0.82f, 1.22f)
                    onResizeSelection(factor, false)
                  },
                  onDragEnd = { onResizeSelection(1f, true) },
                )
              }
              .testTag("lasso_resize_handle"),
        )
      }

      // Top-center Rotate handle
      if (!selection.isEmpty) {
        val rotOffsetPx = with(density) { 42.dp.toPx() }
        val knobSizePx = with(density) { 48.dp.toPx() }
        Box(
          modifier =
            Modifier
              .offset {
                IntOffset(
                  (centerX - knobSizePx / 2f).roundToInt(),
                  (boxTop - rotOffsetPx).roundToInt(),
                )
              }
              .size(48.dp)
              .semantics { contentDescription = "Rotate selection" }
              .pointerInput(selection.totalCount, centerX, centerY, angleSnapEnabled) {
                detectDragGestures(
                  onDragStart = { startOffset ->
                    val absX = (centerX - knobSizePx / 2f) + startOffset.x
                    val absY = (boxTop - rotOffsetPx) + startOffset.y
                    lastRotateAngle = atan2(absY - centerY, absX - centerX)
                    cumulativeRotateDeg = 0f
                  },
                  onDrag = { change, _ ->
                    change.consume()
                    val absX = (centerX - knobSizePx / 2f) + change.position.x
                    val absY = (boxTop - rotOffsetPx) + change.position.y
                    val currentAngle = atan2(absY - centerY, absX - centerX)
                    val deltaRad = currentAngle - lastRotateAngle
                    lastRotateAngle = currentAngle
                    val rawDeltaDeg = (deltaRad * (180.0 / PI)).toFloat()
                    if (rawDeltaDeg.isFinite() && abs(rawDeltaDeg) < 45f) {
                      val prevCumulative = cumulativeRotateDeg
                      cumulativeRotateDeg += rawDeltaDeg
                      if (curAngleSnap) {
                        val (snappedTotal, label) = CanvasSelectionSnapHelper.snapRotationAngle(cumulativeRotateDeg)
                        if (label != null) {
                          activeSnapGuide = CanvasSelectionSnapHelper.SnapGuide(angleDegLabel = label)
                          onRotateSelection(snappedTotal - prevCumulative, false)
                          cumulativeRotateDeg = snappedTotal
                        } else {
                          activeSnapGuide = null
                          onRotateSelection(rawDeltaDeg, false)
                        }
                      } else {
                        onRotateSelection(rawDeltaDeg, false)
                      }
                    }
                  },
                  onDragEnd = {
                    activeSnapGuide = null
                    onRotateSelection(0f, true)
                  },
                  onDragCancel = {
                    activeSnapGuide = null
                  },
                )
              }
              .testTag("lasso_rotate_handle"),
          contentAlignment = Alignment.Center,
        ) {
          Surface(
            modifier = Modifier.size(26.dp),
            shape = CircleShape,
            color = Color(0xFF0EA5E9),
            border = BorderStroke(1.8.dp, Color.White),
            shadowElevation = 6.dp,
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Rounded.RotateRight,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(15.dp),
              )
            }
          }
        }
      }

      // Floating Action Menu above bounding box (positioned above rotate knob when present)
      val menuLift = if (!selection.isEmpty) 96.dp else 64.dp
      val menuY = (boxTop - with(density) { menuLift.toPx() }).roundToInt().coerceAtLeast(110)
      val menuX = boxLeft.roundToInt().coerceAtLeast(12)
      Column(
        modifier = Modifier.offset { IntOffset(menuX, menuY) },
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        if (tooltipHint != null) {
          Surface(
            shape = RoundedCornerShape(50),
            color = Color(0xFF0B1325).copy(alpha = 0.94f),
            border = BorderStroke(1.dp, brightCyan.copy(alpha = 0.55f)),
            shadowElevation = 6.dp,
          ) {
            Text(
              text = tooltipHint ?: "",
              color = Color.White,
              fontSize = 11.sp,
              fontWeight = FontWeight.SemiBold,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }
        Surface(
          shape = RoundedCornerShape(18.dp),
          color = Color(0xFF0F172A).copy(alpha = 0.95f),
          border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(brightCyan.copy(alpha = 0.65f), violet.copy(alpha = 0.65f)))),
          shadowElevation = 10.dp,
        ) {
          if (showColorRow) {
            Row(
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ProShapeColorPresets.forEach { hex ->
                Box(
                  modifier =
                    Modifier
                      .minimumInteractiveComponentSize()
                      .size(24.dp)
                      .clip(CircleShape)
                      .background(parseHexColor(hex))
                      .border(1.5.dp, Color.White, CircleShape)
                      .clickable {
                        showColorRow = false
                        onRecolorSelection(hex)
                      },
                )
              }
              IconButton(onClick = { showColorRow = false }) {
                Icon(Icons.Outlined.Close, contentDescription = "Close colors", tint = Color.White, modifier = Modifier.size(16.dp))
              }
            }
          } else {
            Row(
              modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 6.dp, vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "${selection.totalCount}",
                color = Color(0xFF67E8F9),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 6.dp, end = 4.dp),
              )
              // Glowing Circle AI pill (always shown on selected Ink, Shape, or PDF region)
              Surface(
                shape = RoundedCornerShape(50),
                color = Color.Transparent,
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .padding(horizontal = 4.dp)
                  .clip(RoundedCornerShape(50))
                  .background(Brush.horizontalGradient(listOf(Color(0xFF0EA5E9), violet)))
                  .combinedClickable(
                    onClick = onAskCircleAi,
                    onLongClick = {
                      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                      tooltipHint = "Circle AI • Ask NoteAI Assistant"
                      tooltipNonce++
                    },
                    onLongClickLabel = "Circle AI • Ask NoteAI Assistant",
                  )
                  .semantics { contentDescription = "Circle AI — Ask NoteAI Assistant" }
                  .testTag("lasso_circle_ai_btn"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.AutoAwesome,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                  )
                  Text(
                    text = "Circle AI",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                  )
                }
              }
              SelectionActionIcon(
                icon = Icons.Outlined.TextFields,
                label = "Convert to Text",
                tint = Color(0xFF67E8F9),
                onClick = onConvertToText,
                onLongPressHint = {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  tooltipHint = "Convert to Text"
                  tooltipNonce++
                },
                testTag = "lasso_convert_text_btn",
              )
              SelectionActionIcon(
                icon = Icons.Outlined.Image,
                label = "Save as Image",
                tint = Color(0xFFA78BFA),
                onClick = onSaveAsImage,
                onLongPressHint = {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  tooltipHint = "Save as Image"
                  tooltipNonce++
                },
                testTag = "lasso_save_image_btn",
              )
              if (!selection.isEmpty) {
                if (selection.shapeIds.isNotEmpty() && onStyleSelectedShape != null) {
                  SelectionActionIcon(
                    icon = Icons.Outlined.Tune,
                    label = "Style",
                    tint = Color(0xFF22D3EE),
                    onClick = onStyleSelectedShape,
                    onLongPressHint = {
                      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                      tooltipHint = "Style shape"
                      tooltipNonce++
                    },
                    testTag = "lasso_shape_style_btn",
                  )
                }
                SelectionActionIcon(
                  icon = Icons.Outlined.ContentCopy,
                  label = "Duplicate",
                  tint = Color.White,
                  onClick = onDuplicateSelection,
                  onLongPressHint = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    tooltipHint = "Duplicate"
                    tooltipNonce++
                  },
                  testTag = "lasso_duplicate_btn",
                )
                SelectionActionIcon(
                  icon = Icons.Outlined.Palette,
                  label = "Recolor",
                  tint = Color(0xFF67E8F9),
                  onClick = { showColorRow = true },
                  onLongPressHint = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    tooltipHint = "Recolor"
                    tooltipNonce++
                  },
                  testTag = "lasso_color_btn",
                )
                SelectionActionIcon(
                  icon = Icons.Outlined.DeleteOutline,
                  label = "Delete",
                  tint = Color(0xFFF87171),
                  onClick = onDeleteSelection,
                  onLongPressHint = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    tooltipHint = "Delete"
                    tooltipNonce++
                  },
                  testTag = "lasso_delete_btn",
                )
              }
              SelectionActionIcon(
                icon = Icons.Outlined.Close,
                label = "Deselect",
                tint = Color.White.copy(alpha = 0.8f),
                onClick = onClearSelection,
                onLongPressHint = {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  tooltipHint = "Deselect"
                  tooltipNonce++
                },
                testTag = "lasso_close_btn",
              )
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SelectionActionIcon(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  tint: Color,
  onClick: () -> Unit,
  onLongPressHint: () -> Unit,
  testTag: String,
) {
  Box(
    modifier = Modifier
      .size(48.dp)
      .clip(CircleShape)
      .combinedClickable(
        onClick = onClick,
        onLongClick = onLongPressHint,
        onLongClickLabel = label,
      )
      .semantics { contentDescription = label }
      .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = icon,
      contentDescription = null,
      tint = tint,
      modifier = Modifier.size(18.dp),
    )
  }
}

// ─────────────────────────────────────────────────────────────────────────────
// 3. Laser Pointer Tool (ephemeral ~1.5s glowing trail — never saved/undone!)
// ─────────────────────────────────────────────────────────────────────────────

private data class LaserPoint(val pos: Offset, val timeMs: Long)

@Composable
fun LaserPointerOverlay(
  laserColorHex: String = "#FF2D55",
  modifier: Modifier = Modifier,
) {
  val points = remember { mutableStateListOf<LaserPoint>() }
  var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
  val trailDurationMs = 1500L
  val laserColor = remember(laserColorHex) { parseHexColor(laserColorHex) }

  LaunchedEffect(points.size) {
    while (points.isNotEmpty()) {
      withFrameMillis {
        val t = System.currentTimeMillis()
        nowMs = t
        points.removeAll { t - it.timeMs > trailDurationMs }
      }
    }
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .testTag("laser_pointer_overlay")
        .pointerInput(Unit) {
          detectDragGestures(
            onDragStart = { pos ->
              val t = System.currentTimeMillis()
              nowMs = t
              points.add(LaserPoint(pos, t))
            },
            onDrag = { change, _ ->
              val t = System.currentTimeMillis()
              nowMs = t
              points.add(LaserPoint(change.position, t))
              change.consume()
            },
          )
        },
  ) {
    if (points.isNotEmpty()) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        for (i in 1 until points.size) {
          val a = points[i - 1]
          val b = points[i]
          val gap = b.timeMs - a.timeMs
          if (gap > 180L) continue
          val age = (nowMs - b.timeMs).coerceAtLeast(0L)
          val alpha = (1f - age.toFloat() / trailDurationMs.toFloat()).coerceIn(0f, 1f)
          if (alpha <= 0.01f) continue
          // Soft outer laser glow
          drawLine(
            color = laserColor.copy(alpha = alpha * 0.42f),
            start = a.pos,
            end = b.pos,
            strokeWidth = 14.dp.toPx() * alpha,
            cap = StrokeCap.Round,
          )
          // Bright inner laser beam
          drawLine(
            color = laserColor.copy(alpha = alpha * 0.9f),
            start = a.pos,
            end = b.pos,
            strokeWidth = 5.dp.toPx() * alpha,
            cap = StrokeCap.Round,
          )
          // White-hot core
          drawLine(
            color = Color.White.copy(alpha = alpha),
            start = a.pos,
            end = b.pos,
            strokeWidth = 2.dp.toPx() * alpha,
            cap = StrokeCap.Round,
          )
        }
        val tip = points.last()
        val tipAlpha = (1f - (nowMs - tip.timeMs).toFloat() / trailDurationMs.toFloat()).coerceIn(0f, 1f)
        if (tipAlpha > 0.05f) {
          drawCircle(color = laserColor.copy(alpha = tipAlpha * 0.45f), radius = 14.dp.toPx(), center = tip.pos)
          drawCircle(color = laserColor.copy(alpha = tipAlpha), radius = 6.dp.toPx(), center = tip.pos)
          drawCircle(color = Color.White.copy(alpha = tipAlpha), radius = 3.dp.toPx(), center = tip.pos)
        }
      }
    }
  }
}

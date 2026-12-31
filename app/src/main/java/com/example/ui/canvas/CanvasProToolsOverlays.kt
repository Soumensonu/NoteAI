package com.example.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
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
import com.example.ui.components.parseHexColor
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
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
// 2. Lasso Selection Tool (loop select, Move, Resize, Duplicate, Recolor, Delete)
// ─────────────────────────────────────────────────────────────────────────────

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

@Composable
fun LassoSelectionOverlay(
  selection: LassoSelectionState,
  onLassoLoopComplete: (List<Offset>) -> Unit,
  onMoveSelection: (dx: Float, dy: Float, commit: Boolean) -> Unit,
  onResizeSelection: (scaleFactor: Float, commit: Boolean) -> Unit,
  onDuplicateSelection: () -> Unit,
  onRecolorSelection: (String) -> Unit,
  onDeleteSelection: () -> Unit,
  onClearSelection: () -> Unit,
  onAskCircleAi: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var loopPoints by remember { mutableStateOf<List<Offset>>(emptyList()) }
  var showColorRow by remember { mutableStateOf(false) }
  var dragAccum by remember { mutableStateOf(Offset.Zero) }
  val density = LocalDensity.current

  val curOnLoop by rememberUpdatedState(onLassoLoopComplete)

  Box(modifier = modifier.fillMaxSize()) {
    // Freehand lasso loop drawer (active when nothing is selected OR dragging outside selection box)
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .testTag("lasso_overlay")
          .pointerInput(selection.isEmpty) {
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
          },
    )

    // Glowing dashed freehand loop path
    if (loopPoints.size >= 2) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val path = Path().apply {
          moveTo(loopPoints.first().x, loopPoints.first().y)
          loopPoints.drop(1).forEach { lineTo(it.x, it.y) }
          close()
        }
        drawPath(path, color = Color(0xFF22D3EE).copy(alpha = 0.14f))
        drawPath(
          path,
          brush = Brush.horizontalGradient(listOf(Color(0xFF22D3EE), Color(0xFF8B5CF6))),
          style = DrawStroke(width = 2.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 10f))),
        )
      }
    }

    // Active selection dashed bounding box & floating action pill (also supports PDF-only Circle AI bounds)
    val b = selection.bounds
    if (selection.hasSelectionOrBounds && b != null) {
      val pad = 14f
      val boxLeft = b.left - pad + dragAccum.x
      val boxTop = b.top - pad + dragAccum.y
      val boxW = (b.width + pad * 2f).coerceAtLeast(80f)
      val boxH = (b.height + pad * 2f).coerceAtLeast(64f)

      Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(
          color = Color(0xFF22D3EE).copy(alpha = 0.08f),
          topLeft = Offset(boxLeft, boxTop),
          size = Size(boxW, boxH),
        )
        drawRect(
          brush = Brush.horizontalGradient(listOf(Color(0xFF22D3EE), Color(0xFF8B5CF6))),
          topLeft = Offset(boxLeft, boxTop),
          size = Size(boxW, boxH),
          style = DrawStroke(width = 2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 9f))),
        )
      }

      // Draggable selection interior
      Box(
        modifier =
          Modifier
            .offset { IntOffset(boxLeft.roundToInt(), boxTop.roundToInt()) }
            .size(width = with(density) { boxW.toDp() }, height = with(density) { boxH.toDp() })
            .pointerInput(selection) {
              detectDragGestures(
                onDragStart = { dragAccum = Offset.Zero },
                onDrag = { change, drag ->
                  change.consume()
                  dragAccum += drag
                  onMoveSelection(drag.x, drag.y, false)
                },
                onDragEnd = {
                  dragAccum = Offset.Zero
                  onMoveSelection(0f, 0f, true)
                },
              )
            },
      ) {
        // Resize corner handle
        Box(
          modifier =
            Modifier
              .align(Alignment.BottomEnd)
              .offset(x = 8.dp, y = 8.dp)
              .minimumInteractiveComponentSize()
              .size(26.dp)
              .clip(CircleShape)
              .background(Color(0xFF8B5CF6))
              .border(2.dp, Color.White, CircleShape)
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

      // Floating Action Menu above bounding box
      val menuY = (boxTop - with(density) { 64.dp.toPx() }).roundToInt().coerceAtLeast(110)
      val menuX = boxLeft.roundToInt().coerceAtLeast(12)
      Surface(
        modifier = Modifier.offset { IntOffset(menuX, menuY) },
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0F172A).copy(alpha = 0.95f),
        border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(Color(0xFF22D3EE).copy(alpha = 0.6f), Color(0xFF8B5CF6).copy(alpha = 0.6f)))),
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
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "${selection.totalCount}",
              color = Color(0xFF67E8F9),
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(start = 6.dp, end = 4.dp),
            )
            // Glowing Circle AI pill (always shown on circled Ink or PDF region)
            Surface(
              shape = RoundedCornerShape(50),
              color = Color.Transparent,
              border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
              modifier = Modifier
                .padding(horizontal = 4.dp)
                .clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(Color(0xFF0EA5E9), Color(0xFF8B5CF6))))
                .clickable(onClick = onAskCircleAi)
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
            if (!selection.isEmpty) {
              IconButton(onClick = onDuplicateSelection, modifier = Modifier.testTag("lasso_duplicate_btn")) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplicate", tint = Color.White, modifier = Modifier.size(18.dp))
              }
              IconButton(onClick = { showColorRow = true }, modifier = Modifier.testTag("lasso_color_btn")) {
                Icon(Icons.Outlined.Palette, contentDescription = "Change color", tint = Color(0xFF67E8F9), modifier = Modifier.size(18.dp))
              }
              IconButton(onClick = onDeleteSelection, modifier = Modifier.testTag("lasso_delete_btn")) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete", tint = Color(0xFFF87171), modifier = Modifier.size(18.dp))
              }
            }
            IconButton(onClick = onClearSelection, modifier = Modifier.testTag("lasso_close_btn")) {
              Icon(Icons.Outlined.Close, contentDescription = "Deselect", tint = Color.White.copy(alpha = 0.8f), modifier = Modifier.size(16.dp))
            }
          }
        }
      }
    }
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

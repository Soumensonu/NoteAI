package com.example.ui.canvas

import android.graphics.Bitmap
import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import com.example.data.media.NoteVideoHelper
import com.example.data.model.CanvasShapeItem
import com.example.data.model.CanvasShapeKind
import com.example.data.model.CanvasTableItem
import com.example.data.model.CanvasVideoItem
import com.example.ui.components.parseHexColor
import com.example.ui.theme.LocalNoteAiVisuals
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

internal val ProShapeColorPresets = listOf(
  "#0F172A",
  "#0EA5E9",
  "#8B5CF6",
  "#10B981",
  "#F59E0B",
  "#EF4444",
)

private val TableBorderPresets = listOf(
  "#64748B" to "#E0F2FE",
  "#0EA5E9" to "#E0F2FE",
  "#8B5CF6" to "#EDE9FE",
  "#10B981" to "#D1FAE5",
  "#F59E0B" to "#FEF3C7",
)

/**
 * Shared vector shape renderer for both live drag previews and committed shapes.
 */
fun DrawScope.drawCanvasShape(shape: CanvasShapeItem) {
  with(CanvasInfographicShapes) {
    drawInfographicShape(shape)
  }
}

/**
 * Interactive drag-to-draw overlay when the Shape Tool is active.
 */
@Composable
fun ShapeDrawOverlay(
  shapeKind: CanvasShapeKind,
  strokeColorHex: String,
  strokeWidthDp: Float,
  isFilled: Boolean,
  existingShapes: List<CanvasShapeItem> = emptyList(),
  snapEnabled: Boolean = false,
  onCommitShape: (CanvasShapeItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  var dragStart by remember { mutableStateOf<Offset?>(null) }
  var dragCurrent by remember { mutableStateOf<Offset?>(null) }
  var snapAnchorHint by remember { mutableStateOf<Offset?>(null) }
  val currentKind by rememberUpdatedState(shapeKind)
  val currentColor by rememberUpdatedState(strokeColorHex)
  val currentWidth by rememberUpdatedState(strokeWidthDp)
  val currentFilled by rememberUpdatedState(isFilled)
  val currentShapes by rememberUpdatedState(existingShapes)
  val currentSnap by rememberUpdatedState(snapEnabled)
  val currentCommit by rememberUpdatedState(onCommitShape)

  fun maybeSnap(pos: Offset): Pair<Offset, Offset?> {
    if (!currentSnap) return pos to null
    val isConn = currentKind == CanvasShapeKind.LINE ||
      currentKind == CanvasShapeKind.ARROW ||
      currentKind == CanvasShapeKind.CURVED_CONNECTOR ||
      currentKind == CanvasShapeKind.DOTTED_CONNECTOR
    if (!isConn) return pos to null
    val snapped = CanvasInfographicShapes.snapConnectorEndpoint(pos, currentShapes)
    return (snapped ?: pos) to snapped
  }

  fun buildPreview(start: Offset, end: Offset): CanvasShapeItem {
    val left = min(start.x, end.x)
    val top = min(start.y, end.y)
    val w = abs(end.x - start.x).coerceAtLeast(16f)
    val h = abs(end.y - start.y).coerceAtLeast(16f)
    val base = CanvasInfographicShapes.defaultShapeForKind(
      kind = currentKind,
      strokeColorHex = currentColor,
      strokeWidthDp = currentWidth,
      legacyFilled = currentFilled,
    )
    return base.copy(
      x = left,
      y = top,
      width = w,
      height = h,
      reversedX = end.x < start.x,
      reversedY = end.y < start.y,
    )
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .testTag("shape_draw_overlay")
        .pointerInput(Unit) {
          detectDragGestures(
            onDragStart = { pos ->
              val (snapped, hint) = maybeSnap(pos)
              snapAnchorHint = hint
              dragStart = snapped
              dragCurrent = snapped
            },
            onDrag = { change, _ ->
              val (snapped, hint) = maybeSnap(change.position)
              snapAnchorHint = hint
              dragCurrent = snapped
              change.consume()
            },
            onDragEnd = {
              val s = dragStart
              val e = dragCurrent
              dragStart = null
              dragCurrent = null
              snapAnchorHint = null
              if (s != null && e != null && (abs(e.x - s.x) > 18f || abs(e.y - s.y) > 18f)) {
                currentCommit(buildPreview(s, e))
              }
            },
            onDragCancel = {
              dragStart = null
              dragCurrent = null
              snapAnchorHint = null
            },
          )
        },
  ) {
    val s = dragStart
    val e = dragCurrent
    if (s != null && e != null) {
      val preview = buildPreview(s, e)
      Canvas(modifier = Modifier.fillMaxSize()) {
        drawCanvasShape(preview)
        snapAnchorHint?.let { anchor ->
          drawCircle(color = Color(0xFF22D3EE).copy(alpha = 0.25f), radius = 16.dp.toPx(), center = anchor)
          drawCircle(color = Color(0xFF22D3EE), radius = 6.dp.toPx(), center = anchor)
        }
      }
    }
  }
}

/**
 * Renders committed shapes for a layer with selection, drag, corner resize, fill toggle, color cycle, and delete.
 */
@Composable
fun CanvasShapesOverlay(
  shapes: List<CanvasShapeItem>,
  layerOpacity: Float,
  isLayerLocked: Boolean,
  isInteractive: Boolean,
  selectedShapeId: String?,
  onSelectShape: (String?) -> Unit,
  onMoveResizeShape: (id: String, x: Float, y: Float, width: Float, height: Float, commitHistory: Boolean) -> Unit,
  onUpdateShapeStyle: (CanvasShapeItem) -> Unit,
  onOpenShapeStyle: (String) -> Unit = {},
  onSpawnChildNode: (parentId: String, direction: Int) -> Unit = { _, _ -> },
  onDuplicateShape: (String) -> Unit = {},
  onDeleteShape: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (shapes.isEmpty()) return
  val density = LocalDensity.current
  val isDarkTheme = LocalNoteAiVisuals.current.isDark
  val canInteract = isInteractive && !isLayerLocked
  var containerWidthPx by remember { mutableIntStateOf(0) }
  var containerHeightPx by remember { mutableIntStateOf(0) }

  Box(
    modifier = modifier
      .fillMaxSize()
      .alpha(layerOpacity)
      .onSizeChanged {
        containerWidthPx = it.width
        containerHeightPx = it.height
      },
  ) {
    // Draw all shapes in crisp vector Canvas
    Canvas(modifier = Modifier.fillMaxSize()) {
      shapes.forEach { shape ->
        drawCanvasShape(shape)
        if (canInteract && shape.id == selectedShapeId) {
          drawRect(
            color = Color(0xFF06B6D4),
            topLeft = Offset(shape.x - 8f, shape.y - 8f),
            size = Size(shape.width + 16f, shape.height + 16f),
            style = DrawStroke(
              width = 2.dp.toPx(),
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f)),
            ),
          )
        }
      }
    }

    // Centered label text overlays inside shapes (rendered in both Edit & View Mode)
    shapes.forEach { shape ->
      if (shape.labelText.isNotBlank() && shape.supportsLabel) {
        val labelColor = CanvasInfographicShapes.labelTextColorFor(shape, isDarkTheme)
        val lwDp = with(density) { (shape.width - 16f).coerceAtLeast(36f).toDp() }
        val lhDp = with(density) { (shape.height - 10f).coerceAtLeast(24f).toDp() }
        val topPad = if (shape.kind == CanvasShapeKind.CYLINDER_3D) {
          with(density) { (shape.height * 0.16f).toDp() }
        } else 0.dp
        Box(
          modifier = Modifier
            .offset { IntOffset((shape.x + 8f).roundToInt(), (shape.y + 5f).roundToInt()) }
            .size(width = lwDp, height = lhDp)
            .padding(top = topPad),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = shape.labelText,
            color = labelColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }

    // Accurate single-tap hit-testing across all shapes in topmost z-order
    // (connectors use segment/curve distance so empty bounding boxes never steal taps)
    if (canInteract) {
      val currentShapes by rememberUpdatedState(shapes)
      val currentSelectedId by rememberUpdatedState(selectedShapeId)
      Box(
        modifier = Modifier
          .fillMaxSize()
          .pointerInput(canInteract) {
            detectTapGestures(
              onTap = { pos ->
                val hit = currentShapes.lastOrNull { sh ->
                  CanvasInfographicShapes.isPointNearCanvasShape(pos.x, pos.y, sh, tolerance = 36f)
                }
                if (hit != null) {
                  onSelectShape(if (hit.id == currentSelectedId) null else hit.id)
                } else if (currentSelectedId != null) {
                  onSelectShape(null)
                }
              },
            )
          },
      )

      // Interactive drag, resize, Mind Map '+' handles, and floating bar for the selected shape
      val selectedShape = shapes.firstOrNull { it.id == selectedShapeId }
      if (selectedShape != null) {
        val shape = selectedShape
        var liveX by remember(shape.id, shape.x) { mutableFloatStateOf(shape.x) }
        var liveY by remember(shape.id, shape.y) { mutableFloatStateOf(shape.y) }
        var liveW by remember(shape.id, shape.width) { mutableFloatStateOf(shape.width) }
        var liveH by remember(shape.id, shape.height) { mutableFloatStateOf(shape.height) }

        val minHitPx = with(density) { 56.dp.toPx() }
        val hitWpx = (liveW + 28f).coerceAtLeast(minHitPx)
        val hitHpx = (liveH + 28f).coerceAtLeast(minHitPx)
        val hitLeft = liveX + (liveW - hitWpx) / 2f
        val hitTop = liveY + (liveH - hitHpx) / 2f
        val boxWdp = with(density) { hitWpx.toDp() }
        val boxHdp = with(density) { hitHpx.toDp() }

        Box(
          modifier =
            Modifier
              .zIndex(30f)
              .offset { IntOffset(hitLeft.roundToInt(), hitTop.roundToInt()) }
              .size(width = boxWdp, height = boxHdp)
              .pointerInput(shape.id) {
                detectDragGestures(
                  onDrag = { change, dragAmount ->
                    change.consume()
                    liveX += dragAmount.x
                    liveY += dragAmount.y
                    onMoveResizeShape(shape.id, liveX, liveY, liveW, liveH, false)
                  },
                  onDragEnd = { onMoveResizeShape(shape.id, liveX, liveY, liveW, liveH, true) },
                  onDragCancel = { onMoveResizeShape(shape.id, liveX, liveY, liveW, liveH, true) },
                )
              },
        ) {
          // Corner Resize Handle (48dp touch target wrapping sleek circular knob)
          Box(
            modifier =
              Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 12.dp, y = 12.dp)
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .pointerInput(shape.id) {
                  detectDragGestures(
                    onDrag = { change, dragAmount ->
                      change.consume()
                      liveW = (liveW + dragAmount.x).coerceAtLeast(40f)
                      liveH = (liveH + dragAmount.y).coerceAtLeast(40f)
                      onMoveResizeShape(shape.id, liveX, liveY, liveW, liveH, false)
                    },
                    onDragEnd = { onMoveResizeShape(shape.id, liveX, liveY, liveW, liveH, true) },
                    onDragCancel = { onMoveResizeShape(shape.id, liveX, liveY, liveW, liveH, true) },
                  )
                }
                .testTag("shape_resize_${shape.id}"),
            contentAlignment = Alignment.Center,
          ) {
            Box(
              modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(Color(0xFF06B6D4))
                .border(2.dp, Color.White, CircleShape),
            )
          }

          // Quick '+' handles on all 4 sides of Mind Map / Flow stamps to spawn connected child nodes
          if (shape.kind.isMindMapStamp) {
            val handles = listOf(
              Triple(Alignment.CenterEnd, 0, Pair(28.dp, 0.dp)), // Right
              Triple(Alignment.BottomCenter, 1, Pair(0.dp, 28.dp)), // Bottom
              Triple(Alignment.CenterStart, 2, Pair((-28).dp, 0.dp)), // Left
              Triple(Alignment.TopCenter, 3, Pair(0.dp, (-28).dp)), // Top
            )
            handles.forEach { (align, dir, off) ->
              Box(
                modifier = Modifier
                  .align(align)
                  .offset(x = off.first, y = off.second)
                  .minimumInteractiveComponentSize()
                  .size(48.dp)
                  .clickable { onSpawnChildNode(shape.id, dir) }
                  .testTag("mindmap_spawn_${shape.id}_$dir"),
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF8B5CF6))
                    .border(1.5.dp, Color.White, CircleShape),
                  contentAlignment = Alignment.Center,
                ) {
                  Text("+", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
              }
            }
          }
        }

        // Universal Floating Action Bar: pinned Move left, scrollable Edit/Fill/Style/Colors middle, pinned Duplicate + red Delete right
        val barOffsetYPx = with(density) { 60.dp.toPx() }
        val belowGapPx = with(density) { 18.dp.toPx() }
        val clampedBarX =
          if (containerWidthPx > 0) {
            liveX.roundToInt().coerceIn(8, (containerWidthPx - with(density) { 300.dp.toPx() }.roundToInt()).coerceAtLeast(8))
          } else {
            liveX.roundToInt().coerceAtLeast(8)
          }
        val preferAboveY = (liveY - barOffsetYPx).roundToInt()
        val barY = if (preferAboveY >= 16) preferAboveY else (liveY + liveH + belowGapPx).roundToInt()
          .let { yBelow -> if (containerHeightPx > 0) yBelow.coerceAtMost((containerHeightPx - with(density) { 64.dp.toPx() }.roundToInt()).coerceAtLeast(16)) else yBelow }

        Surface(
          modifier = Modifier
            .zIndex(35f)
            .offset { IntOffset(clampedBarX, barY) }
            .widthIn(max = 356.dp),
          shape = RoundedCornerShape(50),
          color = Color(0xFF0F172A).copy(alpha = 0.95f),
          border = BorderStroke(1.dp, Color(0xFF22D3EE).copy(alpha = 0.5f)),
          shadowElevation = 8.dp,
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            // Pinned Move drag handle
            Box(
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .pointerInput(shape.id) {
                  detectDragGestures(
                    onDrag = { change, dragAmount ->
                      change.consume()
                      liveX += dragAmount.x
                      liveY += dragAmount.y
                      onMoveResizeShape(shape.id, liveX, liveY, liveW, liveH, false)
                    },
                    onDragEnd = { onMoveResizeShape(shape.id, liveX, liveY, liveW, liveH, true) },
                    onDragCancel = { onMoveResizeShape(shape.id, liveX, liveY, liveW, liveH, true) },
                  )
                }
                .testTag("shape_move_${shape.id}"),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Outlined.OpenWith,
                contentDescription = "Move shape",
                tint = Color(0xFF67E8F9),
                modifier = Modifier.size(18.dp),
              )
            }

            // Scrollable middle: Edit, Fill, Style, Color presets
            Row(
              modifier = Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState()),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              if (shape.supportsLabel) {
                IconButton(
                  onClick = { onOpenShapeStyle(shape.id) },
                  modifier = Modifier.testTag("shape_edit_${shape.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Edit label",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                  )
                }
                IconButton(
                  onClick = { onUpdateShapeStyle(shape.copy(isFilled = !shape.isFilled)) },
                  modifier = Modifier.testTag("shape_fill_${shape.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.FormatColorFill,
                    contentDescription = "Toggle fill",
                    tint = if (shape.isFilled) Color(0xFF22D3EE) else Color.White,
                    modifier = Modifier.size(18.dp),
                  )
                }
              }
              IconButton(
                onClick = { onOpenShapeStyle(shape.id) },
                modifier = Modifier.testTag("shape_style_${shape.id}"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Tune,
                  contentDescription = "Style shape",
                  tint = Color(0xFF67E8F9),
                  modifier = Modifier.size(18.dp),
                )
              }
              ProShapeColorPresets.take(3).forEach { hex ->
                val c = parseHexColor(hex)
                Box(
                  modifier =
                    Modifier
                      .minimumInteractiveComponentSize()
                      .clip(CircleShape)
                      .clickable {
                        onUpdateShapeStyle(shape.copy(strokeColorHex = hex, fillColorHex = hex))
                      }
                      .padding(6.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Box(
                    modifier = Modifier
                      .size(20.dp)
                      .clip(CircleShape)
                      .background(c)
                      .border(
                        width = if (shape.strokeColorHex.equals(hex, true)) 2.dp else 1.dp,
                        color = if (shape.strokeColorHex.equals(hex, true)) Color.White else Color.White.copy(alpha = 0.35f),
                        shape = CircleShape,
                      ),
                  )
                }
              }
            }

            // Pinned Duplicate & red Delete (never hidden behind scroll!)
            IconButton(
              onClick = { onDuplicateShape(shape.id) },
              modifier = Modifier.testTag("shape_duplicate_${shape.id}"),
            ) {
              Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = "Duplicate shape",
                tint = Color.White,
                modifier = Modifier.size(18.dp),
              )
            }
            IconButton(
              onClick = { onDeleteShape(shape.id) },
              modifier = Modifier.testTag("shape_delete_${shape.id}"),
            ) {
              Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = "Delete shape",
                tint = Color(0xFFEF4444),
                modifier = Modifier.size(19.dp),
              )
            }
          }
        }
      }
    }
  }
}

/**
 * Editable floating canvas tables with drag handle, corner resize, cell editing, +Row/-Row/+Col/-Col,
 * header highlight toggle, border color presets, and high-contrast readability in Light & Dark modes.
 */
@Composable
fun CanvasTablesOverlay(
  tables: List<CanvasTableItem>,
  layerOpacity: Float,
  isLayerLocked: Boolean,
  isInteractive: Boolean,
  selectedTableId: String?,
  onSelectTable: (String?) -> Unit,
  onMoveResizeTable: (id: String, x: Float, y: Float, width: Float, height: Float, commitHistory: Boolean) -> Unit,
  onUpdateTable: (CanvasTableItem, Boolean) -> Unit,
  onDuplicateTable: (String) -> Unit = {},
  onDeleteTable: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (tables.isEmpty()) return
  val density = LocalDensity.current
  val canInteract = isInteractive && !isLayerLocked

  Box(modifier = modifier.fillMaxSize().alpha(layerOpacity)) {
    tables.forEach { table ->
      val isSelected = canInteract && table.id == selectedTableId
      var liveX by remember(table.id, table.x) { mutableFloatStateOf(table.x) }
      var liveY by remember(table.id, table.y) { mutableFloatStateOf(table.y) }
      var liveW by remember(table.id, table.width) { mutableFloatStateOf(table.width) }
      var liveH by remember(table.id, table.height) { mutableFloatStateOf(table.height) }

      val widthDp = with(density) { liveW.coerceAtLeast(240f).toDp() }
      val heightDp = with(density) { liveH.coerceAtLeast(130f).toDp() }
      val borderColor = parseHexColor(table.borderColorHex)
      val headerColor = parseHexColor(table.headerColorHex)
      val textColor = parseHexColor(table.textColorHex)
      val cells = remember(table.cells, table.rows, table.cols) { table.normalizedCells() }

      Column(
        modifier = Modifier
          .offset { IntOffset(liveX.roundToInt(), liveY.roundToInt()) }
          .zIndex(if (isSelected) 28f else 6f),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        // Floating Table Action Bar: pinned Move left, scrollable tools middle, pinned Duplicate + red Delete right
        if (isSelected) {
          Surface(
            modifier = Modifier.widthIn(max = 356.dp),
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF0F172A).copy(alpha = 0.95f),
            border = BorderStroke(1.dp, Color(0xFF22D3EE).copy(alpha = 0.5f)),
            shadowElevation = 8.dp,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              // Pinned drag handle
              Box(
                modifier =
                  Modifier
                    .minimumInteractiveComponentSize()
                    .size(48.dp)
                    .pointerInput(table.id) {
                      detectDragGestures(
                        onDrag = { change, drag ->
                          change.consume()
                          liveX += drag.x
                          liveY += drag.y
                          onMoveResizeTable(table.id, liveX, liveY, liveW, liveH, false)
                        },
                        onDragEnd = { onMoveResizeTable(table.id, liveX, liveY, liveW, liveH, true) },
                        onDragCancel = { onMoveResizeTable(table.id, liveX, liveY, liveW, liveH, true) },
                      )
                    }
                    .testTag("table_move_${table.id}"),
                contentAlignment = Alignment.Center,
              ) {
                Icon(Icons.Outlined.OpenWith, contentDescription = "Move table", tint = Color(0xFF67E8F9), modifier = Modifier.size(18.dp))
              }

              // Scrollable table controls
              Row(
                modifier = Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                MiniChipAction("+R") {
                  if (table.rows < 12) {
                    val nextRows = table.rows + 1
                    val nextCells = cells + listOf(List(table.cols) { "" })
                    onUpdateTable(table.copy(rows = nextRows, cells = nextCells, height = liveH + 56f), true)
                  }
                }
                MiniChipAction("-R") {
                  if (table.rows > 1) {
                    val nextRows = table.rows - 1
                    val nextCells = cells.take(nextRows)
                    onUpdateTable(table.copy(rows = nextRows, cells = nextCells, height = (liveH - 56f).coerceAtLeast(130f)), true)
                  }
                }
                MiniChipAction("+C") {
                  if (table.cols < 10) {
                    val nextCols = table.cols + 1
                    val nextCells = cells.map { it + "" }
                    onUpdateTable(table.copy(cols = nextCols, cells = nextCells, width = liveW + 100f), true)
                  }
                }
                MiniChipAction("-C") {
                  if (table.cols > 1) {
                    val nextCols = table.cols - 1
                    val nextCells = cells.map { it.take(nextCols) }
                    onUpdateTable(table.copy(cols = nextCols, cells = nextCells, width = (liveW - 100f).coerceAtLeast(240f)), true)
                  }
                }
                MiniChipAction(if (table.hasHeaderRow) "Hdr✓" else "Hdr") {
                  onUpdateTable(table.copy(hasHeaderRow = !table.hasHeaderRow), true)
                }
                TableBorderPresets.forEach { (bHex, hHex) ->
                  Box(
                    modifier =
                      Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable { onUpdateTable(table.copy(borderColorHex = bHex, headerColorHex = hHex), true) }
                        .padding(6.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Box(
                      modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(parseHexColor(bHex))
                        .border(
                          width = if (table.borderColorHex.equals(bHex, true)) 2.dp else 1.dp,
                          color = Color.White,
                          shape = CircleShape,
                        ),
                    )
                  }
                }
              }

              // Pinned Duplicate & red Delete (OUTSIDE horizontalScroll)
              IconButton(
                onClick = { onDuplicateTable(table.id) },
                modifier = Modifier.testTag("table_duplicate_${table.id}"),
              ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = "Duplicate table", tint = Color.White, modifier = Modifier.size(18.dp))
              }
              IconButton(
                onClick = { onDeleteTable(table.id) },
                modifier = Modifier.testTag("table_delete_${table.id}"),
              ) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete table", tint = Color(0xFFEF4444), modifier = Modifier.size(19.dp))
              }
            }
          }
        }

        // Table Grid Surface
        Box(modifier = Modifier.size(width = widthDp, height = heightDp)) {
          Surface(
            modifier =
              Modifier
                .fillMaxSize()
                .then(
                  if (canInteract) {
                    Modifier.clickable { onSelectTable(table.id) }
                  } else {
                    Modifier
                  }
                ),
            shape = RoundedCornerShape(8.dp),
            color = Color.White.copy(alpha = 0.96f),
            border = BorderStroke(if (isSelected) 2.dp else 1.2.dp, if (isSelected) Color(0xFF06B6D4) else borderColor),
            shadowElevation = if (isSelected) 6.dp else 2.dp,
          ) {
            Column(modifier = Modifier.fillMaxSize()) {
              for (r in 0 until table.rows) {
                val isHeader = table.hasHeaderRow && r == 0
                Row(
                  modifier =
                    Modifier
                      .weight(1f)
                      .fillMaxWidth()
                      .background(if (isHeader) headerColor else Color.Transparent),
                ) {
                  for (c in 0 until table.cols) {
                    val cellValue = cells.getOrNull(r)?.getOrNull(c).orEmpty()
                    Box(
                      modifier =
                        Modifier
                          .weight(1f)
                          .fillMaxSize()
                          .border(0.5.dp, borderColor.copy(alpha = 0.55f))
                          .padding(horizontal = 6.dp, vertical = 4.dp),
                      contentAlignment = Alignment.CenterStart,
                    ) {
                      if (canInteract && isSelected) {
                        BasicTextField(
                          value = cellValue,
                          onValueChange = { next ->
                            val updatedCells = cells.mapIndexed { ri, rowList ->
                              if (ri != r) rowList
                              else rowList.mapIndexed { ci, v -> if (ci == c) next else v }
                            }
                            onUpdateTable(table.copy(cells = updatedCells), false)
                          },
                          textStyle = TextStyle(
                            color = textColor,
                            fontSize = 12.sp,
                            fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                          ),
                          cursorBrush = SolidColor(Color(0xFF0284C7)),
                          modifier = Modifier.fillMaxWidth(),
                          decorationBox = { inner ->
                            if (cellValue.isEmpty()) {
                              Text(
                                text = if (isHeader) "H${c + 1}" else "",
                                color = textColor.copy(alpha = 0.35f),
                                fontSize = 11.sp,
                              )
                            }
                            inner()
                          },
                        )
                      } else {
                        SelectionContainer {
                          Text(
                            text = cellValue.ifEmpty { if (isHeader) "H${c + 1}" else "" },
                            color = if (cellValue.isEmpty()) textColor.copy(alpha = 0.35f) else textColor,
                            fontSize = 12.sp,
                            fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                          )
                        }
                      }
                    }
                  }
                }
              }
            }
          }

          if (isSelected) {
            Box(
              modifier =
                Modifier
                  .align(Alignment.BottomEnd)
                  .offset(x = 8.dp, y = 8.dp)
                  .minimumInteractiveComponentSize()
                  .size(24.dp)
                  .clip(CircleShape)
                  .background(Color(0xFF06B6D4))
                  .border(2.dp, Color.White, CircleShape)
                  .pointerInput(table.id) {
                    detectDragGestures(
                      onDrag = { change, drag ->
                        change.consume()
                        liveW = (liveW + drag.x).coerceAtLeast(240f)
                        liveH = (liveH + drag.y).coerceAtLeast(130f)
                        onMoveResizeTable(table.id, liveX, liveY, liveW, liveH, false)
                      },
                      onDragEnd = { onMoveResizeTable(table.id, liveX, liveY, liveW, liveH, true) },
                    )
                  }
                  .testTag("table_resize_${table.id}"),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MiniChipAction(label: String, onClick: () -> Unit) {
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = Color.White.copy(alpha = 0.12f),
    modifier =
      Modifier
        .minimumInteractiveComponentSize()
        .padding(horizontal = 2.dp)
        .clip(RoundedCornerShape(8.dp))
        .clickable(onClick = onClick),
  ) {
    Text(
      text = label,
      color = Color.White,
      fontSize = 11.sp,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
    )
  }
}

/**
 * Compact Table size picker sheet (2x2 up to 8x6, default 3x3).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TableSizePickerSheet(
  onInsertTable: (rows: Int, cols: Int, hasHeader: Boolean) -> Unit,
  onDismiss: () -> Unit,
) {
  val visuals = LocalNoteAiVisuals.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var rows by remember { mutableIntStateOf(3) }
  var cols by remember { mutableIntStateOf(3) }
  var hasHeader by remember { mutableStateOf(true) }

  val textPrimary = if (visuals.isDark) Color(0xFFF1F5F9) else MaterialTheme.colorScheme.onSurface
  val textSecondary = if (visuals.isDark) Color(0xFF94A3B8) else MaterialTheme.colorScheme.onSurfaceVariant

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = if (visuals.isDark) Color(0xFF0E172B) else MaterialTheme.colorScheme.surface,
    contentColor = textPrimary,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp).padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier = Modifier.size(36.dp).clip(CircleShape).background(Color(0xFF06B6D4).copy(alpha = 0.2f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(Icons.Outlined.GridOn, contentDescription = null, tint = Color(0xFF22D3EE), modifier = Modifier.size(20.dp))
        }
        Column {
          Text("Insert Table", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = textPrimary)
          Text("Choose rows × columns ($rows × $cols)", style = MaterialTheme.typography.labelSmall, color = textSecondary)
        }
      }

      // Live Mini Grid Preview (8x6)
      Column(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = if (visuals.isDark) 0.06f else 0.7f)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        for (r in 1..6) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            for (c in 1..6) {
              val active = r <= rows && c <= cols
              Box(
                modifier =
                  Modifier
                    .weight(1f)
                    .height(22.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                      when {
                        active && hasHeader && r == 1 -> Color(0xFF0EA5E9).copy(alpha = 0.75f)
                        active -> Color(0xFF22D3EE).copy(alpha = 0.35f)
                        visuals.isDark -> Color.White.copy(alpha = 0.08f)
                        else -> Color(0xFFE2E8F0)
                      },
                    )
                    .clickable {
                      rows = r.coerceIn(2, 8)
                      cols = c.coerceIn(2, 6)
                    },
              )
            }
          }
        }
      }

      // Steppers (supports 2..8 rows, 2..6 cols)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        StepperControl(label = "Rows", value = rows, min = 2, max = 8, textColor = textPrimary) { rows = it }
        StepperControl(label = "Cols", value = cols, min = 2, max = 6, textColor = textPrimary) { cols = it }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("Highlight Header Row", style = MaterialTheme.typography.bodyMedium, color = textPrimary)
        Switch(checked = hasHeader, onCheckedChange = { hasHeader = it })
      }

      Button(
        onClick = { onInsertTable(rows, cols, hasHeader) },
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9), contentColor = Color.White),
        modifier = Modifier.fillMaxWidth().testTag("confirm_insert_table_button"),
      ) {
        Text("Insert $rows × $cols Table", fontWeight = FontWeight.SemiBold)
      }
    }
  }
}

@Composable
private fun StepperControl(
  label: String,
  value: Int,
  min: Int,
  max: Int,
  textColor: Color,
  onChange: (Int) -> Unit,
) {
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    Text(label, style = MaterialTheme.typography.labelLarge, color = textColor)
    IconButton(onClick = { if (value > min) onChange(value - 1) }) {
      Icon(Icons.Outlined.Remove, contentDescription = "Decrease $label", tint = textColor)
    }
    Text("$value", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = textColor)
    IconButton(onClick = { if (value < max) onChange(value + 1) }) {
      Icon(Icons.Outlined.Add, contentDescription = "Increase $label", tint = textColor)
    }
  }
}

/**
 * Glassmorphic floating Video cards with thumbnail, duration badge, Play button, drag/resize, and Delete.
 * Play works in both View Mode and Edit Mode!
 */
@Composable
fun CanvasVideosOverlay(
  videos: List<CanvasVideoItem>,
  layerOpacity: Float,
  isLayerLocked: Boolean,
  isInteractive: Boolean,
  selectedVideoId: String?,
  onSelectVideo: (String?) -> Unit,
  onPlayVideo: (CanvasVideoItem) -> Unit,
  onMoveResizeVideo: (id: String, x: Float, y: Float, width: Float, height: Float, commitHistory: Boolean) -> Unit,
  onDeleteVideo: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (videos.isEmpty()) return
  val context = LocalContext.current
  val density = LocalDensity.current
  val canEdit = isInteractive && !isLayerLocked

  Box(modifier = modifier.fillMaxSize().alpha(layerOpacity)) {
    videos.forEach { video ->
      val isSelected = canEdit && video.id == selectedVideoId
      var liveX by remember(video.id, video.x) { mutableFloatStateOf(video.x) }
      var liveY by remember(video.id, video.y) { mutableFloatStateOf(video.y) }
      var liveW by remember(video.id, video.width) { mutableFloatStateOf(video.width) }
      var liveH by remember(video.id, video.height) { mutableFloatStateOf(video.height) }
      var thumb by remember(video.videoPathOrUri) { mutableStateOf<Bitmap?>(null) }

      LaunchedEffect(video.videoPathOrUri, video.isContentUri) {
        thumb = NoteVideoHelper.loadVideoThumbnail(context, video.videoPathOrUri, video.isContentUri)
      }

      val wDp = with(density) { liveW.coerceAtLeast(220f).toDp() }
      val hDp = with(density) { liveH.coerceAtLeast(150f).toDp() }

      Box(
        modifier =
          Modifier
            .offset { IntOffset(liveX.roundToInt(), liveY.roundToInt()) }
            .size(width = wDp, height = hDp),
      ) {
        Surface(
          modifier =
            Modifier
              .fillMaxSize()
              .pointerInput(video.id, canEdit, isSelected) {
                detectTapGestures(
                  onTap = {
                    if (canEdit && !isSelected) onSelectVideo(video.id)
                    else onPlayVideo(video)
                  },
                )
              }
              .then(
                if (isSelected) {
                  Modifier.pointerInput(video.id) {
                    detectDragGestures(
                      onDrag = { change, drag ->
                        change.consume()
                        liveX += drag.x
                        liveY += drag.y
                        onMoveResizeVideo(video.id, liveX, liveY, liveW, liveH, false)
                      },
                      onDragEnd = { onMoveResizeVideo(video.id, liveX, liveY, liveW, liveH, true) },
                    )
                  }
                } else {
                  Modifier
                }
              ),
          shape = RoundedCornerShape(16.dp),
          color = Color(0xFF0F172A).copy(alpha = 0.92f),
          border = BorderStroke(if (isSelected) 2.dp else 1.dp, if (isSelected) Color(0xFF22D3EE) else Color.White.copy(alpha = 0.25f)),
          shadowElevation = 6.dp,
        ) {
          Box(modifier = Modifier.fillMaxSize()) {
            val bmp = thumb
            if (bmp != null && !bmp.isRecycled) {
              Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = video.displayName,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
              )
              Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.30f)))
            } else {
              Box(
                modifier = Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF0F172A), Color(0xFF1E293B)))),
                contentAlignment = Alignment.Center,
              ) {
                Icon(Icons.Outlined.VideoLibrary, contentDescription = null, tint = Color.White.copy(alpha = 0.35f), modifier = Modifier.size(36.dp))
              }
            }

            // Center Play button
            Box(
              modifier =
                Modifier
                  .align(Alignment.Center)
                  .minimumInteractiveComponentSize()
                  .size(48.dp)
                  .clip(CircleShape)
                  .background(Brush.horizontalGradient(listOf(Color(0xFF06B6D4), Color(0xFF7C3AED))))
                  .clickable { onPlayVideo(video) }
                  .testTag("video_play_${video.id}"),
              contentAlignment = Alignment.Center,
            ) {
              Icon(Icons.Outlined.PlayArrow, contentDescription = "Play video", tint = Color.White, modifier = Modifier.size(28.dp))
            }

            // Bottom title + duration badge
            Row(
              modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().background(Color.Black.copy(alpha = 0.55f)).padding(horizontal = 8.dp, vertical = 4.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = video.displayName,
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 6.dp),
              )
              if (video.durationMs > 0L) {
                Surface(shape = RoundedCornerShape(6.dp), color = Color.Black.copy(alpha = 0.72f)) {
                  Text(
                    text = NoteVideoHelper.formatDuration(video.durationMs),
                    color = Color(0xFF67E8F9),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                  )
                }
              }
            }
          }
        }

        if (isSelected) {
          // Delete chip top-right
          IconButton(
            onClick = { onDeleteVideo(video.id) },
            modifier =
              Modifier
                .align(Alignment.TopEnd)
                .offset(x = 12.dp, y = (-12).dp)
                .clip(CircleShape)
                .background(Color(0xFFEF4444))
                .testTag("video_delete_${video.id}"),
          ) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete video", tint = Color.White, modifier = Modifier.size(18.dp))
          }
          // Resize handle bottom-right
          Box(
            modifier =
              Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 8.dp, y = 8.dp)
                .minimumInteractiveComponentSize()
                .size(24.dp)
                .clip(CircleShape)
                .background(Color(0xFF06B6D4))
                .border(2.dp, Color.White, CircleShape)
                .pointerInput(video.id) {
                  detectDragGestures(
                    onDrag = { change, drag ->
                      change.consume()
                      liveW = (liveW + drag.x).coerceAtLeast(220f)
                      liveH = (liveH + drag.y).coerceAtLeast(150f)
                      onMoveResizeVideo(video.id, liveX, liveY, liveW, liveH, false)
                    },
                    onDragEnd = { onMoveResizeVideo(video.id, liveX, liveY, liveW, liveH, true) },
                  )
                }
                .testTag("video_resize_${video.id}"),
          )
        }
      }
    }
  }
}

/**
 * Full-screen / large glassmorphic VideoView playback dialog with Play/Pause & seek controls.
 */
@Composable
fun CanvasVideoPlayerDialog(
  video: CanvasVideoItem,
  onDismiss: () -> Unit,
) {
  var isPlaying by remember { mutableStateOf(true) }
  var positionMs by remember { mutableLongStateOf(0L) }
  var totalMs by remember { mutableLongStateOf(video.durationMs.coerceAtLeast(1L)) }
  var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

  LaunchedEffect(isPlaying, videoViewRef) {
    while (true) {
      val vv = videoViewRef
      if (vv != null) {
        runCatching {
          positionMs = vv.currentPosition.toLong()
          if (vv.duration > 0) totalMs = vv.duration.toLong()
          isPlaying = vv.isPlaying
        }
      }
      delay(300L)
    }
  }

  DisposableEffect(Unit) {
    onDispose {
      runCatching { videoViewRef?.stopPlayback() }
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier.fillMaxWidth().padding(16.dp),
      shape = RoundedCornerShape(24.dp),
      color = Color(0xFF0A1120),
      border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(Color(0xFF22D3EE).copy(alpha = 0.5f), Color(0xFF8B5CF6).copy(alpha = 0.5f)))),
      shadowElevation = 16.dp,
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = video.displayName,
            color = Color.White,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          IconButton(onClick = onDismiss, modifier = Modifier.testTag("video_player_close")) {
            Icon(Icons.Outlined.Close, contentDescription = "Close video", tint = Color.White)
          }
        }

        Box(
          modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clip(RoundedCornerShape(16.dp)).background(Color.Black),
          contentAlignment = Alignment.Center,
        ) {
          AndroidView(
            factory = { ctx ->
              VideoView(ctx).apply {
                val uri = if (video.isContentUri) Uri.parse(video.videoPathOrUri) else Uri.fromFile(File(video.videoPathOrUri))
                setVideoURI(uri)
                setMediaController(null as MediaController?)
                setOnPreparedListener { mp ->
                  totalMs = mp.duration.toLong().coerceAtLeast(1L)
                  mp.isLooping = false
                  start()
                  isPlaying = true
                }
                setOnCompletionListener { isPlaying = false }
                videoViewRef = this
              }
            },
            modifier = Modifier.fillMaxSize(),
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          IconButton(
            onClick = {
              val vv = videoViewRef ?: return@IconButton
              if (vv.isPlaying) {
                vv.pause()
                isPlaying = false
              } else {
                vv.start()
                isPlaying = true
              }
            },
            modifier = Modifier.clip(CircleShape).background(Color(0xFF0EA5E9).copy(alpha = 0.25f)),
          ) {
            Icon(
              imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
              contentDescription = if (isPlaying) "Pause" else "Play",
              tint = Color(0xFF67E8F9),
            )
          }
          Slider(
            value = (positionMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f),
            onValueChange = { frac ->
              val target = (frac * totalMs).toInt()
              positionMs = target.toLong()
              runCatching { videoViewRef?.seekTo(target) }
            },
            colors = SliderDefaults.colors(
              thumbColor = Color(0xFF22D3EE),
              activeTrackColor = Color(0xFF22D3EE),
              inactiveTrackColor = Color.White.copy(alpha = 0.2f),
            ),
            modifier = Modifier.weight(1f),
          )
          Text(
            text = "${NoteVideoHelper.formatDuration(positionMs)} / ${NoteVideoHelper.formatDuration(totalMs)}",
            color = Color(0xFFCBD5E1),
            fontSize = 11.sp,
          )
        }
      }
    }
  }
}

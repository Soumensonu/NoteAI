package com.example.ui.mindmap

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.UnfoldLess
import androidx.compose.material.icons.outlined.UnfoldMore
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MindMapData
import com.example.data.model.MindMapEdgeStyle
import com.example.data.model.MindMapEngine
import com.example.data.model.MindMapLayoutMode
import com.example.data.model.MindMapNode
import com.example.data.model.MindMapNodeType
import com.example.data.model.VisualGradientPreset
import com.example.ui.components.parseHexColor
import com.example.ui.theme.LocalNoteAiVisuals
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

private fun nodeDimensionsDp(type: MindMapNodeType): Pair<Dp, Dp> = when (type) {
  MindMapNodeType.CENTRAL -> 152.dp to 58.dp
  MindMapNodeType.DECISION -> 130.dp to 74.dp
  MindMapNodeType.TERMINAL -> 128.dp to 46.dp
  MindMapNodeType.PROCESS -> 136.dp to 52.dp
  MindMapNodeType.BRANCH -> 132.dp to 46.dp
}

/**
 * Shared Interactive Mind Map & Flowchart Canvas built with native Jetpack Compose.
 * Supports pan/pinch-to-zoom, curved Bézier & orthogonal/straight arrow connectors,
 * edge labels, node drag-to-reposition with optional grid snap, collapse/expand,
 * undo/redo, and a floating action pill (+ Child, + Sibling, Edit, Style, Collapse, Delete).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InteractiveMindMapViewport(
  data: MindMapData,
  isEditing: Boolean,
  viewportHeight: Dp = 360.dp,
  fillAvailableHeight: Boolean = false,
  onExpand: (() -> Unit)? = null,
  onUpdate: (MindMapData) -> Unit,
  modifier: Modifier = Modifier,
) {
  val isDark = LocalNoteAiVisuals.current.isDark
  val density = LocalDensity.current

  var scale by remember { mutableFloatStateOf(0.88f) }
  var pan by remember { mutableStateOf(Offset.Zero) }
  var viewportSize by remember { mutableStateOf(IntSize.Zero) }
  var selectedNodeId by remember { mutableStateOf<String?>(null) }
  var editingNodeId by remember { mutableStateOf<String?>(null) }
  var stylingNodeId by remember { mutableStateOf<String?>(null) }

  val undoStack = remember { mutableStateListOf<MindMapData>() }
  val redoStack = remember { mutableStateListOf<MindMapData>() }

  fun commitChange(next: MindMapData) {
    undoStack.add(data)
    if (undoStack.size > 25) undoStack.removeAt(0)
    redoStack.clear()
    onUpdate(next)
  }

  fun performUndo() {
    if (undoStack.isEmpty()) return
    redoStack.add(data)
    onUpdate(undoStack.removeAt(undoStack.lastIndex))
  }

  fun performRedo() {
    if (redoStack.isEmpty()) return
    undoStack.add(data)
    onUpdate(redoStack.removeAt(redoStack.lastIndex))
  }

  val (visibleNodes, visibleEdges) = remember(data) { MindMapEngine.visibleGraph(data) }
  val nodesById = remember(visibleNodes) { visibleNodes.associateBy { it.id } }

  fun fitToView() {
    if (visibleNodes.isEmpty() || viewportSize.width <= 0 || viewportSize.height <= 0) {
      scale = 0.85f
      pan = Offset.Zero
      return
    }
    val minX = visibleNodes.minOf { it.x } - 100f
    val maxX = visibleNodes.maxOf { it.x } + 100f
    val minY = visibleNodes.minOf { it.y } - 64f
    val maxY = visibleNodes.maxOf { it.y } + 64f
    val gw = (maxX - minX).coerceAtLeast(220f)
    val gh = (maxY - minY).coerceAtLeast(160f)
    val vwPx = viewportSize.width.toFloat() / density.density
    val vhPx = viewportSize.height.toFloat() / density.density
    val nextScale = min(vwPx / gw, vhPx / gh).coerceIn(0.4f, 1.35f)
    val cx = (minX + maxX) / 2f
    val cy = (minY + maxY) / 2f
    scale = nextScale
    pan = Offset(-cx * density.density * nextScale, -cy * density.density * nextScale)
  }

  val surfaceBg = if (isDark) Color(0xFF0A1224) else Color(0xFFF4F8FC)
  val borderColor = if (isDark) Color(0xFF22D3EE).copy(alpha = 0.30f) else Color(0xFF0284C7).copy(alpha = 0.25f)

  Surface(
    modifier = modifier.fillMaxWidth().testTag("mindmap_viewport"),
    shape = RoundedCornerShape(18.dp),
    color = surfaceBg,
    border = BorderStroke(1.dp, borderColor),
    shadowElevation = if (isDark) 4.dp else 2.dp,
  ) {
    Column(modifier = if (fillAvailableHeight) Modifier.fillMaxSize() else Modifier.fillMaxWidth()) {
      // Top Compact Header & Layout Switcher
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .background(if (isDark) Color(0xFF0F1930) else Color(0xFFEAF2FA))
          .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = data.title,
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.Bold,
          color = if (isDark) Color(0xFFE2E8F0) else Color(0xFF0F172A),
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )
        if (isEditing) {
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            MindMapLayoutMode.entries.forEach { mode ->
              val selected = data.layoutMode == mode
              Surface(
                shape = RoundedCornerShape(50),
                color = if (selected) Color(0xFF0EA5E9).copy(alpha = 0.22f) else Color.Transparent,
                border = BorderStroke(0.8.dp, if (selected) Color(0xFF22D3EE) else Color.Gray.copy(alpha = 0.3f)),
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(50))
                  .clickable {
                    val edgeStyle = if (mode == MindMapLayoutMode.FLOWCHART_TB) MindMapEdgeStyle.STRAIGHT_ARROW else MindMapEdgeStyle.CURVED_BEZIER
                    val relaid = MindMapEngine.autoLayout(
                      data.copy(
                        layoutMode = mode,
                        edges = data.edges.map { if (it.style == MindMapEdgeStyle.DASHED) it else it.copy(style = edgeStyle) },
                      )
                    )
                    commitChange(relaid)
                    fitToView()
                  },
              ) {
                Text(
                  text = mode.label,
                  fontSize = 10.sp,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  color = if (selected) Color(0xFF22D3EE) else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }
          }
        }
      }

      // Main Interactive Graph Area
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .then(if (fillAvailableHeight) Modifier.weight(1f) else Modifier.height(viewportHeight))
          .clip(RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp))
          .onSizeChanged { viewportSize = it }
          .pointerInput(Unit) {
            detectTapGestures(onTap = { selectedNodeId = null })
          }
          .pointerInput(Unit) {
            detectTransformGestures { _, panDelta, zoom, _ ->
              scale = (scale * zoom).coerceIn(0.38f, 2.2f)
              pan += panDelta
            }
          },
      ) {
        val centerX = viewportSize.width / 2f + pan.x
        val centerY = viewportSize.height / 2f + pan.y

        // Grid dots + Edges Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
          if (data.snapToGrid) {
            val step = 24f * density.density * scale
            if (step >= 12f) {
              val dotColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.08f)
              var gx = (centerX % step)
              while (gx < size.width) {
                var gy = (centerY % step)
                while (gy < size.height) {
                  drawCircle(dotColor, radius = 1.4f, center = Offset(gx, gy))
                  gy += step
                }
                gx += step
              }
            }
          }

          visibleEdges.forEach { edge ->
            val from = nodesById[edge.fromId] ?: return@forEach
            val to = nodesById[edge.toId] ?: return@forEach
            val sx = centerX + from.x * density.density * scale
            val sy = centerY + from.y * density.density * scale
            val ex = centerX + to.x * density.density * scale
            val ey = centerY + to.y * density.density * scale
            val edgeColor = parseHexColor(to.colorPreset.accentHex)
            val strokeW = (2.6.dp.toPx() * scale).coerceIn(1.6f, 5.5f)
            val effect = if (edge.style == MindMapEdgeStyle.DASHED) {
              PathEffect.dashPathEffect(floatArrayOf(12f * scale, 9f * scale))
            } else null

            if (edge.style == MindMapEdgeStyle.CURVED_BEZIER) {
              val midX = (sx + ex) / 2f
              val path = Path().apply {
                moveTo(sx, sy)
                cubicTo(midX, sy, midX, ey, ex, ey)
              }
              drawPath(
                path = path,
                color = edgeColor,
                style = Stroke(width = strokeW, cap = StrokeCap.Round, pathEffect = effect),
              )
            } else {
              drawLine(
                color = edgeColor,
                start = Offset(sx, sy),
                end = Offset(ex, ey),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
                pathEffect = effect,
              )
              val mx = (sx + ex) / 2f
              val my = (sy + ey) / 2f
              val ang = atan2((ey - sy).toDouble(), (ex - sx).toDouble())
              val head = (11.dp.toPx() * scale).coerceIn(7f, 18f)
              drawLine(
                color = edgeColor,
                start = Offset(mx, my),
                end = Offset((mx - head * cos(ang - 0.5)).toFloat(), (my - head * sin(ang - 0.5)).toFloat()),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
              )
              drawLine(
                color = edgeColor,
                start = Offset(mx, my),
                end = Offset((mx - head * cos(ang + 0.5)).toFloat(), (my - head * sin(ang + 0.5)).toFloat()),
                strokeWidth = strokeW,
                cap = StrokeCap.Round,
              )
            }
          }
        }

        // Edge Labels (Yes / No / Custom)
        visibleEdges.forEach { edge ->
          if (edge.label.isBlank()) return@forEach
          val from = nodesById[edge.fromId] ?: return@forEach
          val to = nodesById[edge.toId] ?: return@forEach
          val mx = centerX + ((from.x + to.x) / 2f) * density.density * scale
          val my = centerY + ((from.y + to.y) / 2f) * density.density * scale
          Surface(
            shape = RoundedCornerShape(50),
            color = if (isDark) Color(0xFF0F172A) else Color.White,
            border = BorderStroke(1.dp, parseHexColor(to.colorPreset.accentHex).copy(alpha = 0.65f)),
            modifier = Modifier.offset { IntOffset((mx - 22f).roundToInt(), (my - 12f).roundToInt()) },
          ) {
            Text(
              text = edge.label,
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
              color = if (isDark) Color.White else Color(0xFF0F172A),
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
            )
          }
        }

        // Interactive Node Views
        visibleNodes.forEach { node ->
          val (baseW, baseH) = nodeDimensionsDp(node.nodeType)
          val wPx = with(density) { (baseW * scale).toPx() }
          val hPx = with(density) { (baseH * scale).toPx() }
          val sx = centerX + node.x * density.density * scale - wPx / 2f
          val sy = centerY + node.y * density.density * scale - hPx / 2f
          val isSelected = selectedNodeId == node.id
          val hasKids = MindMapEngine.hasChildren(data, node.id)
          val hiddenCount = if (node.isCollapsed) MindMapEngine.hiddenDescendantCount(data, node.id) else 0
          val startC = parseHexColor(node.colorPreset.startHex)
          val endC = parseHexColor(node.colorPreset.endHex)

          Box(
            modifier = Modifier
              .offset { IntOffset(sx.roundToInt(), sy.roundToInt()) }
              .size(width = baseW * scale, height = baseH * scale)
              .pointerInput(node.id, isEditing) {
                detectTapGestures(
                  onTap = {
                    if (isEditing) selectedNodeId = if (isSelected) null else node.id
                    else if (hasKids) onUpdate(MindMapEngine.toggleCollapse(data, node.id))
                  },
                  onDoubleTap = {
                    if (isEditing) editingNodeId = node.id
                  },
                )
              }
              .then(
                if (isEditing) {
                  Modifier.pointerInput(node.id, data.snapToGrid, scale) {
                    var startNodeX = node.x
                    var startNodeY = node.y
                    var totalDx = 0f
                    var totalDy = 0f
                    detectDragGestures(
                      onDragStart = {
                        selectedNodeId = node.id
                        startNodeX = node.x
                        startNodeY = node.y
                        totalDx = 0f
                        totalDy = 0f
                      },
                      onDrag = { change, drag ->
                        change.consume()
                        totalDx += drag.x / (density.density * scale)
                        totalDy += drag.y / (density.density * scale)
                        val nx = MindMapEngine.snapCoord(startNodeX + totalDx, data.snapToGrid)
                        val ny = MindMapEngine.snapCoord(startNodeY + totalDy, data.snapToGrid)
                        onUpdate(
                          data.copy(nodes = data.nodes.map { if (it.id == node.id) it.copy(x = nx, y = ny) else it })
                        )
                      },
                    )
                  }
                } else Modifier
              ),
            contentAlignment = Alignment.Center,
          ) {
            if (node.nodeType == MindMapNodeType.DECISION) {
              Canvas(modifier = Modifier.fillMaxSize()) {
                val p = Path().apply {
                  moveTo(size.width / 2f, 0f)
                  lineTo(size.width, size.height / 2f)
                  lineTo(size.width / 2f, size.height)
                  lineTo(0f, size.height / 2f)
                  close()
                }
                drawPath(p, brush = Brush.linearGradient(listOf(startC, endC)))
                if (isSelected) {
                  drawPath(p, color = Color.White, style = Stroke(width = 2.5.dp.toPx()))
                }
              }
            } else {
              val corner = when (node.nodeType) {
                MindMapNodeType.TERMINAL -> 50.dp
                MindMapNodeType.PROCESS -> 8.dp
                MindMapNodeType.CENTRAL -> 18.dp
                else -> 14.dp
              }
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .shadow(if (node.nodeType == MindMapNodeType.CENTRAL) 8.dp else 4.dp, RoundedCornerShape(corner))
                  .clip(RoundedCornerShape(corner))
                  .background(Brush.linearGradient(listOf(startC, endC)))
                  .border(
                    width = if (isSelected) 2.5.dp else 1.dp,
                    color = if (isSelected) Color.White else Color.White.copy(alpha = 0.28f),
                    shape = RoundedCornerShape(corner),
                  ),
              )
            }

            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
              Text(
                text = node.label.ifBlank { node.nodeType.label },
                color = Color.White,
                fontSize = ((if (node.nodeType == MindMapNodeType.CENTRAL) 13f else 11.5f) * scale).coerceIn(8.5f, 16f).sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
              )
              if (node.isCollapsed && hiddenCount > 0) {
                Text(
                  text = "+$hiddenCount",
                  color = Color.White.copy(alpha = 0.9f),
                  fontSize = 9.sp,
                  fontWeight = FontWeight.Bold,
                )
              }
            }
          }
        }

        // Bottom-Right Zoom / Fit / Snap / Undo Controls
        Row(
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(8.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          if (isEditing) {
            MiniMapControlChip(Icons.AutoMirrored.Rounded.Undo, "Undo", enabled = undoStack.isNotEmpty()) { performUndo() }
            MiniMapControlChip(Icons.AutoMirrored.Rounded.Redo, "Redo", enabled = redoStack.isNotEmpty()) { performRedo() }
            MiniMapControlChip(
              Icons.Outlined.GridOn,
              "Snap to grid",
              active = data.snapToGrid,
            ) { commitChange(data.copy(snapToGrid = !data.snapToGrid)) }
            MiniMapControlChip(Icons.Outlined.AutoFixHigh, "Auto layout") {
              commitChange(MindMapEngine.autoLayout(data))
              fitToView()
            }
          }
          MiniMapControlChip(Icons.Outlined.ZoomOut, "Zoom out") { scale = (scale * 0.85f).coerceIn(0.38f, 2.2f) }
          MiniMapControlChip(Icons.Outlined.CenterFocusStrong, "Fit view") { fitToView() }
          MiniMapControlChip(Icons.Outlined.ZoomIn, "Zoom in") { scale = (scale * 1.18f).coerceIn(0.38f, 2.2f) }
        }

        // Translucent Top-Right Expand Button (inline Rich Page block)
        if (onExpand != null) {
          com.example.ui.richpage.GlassmorphicExpandButton(
            onClick = onExpand,
            contentDescription = "Expand mind map full screen",
            testTag = "mindmap_expand_button",
            modifier = Modifier
              .align(Alignment.TopEnd)
              .padding(top = 4.dp, end = 4.dp),
          )
        }

        // Compact Floating Node Action Pill (Edit Mode)
        val selNode = selectedNodeId?.let { id -> data.nodes.firstOrNull { it.id == id } }
        androidx.compose.animation.AnimatedVisibility(
          visible = isEditing && selNode != null,
          modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = 8.dp, start = 8.dp, end = if (onExpand != null) 54.dp else 8.dp),
        ) {
          if (selNode != null) {
            val isRoot = data.rootNode()?.id == selNode.id
            val hasKids = MindMapEngine.hasChildren(data, selNode.id)
            Surface(
              shape = RoundedCornerShape(50),
              color = Color(0xFF0F172A).copy(alpha = 0.94f),
              border = BorderStroke(1.dp, Color(0xFF22D3EE).copy(alpha = 0.55f)),
              shadowElevation = 8.dp,
            ) {
              Row(
                modifier = Modifier
                  .horizontalScroll(rememberScrollState())
                  .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                NodePillButton(Icons.Outlined.Add, "+ Child", Color(0xFF22D3EE)) {
                  val (next, newId) = MindMapEngine.addChild(data, selNode.id)
                  commitChange(next)
                  selectedNodeId = newId
                }
                if (!isRoot) {
                  NodePillButton(Icons.Outlined.Add, "+ Sibling", Color(0xFFA78BFA)) {
                    val (next, newId) = MindMapEngine.addSibling(data, selNode.id)
                    commitChange(next)
                    selectedNodeId = newId
                  }
                }
                NodePillButton(Icons.Outlined.Edit, "Edit", Color.White) { editingNodeId = selNode.id }
                NodePillButton(Icons.Outlined.Palette, "Style", Color(0xFF67E8F9)) { stylingNodeId = selNode.id }
                if (hasKids) {
                  NodePillButton(
                    icon = if (selNode.isCollapsed) Icons.Outlined.UnfoldMore else Icons.Outlined.UnfoldLess,
                    label = if (selNode.isCollapsed) "Expand" else "Collapse",
                    tint = Color(0xFFFBBF24),
                  ) {
                    commitChange(MindMapEngine.toggleCollapse(data, selNode.id))
                  }
                }
                if (!isRoot) {
                  NodePillButton(Icons.Outlined.DeleteOutline, "Delete", Color(0xFFF87171)) {
                    commitChange(MindMapEngine.deleteNodeCascade(data, selNode.id))
                    selectedNodeId = null
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  // Edit Node Label, Note & Incoming Edge Label Dialog
  val editingNode = editingNodeId?.let { id -> data.nodes.firstOrNull { it.id == id } }
  if (editingNode != null) {
    val incomingEdge = data.edges.firstOrNull { it.toId == editingNode.id }
    var label by remember(editingNode.id) { mutableStateOf(editingNode.label) }
    var note by remember(editingNode.id) { mutableStateOf(editingNode.note) }
    var edgeLabel by remember(editingNode.id) { mutableStateOf(incomingEdge?.label.orEmpty()) }
    AlertDialog(
      onDismissRequest = { editingNodeId = null },
      title = { Text("Edit Node") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          OutlinedTextField(
            value = label,
            onValueChange = { label = it.take(60) },
            label = { Text("Node label") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("mindmap_node_label_input"),
          )
          OutlinedTextField(
            value = note,
            onValueChange = { note = it.take(180) },
            label = { Text("Optional note") },
            maxLines = 3,
            modifier = Modifier.fillMaxWidth(),
          )
          if (incomingEdge != null) {
            OutlinedTextField(
              value = edgeLabel,
              onValueChange = { edgeLabel = it.take(16) },
              label = { Text("Connector label (e.g., Yes / No)") },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      },
      confirmButton = {
        Button(onClick = {
          val nextNodes = data.nodes.map {
            if (it.id == editingNode.id) it.copy(label = label.trim().ifBlank { it.nodeType.label }, note = note.trim()) else it
          }
          val nextEdges = if (incomingEdge != null) {
            data.edges.map { if (it.toId == editingNode.id) it.copy(label = edgeLabel.trim()) else it }
          } else data.edges
          commitChange(data.copy(nodes = nextNodes, edges = nextEdges))
          editingNodeId = null
        }) { Text("Save") }
      },
      dismissButton = {
        TextButton(onClick = { editingNodeId = null }) { Text("Cancel") }
      },
    )
  }

  // Node Style / Shape / Color Bottom Sheet
  val stylingNode = stylingNodeId?.let { id -> data.nodes.firstOrNull { it.id == id } }
  if (stylingNode != null) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
      onDismissRequest = { stylingNodeId = null },
      sheetState = sheetState,
      containerColor = if (isDark) Color(0xFF0C1528) else MaterialTheme.colorScheme.surface,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Node Style • ${stylingNode.label}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
          IconButton(onClick = { stylingNodeId = null }) {
            Icon(Icons.Outlined.Close, contentDescription = "Close")
          }
        }
        Text("Shape", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          MindMapNodeType.entries.forEach { nt ->
            FilterChip(
              selected = stylingNode.nodeType == nt,
              onClick = {
                commitChange(data.copy(nodes = data.nodes.map { if (it.id == stylingNode.id) it.copy(nodeType = nt) else it }))
              },
              label = { Text(nt.label) },
            )
          }
        }
        Text("Gradient Color", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          VisualGradientPreset.entries.forEach { p ->
            val selected = stylingNode.colorPreset == p
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .clickable {
                  commitChange(data.copy(nodes = data.nodes.map { if (it.id == stylingNode.id) it.copy(colorPreset = p) else it }))
                }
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
  }
}

@Composable
private fun MiniMapControlChip(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  desc: String,
  enabled: Boolean = true,
  active: Boolean = false,
  onClick: () -> Unit,
) {
  Surface(
    shape = CircleShape,
    color = if (active) Color(0xFF0EA5E9).copy(alpha = 0.85f) else Color(0xFF0F172A).copy(alpha = 0.78f),
    border = BorderStroke(0.8.dp, if (active) Color(0xFF67E8F9) else Color.White.copy(alpha = 0.18f)),
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .size(34.dp)
      .clip(CircleShape)
      .clickable(enabled = enabled, onClick = onClick),
  ) {
    Box(contentAlignment = Alignment.Center) {
      Icon(
        imageVector = icon,
        contentDescription = desc,
        tint = if (enabled) Color.White else Color.White.copy(alpha = 0.35f),
        modifier = Modifier.size(16.dp),
      )
    }
  }
}

@Composable
private fun NodePillButton(
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  label: String,
  tint: Color,
  onClick: () -> Unit,
) {
  Row(
    modifier = Modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(50))
      .clickable(onClick = onClick)
      .padding(horizontal = 8.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(3.dp),
  ) {
    Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(15.dp))
    Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White, maxLines = 1)
  }
}

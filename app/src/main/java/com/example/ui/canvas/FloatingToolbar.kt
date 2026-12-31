package com.example.ui.canvas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.ChangeHistory
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CropFree
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.Hexagon
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LinearScale
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.Polyline
import androidx.compose.material.icons.outlined.RoundedCorner
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.ViewInAr
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CropFree
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Polyline
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.example.R
import com.example.data.local.InkStorageSerializer
import com.example.data.model.CanvasShapeKind
import com.example.data.model.InkTool
import com.example.ui.theme.InkPresetColors
import com.example.ui.theme.LocalNoteAiVisuals
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

private enum class ToolbarPanel {
  NONE,
  COLOR_AND_SIZE,
}

/**
 * Floating editorial drawing toolbar with 5 stock brushes, eraser toggle,
 * expandable color palette (presets + saved custom favorites), live-preview size slider,
 * and pro canvas tools (Text, Image, Shape, Ruler, Lasso, Table, Video, Pointer, Layers).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FloatingToolbar(
  selectedTool: InkTool,
  selectedColor: Color,
  brushSize: Float,
  strokeStabilization: Float = 0.25f,
  isEraserMode: Boolean,
  isTapeMode: Boolean = false,
  isTextBoxMode: Boolean = false,
  isShapeMode: Boolean = false,
  selectedShapeKind: CanvasShapeKind = CanvasShapeKind.RECTANGLE,
  shapeColorHex: String = "#0EA5E9",
  shapeStrokeWidthDp: Float = 3f,
  shapeFilled: Boolean = false,
  isRulerActive: Boolean = false,
  isLassoMode: Boolean = false,
  selectionMode: SelectionMode = SelectionMode.FREEHAND,
  isTapMultiSelect: Boolean = false,
  snapToGridEnabled: Boolean = false,
  angleSnapEnabled: Boolean = false,
  isPointerMode: Boolean = false,
  laserColorHex: String = "#FF2D55",
  layerCount: Int = 3,
  selectedTapeColorHex: String = TapeColorPresets.first().hex,
  customFavoriteColors: List<Color>,
  onSelectTool: (InkTool) -> Unit,
  onSelectColor: (Color) -> Unit,
  onSaveCustomColor: (Color) -> Unit,
  onRemoveCustomColor: (Color) -> Unit,
  onBrushSizeChange: (Float) -> Unit,
  onStrokeStabilizationChange: (Float) -> Unit = {},
  onAddCurrentToPenBox: () -> Unit = {},
  onToggleEraser: () -> Unit,
  onToggleTapeMode: () -> Unit = {},
  onToggleTextBoxMode: () -> Unit = {},
  onToggleShapeMode: () -> Unit = {},
  onSelectShapeKind: (CanvasShapeKind) -> Unit = {},
  onSelectShapeColor: (String) -> Unit = {},
  onShapeWidthChange: (Float) -> Unit = {},
  onToggleShapeFilled: () -> Unit = {},
  onToggleRuler: () -> Unit = {},
  onToggleLassoMode: () -> Unit = {},
  onSelectSelectionMode: (SelectionMode) -> Unit = {},
  onToggleTapMultiSelect: () -> Unit = {},
  onToggleSnapToGrid: () -> Unit = {},
  onToggleAngleSnap: () -> Unit = {},
  onOpenTablePicker: () -> Unit = {},
  onOpenVideoPicker: () -> Unit = {},
  onTogglePointerMode: () -> Unit = {},
  onSelectLaserColor: (String) -> Unit = {},
  onOpenImagePicker: () -> Unit = {},
  onOpenLayersPanel: () -> Unit = {},
  onSelectTapeColor: (String) -> Unit = {},
  modifier: Modifier = Modifier,
) {
  var activePanel by remember { mutableStateOf(ToolbarPanel.NONE) }
  var showCustomColorDialog by remember { mutableStateOf(false) }
  var activeTooltipLabel by remember { mutableStateOf<String?>(null) }
  var activeTooltipIcon by remember { mutableStateOf<ImageVector?>(null) }
  var tooltipNonce by remember { mutableLongStateOf(0L) }
  val isDark = LocalNoteAiVisuals.current.isDark
  val haptics = LocalHapticFeedback.current

  fun showToolToast(label: String, icon: ImageVector? = null) {
    activeTooltipLabel = label
    activeTooltipIcon = icon
    tooltipNonce++
  }

  LaunchedEffect(tooltipNonce) {
    if (tooltipNonce > 0L) {
      delay(1500L)
      activeTooltipLabel = null
    }
  }

  Column(
    modifier = modifier.widthIn(max = 580.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    // Crisp Floating Tool Name Pill Tooltip (shown for ~1.5s whenever any tool icon is tapped)
    AnimatedVisibility(
      visible = activeTooltipLabel != null,
      enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
      exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
    ) {
      Surface(
        modifier = Modifier.testTag("tool_name_tooltip_pill"),
        shape = RoundedCornerShape(50),
        color = if (isDark) Color(0xFF0B1325).copy(alpha = 0.96f) else Color(0xFF0F172A).copy(alpha = 0.94f),
        border = BorderStroke(
          1.2.dp,
          Brush.horizontalGradient(listOf(Color(0xFF22D3EE), Color(0xFF8B5CF6))),
        ),
        shadowElevation = 10.dp,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
          activeTooltipIcon?.let { icon ->
            Icon(
              imageVector = icon,
              contentDescription = null,
              tint = Color(0xFF67E8F9),
              modifier = Modifier.size(16.dp),
            )
          }
          Text(
            text = activeTooltipLabel ?: "",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = Color.White,
          )
        }
      }
    }

    // 4-Mode Selection Popover (Freehand Lasso, Rectangle/Box, Polygon, Tap)
    AnimatedVisibility(
      visible = isLassoMode,
      enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
      exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
    ) {
      Surface(
        modifier = Modifier.padding(horizontal = 12.dp).testTag("selection_mode_popover"),
        shape = RoundedCornerShape(22.dp),
        color = if (isDark) Color(0xFF0B1325).copy(alpha = 0.95f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        tonalElevation = 6.dp,
        shadowElevation = 10.dp,
        border = BorderStroke(
          1.1.dp,
          Brush.horizontalGradient(listOf(Color(0xFF22D3EE).copy(alpha = 0.6f), Color(0xFF8B5CF6).copy(alpha = 0.6f))),
        ),
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            SelectionMode.entries.forEach { mode ->
              val isSelected = selectionMode == mode
              val modeIcon = when (mode) {
                SelectionMode.FREEHAND -> if (isSelected) Icons.Rounded.Gesture else Icons.Outlined.Gesture
                SelectionMode.RECTANGLE -> if (isSelected) Icons.Rounded.CropFree else Icons.Outlined.CropFree
                SelectionMode.POLYGON -> if (isSelected) Icons.Rounded.Polyline else Icons.Outlined.Polyline
                SelectionMode.TAP -> if (isSelected) Icons.Rounded.TouchApp else Icons.Outlined.TouchApp
              }
              val accent = when (mode) {
                SelectionMode.FREEHAND -> Color(0xFF8B5CF6)
                SelectionMode.RECTANGLE -> Color(0xFF0EA5E9)
                SelectionMode.POLYGON -> Color(0xFF22D3EE)
                SelectionMode.TAP -> Color(0xFF10B981)
              }
              Surface(
                shape = RoundedCornerShape(16.dp),
                color = if (isSelected) accent.copy(alpha = if (isDark) 0.24f else 0.14f) else Color.Transparent,
                border = BorderStroke(
                  width = if (isSelected) 1.4.dp else 1.dp,
                  color = if (isSelected) accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                ),
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(16.dp))
                  .clickable {
                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSelectSelectionMode(mode)
                    showToolToast(mode.displayName, modeIcon)
                  }
                  .semantics { contentDescription = mode.displayName }
                  .testTag("selection_mode_${mode.name.lowercase()}"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                  Icon(
                    imageVector = modeIcon,
                    contentDescription = null,
                    tint = if (isSelected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                  )
                  Text(
                    text = mode.shortLabel,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    color = if (isSelected) {
                      if (isDark) Color.White else MaterialTheme.colorScheme.onSurface
                    } else {
                      MaterialTheme.colorScheme.onSurfaceVariant
                    },
                  )
                }
              }
            }
          }
          if (selectionMode == SelectionMode.TAP) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Surface(
                shape = RoundedCornerShape(50),
                color = if (isTapMultiSelect) Color(0xFF10B981).copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(
                  1.dp,
                  if (isTapMultiSelect) Color(0xFF10B981) else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(50))
                  .clickable {
                    onToggleTapMultiSelect()
                    showToolToast(
                      if (!isTapMultiSelect) "Multi-Select ON" else "Single-Tap Select",
                      Icons.Rounded.TouchApp,
                    )
                  }
                  .testTag("tap_multi_select_toggle"),
              ) {
                Text(
                  text = if (isTapMultiSelect) "✓ Multi-Select On" else "+ Multi-Select",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.SemiBold,
                  color = if (isTapMultiSelect) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
              }
              Text(
                text = "Tap items or drag a box",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          } else if (selectionMode == SelectionMode.POLYGON) {
            Text(
              text = "Tap corners • tap first point or Close to finish",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          // Compact Snap toggles row (default OFF so freehand stays natural)
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(50),
              color = if (snapToGridEnabled) Color(0xFF06B6D4).copy(alpha = if (isDark) 0.24f else 0.14f) else Color.Transparent,
              border = BorderStroke(
                width = if (snapToGridEnabled) 1.3.dp else 1.dp,
                color = if (snapToGridEnabled) Color(0xFF22D3EE) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
              ),
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(50))
                .clickable {
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onToggleSnapToGrid()
                  showToolToast(
                    if (!snapToGridEnabled) "Snap to Grid: On" else "Snap to Grid: Off",
                    Icons.Outlined.GridOn,
                  )
                }
                .semantics { contentDescription = if (snapToGridEnabled) "Snap to Grid enabled" else "Snap to Grid disabled" }
                .testTag("snap_to_grid_toggle"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.GridOn,
                  contentDescription = null,
                  tint = if (snapToGridEnabled) Color(0xFF22D3EE) else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text = "Snap Grid",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = if (snapToGridEnabled) FontWeight.Bold else FontWeight.Medium,
                  color = if (snapToGridEnabled) Color(0xFF0EA5E9) else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }

            Surface(
              shape = RoundedCornerShape(50),
              color = if (angleSnapEnabled) Color(0xFF8B5CF6).copy(alpha = if (isDark) 0.24f else 0.14f) else Color.Transparent,
              border = BorderStroke(
                width = if (angleSnapEnabled) 1.3.dp else 1.dp,
                color = if (angleSnapEnabled) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
              ),
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(50))
                .clickable {
                  haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  onToggleAngleSnap()
                  showToolToast(
                    if (!angleSnapEnabled) "Angle Snap (0°/45°/90°): On" else "Angle Snap: Off",
                    Icons.Outlined.Straighten,
                  )
                }
                .semantics { contentDescription = if (angleSnapEnabled) "Angle Snap enabled" else "Angle Snap disabled" }
                .testTag("angle_snap_toggle"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Straighten,
                  contentDescription = null,
                  tint = if (angleSnapEnabled) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(15.dp),
                )
                Text(
                  text = "Angle 0°/45°/90°",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = if (angleSnapEnabled) FontWeight.Bold else FontWeight.Medium,
                  color = if (angleSnapEnabled) Color(0xFF8B5CF6) else MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }
    }
    // Active Recall Tape color picker strip
    AnimatedVisibility(
      visible = isTapeMode,
      enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
      exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
    ) {
      Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        border = androidx.compose.foundation.BorderStroke(
          1.dp,
          MaterialTheme.colorScheme.outlineVariant,
        ),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = "Tape",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          TapeColorPresets.forEach { preset ->
            val presetColor = com.example.ui.components.parseHexColor(preset.hex)
            val isSelected = selectedTapeColorHex.equals(preset.hex, ignoreCase = true)
            ColorSwatchButton(
              color = presetColor,
              isSelected = isSelected,
              onClick = { onSelectTapeColor(preset.hex) },
              contentDesc = "Tape color ${preset.name}",
              testTag = "tape_color_${preset.name.lowercase()}",
            )
          }
        }
      }
    }

    // Compact Shape Tool Floating Strip
    AnimatedVisibility(
      visible = isShapeMode,
      enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
      exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
    ) {
      Surface(
        modifier = Modifier.padding(horizontal = 12.dp),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF22D3EE).copy(alpha = 0.45f)),
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          val basicShapes = remember { CanvasShapeKind.entries.filter { !it.isInfographic } }
          val infoShapes = remember { CanvasShapeKind.entries.filter { it.isInfographic && !it.isMindMapStamp } }
          val mindMapStamps = remember { CanvasShapeKind.entries.filter { it.isMindMapStamp } }

          fun iconForShape(kind: CanvasShapeKind) = when (kind) {
            CanvasShapeKind.LINE -> Icons.Outlined.HorizontalRule
            CanvasShapeKind.ARROW -> Icons.Outlined.NorthEast
            CanvasShapeKind.RECTANGLE -> Icons.Outlined.CropSquare
            CanvasShapeKind.OVAL -> Icons.Outlined.Circle
            CanvasShapeKind.TRIANGLE -> Icons.Outlined.ChangeHistory
            CanvasShapeKind.DIAMOND -> Icons.Outlined.Category
            CanvasShapeKind.STAR -> Icons.Outlined.StarOutline
            CanvasShapeKind.GRADIENT_BOX -> Icons.Outlined.RoundedCorner
            CanvasShapeKind.PILL_CARD -> Icons.Outlined.LinearScale
            CanvasShapeKind.DASHED_BOX -> Icons.Outlined.CropSquare
            CanvasShapeKind.DASHED_CIRCLE -> Icons.Outlined.Circle
            CanvasShapeKind.BOX_3D -> Icons.Outlined.ViewInAr
            CanvasShapeKind.CYLINDER_3D -> Icons.Outlined.Layers
            CanvasShapeKind.HEXAGON -> Icons.Outlined.Hexagon
            CanvasShapeKind.CURVED_CONNECTOR -> Icons.Outlined.Gesture
            CanvasShapeKind.DOTTED_CONNECTOR -> Icons.Outlined.MoreHoriz
            CanvasShapeKind.MM_CENTRAL -> Icons.Outlined.Circle
            CanvasShapeKind.MM_BRANCH -> Icons.Outlined.RoundedCorner
            CanvasShapeKind.MM_PROCESS -> Icons.Outlined.CropSquare
            CanvasShapeKind.MM_DECISION -> Icons.Outlined.Category
            CanvasShapeKind.MM_TERMINAL -> Icons.Outlined.LinearScale
          }

          // Row 1: Basic Shapes
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            basicShapes.forEach { kind ->
              val icon = iconForShape(kind)
              val selected = selectedShapeKind == kind
              ToolIconButton(
                label = kind.displayName,
                icon = icon,
                isSelected = selected,
                accentColor = Color(0xFF0EA5E9),
                onClick = {
                  showToolToast("Shape: ${kind.displayName}", icon)
                  onSelectShapeKind(kind)
                },
                onLongPressHint = { showToolToast("Shape: ${kind.displayName}", icon) },
                testTag = "shape_kind_${kind.name.lowercase()}",
              )
            }
            ToolIconButton(
              label = if (shapeFilled) "Shape Fill: On" else "Shape Fill: Off",
              icon = Icons.Outlined.FormatColorFill,
              isSelected = shapeFilled,
              accentColor = Color(0xFF0EA5E9),
              onClick = {
                showToolToast(
                  if (!shapeFilled) "Shape Fill: On" else "Shape Fill: Off",
                  Icons.Outlined.FormatColorFill,
                )
                onToggleShapeFilled()
              },
              onLongPressHint = { showToolToast("Toggle Shape Fill", Icons.Outlined.FormatColorFill) },
              testTag = "shape_fill_toggle",
            )
          }

          // Row 2: Infographic Cards, 3D Shapes & Smart Connectors
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            infoShapes.forEach { kind ->
              val icon = iconForShape(kind)
              val selected = selectedShapeKind == kind
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected) Color(0xFF8B5CF6).copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                border = androidx.compose.foundation.BorderStroke(
                  width = if (selected) 1.4.dp else 0.8.dp,
                  color = if (selected) Color(0xFF22D3EE) else MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable {
                    showToolToast("Infographic: ${kind.displayName}", icon)
                    onSelectShapeKind(kind)
                  }
                  .testTag("shape_kind_${kind.name.lowercase()}"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Icon(
                    imageVector = icon,
                    contentDescription = kind.displayName,
                    tint = if (selected) Color(0xFF22D3EE) else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = kind.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                  )
                }
              }
            }
          }

          // Row 3: Mind Map / Flow Stamps (tap '+' handle on any placed node to spawn connected child!)
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Text(
              text = "Flow:",
              style = MaterialTheme.typography.labelSmall,
              color = Color(0xFF22D3EE),
              modifier = Modifier.padding(start = 2.dp, end = 2.dp),
            )
            mindMapStamps.forEach { kind ->
              val icon = iconForShape(kind)
              val selected = selectedShapeKind == kind
              Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (selected) Color(0xFF06B6D4).copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = androidx.compose.foundation.BorderStroke(
                  width = if (selected) 1.4.dp else 0.8.dp,
                  color = if (selected) Color(0xFF22D3EE) else Color(0xFF8B5CF6).copy(alpha = 0.4f),
                ),
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(12.dp))
                  .clickable {
                    showToolToast("Mind Map: ${kind.displayName}", icon)
                    onSelectShapeKind(kind)
                  }
                  .testTag("shape_kind_${kind.name.lowercase()}"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                  Icon(
                    imageVector = icon,
                    contentDescription = kind.displayName,
                    tint = if (selected) Color(0xFF22D3EE) else Color(0xFFA78BFA),
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = kind.displayName,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                  )
                }
              }
            }
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            ProShapeColorPresets.forEach { hex ->
              ColorSwatchButton(
                color = com.example.ui.components.parseHexColor(hex),
                isSelected = shapeColorHex.equals(hex, true),
                onClick = { onSelectShapeColor(hex) },
                contentDesc = "Shape color $hex",
                testTag = "shape_color_$hex",
              )
            }
            Box(
              modifier =
                Modifier
                  .width(1.dp)
                  .height(20.dp)
                  .background(MaterialTheme.colorScheme.outlineVariant),
            )
            Text(
              text = "${shapeStrokeWidthDp.roundToInt()}dp",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier =
                Modifier
                  .minimumInteractiveComponentSize()
                  .clip(RoundedCornerShape(8.dp))
                  .clickable {
                    val next = when {
                      shapeStrokeWidthDp < 3f -> 3f
                      shapeStrokeWidthDp < 6f -> 6f
                      shapeStrokeWidthDp < 9f -> 9f
                      else -> 2f
                    }
                    onShapeWidthChange(next)
                  }
                  .padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }
    }

    // Compact Laser Pointer Color Pill
    AnimatedVisibility(
      visible = isPointerMode,
      enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
      exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
    ) {
      Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFFFF2D55).copy(alpha = 0.45f)),
        shadowElevation = 8.dp,
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text("Laser", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          listOf("#FF2D55" to "Red", "#22D3EE" to "Cyan", "#A855F7" to "Violet").forEach { (hex, name) ->
            ColorSwatchButton(
              color = com.example.ui.components.parseHexColor(hex),
              isSelected = laserColorHex.equals(hex, true),
              onClick = { onSelectLaserColor(hex) },
              contentDesc = "Laser color $name",
              testTag = "laser_color_${name.lowercase()}",
            )
          }
        }
      }
    }

    // Expandable brush settings drawer (Color Palette + Size Slider)
    AnimatedVisibility(
      visible = activePanel == ToolbarPanel.COLOR_AND_SIZE && !isEraserMode && !isTapeMode && !isTextBoxMode && !isShapeMode && !isLassoMode && !isPointerMode,
      enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
      exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom),
    ) {
      Surface(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 6.dp,
        shadowElevation = 10.dp,
        border = androidx.compose.foundation.BorderStroke(
          1.dp,
          MaterialTheme.colorScheme.outlineVariant,
        ),
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          // Header with tool label & live circular preview dot
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                border = BorderStroke(
                  1.dp,
                  Brush.horizontalGradient(listOf(Color(0xFF22D3EE).copy(alpha = 0.6f), Color(0xFF8B5CF6).copy(alpha = 0.5f))),
                ),
                modifier = Modifier.testTag("brush_popover_tool_badge"),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Icon(
                    imageVector = iconForTool(selectedTool, selected = true),
                    contentDescription = null,
                    tint = Color(0xFF0EA5E9),
                    modifier = Modifier.size(16.dp),
                  )
                  Text(
                    text = selectedTool.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
              val eps = InkStorageSerializer.safeEpsilonFor(brushSize, selectedTool.defaultEpsilon)
              Text(
                text = "${stringResource(R.string.canvas_brush_size)}: ${String.format(java.util.Locale.US, "%.1f", brushSize)} px  •  ε = $eps",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }

            // Live brush dot preview
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Box(
                modifier =
                  Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
              ) {
                val visualSize = brushSize.coerceIn(4f, 38f).dp
                val previewAlpha =
                  if (selectedTool == InkTool.HIGHLIGHTER || selectedTool == InkTool.PENCIL) {
                    selectedTool.alpha
                  } else {
                    1f
                  }
                Box(
                  modifier =
                    Modifier
                      .size(visualSize)
                      .clip(CircleShape)
                      .background(selectedColor.copy(alpha = previewAlpha)),
                )
              }
              IconButton(
                onClick = { activePanel = ToolbarPanel.NONE },
                modifier = Modifier.testTag("close_brush_panel_button"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Close,
                  contentDescription = stringResource(R.string.action_close),
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }

          // Smooth Size Slider
          Slider(
            value = brushSize.coerceIn(selectedTool.minSize, selectedTool.maxSize),
            onValueChange = onBrushSizeChange,
            valueRange = selectedTool.minSize..selectedTool.maxSize,
            colors = SliderDefaults.colors(
              thumbColor = MaterialTheme.colorScheme.primary,
              activeTrackColor = MaterialTheme.colorScheme.primary,
              inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
            modifier = Modifier.fillMaxWidth().testTag("brush_size_slider"),
          )

          // Stroke Stabilization Slider (0% - 100%) + 1-line helper subtitle
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = stringResource(R.string.canvas_stroke_stabilization),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              val clampedStab = strokeStabilization.coerceIn(0f, 1f)
              Text(
                text = "${(clampedStab * 100).roundToInt()}% • ${StrokeStabilizer.labelForLevel(clampedStab)}",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF0EA5E9),
              )
            }
            Slider(
              value = strokeStabilization.coerceIn(0f, 1f),
              onValueChange = onStrokeStabilizationChange,
              valueRange = 0f..1f,
              colors = SliderDefaults.colors(
                thumbColor = Color(0xFF22D3EE),
                activeTrackColor = Color(0xFF0EA5E9),
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
              ),
              modifier = Modifier.fillMaxWidth().testTag("stroke_stabilization_slider"),
            )
            Text(
              text = stringResource(R.string.canvas_stroke_stabilization_hint),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.testTag("stroke_stabilization_hint"),
            )
          }

          // Save current brush preset directly to floating Pen Box
          Surface(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .clickable(onClick = onAddCurrentToPenBox)
              .testTag("add_to_pen_box_button"),
            shape = RoundedCornerShape(14.dp),
            color = Color(0xFF0EA5E9).copy(alpha = 0.14f),
            border = androidx.compose.foundation.BorderStroke(
              1.dp,
              Color(0xFF22D3EE).copy(alpha = 0.55f),
            ),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = Color(0xFF0EA5E9),
                modifier = Modifier.size(16.dp),
              )
              Spacer(Modifier.width(6.dp))
              Text(
                text = "Add to Pen Box",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

          // Preset + Saved Favorite Color Swatches
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            InkPresetColors.forEachIndexed { index, swatchColor ->
              ColorSwatchButton(
                color = swatchColor,
                isSelected = selectedColor.toArgb() == swatchColor.toArgb(),
                onClick = { onSelectColor(swatchColor) },
                contentDesc = "Preset ink color ${index + 1}",
                testTag = "color_swatch_$index",
              )
            }

            if (customFavoriteColors.isNotEmpty()) {
              Box(
                modifier =
                  Modifier
                    .padding(horizontal = 4.dp)
                    .width(1.dp)
                    .height(24.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant),
              )
              customFavoriteColors.forEachIndexed { idx, favColor ->
                ColorSwatchButton(
                  color = favColor,
                  isSelected = selectedColor.toArgb() == favColor.toArgb(),
                  onClick = { onSelectColor(favColor) },
                  contentDesc = "Favorite color ${idx + 1}",
                  testTag = "favorite_color_$idx",
                )
              }
            }

            // Add custom color button
            Box(
              modifier =
                Modifier
                  .minimumInteractiveComponentSize()
                  .size(36.dp)
                  .clip(CircleShape)
                  .background(MaterialTheme.colorScheme.surfaceVariant)
                  .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outline,
                    shape = CircleShape,
                  )
                  .clickable { showCustomColorDialog = true }
                  .testTag("add_custom_color_button"),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = stringResource(R.string.action_add_color),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }
    }

    // Main Floating Tool Pill
    Surface(
      modifier = Modifier.padding(horizontal = 12.dp),
      shape = RoundedCornerShape(28.dp),
      color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
      tonalElevation = 6.dp,
      shadowElevation = 12.dp,
      border = androidx.compose.foundation.BorderStroke(
        1.dp,
        MaterialTheme.colorScheme.outlineVariant,
      ),
    ) {
      Row(
        modifier =
          Modifier
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        InkTool.entries.forEach { tool ->
          val isSelected = !isEraserMode && !isTapeMode && !isTextBoxMode && !isShapeMode && !isLassoMode && !isPointerMode && selectedTool == tool
          val toolIcon = iconForTool(tool, isSelected)
          ToolIconButton(
            label = tool.displayName,
            icon = toolIcon,
            isSelected = isSelected,
            accentColor =
              if (tool == InkTool.HIGHLIGHTER && isSelected) {
                selectedColor.copy(alpha = 0.7f)
              } else {
                MaterialTheme.colorScheme.primary
              },
            onClick = {
              showToolToast(tool.displayName, toolIcon)
              onSelectTool(tool)
            },
            onLongPressHint = { showToolToast(tool.displayName, toolIcon) },
            testTag = "tool_${tool.name.lowercase()}",
          )
        }

        // Subtle separator before eraser, tape, and color/size controls
        Box(
          modifier =
            Modifier
              .padding(horizontal = 4.dp)
              .width(1.dp)
              .height(26.dp)
              .background(MaterialTheme.colorScheme.outlineVariant),
        )

        val eraserLabel = stringResource(R.string.canvas_tool_eraser)
        val eraserIcon = if (isEraserMode) Icons.Rounded.AutoFixHigh else Icons.Outlined.AutoFixHigh
        ToolIconButton(
          label = eraserLabel,
          icon = eraserIcon,
          isSelected = isEraserMode,
          accentColor = MaterialTheme.colorScheme.tertiary,
          onClick = {
            if (!isEraserMode) {
              activePanel = ToolbarPanel.NONE
            }
            showToolToast(eraserLabel, eraserIcon)
            onToggleEraser()
          },
          onLongPressHint = { showToolToast(eraserLabel, eraserIcon) },
          testTag = "tool_eraser",
        )

        // Floating Canvas Text Box (`T`) Tool
        val textIcon = if (isTextBoxMode) Icons.Rounded.Title else Icons.Outlined.Title
        ToolIconButton(
          label = "Text Box",
          icon = textIcon,
          isSelected = isTextBoxMode,
          accentColor = Color(0xFF8B5CF6),
          onClick = {
            if (!isTextBoxMode) {
              activePanel = ToolbarPanel.NONE
            }
            showToolToast("Text Box", textIcon)
            onToggleTextBoxMode()
          },
          onLongPressHint = { showToolToast("Text Box", textIcon) },
          testTag = "tool_text_box",
        )

        // Canvas Image Input Tool (Gallery / Camera)
        ToolIconButton(
          label = "Insert Image",
          icon = Icons.Outlined.AddPhotoAlternate,
          isSelected = false,
          accentColor = Color(0xFF0EA5E9),
          onClick = {
            activePanel = ToolbarPanel.NONE
            showToolToast("Insert Image", Icons.Outlined.AddPhotoAlternate)
            onOpenImagePicker()
          },
          onLongPressHint = { showToolToast("Insert Image", Icons.Outlined.AddPhotoAlternate) },
          testTag = "tool_canvas_image",
        )

        // Active Recall Tape Tool toggle (distinct Label/band icon)
        val tapeIcon = if (isTapeMode) Icons.Rounded.Label else Icons.Outlined.Label
        ToolIconButton(
          label = "Recall Tape",
          icon = tapeIcon,
          isSelected = isTapeMode,
          accentColor = com.example.ui.components.parseHexColor(selectedTapeColorHex),
          onClick = {
            if (!isTapeMode) {
              activePanel = ToolbarPanel.NONE
            }
            showToolToast("Recall Tape", tapeIcon)
            onToggleTapeMode()
          },
          onLongPressHint = { showToolToast("Recall Tape", tapeIcon) },
          testTag = "tool_tape",
        )

        // Shape Vector Tool
        val shapeIcon = if (isShapeMode) Icons.Rounded.Category else Icons.Outlined.Category
        ToolIconButton(
          label = "Shape",
          icon = shapeIcon,
          isSelected = isShapeMode,
          accentColor = Color(0xFF0EA5E9),
          onClick = {
            activePanel = ToolbarPanel.NONE
            showToolToast("Shape", shapeIcon)
            onToggleShapeMode()
          },
          onLongPressHint = { showToolToast("Shape", shapeIcon) },
          testTag = "tool_shape",
        )

        // Virtual Ruler Overlay Tool
        val rulerIcon = if (isRulerActive) Icons.Rounded.Straighten else Icons.Outlined.Straighten
        ToolIconButton(
          label = "Line / Ruler",
          icon = rulerIcon,
          isSelected = isRulerActive,
          accentColor = Color(0xFF22D3EE),
          onClick = {
            activePanel = ToolbarPanel.NONE
            showToolToast("Line / Ruler", rulerIcon)
            onToggleRuler()
          },
          onLongPressHint = { showToolToast("Line / Ruler", rulerIcon) },
          testTag = "tool_ruler",
        )

        // Unified Select / Lasso Tool (opens 4-mode popover)
        val selectIcon = when {
          !isLassoMode -> Icons.Outlined.Gesture
          selectionMode == SelectionMode.RECTANGLE -> Icons.Rounded.CropFree
          selectionMode == SelectionMode.POLYGON -> Icons.Rounded.Polyline
          selectionMode == SelectionMode.TAP -> Icons.Rounded.TouchApp
          else -> Icons.Rounded.Gesture
        }
        val selectLabel = if (isLassoMode) selectionMode.displayName else "Select / Lasso"
        ToolIconButton(
          label = selectLabel,
          icon = selectIcon,
          isSelected = isLassoMode,
          accentColor = Color(0xFF8B5CF6),
          onClick = {
            activePanel = ToolbarPanel.NONE
            showToolToast(if (!isLassoMode) selectionMode.displayName else "Select / Lasso", selectIcon)
            onToggleLassoMode()
          },
          onLongPressHint = { showToolToast("Select / Lasso (${selectionMode.shortLabel})", selectIcon) },
          testTag = "tool_lasso",
        )

        // Editable Table Tool
        ToolIconButton(
          label = "Table",
          icon = Icons.Outlined.TableChart,
          isSelected = false,
          accentColor = Color(0xFF10B981),
          onClick = {
            activePanel = ToolbarPanel.NONE
            showToolToast("Table", Icons.Outlined.TableChart)
            onOpenTablePicker()
          },
          onLongPressHint = { showToolToast("Table", Icons.Outlined.TableChart) },
          testTag = "tool_table",
        )

        // Video Attachment Tool
        ToolIconButton(
          label = "Video",
          icon = Icons.Outlined.VideoLibrary,
          isSelected = false,
          accentColor = Color(0xFFF59E0B),
          onClick = {
            activePanel = ToolbarPanel.NONE
            showToolToast("Video", Icons.Outlined.VideoLibrary)
            onOpenVideoPicker()
          },
          onLongPressHint = { showToolToast("Video", Icons.Outlined.VideoLibrary) },
          testTag = "tool_video",
        )

        // Ephemeral Laser Pointer Tool
        val pointerIcon = if (isPointerMode) Icons.Rounded.FiberManualRecord else Icons.Outlined.FiberManualRecord
        ToolIconButton(
          label = "Laser Pointer",
          icon = pointerIcon,
          isSelected = isPointerMode,
          accentColor = com.example.ui.components.parseHexColor(laserColorHex),
          onClick = {
            activePanel = ToolbarPanel.NONE
            showToolToast("Laser Pointer", pointerIcon)
            onTogglePointerMode()
          },
          onLongPressHint = { showToolToast("Laser Pointer", pointerIcon) },
          testTag = "tool_pointer",
        )

        // Layers Panel Button (distinct stacked Layers icon)
        Box(contentAlignment = Alignment.Center) {
          ToolIconButton(
            label = "Layers ($layerCount)",
            icon = Icons.Outlined.Layers,
            isSelected = false,
            accentColor = Color(0xFF22D3EE),
            onClick = {
              activePanel = ToolbarPanel.NONE
              showToolToast("Layers ($layerCount)", Icons.Outlined.Layers)
              onOpenLayersPanel()
            },
            onLongPressHint = { showToolToast("Layers ($layerCount)", Icons.Outlined.Layers) },
            testTag = "tool_layers",
          )
        }

        // Color dot + size trigger
        Box(
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .clip(CircleShape)
              .combinedClickable(
                onClick = {
                  showToolToast("${selectedTool.displayName} • Color & Size", iconForTool(selectedTool, true))
                  if (isEraserMode) {
                    onToggleEraser()
                    activePanel = ToolbarPanel.COLOR_AND_SIZE
                  } else {
                    activePanel =
                      if (activePanel == ToolbarPanel.COLOR_AND_SIZE) {
                        ToolbarPanel.NONE
                      } else {
                        ToolbarPanel.COLOR_AND_SIZE
                      }
                  }
                },
                onLongClick = {
                  haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                  showToolToast("Color & Size Settings", iconForTool(selectedTool, true))
                },
                onLongClickLabel = "Brush color and size settings",
              )
              .padding(6.dp)
              .semantics { contentDescription = "Brush color and size settings" }
              .testTag("open_brush_panel_button"),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier =
              Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(
                  if (activePanel == ToolbarPanel.COLOR_AND_SIZE && !isEraserMode) {
                    MaterialTheme.colorScheme.primaryContainer
                  } else {
                    Color.Transparent
                  }
                )
                .border(
                  width = 1.5.dp,
                  color =
                    if (activePanel == ToolbarPanel.COLOR_AND_SIZE && !isEraserMode) {
                      MaterialTheme.colorScheme.primary
                    } else {
                      MaterialTheme.colorScheme.outlineVariant
                    },
                  shape = CircleShape,
                ),
            contentAlignment = Alignment.Center,
          ) {
            Box(
              modifier =
                Modifier
                  .size(18.dp)
                  .clip(CircleShape)
                  .background(selectedColor)
                  .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape),
            )
          }
        }

        // Extra tune icon cue for size & stabilization slider discoverability
        ToolIconButton(
          label = "${selectedTool.displayName} Settings",
          icon = Icons.Rounded.Tune,
          isSelected = activePanel == ToolbarPanel.COLOR_AND_SIZE && !isEraserMode,
          accentColor = MaterialTheme.colorScheme.primary,
          onClick = {
            showToolToast("${selectedTool.displayName} Settings", Icons.Rounded.Tune)
            if (isEraserMode) onToggleEraser()
            activePanel =
              if (activePanel == ToolbarPanel.COLOR_AND_SIZE) {
                ToolbarPanel.NONE
              } else {
                ToolbarPanel.COLOR_AND_SIZE
              }
          },
          onLongPressHint = { showToolToast("${selectedTool.displayName} Settings", Icons.Rounded.Tune) },
          testTag = "toolbar_tune_button",
        )
      }
    }
  }

  if (showCustomColorDialog) {
    CustomColorPickerDialog(
      initialColor = selectedColor,
      onDismiss = { showCustomColorDialog = false },
      onSave = { newColor ->
        onSaveCustomColor(newColor)
        showCustomColorDialog = false
      },
    )
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ToolIconButton(
  label: String,
  icon: ImageVector,
  isSelected: Boolean,
  accentColor: Color,
  onClick: () -> Unit,
  onLongPressHint: () -> Unit = {},
  testTag: String,
) {
  var showPopupTooltip by remember { mutableStateOf(false) }
  var popupNonce by remember { mutableLongStateOf(0L) }
  val haptics = LocalHapticFeedback.current
  val density = LocalDensity.current
  val popupOffsetPx = with(density) { 52.dp.roundToPx() }

  LaunchedEffect(popupNonce) {
    if (showPopupTooltip) {
      delay(1800L)
      showPopupTooltip = false
    }
  }

  Box(contentAlignment = Alignment.Center) {
    Box(
      modifier =
        Modifier
          .minimumInteractiveComponentSize()
          .clip(RoundedCornerShape(18.dp))
          .background(
            if (isSelected) accentColor.copy(alpha = 0.16f) else Color.Transparent,
          )
          .combinedClickable(
            onClick = {
              showPopupTooltip = false
              onClick()
            },
            onLongClick = {
              haptics.performHapticFeedback(HapticFeedbackType.LongPress)
              showPopupTooltip = true
              popupNonce++
              onLongPressHint()
            },
            onLongClickLabel = label,
          )
          .padding(horizontal = 10.dp, vertical = 10.dp)
          .semantics { contentDescription = label }
          .testTag(testTag),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(22.dp),
      )
    }

    if (showPopupTooltip) {
      Popup(
        alignment = Alignment.TopCenter,
        offset = IntOffset(0, -popupOffsetPx),
        onDismissRequest = { showPopupTooltip = false },
        properties = PopupProperties(focusable = false),
      ) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Color(0xFF0B1325).copy(alpha = 0.96f),
          border = BorderStroke(1.dp, Color(0xFF22D3EE).copy(alpha = 0.7f)),
          shadowElevation = 8.dp,
        ) {
          Text(
            text = label,
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun ColorSwatchButton(
  color: Color,
  isSelected: Boolean,
  onClick: () -> Unit,
  contentDesc: String,
  testTag: String,
) {
  Box(
    modifier =
      Modifier
        .minimumInteractiveComponentSize()
        .clip(CircleShape)
        .clickable(onClick = onClick)
        .semantics { contentDescription = contentDesc }
        .testTag(testTag),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier =
        Modifier
          .size(32.dp)
          .clip(CircleShape)
          .background(color)
          .border(
            width = if (isSelected) 2.5.dp else 1.dp,
            color =
              if (isSelected) {
                MaterialTheme.colorScheme.primary
              } else {
                MaterialTheme.colorScheme.outlineVariant
              },
            shape = CircleShape,
          ),
      contentAlignment = Alignment.Center,
    ) {
      if (isSelected) {
        val luminance = (0.299f * color.red + 0.587f * color.green + 0.114f * color.blue)
        Icon(
          imageVector = Icons.Outlined.Check,
          contentDescription = null,
          tint = if (luminance > 0.6f) Color.Black else Color.White,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@Composable
private fun CustomColorPickerDialog(
  initialColor: Color,
  onDismiss: () -> Unit,
  onSave: (Color) -> Unit,
) {
  val hsv = remember {
    FloatArray(3).also { out ->
      android.graphics.Color.colorToHSV(initialColor.toArgb(), out)
    }
  }
  var hue by remember { mutableFloatStateOf(hsv[0]) }
  var saturation by remember { mutableFloatStateOf(hsv[1].coerceAtLeast(0.25f)) }
  var value by remember { mutableFloatStateOf(hsv[2].coerceAtLeast(0.35f)) }

  val previewColor = remember(hue, saturation, value) {
    Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value)))
  }
  val hexLabel = remember(previewColor) {
    String.format(java.util.Locale.US, "#%06X", 0xFFFFFF and previewColor.toArgb())
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = stringResource(R.string.canvas_custom_color_title),
        style = MaterialTheme.typography.headlineSmall,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(previewColor)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
          )
          Column {
            Text(
              text = hexLabel,
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Saved locally in favorites",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        Column {
          Text(text = "Hue (${hue.roundToInt()}°)", style = MaterialTheme.typography.labelMedium)
          Slider(value = hue, onValueChange = { hue = it }, valueRange = 0f..360f)
        }
        Column {
          Text(
            text = "Saturation (${(saturation * 100).roundToInt()}%)",
            style = MaterialTheme.typography.labelMedium,
          )
          Slider(value = saturation, onValueChange = { saturation = it }, valueRange = 0f..1f)
        }
        Column {
          Text(
            text = "Brightness (${(value * 100).roundToInt()}%)",
            style = MaterialTheme.typography.labelMedium,
          )
          Slider(value = value, onValueChange = { value = it }, valueRange = 0.1f..1f)
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = { onSave(previewColor) },
        modifier = Modifier.testTag("save_custom_color_confirm"),
      ) {
        Text(stringResource(R.string.action_save_color))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

private fun iconForTool(tool: InkTool, selected: Boolean): ImageVector =
  when (tool) {
    InkTool.PRESSURE_PEN -> if (selected) Icons.Rounded.Draw else Icons.Outlined.Draw
    InkTool.MARKER -> if (selected) Icons.Rounded.Brush else Icons.Outlined.Brush
    InkTool.HIGHLIGHTER -> Icons.Outlined.BorderColor
    InkTool.DASHED_LINE ->
      if (selected) Icons.Rounded.HorizontalRule else Icons.Outlined.HorizontalRule
    InkTool.CALLIGRAPHY -> if (selected) Icons.Rounded.Tune else Icons.Outlined.Edit
    InkTool.PENCIL -> if (selected) Icons.Rounded.Edit else Icons.Outlined.Edit
  }

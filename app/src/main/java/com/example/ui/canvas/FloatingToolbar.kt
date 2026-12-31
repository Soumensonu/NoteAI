package com.example.ui.canvas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.CropSquare
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FiberManualRecord
import androidx.compose.material.icons.outlined.FormatColorFill
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.NorthEast
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Title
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.InkStorageSerializer
import com.example.data.model.CanvasShapeKind
import com.example.data.model.InkTool
import com.example.ui.theme.InkPresetColors
import kotlin.math.roundToInt

private enum class ToolbarPanel {
  NONE,
  COLOR_AND_SIZE,
}

/**
 * Floating editorial drawing toolbar with 5 stock brushes, eraser toggle,
 * expandable color palette (presets + saved custom favorites), live-preview size slider,
 * and pro canvas tools (Text, Image, Shape, Ruler, Lasso, Table, Video, Pointer, Layers).
 */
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

  Column(
    modifier = modifier.widthIn(max = 580.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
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
          Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            CanvasShapeKind.entries.forEach { kind ->
              val icon = when (kind) {
                CanvasShapeKind.LINE -> Icons.Outlined.HorizontalRule
                CanvasShapeKind.ARROW -> Icons.Outlined.NorthEast
                CanvasShapeKind.RECTANGLE -> Icons.Outlined.CropSquare
                CanvasShapeKind.OVAL -> Icons.Outlined.Circle
                CanvasShapeKind.TRIANGLE -> Icons.Outlined.ChangeHistory
                CanvasShapeKind.DIAMOND -> Icons.Outlined.Category
                CanvasShapeKind.STAR -> Icons.Outlined.StarOutline
              }
              val selected = selectedShapeKind == kind
              ToolIconButton(
                label = kind.displayName,
                icon = icon,
                isSelected = selected,
                accentColor = Color(0xFF0EA5E9),
                onClick = { onSelectShapeKind(kind) },
                testTag = "shape_kind_${kind.name.lowercase()}",
              )
            }
            IconButton(
              onClick = onToggleShapeFilled,
              modifier = Modifier.testTag("shape_fill_toggle"),
            ) {
              Icon(
                imageVector = Icons.Outlined.FormatColorFill,
                contentDescription = "Toggle shape fill",
                tint = if (shapeFilled) Color(0xFF0EA5E9) else MaterialTheme.colorScheme.onSurfaceVariant,
              )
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
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = "${selectedTool.displayName} • ${stringResource(R.string.canvas_brush_size)}",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              val eps = InkStorageSerializer.safeEpsilonFor(brushSize, selectedTool.defaultEpsilon)
              Text(
                text = "${String.format(java.util.Locale.US, "%.1f", brushSize)} px  •  ε = $eps",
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

          // Stroke Stabilization Slider (0% - 100%)
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = "Stroke Stabilization",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "${(strokeStabilization.coerceIn(0f, 1f) * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelMedium,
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
          ToolIconButton(
            label = tool.displayName,
            icon = iconForTool(tool, isSelected),
            isSelected = isSelected,
            accentColor =
              if (tool == InkTool.HIGHLIGHTER && isSelected) {
                selectedColor.copy(alpha = 0.7f)
              } else {
                MaterialTheme.colorScheme.primary
              },
            onClick = { onSelectTool(tool) },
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

        ToolIconButton(
          label = stringResource(R.string.canvas_tool_eraser),
          icon = if (isEraserMode) Icons.Rounded.AutoFixHigh else Icons.Outlined.AutoFixHigh,
          isSelected = isEraserMode,
          accentColor = MaterialTheme.colorScheme.tertiary,
          onClick = {
            if (!isEraserMode) {
              activePanel = ToolbarPanel.NONE
            }
            onToggleEraser()
          },
          testTag = "tool_eraser",
        )

        // Floating Canvas Text Box (`T`) Tool
        ToolIconButton(
          label = "Text Box",
          icon = if (isTextBoxMode) Icons.Rounded.Title else Icons.Outlined.Title,
          isSelected = isTextBoxMode,
          accentColor = Color(0xFF8B5CF6),
          onClick = {
            if (!isTextBoxMode) {
              activePanel = ToolbarPanel.NONE
            }
            onToggleTextBoxMode()
          },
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
            onOpenImagePicker()
          },
          testTag = "tool_canvas_image",
        )

        // Active Recall Tape Tool toggle (distinct Label/band icon)
        ToolIconButton(
          label = "Recall Tape",
          icon = if (isTapeMode) Icons.Rounded.Label else Icons.Outlined.Label,
          isSelected = isTapeMode,
          accentColor = com.example.ui.components.parseHexColor(selectedTapeColorHex),
          onClick = {
            if (!isTapeMode) {
              activePanel = ToolbarPanel.NONE
            }
            onToggleTapeMode()
          },
          testTag = "tool_tape",
        )

        // Shape Vector Tool
        ToolIconButton(
          label = "Shapes",
          icon = if (isShapeMode) Icons.Rounded.Category else Icons.Outlined.Category,
          isSelected = isShapeMode,
          accentColor = Color(0xFF0EA5E9),
          onClick = {
            activePanel = ToolbarPanel.NONE
            onToggleShapeMode()
          },
          testTag = "tool_shape",
        )

        // Virtual Ruler Overlay Tool
        ToolIconButton(
          label = "Ruler",
          icon = if (isRulerActive) Icons.Rounded.Straighten else Icons.Outlined.Straighten,
          isSelected = isRulerActive,
          accentColor = Color(0xFF22D3EE),
          onClick = {
            activePanel = ToolbarPanel.NONE
            onToggleRuler()
          },
          testTag = "tool_ruler",
        )

        // Lasso Selection Tool
        ToolIconButton(
          label = "Lasso",
          icon = if (isLassoMode) Icons.Rounded.Gesture else Icons.Outlined.Gesture,
          isSelected = isLassoMode,
          accentColor = Color(0xFF8B5CF6),
          onClick = {
            activePanel = ToolbarPanel.NONE
            onToggleLassoMode()
          },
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
            onOpenTablePicker()
          },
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
            onOpenVideoPicker()
          },
          testTag = "tool_video",
        )

        // Ephemeral Laser Pointer Tool
        ToolIconButton(
          label = "Pointer",
          icon = if (isPointerMode) Icons.Rounded.FiberManualRecord else Icons.Outlined.FiberManualRecord,
          isSelected = isPointerMode,
          accentColor = com.example.ui.components.parseHexColor(laserColorHex),
          onClick = {
            activePanel = ToolbarPanel.NONE
            onTogglePointerMode()
          },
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
              onOpenLayersPanel()
            },
            testTag = "tool_layers",
          )
        }

        // Color dot + size trigger
        Box(
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .clip(CircleShape)
              .clickable {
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
              }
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

        // Extra tune icon cue for size slider discoverability
        IconButton(
          onClick = {
            if (isEraserMode) onToggleEraser()
            activePanel =
              if (activePanel == ToolbarPanel.COLOR_AND_SIZE) {
                ToolbarPanel.NONE
              } else {
                ToolbarPanel.COLOR_AND_SIZE
              }
          },
          modifier = Modifier.testTag("toolbar_tune_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Tune,
            contentDescription = stringResource(R.string.canvas_brush_size),
            tint =
              if (activePanel == ToolbarPanel.COLOR_AND_SIZE && !isEraserMode) {
                MaterialTheme.colorScheme.primary
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
            modifier = Modifier.size(20.dp),
          )
        }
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

@Composable
private fun ToolIconButton(
  label: String,
  icon: ImageVector,
  isSelected: Boolean,
  accentColor: Color,
  onClick: () -> Unit,
  testTag: String,
) {
  Box(
    modifier =
      Modifier
        .minimumInteractiveComponentSize()
        .clip(RoundedCornerShape(18.dp))
        .background(
          if (isSelected) accentColor.copy(alpha = 0.14f) else Color.Transparent,
        )
        .clickable(onClick = onClick)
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

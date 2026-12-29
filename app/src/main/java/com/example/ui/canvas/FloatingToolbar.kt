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
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.outlined.Layers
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
import com.example.data.model.InkTool
import com.example.ui.theme.InkPresetColors
import kotlin.math.roundToInt

private enum class ToolbarPanel {
  NONE,
  COLOR_AND_SIZE,
}

/**
 * Floating editorial drawing toolbar with 5 stock brushes, eraser toggle,
 * expandable color palette (presets + saved custom favorites), and live-preview size slider.
 */
@Composable
fun FloatingToolbar(
  selectedTool: InkTool,
  selectedColor: Color,
  brushSize: Float,
  isEraserMode: Boolean,
  isTapeMode: Boolean = false,
  selectedTapeColorHex: String = TapeColorPresets.first().hex,
  customFavoriteColors: List<Color>,
  onSelectTool: (InkTool) -> Unit,
  onSelectColor: (Color) -> Unit,
  onSaveCustomColor: (Color) -> Unit,
  onRemoveCustomColor: (Color) -> Unit,
  onBrushSizeChange: (Float) -> Unit,
  onToggleEraser: () -> Unit,
  onToggleTapeMode: () -> Unit = {},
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

    // Expandable brush settings drawer (Color Palette + Size Slider)
    AnimatedVisibility(
      visible = activePanel == ToolbarPanel.COLOR_AND_SIZE && !isEraserMode && !isTapeMode,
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
          val isSelected = !isEraserMode && !isTapeMode && selectedTool == tool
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

        // Active Recall Tape Tool toggle
        ToolIconButton(
          label = "Recall Tape",
          icon = if (isTapeMode) Icons.Rounded.Layers else Icons.Outlined.Layers,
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
    InkTool.PENCIL -> if (selected) Icons.Rounded.Edit else Icons.Outlined.Edit
  }

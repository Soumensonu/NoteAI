package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalNoteAiVisuals
import java.util.Locale

/**
 * Interactive glassmorphic Custom Color Picker dialog built with Jetpack Compose Canvas.
 * Supports Hue/Saturation 2D box selection, Value/Brightness slider, live preview swatch,
 * and bidirectional Hex code input.
 */
@Composable
fun CustomColorPickerDialog(
  initialColorHex: String,
  onDismiss: () -> Unit,
  onSelectColor: (String) -> Unit,
) {
  val visuals = LocalNoteAiVisuals.current
  val initialHsv = remember(initialColorHex) {
    val parsed = parseHexColor(initialColorHex, Color(0xFF7C4DFF))
    FloatArray(3).also { android.graphics.Color.colorToHSV(parsed.toArgb(), it) }
  }

  var hue by remember { mutableFloatStateOf(initialHsv[0].coerceIn(0f, 360f)) }
  var saturation by remember { mutableFloatStateOf(initialHsv[1].coerceIn(0f, 1f)) }
  var value by remember { mutableFloatStateOf(initialHsv[2].coerceIn(0.05f, 1f)) }

  val currentColor = remember(hue, saturation, value) {
    Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, value)))
  }
  val formattedHex = remember(currentColor) {
    formatColorHex(currentColor)
  }

  var hexInput by remember { mutableStateOf(formattedHex) }
  var hexError by remember { mutableStateOf(false) }

  fun syncHexFromHsv(h: Float, s: Float, v: Float) {
    val color = Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)))
    hexInput = formatColorHex(color)
    hexError = false
  }

  val dialogShape = RoundedCornerShape(26.dp)
  val borderBrush =
    if (visuals.isDark) {
      Brush.linearGradient(
        listOf(
          Color(0xFF22D3EE).copy(alpha = 0.55f),
          Color(0xFF8B5CF6).copy(alpha = 0.55f),
          Color.White.copy(alpha = 0.14f),
        )
      )
    } else {
      Brush.linearGradient(
        listOf(
          MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
          MaterialTheme.colorScheme.outlineVariant,
        )
      )
    }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 24.dp)
          .testTag("custom_color_picker_dialog"),
      shape = dialogShape,
      color = if (visuals.isDark) Color(0xFF0E172B) else MaterialTheme.colorScheme.surface,
      contentColor = MaterialTheme.colorScheme.onSurface,
      border = BorderStroke(1.2.dp, borderBrush),
      tonalElevation = 8.dp,
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        Text(
          text = "Custom Color",
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )

        // Interactive Hue (X) / Saturation (Y) 2D Color Box
        Box(
          modifier =
            Modifier
              .fillMaxWidth()
              .height(176.dp)
              .clip(RoundedCornerShape(16.dp))
              .border(
                1.dp,
                if (visuals.isDark) Color.White.copy(alpha = 0.18f)
                else MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(16.dp),
              )
              .pointerInput(Unit) {
                detectTapGestures { offset ->
                  val newH = ((offset.x / size.width.coerceAtLeast(1)) * 360f).coerceIn(0f, 360f)
                  val newS = (1f - (offset.y / size.height.coerceAtLeast(1))).coerceIn(0f, 1f)
                  hue = newH
                  saturation = newS
                  syncHexFromHsv(newH, newS, value)
                }
              }
              .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                  change.consume()
                  val newH = ((change.position.x / size.width.coerceAtLeast(1)) * 360f).coerceIn(0f, 360f)
                  val newS = (1f - (change.position.y / size.height.coerceAtLeast(1))).coerceIn(0f, 1f)
                  hue = newH
                  saturation = newS
                  syncHexFromHsv(newH, newS, value)
                }
              }
              .testTag("color_picker_hs_box"),
        ) {
          Canvas(modifier = Modifier.fillMaxSize()) {
            // Horizontal rainbow Hue gradient
            val hueColors =
              listOf(
                Color.Red,
                Color.Yellow,
                Color.Green,
                Color.Cyan,
                Color.Blue,
                Color.Magenta,
                Color.Red,
              )
            drawRect(brush = Brush.horizontalGradient(hueColors))

            // Vertical Saturation overlay (fully saturated at top -> white at bottom)
            drawRect(
              brush = Brush.verticalGradient(listOf(Color.Transparent, Color.White))
            )

            // Subtle brightness overlay so box visually reflects current Value slider
            if (value < 0.99f) {
              drawRect(color = Color.Black.copy(alpha = (1f - value).coerceIn(0f, 0.9f)))
            }

            // Draggable selector reticle
            val cx = (hue / 360f).coerceIn(0f, 1f) * size.width
            val cy = (1f - saturation.coerceIn(0f, 1f)) * size.height
            drawCircle(
              color = Color.Black.copy(alpha = 0.45f),
              radius = 12.dp.toPx(),
              center = Offset(cx, cy),
              style = Stroke(width = 3.5.dp.toPx()),
            )
            drawCircle(
              color = currentColor,
              radius = 9.5.dp.toPx(),
              center = Offset(cx, cy),
            )
            drawCircle(
              color = Color.White,
              radius = 10.5.dp.toPx(),
              center = Offset(cx, cy),
              style = Stroke(width = 2.4.dp.toPx()),
            )
          }
        }

        // Brightness / Value Slider
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              text = "Brightness",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = "${(value * 100).toInt()}%",
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          val fullValueColor = remember(hue, saturation) {
            Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, 1f)))
          }

          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(34.dp)
                .clip(RoundedCornerShape(17.dp))
                .pointerInput(hue, saturation) {
                  detectTapGestures { offset ->
                    val newV = (offset.x / size.width.coerceAtLeast(1)).coerceIn(0.05f, 1f)
                    value = newV
                    syncHexFromHsv(hue, saturation, newV)
                  }
                }
                .pointerInput(hue, saturation) {
                  detectDragGestures { change, _ ->
                    change.consume()
                    val newV = (change.position.x / size.width.coerceAtLeast(1)).coerceIn(0.05f, 1f)
                    value = newV
                    syncHexFromHsv(hue, saturation, newV)
                  }
                }
                .testTag("color_picker_value_slider"),
          ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              val barHeight = 16.dp.toPx()
              val top = (size.height - barHeight) / 2f
              drawRoundRect(
                brush = Brush.horizontalGradient(listOf(Color.Black, fullValueColor)),
                topLeft = Offset(0f, top),
                size = androidx.compose.ui.geometry.Size(size.width, barHeight),
                cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f),
              )
              drawRoundRect(
                color = Color.White.copy(alpha = 0.28f),
                topLeft = Offset(0f, top),
                size = androidx.compose.ui.geometry.Size(size.width, barHeight),
                cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f),
                style = Stroke(width = 1.dp.toPx()),
              )

              val thumbX = value.coerceIn(0.05f, 1f) * size.width
              val clampedX = thumbX.coerceIn(11.dp.toPx(), size.width - 11.dp.toPx())
              val cy = size.height / 2f
              drawCircle(
                color = Color.Black.copy(alpha = 0.35f),
                radius = 11.5.dp.toPx(),
                center = Offset(clampedX, cy),
              )
              drawCircle(
                color = currentColor,
                radius = 9.dp.toPx(),
                center = Offset(clampedX, cy),
              )
              drawCircle(
                color = Color.White,
                radius = 9.5.dp.toPx(),
                center = Offset(clampedX, cy),
                style = Stroke(width = 2.4.dp.toPx()),
              )
            }
          }
        }

        // Live preview swatch + optional Hex code input
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(currentColor)
                .border(
                  width = 2.dp,
                  color =
                    if (visuals.isDark) Color.White.copy(alpha = 0.65f)
                    else MaterialTheme.colorScheme.outline,
                  shape = CircleShape,
                ),
          )
          OutlinedTextField(
            value = hexInput,
            onValueChange = { raw ->
              val cleaned = raw.trim().uppercase(Locale.US)
              hexInput = if (cleaned.length <= 7) cleaned else cleaned.take(7)
              val normalized = if (cleaned.startsWith("#")) cleaned else "#$cleaned"
              if (normalized.matches(Regex("^#[0-9A-F]{6}$"))) {
                hexError = false
                val parsed = parseHexColor(normalized, currentColor)
                val hsv = FloatArray(3)
                android.graphics.Color.colorToHSV(parsed.toArgb(), hsv)
                hue = hsv[0].coerceIn(0f, 360f)
                saturation = hsv[1].coerceIn(0f, 1f)
                value = hsv[2].coerceIn(0.05f, 1f)
              } else {
                hexError = cleaned.isNotEmpty()
              }
            },
            label = { Text("Hex code") },
            placeholder = { Text("#7C4DFF") },
            singleLine = true,
            isError = hexError,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).testTag("color_picker_hex_input"),
          )
        }

        // Actions
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = onDismiss) {
            Text("Cancel")
          }
          Button(
            onClick = { onSelectColor(formattedHex) },
            shape = RoundedCornerShape(14.dp),
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ),
            modifier = Modifier.padding(start = 8.dp).testTag("color_picker_select_button"),
          ) {
            Text("Select Color")
          }
        }
      }
    }
  }
}

private fun formatColorHex(color: Color): String {
  val rgb = color.toArgb() and 0xFFFFFF
  return String.format(Locale.US, "#%06X", rgb)
}

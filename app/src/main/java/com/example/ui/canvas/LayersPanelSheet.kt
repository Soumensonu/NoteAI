package com.example.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Label
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Add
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
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CanvasLayerKind
import com.example.data.model.CanvasLayerMeta
import com.example.ui.theme.LocalNoteAiVisuals
import kotlin.math.roundToInt

/**
 * Sleek glassmorphic Layers Panel showing ordered canvas layers (top to bottom),
 * visibility toggle, lock toggle, opacity slider, Move Up/Down reorder,
 * custom layer deletion, and "+ Add Layer".
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LayersPanelSheet(
  layers: List<CanvasLayerMeta>,
  activeLayerId: String,
  onSelectLayer: (String) -> Unit,
  onToggleVisible: (String) -> Unit,
  onToggleLocked: (String) -> Unit,
  onOpacityChange: (String, Float) -> Unit,
  onMoveLayerUp: (String) -> Unit,
  onMoveLayerDown: (String) -> Unit,
  onAddLayer: (String) -> Unit,
  onDeleteLayer: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val visuals = LocalNoteAiVisuals.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var showAddLayerDialog by remember { mutableStateOf(false) }

  val surfaceBg = if (visuals.isDark) Color(0xFF0E172B) else MaterialTheme.colorScheme.surface
  val textPrimary = if (visuals.isDark) Color(0xFFF1F5F9) else MaterialTheme.colorScheme.onSurface
  val textSecondary = if (visuals.isDark) Color(0xFF94A3B8) else MaterialTheme.colorScheme.onSurfaceVariant
  val accentCyan = if (visuals.isDark) Color(0xFF22D3EE) else Color(0xFF0284C7)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = surfaceBg,
    contentColor = textPrimary,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 18.dp)
          .padding(bottom = 20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(
                  Brush.linearGradient(
                    listOf(Color(0xFF0EA5E9).copy(alpha = 0.25f), Color(0xFF7C3AED).copy(alpha = 0.25f)),
                  ),
                ),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Outlined.Layers,
              contentDescription = null,
              tint = accentCyan,
              modifier = Modifier.size(20.dp),
            )
          }
          Column {
            Text(
              text = "Layers",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.Bold,
              color = textPrimary,
            )
            Text(
              text = "Top to bottom • Tap to select active layer",
              style = MaterialTheme.typography.labelSmall,
              color = textSecondary,
            )
          }
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Outlined.Close, contentDescription = "Close layers", tint = textPrimary)
        }
      }

      LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 380.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        itemsIndexed(layers, key = { _, item -> item.id }) { index, layer ->
          val isActive = layer.id == activeLayerId
          val kindIcon =
            when (layer.kind) {
              CanvasLayerKind.TAPE -> Icons.Outlined.Label
              CanvasLayerKind.INK -> Icons.Outlined.Draw
              CanvasLayerKind.MEDIA -> Icons.Outlined.Image
            }

          Surface(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .clickable { onSelectLayer(layer.id) }
                .testTag("layer_row_${layer.id}"),
            shape = RoundedCornerShape(18.dp),
            color =
              when {
                isActive && visuals.isDark -> Color(0xFF162442)
                isActive -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                visuals.isDark -> Color(0xFF121D35)
                else -> MaterialTheme.colorScheme.surfaceContainerLow
              },
            contentColor = textPrimary,
            border =
              BorderStroke(
                width = if (isActive) 1.5.dp else 1.dp,
                brush =
                  if (isActive) {
                    Brush.horizontalGradient(listOf(Color(0xFF22D3EE), Color(0xFF8B5CF6)))
                  } else {
                    Brush.horizontalGradient(
                      listOf(
                        if (visuals.isDark) Color.White.copy(alpha = 0.1f) else MaterialTheme.colorScheme.outlineVariant,
                        if (visuals.isDark) Color.White.copy(alpha = 0.1f) else MaterialTheme.colorScheme.outlineVariant,
                      ),
                    )
                  },
              ),
          ) {
            Column(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Box(
                  modifier =
                    Modifier
                      .size(34.dp)
                      .clip(RoundedCornerShape(10.dp))
                      .background(
                        if (isActive) accentCyan.copy(alpha = 0.2f)
                        else if (visuals.isDark) Color.White.copy(alpha = 0.06f)
                        else MaterialTheme.colorScheme.surfaceVariant,
                      ),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = kindIcon,
                    contentDescription = null,
                    tint = if (isActive) accentCyan else textSecondary,
                    modifier = Modifier.size(18.dp),
                  )
                }

                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = layer.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                    color = textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text =
                      when {
                        layer.isLocked -> "Locked • ${layer.kind.name.lowercase().replaceFirstChar { it.uppercase() }}"
                        isActive -> "Active • ${(layer.opacity * 100).roundToInt()}%"
                        else -> "${(layer.opacity * 100).roundToInt()}% opacity"
                      },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isActive) accentCyan else textSecondary,
                  )
                }

                IconButton(
                  onClick = { onToggleVisible(layer.id) },
                  modifier = Modifier.testTag("layer_visibility_${layer.id}"),
                ) {
                  Icon(
                    imageVector = if (layer.isVisible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                    contentDescription = if (layer.isVisible) "Hide layer" else "Show layer",
                    tint = if (layer.isVisible) textPrimary else textSecondary.copy(alpha = 0.5f),
                    modifier = Modifier.size(20.dp),
                  )
                }

                IconButton(
                  onClick = { onToggleLocked(layer.id) },
                  modifier = Modifier.testTag("layer_lock_${layer.id}"),
                ) {
                  Icon(
                    imageVector = if (layer.isLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                    contentDescription = if (layer.isLocked) "Unlock layer" else "Lock layer",
                    tint = if (layer.isLocked) Color(0xFFF59E0B) else textSecondary,
                    modifier = Modifier.size(19.dp),
                  )
                }
              }

              // Opacity slider + reorder / delete controls
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = "${(layer.opacity * 100).roundToInt()}%",
                  style = MaterialTheme.typography.labelSmall,
                  color = textSecondary,
                  modifier = Modifier.padding(start = 4.dp),
                )
                Slider(
                  value = layer.opacity.coerceIn(0.1f, 1f),
                  onValueChange = { onOpacityChange(layer.id, it) },
                  valueRange = 0.1f..1f,
                  colors = SliderDefaults.colors(
                    thumbColor = accentCyan,
                    activeTrackColor = accentCyan,
                    inactiveTrackColor = if (visuals.isDark) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                  ),
                  modifier = Modifier.weight(1f).testTag("layer_opacity_${layer.id}"),
                )
                IconButton(
                  onClick = { onMoveLayerUp(layer.id) },
                  enabled = index > 0,
                  modifier = Modifier.testTag("layer_up_${layer.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.KeyboardArrowUp,
                    contentDescription = "Move layer up",
                    tint = if (index > 0) textPrimary else textSecondary.copy(alpha = 0.35f),
                    modifier = Modifier.size(20.dp),
                  )
                }
                IconButton(
                  onClick = { onMoveLayerDown(layer.id) },
                  enabled = index < layers.lastIndex,
                  modifier = Modifier.testTag("layer_down_${layer.id}"),
                ) {
                  Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = "Move layer down",
                    tint = if (index < layers.lastIndex) textPrimary else textSecondary.copy(alpha = 0.35f),
                    modifier = Modifier.size(20.dp),
                  )
                }
                if (layer.isCustom) {
                  IconButton(
                    onClick = { onDeleteLayer(layer.id) },
                    modifier = Modifier.testTag("layer_delete_${layer.id}"),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.DeleteOutline,
                      contentDescription = "Delete layer",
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

      Spacer(Modifier.height(2.dp))

      Button(
        onClick = { showAddLayerDialog = true },
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = if (visuals.isDark) Color(0xFF0EA5E9) else MaterialTheme.colorScheme.primary,
          contentColor = Color.White,
        ),
        modifier = Modifier.fillMaxWidth().testTag("add_custom_layer_button"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Text("  Add Layer", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
      }
    }
  }

  if (showAddLayerDialog) {
    AddLayerDialog(
      onDismiss = { showAddLayerDialog = false },
      onConfirm = { layerName ->
        showAddLayerDialog = false
        onAddLayer(layerName)
      },
    )
  }
}

/**
 * Sleek glassmorphic chooser for inserting a canvas image from Gallery or Camera.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CanvasImageSourceSheet(
  onPickGallery: () -> Unit,
  onTakePhoto: () -> Unit,
  onDismiss: () -> Unit,
) {
  val visuals = LocalNoteAiVisuals.current
  val textPrimary = if (visuals.isDark) Color(0xFFF1F5F9) else MaterialTheme.colorScheme.onSurface
  val textSecondary = if (visuals.isDark) Color(0xFF94A3B8) else MaterialTheme.colorScheme.onSurfaceVariant

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    containerColor = if (visuals.isDark) Color(0xFF0E172B) else MaterialTheme.colorScheme.surface,
    contentColor = textPrimary,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .navigationBarsPadding()
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Box(
          modifier = Modifier.size(36.dp).clip(CircleShape).background(Color(0xFF0EA5E9).copy(alpha = 0.2f)),
          contentAlignment = Alignment.Center,
        ) {
          Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(20.dp))
        }
        Text(
          text = "Insert Image on Canvas",
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = textPrimary,
        )
      }

      Surface(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable {
              onDismiss()
              onPickGallery()
            }
            .testTag("canvas_pick_gallery_option"),
        shape = RoundedCornerShape(18.dp),
        color = if (visuals.isDark) Color(0xFF15213B) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, if (visuals.isDark) Color.White.copy(alpha = 0.1f) else MaterialTheme.colorScheme.outlineVariant),
      ) {
        Row(
          modifier = Modifier.padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Icon(Icons.Outlined.PhotoLibrary, contentDescription = null, tint = Color(0xFF22D3EE), modifier = Modifier.size(24.dp))
          Column {
            Text("Choose from Gallery", style = MaterialTheme.typography.titleSmall, color = textPrimary)
            Text("Zero-permission Android Photo Picker", style = MaterialTheme.typography.labelSmall, color = textSecondary)
          }
        }
      }

      Surface(
        modifier =
          Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable {
              onDismiss()
              onTakePhoto()
            }
            .testTag("canvas_take_photo_option"),
        shape = RoundedCornerShape(18.dp),
        color = if (visuals.isDark) Color(0xFF15213B) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, if (visuals.isDark) Color.White.copy(alpha = 0.1f) else MaterialTheme.colorScheme.outlineVariant),
      ) {
        Row(
          modifier = Modifier.padding(16.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
          Icon(Icons.Outlined.CameraAlt, contentDescription = null, tint = Color(0xFFA78BFA), modifier = Modifier.size(24.dp))
          Column {
            Text("Take Photo", style = MaterialTheme.typography.titleSmall, color = textPrimary)
            Text("Capture straight onto your canvas", style = MaterialTheme.typography.labelSmall, color = textSecondary)
          }
        }
      }
    }
  }
}

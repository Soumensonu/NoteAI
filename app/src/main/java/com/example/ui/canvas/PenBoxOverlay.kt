package com.example.ui.canvas

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Create
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.FavoritePenPreset
import com.example.data.model.InkTool
import kotlin.math.abs

/**
 * Compact, collapsible edge-docked glassmorphic Pen Box for 1-tap switching between
 * saved favorite pen presets (pen type + color + thickness + stabilization).
 * Auto-hidden by the caller in View Mode.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FloatingPenBox(
  presets: List<FavoritePenPreset>,
  selectedTool: InkTool,
  selectedColor: Color,
  brushSize: Float,
  onSelectPreset: (FavoritePenPreset) -> Unit,
  onAddCurrentPreset: () -> Unit,
  onRemovePreset: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  var isExpanded by remember { mutableStateOf(false) }
  var isRemovingMode by remember { mutableStateOf(false) }
  val haptics = LocalHapticFeedback.current
  val cyan = Color(0xFF22D3EE)
  val violet = Color(0xFF8B5CF6)
  val borderBrush = Brush.verticalGradient(listOf(cyan.copy(alpha = 0.65f), violet.copy(alpha = 0.60f)))

  Box(
    modifier = modifier.testTag("floating_pen_box"),
    contentAlignment = Alignment.CenterStart,
  ) {
    AnimatedVisibility(
      visible = isExpanded,
      enter = fadeIn() + expandHorizontally(expandFrom = Alignment.Start),
      exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.Start),
    ) {
      Surface(
        shape = RoundedCornerShape(topEnd = 22.dp, bottomEnd = 22.dp),
        color = Color(0xFF0B1325).copy(alpha = 0.94f),
        border = BorderStroke(1.2.dp, borderBrush),
        shadowElevation = 10.dp,
      ) {
        Column(
          modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 6.dp, bottom = 10.dp).widthIn(min = 64.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          // Header with integrated "<" Collapse button
          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .clickable {
                isExpanded = false
                isRemovingMode = false
              }
              .testTag("pen_box_toggle_tab"),
            contentAlignment = Alignment.Center,
          ) {
            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(1.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.ChevronLeft,
                  contentDescription = "Collapse Pen Box",
                  tint = Color.White,
                  modifier = Modifier.size(16.dp),
                )
                Icon(
                  imageVector = Icons.Outlined.Draw,
                  contentDescription = null,
                  tint = cyan,
                  modifier = Modifier.size(14.dp),
                )
              }
              Text(
                text = "Pens",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF67E8F9),
                fontSize = 10.sp,
              )
            }
          }

          presets.forEach { preset ->
            val presetColor = Color(preset.colorArgb)
            val isActive =
              preset.tool == selectedTool &&
                selectedColor.toArgb() == preset.colorArgb &&
                abs(preset.size - brushSize) < 1.0f
            val dotSize = (preset.size * 1.1f).coerceIn(10f, 24f).dp

            Box(contentAlignment = Alignment.Center) {
              Box(
                modifier = Modifier
                  .size(48.dp)
                  .clip(CircleShape)
                  .combinedClickable(
                    onClick = {
                      if (isRemovingMode) {
                        onRemovePreset(preset.id)
                      } else {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelectPreset(preset)
                      }
                    },
                    onLongClick = {
                      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                      isRemovingMode = !isRemovingMode
                    },
                  )
                  .testTag("pen_box_item_${preset.id}"),
                contentAlignment = Alignment.Center,
              ) {
                Surface(
                  modifier = Modifier.size(40.dp),
                  shape = CircleShape,
                  color = if (isActive) cyan.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
                  border = BorderStroke(
                    width = if (isActive) 2.dp else 1.dp,
                    color = when {
                      isRemovingMode -> Color(0xFFFB7185)
                      isActive -> cyan
                      else -> Color.White.copy(alpha = 0.20f)
                    },
                  ),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Box(
                      modifier = Modifier
                        .size(dotSize)
                        .clip(CircleShape)
                        .background(presetColor.copy(alpha = if (preset.tool == InkTool.HIGHLIGHTER) 0.55f else 1f))
                        .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                    )
                    if (preset.tool == InkTool.CALLIGRAPHY) {
                      Icon(
                        imageVector = Icons.Rounded.Create,
                        contentDescription = "Calligraphy",
                        tint = Color.White,
                        modifier = Modifier.size(11.dp),
                      )
                    } else if (preset.tool == InkTool.HIGHLIGHTER) {
                      Icon(
                        imageVector = Icons.Outlined.Brush,
                        contentDescription = "Highlighter",
                        tint = Color.White,
                        modifier = Modifier.size(11.dp),
                      )
                    } else if (preset.tool == InkTool.DASHED_LINE) {
                      Icon(
                        imageVector = Icons.Outlined.HorizontalRule,
                        contentDescription = "Dashed",
                        tint = Color.White,
                        modifier = Modifier.size(11.dp),
                      )
                    }
                  }
                }
              }

              if (isRemovingMode) {
                Box(
                  modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(15.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFB7185)),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(Icons.Outlined.Close, contentDescription = "Remove pen", tint = Color.White, modifier = Modifier.size(10.dp))
                }
              }
            }
          }

          // Quick "+ Save Current" button
          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .clickable {
                isRemovingMode = false
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onAddCurrentPreset()
              }
              .testTag("pen_box_add_current"),
            contentAlignment = Alignment.Center,
          ) {
            Surface(
              modifier = Modifier.size(36.dp),
              shape = CircleShape,
              color = violet.copy(alpha = 0.28f),
              border = BorderStroke(1.dp, violet.copy(alpha = 0.65f)),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.Rounded.Add,
                  contentDescription = "Add current pen to Pen Box",
                  tint = Color.White,
                  modifier = Modifier.size(18.dp),
                )
              }
            }
          }
        }
      }
    }

    // Compact Edge-Docked Handle Tab (visible ONLY when collapsed, flush against left edge)
    AnimatedVisibility(
      visible = !isExpanded,
      enter = fadeIn() + expandHorizontally(expandFrom = Alignment.Start),
      exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.Start),
    ) {
      Box(
        modifier = Modifier
          .widthIn(min = 48.dp)
          .clip(RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp))
          .clickable { isExpanded = true }
          .testTag("pen_box_toggle_tab"),
        contentAlignment = Alignment.CenterStart,
      ) {
        Surface(
          shape = RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp),
          color = Color(0xFF0B1325).copy(alpha = 0.92f),
          border = BorderStroke(1.dp, borderBrush),
          shadowElevation = 6.dp,
        ) {
          Column(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.ChevronRight,
              contentDescription = "Expand Pen Box",
              tint = Color.White,
              modifier = Modifier.size(16.dp),
            )
            Icon(
              imageVector = Icons.Outlined.Draw,
              contentDescription = null,
              tint = cyan,
              modifier = Modifier.size(15.dp),
            )
            Text(
              text = "${presets.size}",
              color = Color.White,
              fontSize = 10.sp,
              fontWeight = FontWeight.Bold,
            )
          }
        }
      }
    }
  }
}

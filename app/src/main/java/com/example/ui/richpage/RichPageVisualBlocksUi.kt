package com.example.ui.richpage

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.RichBentoCard
import com.example.data.model.RichBlockAccentPresets
import com.example.data.model.RichCardGridData
import com.example.data.model.RichMatrixData
import com.example.data.model.RichMatrixQuadrant
import com.example.data.model.RichPageJsonHelper
import com.example.data.model.RichStepFlowData
import com.example.data.model.RichStepFlowItem
import com.example.data.model.RichStyledBoxData
import com.example.data.model.StepFlowStyle
import com.example.data.model.VisualBoxBorderStyle
import com.example.data.model.VisualGradientPreset
import java.util.UUID
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val visualEmojiPresets = listOf("💡", "🚀", "📌", "🗓️", "✨", "🎯", "🧠", "⚡", "📚", "🏆", "🔥", "✅")
private val matrixAccentPresets = listOf("#10B981", "#0EA5E9", "#F59E0B", "#F43F5E", "#8B5CF6", "#64748B")

private fun safeAccent(hex: String?, fallback: Color): Color =
  RichPageJsonHelper.parseHexColorSafe(hex).takeIf { it != Color.Unspecified } ?: fallback

private fun nextInList(list: List<String>, current: String): String {
  val idx = list.indexOfFirst { it.equals(current, ignoreCase = true) }
  return if (idx < 0) list.first() else list[(idx + 1) % list.size]
}

private fun blendDarker(color: Color, factor: Float = 0.72f): Color =
  Color(
    red = (color.red * factor).coerceIn(0f, 1f),
    green = (color.green * factor).coerceIn(0f, 1f),
    blue = (color.blue * factor).coerceIn(0f, 1f),
    alpha = color.alpha,
  )

private fun blendLighter(color: Color, factor: Float = 0.28f): Color =
  Color(
    red = (color.red + (1f - color.red) * factor).coerceIn(0f, 1f),
    green = (color.green + (1f - color.green) * factor).coerceIn(0f, 1f),
    blue = (color.blue + (1f - color.blue) * factor).coerceIn(0f, 1f),
    alpha = color.alpha,
  )

// ============================================================================
// 1. CARD GRID / BENTO BLOCK
// ============================================================================
@Composable
fun RichCardGridBlock(
  data: RichCardGridData,
  isEditing: Boolean,
  palette: RichPagePalette,
  onUpdate: (RichCardGridData) -> Unit,
) {
  val cards = data.cards.ifEmpty { RichCardGridData.defaultCards().take(1) }
  val requestedCols = data.normalizedColumns()

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 4.dp)
      .testTag("visual_card_grid_block"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    if (isEditing) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Text(
          text = "Columns:",
          style = MaterialTheme.typography.labelMedium,
          color = palette.textSecondary,
        )
        listOf(1, 2, 3).forEach { col ->
          FilterChip(
            selected = requestedCols == col,
            onClick = { onUpdate(data.copy(columns = col)) },
            label = { Text("$col") },
            modifier = Modifier.testTag("bento_col_$col"),
          )
        }
        Spacer(Modifier.width(4.dp))
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Color(0xFF0EA5E9).copy(alpha = 0.16f),
          border = BorderStroke(1.dp, Color(0xFF22D3EE).copy(alpha = 0.5f)),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable {
              val nextAccent = RichBlockAccentPresets[cards.size % RichBlockAccentPresets.size]
              val added = RichBentoCard(
                id = UUID.randomUUID().toString(),
                emoji = visualEmojiPresets[cards.size % visualEmojiPresets.size],
                badge = "STEP ${cards.size + 1}",
                title = "Card Title",
                body = "Key details...",
                accentHex = nextAccent,
              )
              onUpdate(data.copy(cards = cards + added))
            }
            .testTag("bento_add_card_btn"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add card", tint = Color(0xFF22D3EE), modifier = Modifier.size(16.dp))
            Text("Card", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Color(0xFF0EA5E9))
          }
        }
      }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
      val effectiveCols = when {
        maxWidth < 290.dp -> 1
        maxWidth < 430.dp -> minOf(requestedCols, 2)
        else -> requestedCols
      }
      val rows = cards.chunked(effectiveCols)
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { rowItems ->
          Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            rowItems.forEach { card ->
              val index = cards.indexOfFirst { it.id == card.id }
              BentoCardItem(
                card = card,
                index = index,
                total = cards.size,
                isEditing = isEditing,
                palette = palette,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onChange = { updated ->
                  onUpdate(data.copy(cards = cards.map { if (it.id == card.id) updated else it }))
                },
                onMoveLeft = {
                  if (index > 0) {
                    val m = cards.toMutableList()
                    val item = m.removeAt(index)
                    m.add(index - 1, item)
                    onUpdate(data.copy(cards = m))
                  }
                },
                onMoveRight = {
                  if (index in 0 until cards.lastIndex) {
                    val m = cards.toMutableList()
                    val item = m.removeAt(index)
                    m.add(index + 1, item)
                    onUpdate(data.copy(cards = m))
                  }
                },
                onDelete = {
                  if (cards.size > 1) {
                    onUpdate(data.copy(cards = cards.filterNot { it.id == card.id }))
                  }
                },
              )
            }
            // Keep incomplete last row visually balanced
            repeat(effectiveCols - rowItems.size) {
              Spacer(modifier = Modifier.weight(1f))
            }
          }
        }
      }
    }
  }
}

@Composable
private fun BentoCardItem(
  card: RichBentoCard,
  index: Int,
  total: Int,
  isEditing: Boolean,
  palette: RichPagePalette,
  modifier: Modifier = Modifier,
  onChange: (RichBentoCard) -> Unit,
  onMoveLeft: () -> Unit,
  onMoveRight: () -> Unit,
  onDelete: () -> Unit,
) {
  val accent = safeAccent(card.accentHex, Color(0xFF0EA5E9))
  val bgColor = if (palette.isDark) {
    Color(0xFF0F1A30).copy(alpha = 0.88f)
  } else {
    Color.White.copy(alpha = 0.94f)
  }
  val topTint = accent.copy(alpha = if (palette.isDark) 0.16f else 0.10f)

  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(16.dp),
    color = bgColor,
    border = BorderStroke(1.2.dp, accent.copy(alpha = if (palette.isDark) 0.55f else 0.45f)),
    shadowElevation = if (palette.isDark) 4.dp else 2.dp,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(
          Brush.verticalGradient(listOf(topTint, Color.Transparent))
        )
        .padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      // Badge pill + Emoji
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (isEditing) {
          Box(
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .clip(RoundedCornerShape(8.dp))
              .clickable { onChange(card.copy(emoji = nextInList(visualEmojiPresets, card.emoji))) }
              .padding(2.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(card.emoji.ifBlank { "💡" }, fontSize = 16.sp)
          }
        } else if (card.emoji.isNotBlank()) {
          Text(card.emoji, fontSize = 16.sp)
        }

        // Colored badge pill
        Surface(
          shape = RoundedCornerShape(50),
          color = accent.copy(alpha = if (palette.isDark) 0.28f else 0.18f),
          border = BorderStroke(0.8.dp, accent.copy(alpha = 0.6f)),
          modifier = Modifier.weight(1f, fill = false),
        ) {
          val badgeTextColor = if (palette.isDark) blendLighter(accent, 0.45f) else blendDarker(accent, 0.68f)
          if (isEditing) {
            BasicTextField(
              value = card.badge,
              onValueChange = { onChange(card.copy(badge = it.take(18))) },
              singleLine = true,
              textStyle = TextStyle(
                color = badgeTextColor,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.6.sp,
              ),
              cursorBrush = SolidColor(accent),
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          } else {
            Text(
              text = card.badge.ifBlank { "CARD" },
              fontSize = 10.sp,
              fontWeight = FontWeight.ExtraBold,
              letterSpacing = 0.6.sp,
              color = badgeTextColor,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }

      // Bold Title
      if (isEditing) {
        BasicTextField(
          value = card.title,
          onValueChange = { onChange(card.copy(title = it)) },
          textStyle = TextStyle(
            color = palette.textPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
          ),
          cursorBrush = SolidColor(accent),
          modifier = Modifier.fillMaxWidth(),
          decorationBox = { inner ->
            Box {
              if (card.title.isEmpty()) Text("Card title", fontSize = 14.sp, color = palette.textSecondary.copy(alpha = 0.6f))
              inner()
            }
          },
        )
      } else if (card.title.isNotBlank()) {
        Text(
          text = card.title,
          fontSize = 15.sp,
          fontWeight = FontWeight.Bold,
          color = palette.textPrimary,
        )
      }

      // Body / Bullets
      if (isEditing) {
        BasicTextField(
          value = card.body,
          onValueChange = { onChange(card.copy(body = it)) },
          textStyle = TextStyle(
            color = palette.textSecondary,
            fontSize = 13.sp,
            lineHeight = 18.sp,
          ),
          cursorBrush = SolidColor(accent),
          modifier = Modifier.fillMaxWidth(),
          decorationBox = { inner ->
            Box {
              if (card.body.isEmpty()) Text("Summary or bullets...", fontSize = 12.sp, color = palette.textSecondary.copy(alpha = 0.55f))
              inner()
            }
          },
        )
      } else if (card.body.isNotBlank()) {
        Text(
          text = card.body,
          fontSize = 13.sp,
          lineHeight = 18.sp,
          color = palette.textSecondary,
        )
      }

      // Compact Edit Controls (color cycle, move, delete)
      if (isEditing) {
        Spacer(Modifier.weight(1f, fill = true))
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.End,
        ) {
          Box(
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .size(20.dp)
              .clip(CircleShape)
              .background(accent)
              .border(1.5.dp, Color.White.copy(alpha = 0.8f), CircleShape)
              .clickable {
                onChange(card.copy(accentHex = nextInList(RichBlockAccentPresets, card.accentHex)))
              },
          )
          if (index > 0) {
            IconButton(onClick = onMoveLeft) {
              Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Move card left", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
            }
          }
          if (index < total - 1) {
            IconButton(onClick = onMoveRight) {
              Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Move card right", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
            }
          }
          if (total > 1) {
            IconButton(onClick = onDelete) {
              Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete card", tint = Color(0xFFFB7185), modifier = Modifier.size(18.dp))
            }
          }
        }
      }
    }
  }
}

// ============================================================================
// 2. STYLED BOX / CALLOUT CONTAINER (SOLID, DASHED, GRADIENT, 3D ELEVATED)
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RichStyledBoxBlock(
  data: RichStyledBoxData,
  isEditing: Boolean,
  palette: RichPagePalette,
  onUpdate: (RichStyledBoxData) -> Unit,
) {
  var showStylePopover by remember { mutableStateOf(false) }
  val preset = data.gradientPreset
  val startColor = safeAccent(preset.startHex, Color(0xFF06B6D4))
  val endColor = safeAccent(preset.endHex, Color(0xFF8B5CF6))
  val accent = safeAccent(preset.accentHex, Color(0xFF22D3EE))
  val radius = data.cornerRadiusDp.coerceIn(8f, 30f).dp
  val use3d = data.depth3dEnabled || data.borderStyle == VisualBoxBorderStyle.ELEVATED_3D

  // Compute readable text contrast on every gradient & theme combination
  val isSolidDarkFill = data.borderStyle == VisualBoxBorderStyle.GRADIENT || preset.isDarkFill
  val titleTextColor = when {
    isSolidDarkFill && data.borderStyle == VisualBoxBorderStyle.GRADIENT -> Color.White
    preset.isDarkFill && palette.isDark -> Color(0xFFF8FAFC)
    preset.isDarkFill && !palette.isDark -> Color(0xFF0F172A)
    else -> palette.textPrimary
  }
  val bodyTextColor = when {
    isSolidDarkFill && data.borderStyle == VisualBoxBorderStyle.GRADIENT -> Color.White.copy(alpha = 0.90f)
    else -> if (palette.isDark) Color(0xFFCBD5E1) else Color(0xFF334155)
  }

  val softSurface = if (palette.isDark) {
    safeAccent(preset.darkBgHex, Color(0xFF0C223A))
  } else {
    safeAccent(preset.lightBgHex, Color(0xFFECFEFF))
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 4.dp)
      .testTag("visual_styled_box_block"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .drawBehind {
          val cr = CornerRadius(radius.toPx(), radius.toPx())
          if (use3d) {
            // Layered 3D depth drop shadow + bottom rim
            drawRoundRect(
              color = blendDarker(startColor, 0.35f).copy(alpha = if (palette.isDark) 0.65f else 0.28f),
              topLeft = Offset(0f, 7.dp.toPx()),
              size = Size(size.width, size.height - 2.dp.toPx()),
              cornerRadius = cr,
            )
            drawRoundRect(
              color = blendDarker(endColor, 0.45f).copy(alpha = if (palette.isDark) 0.55f else 0.20f),
              topLeft = Offset(0f, 4.dp.toPx()),
              size = Size(size.width, size.height),
              cornerRadius = cr,
            )
          }
        }
        .padding(bottom = if (use3d) 6.dp else 0.dp)
        .clip(RoundedCornerShape(radius))
        .background(
          brush = when (data.borderStyle) {
            VisualBoxBorderStyle.GRADIENT -> Brush.linearGradient(
              colors = listOf(startColor, endColor),
              start = Offset.Zero,
              end = Offset(1000f, 500f),
            )
            VisualBoxBorderStyle.ELEVATED_3D -> Brush.verticalGradient(
              colors = listOf(
                if (palette.isDark) blendLighter(softSurface, 0.14f) else Color.White,
                softSurface,
              ),
            )
            else -> SolidColor(softSurface)
          },
        )
        .drawBehind {
          val cr = CornerRadius(radius.toPx(), radius.toPx())
          val strokeW = 2.dp.toPx()
          when (data.borderStyle) {
            VisualBoxBorderStyle.DASHED -> {
              drawRoundRect(
                color = accent,
                topLeft = Offset(strokeW / 2f, strokeW / 2f),
                size = Size(size.width - strokeW, size.height - strokeW),
                cornerRadius = cr,
                style = Stroke(
                  width = strokeW,
                  cap = StrokeCap.Round,
                  pathEffect = PathEffect.dashPathEffect(floatArrayOf(20f, 12f), 0f),
                ),
              )
            }
            VisualBoxBorderStyle.SOLID -> {
              drawRoundRect(
                color = accent.copy(alpha = 0.72f),
                topLeft = Offset(strokeW / 2f, strokeW / 2f),
                size = Size(size.width - strokeW, size.height - strokeW),
                cornerRadius = cr,
                style = Stroke(width = 1.6.dp.toPx()),
              )
            }
            VisualBoxBorderStyle.GRADIENT -> {
              // Subtle top specular highlight + crisp white rim
              drawRoundRect(
                brush = Brush.verticalGradient(
                  listOf(Color.White.copy(alpha = 0.28f), Color.Transparent),
                  endY = size.height * 0.45f,
                ),
                cornerRadius = cr,
              )
              drawRoundRect(
                color = Color.White.copy(alpha = 0.26f),
                topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
                cornerRadius = cr,
                style = Stroke(width = 1.2.dp.toPx()),
              )
            }
            VisualBoxBorderStyle.ELEVATED_3D -> {
              // Bevel border with bright top highlight
              drawRoundRect(
                brush = Brush.verticalGradient(
                  listOf(
                    Color.White.copy(alpha = if (palette.isDark) 0.45f else 0.9f),
                    accent.copy(alpha = 0.55f),
                  ),
                ),
                topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
                cornerRadius = cr,
                style = Stroke(width = 1.6.dp.toPx()),
              )
            }
          }
        }
        .padding(16.dp),
    ) {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (isEditing) {
            Box(
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.14f))
                .clickable { onUpdate(data.copy(emoji = nextInList(visualEmojiPresets, data.emoji))) }
                .padding(horizontal = 8.dp, vertical = 6.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(data.emoji.ifBlank { "✨" }, fontSize = 18.sp)
            }
          } else if (data.emoji.isNotBlank()) {
            Text(data.emoji, fontSize = 20.sp)
          }

          if (isEditing) {
            BasicTextField(
              value = data.title,
              onValueChange = { onUpdate(data.copy(title = it)) },
              textStyle = TextStyle(
                color = titleTextColor,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
              ),
              cursorBrush = SolidColor(if (data.borderStyle == VisualBoxBorderStyle.GRADIENT) Color.White else accent),
              modifier = Modifier.weight(1f),
              decorationBox = { inner ->
                Box {
                  if (data.title.isEmpty()) Text("Box heading", fontSize = 16.sp, color = titleTextColor.copy(alpha = 0.6f))
                  inner()
                }
              },
            )
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = if (data.borderStyle == VisualBoxBorderStyle.GRADIENT) Color.White.copy(alpha = 0.2f)
              else accent.copy(alpha = 0.16f),
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .clickable { showStylePopover = !showStylePopover }
                .testTag("styled_box_style_btn"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(Icons.Outlined.Tune, contentDescription = "Style options", tint = titleTextColor, modifier = Modifier.size(16.dp))
                Text("Style", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = titleTextColor)
              }
            }
          } else if (data.title.isNotBlank()) {
            Text(
              text = data.title,
              fontSize = 17.sp,
              fontWeight = FontWeight.Bold,
              color = titleTextColor,
              modifier = Modifier.weight(1f),
            )
          }
        }

        if (isEditing) {
          BasicTextField(
            value = data.body,
            onValueChange = { onUpdate(data.copy(body = it)) },
            textStyle = TextStyle(
              color = bodyTextColor,
              fontSize = 14.5.sp,
              lineHeight = 21.sp,
            ),
            cursorBrush = SolidColor(if (data.borderStyle == VisualBoxBorderStyle.GRADIENT) Color.White else accent),
            modifier = Modifier.fillMaxWidth().heightIn(min = 38.dp),
            decorationBox = { inner ->
              Box {
                if (data.body.isEmpty()) Text("Write formulas, key rules, or notes...", fontSize = 14.sp, color = bodyTextColor.copy(alpha = 0.65f))
                inner()
              }
            },
          )
        } else if (data.body.isNotBlank()) {
          Text(
            text = data.body,
            fontSize = 14.5.sp,
            lineHeight = 21.sp,
            color = bodyTextColor,
          )
        }
      }
    }

    // Compact Color & Style Popover (inline animated card)
    AnimatedVisibility(
      visible = isEditing && showStylePopover,
      enter = expandVertically() + fadeIn(),
      exit = shrinkVertically() + fadeOut(),
    ) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (palette.isDark) Color(0xFF0E172B) else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, palette.border),
        modifier = Modifier.fillMaxWidth().testTag("styled_box_popover"),
      ) {
        Column(
          modifier = Modifier.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              Icon(Icons.Outlined.Palette, contentDescription = null, tint = Color(0xFF22D3EE), modifier = Modifier.size(16.dp))
              Text("Box Style & Color", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            }
            IconButton(onClick = { showStylePopover = false }) {
              Icon(Icons.Outlined.Close, contentDescription = "Close style panel", modifier = Modifier.size(18.dp))
            }
          }

          // Border / Surface Style Chips
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            VisualBoxBorderStyle.entries.forEach { st ->
              FilterChip(
                selected = data.borderStyle == st,
                onClick = { onUpdate(data.copy(borderStyle = st)) },
                label = { Text(st.label) },
              )
            }
          }

          // Gradient Presets
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            VisualGradientPreset.entries.forEach { p ->
              val selected = data.gradientPreset == p
              val ps = safeAccent(p.startHex, Color(0xFF06B6D4))
              val pe = safeAccent(p.endHex, Color(0xFF8B5CF6))
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                  .clip(RoundedCornerShape(12.dp))
                  .clickable { onUpdate(data.copy(gradientPreset = p)) }
                  .padding(4.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(width = 56.dp, height = 30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.linearGradient(listOf(ps, pe)))
                    .border(
                      width = if (selected) 2.5.dp else 1.dp,
                      color = if (selected) Color(0xFF22D3EE) else Color.White.copy(alpha = 0.25f),
                      shape = RoundedCornerShape(10.dp),
                    ),
                )
                Text(
                  text = p.label.substringBefore("–"),
                  fontSize = 10.sp,
                  color = if (selected) Color(0xFF0EA5E9) else palette.textSecondary,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                )
              }
            }
          }

          // Corner Radius + 3D Depth Toggle
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = "Corners ${data.cornerRadiusDp.roundToInt()}dp",
              style = MaterialTheme.typography.labelSmall,
              color = palette.textSecondary,
              modifier = Modifier.width(84.dp),
            )
            Slider(
              value = data.cornerRadiusDp,
              onValueChange = { onUpdate(data.copy(cornerRadiusDp = it)) },
              valueRange = 8f..30f,
              colors = SliderDefaults.colors(
                thumbColor = Color(0xFF22D3EE),
                activeTrackColor = Color(0xFF0EA5E9),
              ),
              modifier = Modifier.weight(1f),
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text("3D Depth Shadow", style = MaterialTheme.typography.bodyMedium, color = palette.textPrimary)
            Switch(
              checked = data.depth3dEnabled,
              onCheckedChange = { onUpdate(data.copy(depth3dEnabled = it)) },
            )
          }
        }
      }
    }
  }
}

// ============================================================================
// 3. MATRIX / 2x2 GRID BLOCK (EISENHOWER MATRIX)
// ============================================================================
@Composable
fun RichMatrix2x2Block(
  data: RichMatrixData,
  isEditing: Boolean,
  palette: RichPagePalette,
  onUpdate: (RichMatrixData) -> Unit,
) {
  val quadrants = data.normalizedQuadrants()

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 4.dp)
      .testTag("visual_matrix_2x2_block"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // Matrix Title Header
    if (isEditing) {
      BasicTextField(
        value = data.title,
        onValueChange = { onUpdate(data.copy(title = it)) },
        singleLine = true,
        textStyle = TextStyle(
          color = palette.textPrimary,
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
        ),
        cursorBrush = SolidColor(Color(0xFF22D3EE)),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        decorationBox = { inner ->
          Box {
            if (data.title.isEmpty()) Text("Matrix title (e.g., Eisenhower Matrix)", fontSize = 15.sp, color = palette.textSecondary.copy(alpha = 0.6f))
            inner()
          }
        },
      )
    } else if (data.title.isNotBlank()) {
      Text(
        text = data.title,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        color = palette.textPrimary,
        modifier = Modifier.padding(horizontal = 4.dp),
      )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
      val twoCol = maxWidth >= 270.dp
      if (twoCol) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          listOf(0 to 1, 2 to 3).forEach { (leftIdx, rightIdx) ->
            Row(
              modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              MatrixQuadrantCard(
                quadrant = quadrants[leftIdx],
                isEditing = isEditing,
                palette = palette,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onChange = { updated ->
                  onUpdate(data.copy(quadrants = quadrants.mapIndexed { i, q -> if (i == leftIdx) updated else q }))
                },
              )
              MatrixQuadrantCard(
                quadrant = quadrants[rightIdx],
                isEditing = isEditing,
                palette = palette,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onChange = { updated ->
                  onUpdate(data.copy(quadrants = quadrants.mapIndexed { i, q -> if (i == rightIdx) updated else q }))
                },
              )
            }
          }
        }
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          quadrants.forEachIndexed { idx, q ->
            MatrixQuadrantCard(
              quadrant = q,
              isEditing = isEditing,
              palette = palette,
              modifier = Modifier.fillMaxWidth(),
              onChange = { updated ->
                onUpdate(data.copy(quadrants = quadrants.mapIndexed { i, old -> if (i == idx) updated else old }))
              },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MatrixQuadrantCard(
  quadrant: RichMatrixQuadrant,
  isEditing: Boolean,
  palette: RichPagePalette,
  modifier: Modifier = Modifier,
  onChange: (RichMatrixQuadrant) -> Unit,
) {
  val accent = safeAccent(quadrant.accentHex, Color(0xFF0EA5E9))
  val tintBg = accent.copy(alpha = if (palette.isDark) 0.14f else 0.09f)
  val labelColor = if (palette.isDark) blendLighter(accent, 0.45f) else blendDarker(accent, 0.65f)

  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(14.dp),
    color = if (palette.isDark) Color(0xFF0F192E).copy(alpha = 0.92f) else Color.White,
    border = BorderStroke(1.2.dp, accent.copy(alpha = 0.55f)),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .background(tintBg),
    ) {
      // Top accent bar
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(4.dp)
          .background(accent),
      )
      Column(
        modifier = Modifier.padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = accent.copy(alpha = if (palette.isDark) 0.28f else 0.16f),
            modifier = Modifier.weight(1f, fill = false),
          ) {
            if (isEditing) {
              BasicTextField(
                value = quadrant.label,
                onValueChange = { onChange(quadrant.copy(label = it.take(18))) },
                singleLine = true,
                textStyle = TextStyle(
                  color = labelColor,
                  fontSize = 11.sp,
                  fontWeight = FontWeight.ExtraBold,
                  letterSpacing = 0.6.sp,
                ),
                cursorBrush = SolidColor(accent),
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            } else {
              Text(
                text = quadrant.label.ifBlank { "QUADRANT" },
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.6.sp,
                color = labelColor,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          }
          if (isEditing) {
            Box(
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(16.dp)
                .clip(CircleShape)
                .background(accent)
                .clickable {
                  onChange(quadrant.copy(accentHex = nextInList(matrixAccentPresets, quadrant.accentHex)))
                },
            )
          }
        }

        if (isEditing) {
          BasicTextField(
            value = quadrant.body,
            onValueChange = { onChange(quadrant.copy(body = it)) },
            textStyle = TextStyle(
              color = palette.textPrimary,
              fontSize = 13.sp,
              lineHeight = 19.sp,
            ),
            cursorBrush = SolidColor(accent),
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
            decorationBox = { inner ->
              Box {
                if (quadrant.body.isEmpty()) Text("• Add items...", fontSize = 12.sp, color = palette.textSecondary.copy(alpha = 0.6f))
                inner()
              }
            },
          )
        } else {
          Text(
            text = quadrant.body,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = palette.textPrimary,
          )
        }
      }
    }
  }
}

// ============================================================================
// 4. CONNECTED PILL LIST / STEP FLOW BLOCK (+ 3D STACKED CYLINDER TOGGLE)
// ============================================================================
@Composable
fun RichStepFlowBlock(
  data: RichStepFlowData,
  isEditing: Boolean,
  palette: RichPagePalette,
  onUpdate: (RichStepFlowData) -> Unit,
) {
  val steps = data.steps.ifEmpty { RichStepFlowData.defaultSteps().take(1) }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 4.dp)
      .testTag("visual_step_flow_block"),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // Header & Style Toggle
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      if (isEditing) {
        BasicTextField(
          value = data.title,
          onValueChange = { onUpdate(data.copy(title = it)) },
          singleLine = true,
          textStyle = TextStyle(
            color = palette.textPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
          ),
          cursorBrush = SolidColor(Color(0xFF22D3EE)),
          modifier = Modifier.weight(1f),
          decorationBox = { inner ->
            Box {
              if (data.title.isEmpty()) Text("Flow title", fontSize = 15.sp, color = palette.textSecondary.copy(alpha = 0.6f))
              inner()
            }
          },
        )
      } else if (data.title.isNotBlank()) {
        Text(
          text = data.title,
          fontSize = 16.sp,
          fontWeight = FontWeight.Bold,
          color = palette.textPrimary,
          modifier = Modifier.weight(1f),
        )
      }
    }

    if (isEditing) {
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        StepFlowStyle.entries.forEach { st ->
          FilterChip(
            selected = data.style == st,
            onClick = { onUpdate(data.copy(style = st)) },
            label = { Text(st.label) },
            modifier = Modifier.testTag("step_flow_style_${st.name.lowercase()}"),
          )
        }
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = Color(0xFF8B5CF6).copy(alpha = 0.16f),
          border = BorderStroke(1.dp, Color(0xFF8B5CF6).copy(alpha = 0.5f)),
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable {
              val nextNum = (steps.size + 1).toString().padStart(2, '0')
              val nextAccent = RichBlockAccentPresets[steps.size % RichBlockAccentPresets.size]
              onUpdate(
                data.copy(
                  steps = steps + RichStepFlowItem(
                    label = nextNum,
                    title = "Next Step",
                    body = "Describe this step...",
                    accentHex = nextAccent,
                  ),
                ),
              )
            }
            .testTag("step_flow_add_btn"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add step", tint = Color(0xFFA78BFA), modifier = Modifier.size(16.dp))
            Text("Step", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Color(0xFF8B5CF6))
          }
        }
      }
    }

    if (data.style == StepFlowStyle.CYLINDER_3D) {
      StepFlowCylinder3DView(
        steps = steps,
        isEditing = isEditing,
        palette = palette,
        onUpdateSteps = { onUpdate(data.copy(steps = it)) },
      )
    } else {
      StepFlowConnectedPillsView(
        steps = steps,
        isEditing = isEditing,
        palette = palette,
        onUpdateSteps = { onUpdate(data.copy(steps = it)) },
      )
    }
  }
}

@Composable
private fun StepFlowConnectedPillsView(
  steps: List<RichStepFlowItem>,
  isEditing: Boolean,
  palette: RichPagePalette,
  onUpdateSteps: (List<RichStepFlowItem>) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    steps.forEachIndexed { idx, step ->
      val accent = safeAccent(step.accentHex, Color(0xFF0EA5E9))
      val isLast = idx == steps.lastIndex

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // Left Hexagon Badge + vertical connector
        Box(
          modifier = Modifier.size(44.dp),
          contentAlignment = Alignment.Center,
        ) {
          Canvas(modifier = Modifier.size(44.dp)) {
            val path = Path()
            val cx = size.width / 2f
            val cy = size.height / 2f
            val r = size.minDimension / 2f - 2.dp.toPx()
            for (i in 0 until 6) {
              val angleRad = Math.toRadians((60 * i - 30).toDouble())
              val x = cx + r * cos(angleRad).toFloat()
              val y = cy + r * sin(angleRad).toFloat()
              if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(
              path = path,
              brush = Brush.linearGradient(listOf(accent, blendDarker(accent, 0.72f))),
            )
            drawPath(
              path = path,
              color = Color.White.copy(alpha = 0.55f),
              style = Stroke(width = 1.4.dp.toPx(), join = StrokeJoin.Round),
            )
          }
          if (isEditing) {
            BasicTextField(
              value = step.label,
              onValueChange = { updated ->
                onUpdateSteps(steps.mapIndexed { i, s -> if (i == idx) s.copy(label = updated.take(4)) else s })
              },
              singleLine = true,
              textStyle = TextStyle(
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
              ),
              cursorBrush = SolidColor(Color.White),
              modifier = Modifier.width(34.dp),
            )
          } else {
            Text(
              text = step.label.ifBlank { "${idx + 1}" },
              fontSize = 12.sp,
              fontWeight = FontWeight.ExtraBold,
              color = Color.White,
              maxLines = 1,
            )
          }
        }

        // Pill Content Card
        Surface(
          modifier = Modifier.weight(1f),
          shape = RoundedCornerShape(18.dp),
          color = if (palette.isDark) Color(0xFF0F1B33).copy(alpha = 0.9f) else Color.White,
          border = BorderStroke(1.2.dp, accent.copy(alpha = 0.52f)),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .background(accent.copy(alpha = if (palette.isDark) 0.12f else 0.06f))
              .padding(horizontal = 13.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            if (isEditing) {
              BasicTextField(
                value = step.title,
                onValueChange = { updated ->
                  onUpdateSteps(steps.mapIndexed { i, s -> if (i == idx) s.copy(title = updated) else s })
                },
                textStyle = TextStyle(
                  color = palette.textPrimary,
                  fontSize = 14.5.sp,
                  fontWeight = FontWeight.Bold,
                ),
                cursorBrush = SolidColor(accent),
                modifier = Modifier.fillMaxWidth(),
              )
              BasicTextField(
                value = step.body,
                onValueChange = { updated ->
                  onUpdateSteps(steps.mapIndexed { i, s -> if (i == idx) s.copy(body = updated) else s })
                },
                textStyle = TextStyle(
                  color = palette.textSecondary,
                  fontSize = 12.5.sp,
                  lineHeight = 17.sp,
                ),
                cursorBrush = SolidColor(accent),
                modifier = Modifier.fillMaxWidth(),
              )
            } else {
              if (step.title.isNotBlank()) {
                Text(step.title, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = palette.textPrimary)
              }
              if (step.body.isNotBlank()) {
                Text(step.body, fontSize = 12.5.sp, lineHeight = 17.sp, color = palette.textSecondary)
              }
            }
          }
        }

        if (isEditing) {
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (idx > 0) {
              IconButton(onClick = {
                val m = steps.toMutableList()
                val item = m.removeAt(idx)
                m.add(idx - 1, item)
                onUpdateSteps(m)
              }) {
                Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = "Move step up", modifier = Modifier.size(18.dp), tint = palette.textSecondary)
              }
            }
            if (idx < steps.lastIndex) {
              IconButton(onClick = {
                val m = steps.toMutableList()
                val item = m.removeAt(idx)
                m.add(idx + 1, item)
                onUpdateSteps(m)
              }) {
                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = "Move step down", modifier = Modifier.size(18.dp), tint = palette.textSecondary)
              }
            }
            if (steps.size > 1) {
              IconButton(onClick = { onUpdateSteps(steps.filterNot { it.id == step.id }) }) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete step", modifier = Modifier.size(16.dp), tint = Color(0xFFFB7185))
              }
            }
          }
        }
      }

      // Connector Arrow / Dotted line downward
      if (!isLast) {
        val nextAccent = safeAccent(steps[idx + 1].accentHex, Color(0xFF8B5CF6))
        Row(modifier = Modifier.fillMaxWidth()) {
          Canvas(modifier = Modifier.width(44.dp).height(24.dp)) {
            val cx = size.width / 2f
            drawLine(
              brush = Brush.verticalGradient(listOf(accent, nextAccent)),
              start = Offset(cx, 0f),
              end = Offset(cx, size.height - 5.dp.toPx()),
              strokeWidth = 2.dp.toPx(),
              pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 5f), 0f),
            )
            // Arrow head
            val arrow = Path().apply {
              moveTo(cx - 5.dp.toPx(), size.height - 9.dp.toPx())
              lineTo(cx, size.height - 2.dp.toPx())
              lineTo(cx + 5.dp.toPx(), size.height - 9.dp.toPx())
            }
            drawPath(
              path = arrow,
              color = nextAccent,
              style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun StepFlowCylinder3DView(
  steps: List<RichStepFlowItem>,
  isEditing: Boolean,
  palette: RichPagePalette,
  onUpdateSteps: (List<RichStepFlowItem>) -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy((-6).dp),
  ) {
    steps.forEachIndexed { idx, step ->
      val accent = safeAccent(step.accentHex, Color(0xFF0EA5E9))
      // Slightly tapered widths for hierarchy pyramid/cylinder look
      val widthFraction = (0.76f + (idx.toFloat() / steps.lastIndex.coerceAtLeast(1)) * 0.24f).coerceIn(0.76f, 1f)
      val bodyColor = blendDarker(accent, 0.80f)
      val topHighlight = blendLighter(accent, 0.26f)
      val textOnCylinder = if (accent.luminance() > 0.62f) Color(0xFF0F172A) else Color.White

      Box(
        modifier = Modifier
          .fillMaxWidth(widthFraction)
          .heightIn(min = 66.dp)
          .drawBehind {
            val ovalH = 14.dp.toPx()
            val w = size.width
            val h = size.height
            // Cylinder side body
            val bodyPath = Path().apply {
              moveTo(0f, ovalH / 2f)
              lineTo(0f, h - ovalH / 2f)
              arcTo(
                rect = androidx.compose.ui.geometry.Rect(0f, h - ovalH, w, h),
                startAngleDegrees = 180f,
                sweepAngleDegrees = -180f,
                forceMoveTo = false,
              )
              lineTo(w, ovalH / 2f)
              close()
            }
            drawPath(
              path = bodyPath,
              brush = Brush.horizontalGradient(
                listOf(blendDarker(bodyColor, 0.78f), accent, blendDarker(bodyColor, 0.75f)),
              ),
            )
            // Top elliptical disc cap
            drawOval(
              brush = Brush.horizontalGradient(
                listOf(topHighlight, blendLighter(topHighlight, 0.2f), topHighlight),
              ),
              topLeft = Offset.Zero,
              size = Size(w, ovalH),
            )
            drawOval(
              color = Color.White.copy(alpha = 0.35f),
              topLeft = Offset(0.5.dp.toPx(), 0.5.dp.toPx()),
              size = Size(w - 1.dp.toPx(), ovalH - 1.dp.toPx()),
              style = Stroke(width = 1.dp.toPx()),
            )
          }
          .padding(start = 18.dp, end = 14.dp, top = 16.dp, bottom = 12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = step.label.ifBlank { "${idx + 1}" },
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            color = textOnCylinder.copy(alpha = 0.88f),
          )
          Column(modifier = Modifier.weight(1f)) {
            if (isEditing) {
              BasicTextField(
                value = step.title,
                onValueChange = { updated ->
                  onUpdateSteps(steps.mapIndexed { i, s -> if (i == idx) s.copy(title = updated) else s })
                },
                singleLine = true,
                textStyle = TextStyle(color = textOnCylinder, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                cursorBrush = SolidColor(textOnCylinder),
                modifier = Modifier.fillMaxWidth(),
              )
              BasicTextField(
                value = step.body,
                onValueChange = { updated ->
                  onUpdateSteps(steps.mapIndexed { i, s -> if (i == idx) s.copy(body = updated) else s })
                },
                textStyle = TextStyle(color = textOnCylinder.copy(alpha = 0.88f), fontSize = 12.sp),
                cursorBrush = SolidColor(textOnCylinder),
                modifier = Modifier.fillMaxWidth(),
              )
            } else {
              Text(step.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = textOnCylinder)
              if (step.body.isNotBlank()) {
                Text(step.body, fontSize = 12.sp, color = textOnCylinder.copy(alpha = 0.90f))
              }
            }
          }
          if (isEditing && steps.size > 1) {
            IconButton(onClick = { onUpdateSteps(steps.filterNot { it.id == step.id }) }) {
              Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete tier", tint = textOnCylinder, modifier = Modifier.size(16.dp))
            }
          }
        }
      }
    }
  }
}

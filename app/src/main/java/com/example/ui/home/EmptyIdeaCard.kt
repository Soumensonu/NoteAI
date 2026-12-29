package com.example.ui.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalNoteAiVisuals

private val NeonCyan = Color(0xFF22D3EE)
private val NeonBlue = Color(0xFF3B82F6)
private val NeonViolet = Color(0xFF8B5CF6)
private val SoftGold = Color(0xFFF4C96B)

/**
 * Modern dark glassmorphic empty-state card featuring a custom glowing Canvas fountain-pen
 * illustration, cyan-violet gradient border, inner ambient glow, and 2x2 quick-action grid.
 */
@Composable
fun EmptyIdeaCard(
  onInkSketchClick: () -> Unit,
  onAiNoteClick: () -> Unit,
  onNewCategoryClick: () -> Unit,
  onQuickNoteClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val visuals = LocalNoteAiVisuals.current
  val cardShape = RoundedCornerShape(24.dp)

  val borderBrush =
    Brush.linearGradient(
      colors =
        if (visuals.isDark) {
          listOf(
            NeonCyan.copy(alpha = 0.45f),
            NeonViolet.copy(alpha = 0.38f),
            NeonBlue.copy(alpha = 0.22f),
          )
        } else {
          listOf(
            NeonBlue.copy(alpha = 0.35f),
            NeonViolet.copy(alpha = 0.28f),
            NeonCyan.copy(alpha = 0.24f),
          )
        }
    )

  Surface(
    modifier =
      modifier
        .fillMaxWidth()
        .padding(vertical = 6.dp)
        .shadow(
          elevation = if (visuals.isDark) 14.dp else 6.dp,
          shape = cardShape,
          ambientColor = NeonViolet.copy(alpha = if (visuals.isDark) 0.28f else 0.12f),
          spotColor = NeonCyan.copy(alpha = if (visuals.isDark) 0.24f else 0.10f),
        ),
    shape = cardShape,
    color = if (visuals.isDark) Color(0xFF0E1526).copy(alpha = 0.88f) else visuals.glassSurfaceElevated,
    border = BorderStroke(1.2.dp, borderBrush),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(
            Brush.radialGradient(
              colors =
                if (visuals.isDark) {
                  listOf(
                    NeonCyan.copy(alpha = 0.13f),
                    NeonViolet.copy(alpha = 0.08f),
                    Color.Transparent,
                  )
                } else {
                  listOf(
                    NeonCyan.copy(alpha = 0.10f),
                    NeonViolet.copy(alpha = 0.06f),
                    Color.Transparent,
                  )
                },
              center = Offset(480f, 210f),
              radius = 520f,
            )
          ),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
      ) {
        EmptyIdeaIllustration(
          modifier = Modifier.size(width = 216.dp, height = 148.dp),
          isDark = visuals.isDark,
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text(
          text = stringResource(R.string.home_empty_title),
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color = if (visuals.isDark) Color(0xFFF5F8FF) else MaterialTheme.colorScheme.onSurface,
          textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
          text = stringResource(R.string.home_empty_body),
          style = MaterialTheme.typography.bodyMedium,
          color = if (visuals.isDark) Color(0xFF94A3B8) else MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
          modifier = Modifier.widthIn(max = 320.dp),
        )

        Spacer(modifier = Modifier.height(22.dp))

        // 2x2 Quick Action Grid
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            QuickActionTile(
              label = stringResource(R.string.quick_ink_sketch),
              icon = Icons.Outlined.Draw,
              accentColor = NeonCyan,
              testTag = "empty_action_ink_sketch",
              onClick = onInkSketchClick,
              modifier = Modifier.weight(1f),
            )
            QuickActionTile(
              label = stringResource(R.string.quick_ai_note),
              icon = Icons.Rounded.AutoAwesome,
              accentColor = NeonViolet,
              testTag = "empty_action_ai_note",
              onClick = onAiNoteClick,
              modifier = Modifier.weight(1f),
            )
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            QuickActionTile(
              label = stringResource(R.string.quick_new_category),
              icon = Icons.Outlined.CreateNewFolder,
              accentColor = SoftGold,
              testTag = "empty_action_new_category",
              onClick = onNewCategoryClick,
              modifier = Modifier.weight(1f),
            )
            QuickActionTile(
              label = stringResource(R.string.quick_text_note),
              icon = Icons.Outlined.Description,
              accentColor = Color(0xFF60A5FA),
              testTag = "empty_action_quick_note",
              onClick = onQuickNoteClick,
              modifier = Modifier.weight(1f),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun QuickActionTile(
  label: String,
  icon: ImageVector,
  accentColor: Color,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val visuals = LocalNoteAiVisuals.current
  val shape = RoundedCornerShape(16.dp)

  Surface(
    modifier =
      modifier
        .height(58.dp)
        .clip(shape)
        .clickable(onClick = onClick)
        .testTag(testTag),
    shape = shape,
    color =
      if (visuals.isDark) Color(0xFF151E34).copy(alpha = 0.85f)
      else MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
    border =
      BorderStroke(
        width = 1.dp,
        color =
          if (visuals.isDark) accentColor.copy(alpha = 0.28f)
          else accentColor.copy(alpha = 0.32f),
      ),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(accentColor.copy(alpha = if (visuals.isDark) 0.16f else 0.14f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = label,
          tint = accentColor,
          modifier = Modifier.size(18.dp),
        )
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = if (visuals.isDark) Color(0xFFE8EEF9) else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

/**
 * Custom neon vector-style Canvas illustration:
 * glowing fountain pen nib sketching a curved ink ribbon, surrounded by a subtle
 * notepad page, folder silhouette, geometric accents, and cyan/violet/gold sparkles.
 */
@Composable
private fun EmptyIdeaIllustration(
  modifier: Modifier = Modifier,
  isDark: Boolean,
) {
  val transition = rememberInfiniteTransition(label = "empty_idea_glow")
  val pulse by transition.animateFloat(
    initialValue = 0.85f,
    targetValue = 1.12f,
    animationSpec =
      infiniteRepeatable(
        animation = tween(2600, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
      ),
    label = "glow_pulse",
  )

  Canvas(modifier = modifier) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val cy = h * 0.48f

    // 1. Soft radial glow backdrops in cyan & violet
    drawCircle(
      brush =
        Brush.radialGradient(
          colors = listOf(NeonCyan.copy(alpha = if (isDark) 0.24f else 0.16f), Color.Transparent),
          center = Offset(cx - w * 0.10f, cy),
          radius = w * 0.34f * pulse,
        ),
      center = Offset(cx - w * 0.10f, cy),
      radius = w * 0.34f * pulse,
    )
    drawCircle(
      brush =
        Brush.radialGradient(
          colors = listOf(NeonViolet.copy(alpha = if (isDark) 0.24f else 0.14f), Color.Transparent),
          center = Offset(cx + w * 0.12f, cy - h * 0.04f),
          radius = w * 0.32f * pulse,
        ),
      center = Offset(cx + w * 0.12f, cy - h * 0.04f),
      radius = w * 0.32f * pulse,
    )

    // 2. Subtle floating notepad wireframe (left-back)
    rotate(degrees = -12f, pivot = Offset(w * 0.25f, h * 0.44f)) {
      val padTopLeft = Offset(w * 0.15f, h * 0.27f)
      val padSize = Size(w * 0.18f, h * 0.32f)
      drawRoundRect(
        color = NeonBlue.copy(alpha = if (isDark) 0.10f else 0.08f),
        topLeft = padTopLeft,
        size = padSize,
        cornerRadius = CornerRadius(10f, 10f),
      )
      drawRoundRect(
        color = NeonCyan.copy(alpha = 0.55f),
        topLeft = padTopLeft,
        size = padSize,
        cornerRadius = CornerRadius(10f, 10f),
        style = Stroke(width = 2.2f),
      )
      // Ruled lines inside notepad
      for (i in 1..3) {
        val ly = padTopLeft.y + padSize.height * (0.26f + i * 0.18f)
        drawLine(
          color = NeonCyan.copy(alpha = 0.42f),
          start = Offset(padTopLeft.x + padSize.width * 0.2f, ly),
          end = Offset(padTopLeft.x + padSize.width * 0.8f, ly),
          strokeWidth = 2f,
          cap = StrokeCap.Round,
        )
      }
    }

    // 3. Subtle floating folder wireframe (right-back)
    val folderX = w * 0.68f
    val folderY = h * 0.36f
    val folderPath =
      Path().apply {
        moveTo(folderX, folderY + h * 0.04f)
        lineTo(folderX + w * 0.06f, folderY + h * 0.04f)
        lineTo(folderX + w * 0.085f, folderY)
        lineTo(folderX + w * 0.18f, folderY)
        lineTo(folderX + w * 0.18f, folderY + h * 0.21f)
        lineTo(folderX, folderY + h * 0.21f)
        close()
      }
    drawPath(folderPath, color = SoftGold.copy(alpha = if (isDark) 0.09f else 0.10f))
    drawPath(
      folderPath,
      color = SoftGold.copy(alpha = 0.62f),
      style = Stroke(width = 2.2f, join = StrokeJoin.Round),
    )

    // 4. Sweeping curved glowing ink ribbon
    val ribbonPath =
      Path().apply {
        moveTo(w * 0.14f, h * 0.78f)
        cubicTo(
          w * 0.30f, h * 0.90f,
          w * 0.42f, h * 0.56f,
          w * 0.52f, h * 0.62f,
        )
        cubicTo(
          w * 0.62f, h * 0.68f,
          w * 0.74f, h * 0.78f,
          w * 0.88f, h * 0.66f,
        )
      }
    // Outer soft ribbon halo
    drawPath(
      path = ribbonPath,
      brush = Brush.horizontalGradient(listOf(NeonCyan.copy(alpha = 0.28f), NeonViolet.copy(alpha = 0.28f))),
      style = Stroke(width = 11f, cap = StrokeCap.Round),
    )
    // Crisp glowing ink line
    drawPath(
      path = ribbonPath,
      brush = Brush.horizontalGradient(listOf(NeonCyan, NeonBlue, NeonViolet)),
      style = Stroke(width = 3.8f, cap = StrokeCap.Round),
    )

    // 5. Centerpiece glowing fountain pen nib
    rotate(degrees = 32f, pivot = Offset(cx, cy)) {
      val nibTipY = cy + h * 0.15f
      val nibTopY = cy - h * 0.23f
      val nibHalfW = w * 0.088f

      val nibPath =
        Path().apply {
          moveTo(cx, nibTipY)
          cubicTo(cx - nibHalfW * 0.25f, cy + h * 0.04f, cx - nibHalfW, cy - h * 0.03f, cx - nibHalfW * 0.78f, nibTopY)
          lineTo(cx + nibHalfW * 0.78f, nibTopY)
          cubicTo(cx + nibHalfW, cy - h * 0.03f, cx + nibHalfW * 0.25f, cy + h * 0.04f, cx, nibTipY)
          close()
        }

      // Inner translucent fill
      drawPath(
        path = nibPath,
        brush =
          Brush.verticalGradient(
            colors =
              listOf(
                NeonViolet.copy(alpha = 0.30f),
                NeonBlue.copy(alpha = 0.22f),
                NeonCyan.copy(alpha = 0.36f),
              ),
            startY = nibTopY,
            endY = nibTipY,
          ),
      )

      // Outer neon stroke
      drawPath(
        path = nibPath,
        brush = Brush.verticalGradient(listOf(NeonViolet, NeonCyan), startY = nibTopY, endY = nibTipY),
        style = Stroke(width = 3.4f, join = StrokeJoin.Round),
      )

      // Pen collar band
      drawRoundRect(
        color = SoftGold.copy(alpha = 0.9f),
        topLeft = Offset(cx - nibHalfW * 0.85f, nibTopY - h * 0.055f),
        size = Size(nibHalfW * 1.7f, h * 0.055f),
        cornerRadius = CornerRadius(6f, 6f),
      )

      // Center slit & breather hole
      val holeCenter = Offset(cx, cy - h * 0.04f)
      drawLine(
        color = Color.White.copy(alpha = 0.88f),
        start = holeCenter,
        end = Offset(cx, nibTipY - 3f),
        strokeWidth = 2.4f,
        cap = StrokeCap.Round,
      )
      drawCircle(
        color = Color.White.copy(alpha = 0.92f),
        radius = 4.8f,
        center = holeCenter,
      )
      drawCircle(
        color = if (isDark) Color(0xFF0E1526) else Color.White,
        radius = 2.1f,
        center = holeCenter,
      )
    }

    // 6. Small geometric accents
    drawCircle(
      color = NeonViolet.copy(alpha = 0.55f),
      radius = 6f,
      center = Offset(w * 0.35f, h * 0.20f),
      style = Stroke(width = 2f),
    )
    drawCircle(
      color = NeonCyan.copy(alpha = 0.7f),
      radius = 3.5f,
      center = Offset(w * 0.76f, h * 0.24f),
    )
    drawDiamond(center = Offset(w * 0.14f, h * 0.62f), radius = 6f, color = NeonBlue.copy(alpha = 0.6f))
    drawDiamond(center = Offset(w * 0.87f, h * 0.50f), radius = 5f, color = SoftGold.copy(alpha = 0.7f))

    // 7. Crisp glowing 4-point sparkles
    drawFourPointSparkle(center = Offset(w * 0.64f, h * 0.18f), radius = 11f * pulse, color = SoftGold)
    drawFourPointSparkle(center = Offset(w * 0.24f, h * 0.18f), radius = 8f, color = NeonCyan)
    drawFourPointSparkle(center = Offset(w * 0.82f, h * 0.34f), radius = 7f, color = NeonViolet)
    drawFourPointSparkle(center = Offset(w * 0.42f, h * 0.84f), radius = 6.5f, color = NeonCyan.copy(alpha = 0.9f))
  }
}

private fun DrawScope.drawFourPointSparkle(center: Offset, radius: Float, color: Color) {
  val inner = radius * 0.28f
  val path =
    Path().apply {
      moveTo(center.x, center.y - radius)
      quadraticTo(center.x + inner, center.y - inner, center.x + radius, center.y)
      quadraticTo(center.x + inner, center.y + inner, center.x, center.y + radius)
      quadraticTo(center.x - inner, center.y + inner, center.x - radius, center.y)
      quadraticTo(center.x - inner, center.y - inner, center.x, center.y - radius)
      close()
    }
  drawPath(path, color = color)
}

private fun DrawScope.drawDiamond(center: Offset, radius: Float, color: Color) {
  val path =
    Path().apply {
      moveTo(center.x, center.y - radius)
      lineTo(center.x + radius, center.y)
      lineTo(center.x, center.y + radius)
      lineTo(center.x - radius, center.y)
      close()
    }
  drawPath(path, color = color, style = Stroke(width = 1.8f, join = StrokeJoin.Round))
}

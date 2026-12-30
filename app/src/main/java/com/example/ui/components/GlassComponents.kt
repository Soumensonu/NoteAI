package com.example.ui.components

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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalNoteAiVisuals

/**
 * Rich layered atmospheric background replacing flat solid fills across NoteAI.
 */
@Composable
fun NoteAiAmbientBackground(
  modifier: Modifier = Modifier,
  showAiGlow: Boolean = false,
  content: @Composable BoxScope.() -> Unit,
) {
  val visuals = LocalNoteAiVisuals.current

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .background(
          Brush.verticalGradient(
            colors =
              listOf(
                visuals.bgGradientTop,
                visuals.bgGradientMid,
                visuals.bgGradientBottom,
              )
          )
        )
  ) {
    // Subtle ambient radial glows painted softly behind content
    Canvas(modifier = Modifier.fillMaxSize()) {
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                if (showAiGlow) visuals.aiGlowStart else visuals.ambientOrbPrimary,
                Color.Transparent,
              ),
            center = Offset(size.width * 0.18f, size.height * 0.08f),
            radius = size.width * 0.72f,
          ),
        center = Offset(size.width * 0.18f, size.height * 0.08f),
        radius = size.width * 0.72f,
      )
      drawCircle(
        brush =
          Brush.radialGradient(
            colors =
              listOf(
                if (showAiGlow) visuals.aiGlowEnd else visuals.ambientOrbSecondary,
                Color.Transparent,
              ),
            center = Offset(size.width * 0.88f, size.height * 0.14f),
            radius = size.width * 0.65f,
          ),
        center = Offset(size.width * 0.88f, size.height * 0.14f),
        radius = size.width * 0.65f,
      )
    }
    content()
  }
}

/**
 * Tactile elevated glassmorphic card featuring a translucent layered surface,
 * delicate specular top-edge border, and crisp soft drop shadow.
 */
@Composable
fun GlassSurfaceCard(
  modifier: Modifier = Modifier,
  shape: Shape = RoundedCornerShape(20.dp),
  elevated: Boolean = false,
  elevation: Dp = if (elevated) 6.dp else 3.dp,
  onClick: (() -> Unit)? = null,
  content: @Composable BoxScope.() -> Unit,
) {
  val visuals = LocalNoteAiVisuals.current
  val borderBrush =
    Brush.verticalGradient(
      colors = listOf(visuals.glassBorderTop, visuals.glassBorderBottom)
    )
  val fillColor = if (elevated) visuals.glassSurfaceElevated else visuals.glassSurface

  val baseModifier =
    modifier
      .shadow(
        elevation = elevation,
        shape = shape,
        ambientColor = Color.Black.copy(alpha = if (visuals.isDark) 0.45f else 0.10f),
        spotColor = Color.Black.copy(alpha = if (visuals.isDark) 0.55f else 0.12f),
      )

  Surface(
    modifier =
      if (onClick != null) baseModifier.clip(shape).clickable(onClick = onClick)
      else baseModifier,
    shape = shape,
    color = fillColor,
    contentColor = MaterialTheme.colorScheme.onSurface,
    border = BorderStroke(1.dp, borderBrush),
  ) {
    Box(content = content)
  }
}

/**
 * Subtle glowing sparkle emblem displayed next to the NoteAI header wordmark.
 */
@Composable
fun SparkleBrandBadge(modifier: Modifier = Modifier) {
  val visuals = LocalNoteAiVisuals.current
  val transition = rememberInfiniteTransition(label = "brand_sparkle")
  val pulse by transition.animateFloat(
    initialValue = 0.92f,
    targetValue = 1.08f,
    animationSpec =
      infiniteRepeatable(
        animation = tween(2200, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
      ),
    label = "sparkle_pulse",
  )

  Box(
    modifier =
      modifier
        .size(28.dp)
        .scale(pulse)
        .clip(RoundedCornerShape(9.dp))
        .background(
          Brush.linearGradient(
            colors =
              listOf(
                visuals.accentGold.copy(alpha = 0.28f),
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f),
              )
          )
        ),
    contentAlignment = Alignment.Center,
  ) {
    Icon(
      imageVector = Icons.Rounded.AutoAwesome,
      contentDescription = null,
      tint = visuals.accentGold,
      modifier = Modifier.size(16.dp),
    )
  }
}

/**
 * Folder-style elevated tile used on the categorized Settings Hub.
 */
@Composable
fun SettingsHubTile(
  title: String,
  subtitle: String,
  icon: ImageVector,
  accentColor: Color,
  testTag: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  GlassSurfaceCard(
    modifier = modifier.fillMaxWidth().testTag(testTag),
    shape = RoundedCornerShape(20.dp),
    elevation = 3.dp,
    onClick = onClick,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
              Brush.linearGradient(
                colors =
                  listOf(
                    accentColor.copy(alpha = 0.24f),
                    accentColor.copy(alpha = 0.12f),
                  )
              )
            ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accentColor,
          modifier = Modifier.size(22.dp),
        )
      }

      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
        modifier = Modifier.size(22.dp),
      )
    }
  }
}

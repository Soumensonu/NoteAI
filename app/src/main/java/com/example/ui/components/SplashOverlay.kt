package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalNoteAiVisuals
import kotlinx.coroutines.delay

/**
 * Crisp ~1.8-second animated splash transition overlay displaying the custom
 * glowing NoteAI emblem, delicate sparkles, and wordmark matching the active theme.
 */
@Composable
fun AnimatedSplashOverlay(
  visible: Boolean,
  onFinished: () -> Unit,
) {
  val visuals = LocalNoteAiVisuals.current
  val iconScale = remember { Animatable(0.78f) }
  val contentAlpha = remember { Animatable(0f) }

  val pulseTransition = rememberInfiniteTransition(label = "splash_glow")
  val glowScale by pulseTransition.animateFloat(
    initialValue = 0.92f,
    targetValue = 1.15f,
    animationSpec =
      infiniteRepeatable(
        animation = tween(1200, easing = FastOutSlowInEasing),
        repeatMode = RepeatMode.Reverse,
      ),
    label = "glow_scale",
  )

  LaunchedEffect(visible) {
    if (visible) {
      contentAlpha.animateTo(1f, tween(360, easing = FastOutSlowInEasing))
      iconScale.animateTo(1f, tween(480, easing = FastOutSlowInEasing))
      delay(950L)
      onFinished()
    }
  }

  AnimatedVisibility(
    visible = visible,
    exit = fadeOut(tween(420)) + scaleOut(targetScale = 1.04f, animationSpec = tween(420)),
  ) {
    NoteAiAmbientBackground(showAiGlow = true) {
      Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.Center,
          modifier = Modifier.alpha(contentAlpha.value),
        ) {
          Box(contentAlignment = Alignment.Center) {
            // Radial golden-indigo ambient halo
            Box(
              modifier =
                Modifier
                  .size(152.dp)
                  .scale(glowScale)
                  .clip(CircleShape)
                  .background(
                    Brush.radialGradient(
                      colors =
                        listOf(
                          visuals.accentGold.copy(alpha = 0.38f),
                          MaterialTheme.colorScheme.tertiary.copy(alpha = 0.18f),
                          Color.Transparent,
                        )
                    )
                  )
            )

            // Custom generated NoteAI launcher emblem
            Image(
              painter = painterResource(R.drawable.ic_noteai_launcher_src_1798533057124),
              contentDescription = stringResource(R.string.app_name),
              contentScale = ContentScale.Crop,
              modifier =
                Modifier
                  .size(96.dp)
                  .scale(iconScale.value)
                  .shadow(
                    elevation = 18.dp,
                    shape = RoundedCornerShape(26.dp),
                    ambientColor = visuals.accentGold.copy(alpha = 0.35f),
                    spotColor = Color.Black.copy(alpha = 0.5f),
                  )
                  .clip(RoundedCornerShape(26.dp)),
            )

            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = null,
              tint = visuals.accentGold,
              modifier =
                Modifier
                  .align(Alignment.TopEnd)
                  .offset(x = (-10).dp, y = 8.dp)
                  .size(22.dp)
                  .scale(glowScale),
            )
          }

          Spacer(modifier = Modifier.height(22.dp))

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.displaySmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
          }
          Spacer(modifier = Modifier.height(4.dp))
          Text(
            text = stringResource(R.string.splash_tagline),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
    }
  }
}

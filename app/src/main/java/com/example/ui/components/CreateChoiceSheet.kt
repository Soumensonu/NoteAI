package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.LocalNoteAiVisuals
import kotlinx.coroutines.delay

/**
 * Floating glassmorphic morphing Speed Dial anchored directly above the Extended FAB,
 * separating Simple Note, Ink Canvas, and Rich Page (Mini Notion) clearly.
 */
@Composable
fun CreateSpeedDialOverlay(
  visible: Boolean,
  onDismiss: () -> Unit,
  onNewNote: () -> Unit,
  onNewInkCanvas: () -> Unit = onNewNote,
  onNewRichPage: () -> Unit = onNewNote,
  onImportPdf: () -> Unit,
  onNewCategory: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val haptics = LocalHapticFeedback.current
  val visuals = LocalNoteAiVisuals.current

  LaunchedEffect(visible) {
    if (visible) {
      haptics.performHapticFeedback(HapticFeedbackType.LongPress)
    }
  }

  AnimatedVisibility(
    visible = visible,
    enter = fadeIn(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
    exit = fadeOut(animationSpec = spring(stiffness = Spring.StiffnessMedium)),
    modifier = modifier.fillMaxSize(),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxSize()
          .background(
            if (visuals.isDark) Color(0xFF040814).copy(alpha = 0.72f)
            else Color(0xFF0F172A).copy(alpha = 0.42f)
          )
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onDismiss,
          ),
    ) {
      Column(
        modifier =
          Modifier
            .align(Alignment.BottomEnd)
            .navigationBarsPadding()
            .padding(end = 16.dp, bottom = 164.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        SpeedDialActionCard(
          visible = visible,
          delayMs = 120L,
          title = stringResource(R.string.quick_new_category),
          subtitle = stringResource(R.string.speed_dial_new_category_sub),
          icon = Icons.Rounded.CreateNewFolder,
          accent = Color(0xFF2DD4BF),
          testTag = "fab_choice_new_category",
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onDismiss()
            onNewCategory()
          },
        )

        SpeedDialActionCard(
          visible = visible,
          delayMs = 90L,
          title = "Import PDF",
          subtitle = stringResource(R.string.speed_dial_import_pdf_sub),
          icon = Icons.Outlined.PictureAsPdf,
          accent = Color(0xFFFB7185),
          testTag = "fab_choice_import_pdf",
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onDismiss()
            onImportPdf()
          },
        )

        SpeedDialActionCard(
          visible = visible,
          delayMs = 60L,
          title = "Rich Page",
          subtitle = "Notion-style study page",
          icon = Icons.Rounded.AutoStories,
          accent = Color(0xFFA78BFA),
          testTag = "fab_choice_new_rich_page",
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onDismiss()
            onNewRichPage()
          },
        )

        SpeedDialActionCard(
          visible = visible,
          delayMs = 30L,
          title = "Ink Canvas",
          subtitle = "Draw & annotate PDFs",
          icon = Icons.Rounded.Draw,
          accent = Color(0xFF22D3EE),
          testTag = "fab_choice_new_ink_canvas",
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onDismiss()
            onNewInkCanvas()
          },
        )

        SpeedDialActionCard(
          visible = visible,
          delayMs = 0L,
          title = "Simple Note",
          subtitle = "Text & checklist",
          icon = Icons.Rounded.NoteAdd,
          accent = Color(0xFF38BDF8),
          testTag = "fab_choice_new_note",
          onClick = {
            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onDismiss()
            onNewNote()
          },
        )
      }
    }
  }
}

@Composable
private fun SpeedDialActionCard(
  visible: Boolean,
  delayMs: Long,
  title: String,
  subtitle: String,
  icon: ImageVector,
  accent: Color,
  testTag: String,
  onClick: () -> Unit,
) {
  val visuals = LocalNoteAiVisuals.current
  var entered by remember { mutableStateOf(false) }

  LaunchedEffect(visible) {
    if (visible) {
      delay(delayMs)
      entered = true
    } else {
      entered = false
    }
  }

  val progress by animateFloatAsState(
    targetValue = if (entered) 1f else 0f,
    animationSpec =
      spring(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessMediumLow,
      ),
    label = "speed_dial_item_$testTag",
  )

  val shape = RoundedCornerShape(18.dp)
  Surface(
    modifier =
      Modifier
        .widthIn(min = 240.dp, max = 300.dp)
        .graphicsLayer {
          alpha = progress.coerceIn(0f, 1f)
          translationY = (1f - progress) * 42f
          val s = 0.86f + (0.14f * progress)
          scaleX = s
          scaleY = s
        }
        .shadow(
          elevation = if (visuals.isDark) 16.dp else 8.dp,
          shape = shape,
          ambientColor = accent.copy(alpha = 0.35f),
          spotColor = Color.Black.copy(alpha = 0.45f),
        )
        .clip(shape)
        .clickable(onClick = onClick)
        .testTag(testTag),
    shape = shape,
    color =
      if (visuals.isDark) Color(0xFF101B33).copy(alpha = 0.96f)
      else MaterialTheme.colorScheme.surface.copy(alpha = 0.98f),
    border =
      BorderStroke(
        width = 1.dp,
        brush =
          Brush.linearGradient(
            listOf(
              accent.copy(alpha = if (visuals.isDark) 0.58f else 0.45f),
              Color.White.copy(alpha = if (visuals.isDark) 0.14f else 0.65f),
            )
          ),
      ),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(42.dp)
            .shadow(
              elevation = 8.dp,
              shape = RoundedCornerShape(13.dp),
              ambientColor = accent.copy(alpha = 0.55f),
              spotColor = accent.copy(alpha = 0.45f),
            )
            .clip(RoundedCornerShape(13.dp))
            .background(
              Brush.linearGradient(
                listOf(accent.copy(alpha = 0.32f), accent.copy(alpha = 0.14f))
              )
            ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = accent,
          modifier = Modifier.size(22.dp),
        )
      }
      Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = if (visuals.isDark) Color.White else MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = subtitle,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

/**
 * Legacy helper kept for compatibility if anything references CreateChoiceSheet directly.
 */
@Composable
fun CreateChoiceSheet(
  onDismiss: () -> Unit,
  onNewNote: () -> Unit,
  onNewCategory: () -> Unit,
  onImportPdf: () -> Unit = {},
) {
  CreateSpeedDialOverlay(
    visible = true,
    onDismiss = onDismiss,
    onNewNote = onNewNote,
    onImportPdf = onImportPdf,
    onNewCategory = onNewCategory,
  )
}

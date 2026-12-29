package com.example.ui.canvas

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.data.local.NoteTapeEntity
import com.example.ui.components.parseHexColor
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class TapeColorPreset(val name: String, val hex: String)

val TapeColorPresets =
  listOf(
    TapeColorPreset("Indigo", "#3F51B5"),
    TapeColorPreset("Teal", "#0F766E"),
    TapeColorPreset("Amber", "#B45309"),
    TapeColorPreset("Coral", "#C4553F"),
  )

/**
 * Active Recall Tape strips rendered over the ink canvas.
 *
 * - Visual layer: renders solid patterned tape when hidden, translucent dashed frame when revealed.
 * - Drag overlay (active only in Tape Mode): lets user drag out a new tape rectangle.
 * - Per-tape hit boxes (active whenever NOT erasing): tapping any tape toggles reveal/hide
 *   without blocking drawing anywhere else on the canvas; long-press asks to delete.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TapeOverlayLayer(
  tapes: List<NoteTapeEntity>,
  isTapeMode: Boolean,
  isEraserMode: Boolean,
  selectedColorHex: String,
  onAddTape: (left: Float, top: Float, right: Float, bottom: Float) -> Unit,
  onToggleReveal: (NoteTapeEntity) -> Unit,
  onDeleteTape: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val currentOnAddTape by rememberUpdatedState(onAddTape)

  var dragStart by remember { mutableStateOf<Offset?>(null) }
  var dragEnd by remember { mutableStateOf<Offset?>(null) }
  var pendingDeleteTape by remember { mutableStateOf<NoteTapeEntity?>(null) }

  Box(modifier = modifier.fillMaxSize()) {
    // 1. Live drag preview when creating a new tape strip
    if (isTapeMode) {
      Box(
        modifier =
          Modifier
            .fillMaxSize()
            .testTag("tape_drag_overlay")
            .pointerInput(selectedColorHex) {
              detectDragGestures(
                onDragStart = { start ->
                  dragStart = start
                  dragEnd = start
                },
                onDrag = { change, _ ->
                  dragEnd = change.position
                  change.consume()
                },
                onDragEnd = {
                  val s = dragStart
                  val e = dragEnd
                  dragStart = null
                  dragEnd = null
                  if (s != null && e != null) {
                    val left = min(s.x, e.x)
                    val top = min(s.y, e.y)
                    val right = max(s.x, e.x)
                    val bottom = max(s.y, e.y)
                    if (abs(right - left) >= 24f && abs(bottom - top) >= 18f) {
                      currentOnAddTape(left, top, right, bottom)
                    }
                  }
                },
                onDragCancel = {
                  dragStart = null
                  dragEnd = null
                },
              )
            },
      ) {
        val s = dragStart
        val e = dragEnd
        if (s != null && e != null) {
          val previewColor = parseHexColor(selectedColorHex)
          Canvas(modifier = Modifier.fillMaxSize()) {
            val left = min(s.x, e.x)
            val top = min(s.y, e.y)
            val w = abs(e.x - s.x)
            val h = abs(e.y - s.y)
            drawRoundRect(
              color = previewColor.copy(alpha = 0.6f),
              topLeft = Offset(left, top),
              size = Size(w, h),
              cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
            )
            drawRoundRect(
              color = previewColor,
              topLeft = Offset(left, top),
              size = Size(w, h),
              cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
              style = Stroke(width = 2.dp.toPx()),
            )
          }
        }
      }
    }

    // 2. Individual interactive tape strips (only occupy their own rect bounds so
    //    drawing anywhere else on the canvas flows directly to InProgressStrokes!)
    tapes.forEach { tape ->
      val widthPx = (tape.right - tape.left).coerceAtLeast(16f)
      val heightPx = (tape.bottom - tape.top).coerceAtLeast(16f)
      val baseColor = parseHexColor(tape.colorHex)
      val fillAlpha by animateFloatAsState(
        targetValue = if (tape.isRevealed) 0.14f else 0.94f,
        animationSpec = tween(durationMillis = 220),
        label = "tape_alpha_${tape.id}",
      )
      val stripeAlpha by animateFloatAsState(
        targetValue = if (tape.isRevealed) 0f else 0.22f,
        animationSpec = tween(durationMillis = 200),
        label = "tape_stripe_${tape.id}",
      )

      val widthDp = with(density) { widthPx.toDp() }
      val heightDp = with(density) { heightPx.toDp() }
      val shape = RoundedCornerShape(10.dp)

      val interactiveModifier =
        if (!isEraserMode) {
          Modifier.combinedClickable(
            onClick = { onToggleReveal(tape) },
            onLongClick = { pendingDeleteTape = tape },
          )
        } else {
          Modifier
        }

      Box(
        modifier =
          Modifier
            .offset { IntOffset(tape.left.roundToInt(), tape.top.roundToInt()) }
            .size(width = widthDp, height = heightDp)
            .clip(shape)
            .then(interactiveModifier)
            .testTag("tape_strip_${tape.id}"),
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val corner = CornerRadius(10.dp.toPx(), 10.dp.toPx())
          drawRoundRect(
            color = baseColor.copy(alpha = fillAlpha),
            cornerRadius = corner,
          )

          // Diagonal tactile study-tape pattern when covering content
          if (stripeAlpha > 0.01f) {
            val stripeStep = 14.dp.toPx()
            var startX = -size.height
            while (startX < size.width + size.height) {
              drawLine(
                color = Color.White.copy(alpha = stripeAlpha),
                start = Offset(startX, size.height),
                end = Offset(startX + size.height, 0f),
                strokeWidth = 3.dp.toPx(),
              )
              startX += stripeStep
            }
          }

          val borderStyle =
            if (tape.isRevealed) {
              Stroke(
                width = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
              )
            } else {
              Stroke(width = 1.5.dp.toPx())
            }
          drawRoundRect(
            color = baseColor.copy(alpha = if (tape.isRevealed) 0.65f else 1f),
            cornerRadius = corner,
            style = borderStyle,
          )
        }
      }
    }
  }

  pendingDeleteTape?.let { target ->
    AlertDialog(
      onDismissRequest = { pendingDeleteTape = null },
      title = { Text("Remove tape strip?") },
      text = {
        Text("Delete this active recall tape? The handwriting or PDF content underneath will not be affected.")
      },
      confirmButton = {
        TextButton(
          onClick = {
            onDeleteTape(target.id)
            pendingDeleteTape = null
          },
          modifier = Modifier.testTag("confirm_delete_tape_button"),
        ) {
          Text("Delete", color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteTape = null }) {
          Text("Cancel")
        }
      },
    )
  }
}

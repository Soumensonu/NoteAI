package com.example.ui.canvas

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FlipToBack
import androidx.compose.material.icons.outlined.FlipToFront
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.Highlight
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.OpenWith
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.media.NoteImageHelper
import com.example.data.model.CanvasImageItem
import com.example.data.model.CanvasTextBoxItem
import com.example.ui.components.parseHexColor
import com.example.ui.theme.LocalNoteAiVisuals
import kotlin.math.roundToInt

private val TextBoxColorOptions =
  listOf("#0F172A", "#1D4ED8", "#0F766E", "#7C3AED", "#BE123C", "#B45309")

private val TextBoxHighlightOptions =
  listOf("#FEF08A", "#BAE6FD", "#BBF7D0", "#E9D5FF", "#FECDD3")

/**
 * Tap-to-place overlay active only when the Text Box (`T`) tool is selected in Edit Mode.
 */
@Composable
fun TextBoxPlacementOverlay(
  onTapPlace: (x: Float, y: Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val currentOnTapPlace by rememberUpdatedState(onTapPlace)
  Box(
    modifier =
      modifier
        .fillMaxSize()
        .testTag("text_box_placement_overlay")
        .pointerInput(Unit) {
          detectTapGestures { offset ->
            currentOnTapPlace(offset.x, offset.y)
          }
        },
  )
}

/**
 * Renders floating draggable/resizable images on the Ink Canvas.
 * Can be rendered either behind ink (`behindInkFilter = true`) or above ink (`behindInkFilter = false`).
 */
@Composable
fun CanvasImagesOverlay(
  images: List<CanvasImageItem>,
  behindInkFilter: Boolean,
  layerOpacity: Float,
  isLayerLocked: Boolean,
  isInteractive: Boolean,
  selectedImageId: String?,
  onSelectImage: (String?) -> Unit,
  onMoveResizeImage: (id: String, x: Float, y: Float, width: Float, height: Float, commitHistory: Boolean) -> Unit,
  onToggleBehindInk: (String) -> Unit,
  onDuplicateImage: (String) -> Unit = {},
  onDeleteImage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val visuals = LocalNoteAiVisuals.current
  val filtered = remember(images, behindInkFilter) {
    images.filter { it.behindInk == behindInkFilter }
  }

  Box(modifier = modifier.fillMaxSize().alpha(layerOpacity.coerceIn(0.05f, 1f))) {
    filtered.forEach { item ->
      val isSelected = isInteractive && !isLayerLocked && selectedImageId == item.id
      var liveX by remember(item.id, item.x) { mutableFloatStateOf(item.x) }
      var liveY by remember(item.id, item.y) { mutableFloatStateOf(item.y) }
      var liveW by remember(item.id, item.width) { mutableFloatStateOf(item.width.coerceAtLeast(120f)) }
      var liveH by remember(item.id, item.height) { mutableFloatStateOf(item.height.coerceAtLeast(100f)) }

      var bitmap by remember(item.imagePath) { mutableStateOf<Bitmap?>(null) }
      LaunchedEffect(item.imagePath) {
        bitmap = NoteImageHelper.loadThumbnail(item.imagePath, maxDim = 1280)
      }

      val widthDp = with(density) { liveW.toDp() }
      val heightDp = with(density) { liveH.toDp() }
      val canManipulate = isInteractive && !isLayerLocked

      Box(
        modifier =
          Modifier
            .offset { IntOffset(liveX.roundToInt(), liveY.roundToInt()) }
            .zIndex(if (isSelected) 20f else 1f),
      ) {
        Box(
          modifier =
            Modifier
              .size(width = widthDp, height = heightDp)
              .clip(RoundedCornerShape(10.dp))
              .then(
                if (isSelected) {
                  Modifier.border(
                    width = 2.dp,
                    brush = Brush.horizontalGradient(listOf(Color(0xFF22D3EE), Color(0xFF8B5CF6))),
                    shape = RoundedCornerShape(10.dp),
                  )
                } else {
                  Modifier
                }
              )
              .then(
                if (canManipulate) {
                  Modifier
                    .pointerInput(item.id, isLayerLocked, isInteractive) {
                      detectTapGestures { onSelectImage(item.id) }
                    }
                    .pointerInput(item.id, isLayerLocked, isInteractive, isSelected) {
                      if (isSelected) {
                        awaitEachGesture {
                          awaitFirstDown(requireUnconsumed = false)
                          var moved = false
                          do {
                            val event = awaitPointerEvent()
                            val zoom = event.calculateZoom()
                            val pan = event.calculatePan()
                            if (zoom != 1f || pan != Offset.Zero) {
                              moved = true
                              liveX += pan.x
                              liveY += pan.y
                              if (zoom != 1f) {
                                val newW = (liveW * zoom).coerceIn(120f, 1600f)
                                val ratio = liveH / liveW.coerceAtLeast(1f)
                                liveW = newW
                                liveH = (newW * ratio).coerceIn(90f, 1600f)
                              }
                              onMoveResizeImage(item.id, liveX, liveY, liveW, liveH, false)
                              event.changes.forEach { it.consume() }
                            }
                          } while (event.changes.any { it.pressed })
                          if (moved) {
                            onMoveResizeImage(item.id, liveX, liveY, liveW, liveH, true)
                          }
                        }
                      }
                    }
                } else {
                  Modifier
                }
              )
              .testTag("canvas_image_${item.id}"),
        ) {
          val bmp = bitmap
          if (bmp != null && !bmp.isRecycled) {
            Image(
              bitmap = bmp.asImageBitmap(),
              contentDescription = "Canvas image",
              contentScale = ContentScale.Fit,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            Box(
              modifier = Modifier.fillMaxSize().background(Color(0x220F172A)),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = "Image",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF475569),
              )
            }
          }
        }

        // Selected controls: floating bar (Move, Depth, Duplicate, red Delete) + bottom-right resize handle
        if (isSelected) {
          val showBarBelow = liveY < with(density) { 64.dp.toPx() }
          Surface(
            modifier = Modifier
              .align(if (showBarBelow) Alignment.BottomEnd else Alignment.TopEnd)
              .offset(y = if (showBarBelow) 52.dp else (-52).dp),
            shape = RoundedCornerShape(50),
            color = if (visuals.isDark) Color(0xFF0F182D).copy(alpha = 0.96f) else Color.White.copy(alpha = 0.96f),
            contentColor = if (visuals.isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
            shadowElevation = 8.dp,
            border = BorderStroke(
              1.dp,
              Brush.horizontalGradient(listOf(Color(0xFF22D3EE).copy(alpha = 0.55f), Color(0xFF8B5CF6).copy(alpha = 0.55f))),
            ),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            ) {
              // Drag-to-move handle
              Box(
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .size(48.dp)
                  .pointerInput(item.id) {
                    detectDragGestures(
                      onDrag = { change, drag ->
                        change.consume()
                        liveX += drag.x
                        liveY += drag.y
                        onMoveResizeImage(item.id, liveX, liveY, liveW, liveH, false)
                      },
                      onDragEnd = { onMoveResizeImage(item.id, liveX, liveY, liveW, liveH, true) },
                      onDragCancel = { onMoveResizeImage(item.id, liveX, liveY, liveW, liveH, true) },
                    )
                  }
                  .testTag("canvas_image_move_${item.id}"),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Outlined.OpenWith,
                  contentDescription = "Move image",
                  tint = if (visuals.isDark) Color(0xFF67E8F9) else Color(0xFF0284C7),
                  modifier = Modifier.size(18.dp),
                )
              }
              IconButton(
                onClick = { onToggleBehindInk(item.id) },
                modifier = Modifier.testTag("canvas_image_depth_${item.id}"),
              ) {
                Icon(
                  imageVector = if (item.behindInk) Icons.Outlined.FlipToFront else Icons.Outlined.FlipToBack,
                  contentDescription = if (item.behindInk) "Bring above ink" else "Send behind ink",
                  tint = if (visuals.isDark) Color(0xFF67E8F9) else Color(0xFF0284C7),
                  modifier = Modifier.size(18.dp),
                )
              }
              IconButton(
                onClick = { onDuplicateImage(item.id) },
                modifier = Modifier.testTag("canvas_image_duplicate_${item.id}"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.ContentCopy,
                  contentDescription = "Duplicate image",
                  tint = LocalContentTint(visuals.isDark),
                  modifier = Modifier.size(18.dp),
                )
              }
              IconButton(
                onClick = { onDeleteImage(item.id) },
                modifier = Modifier.testTag("canvas_image_delete_${item.id}"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.DeleteOutline,
                  contentDescription = stringResource(R.string.action_delete),
                  tint = Color(0xFFEF4444),
                  modifier = Modifier.size(19.dp),
                )
              }
            }
          }

          // Corner resize handle (48dp touch area wrapping sleek circular knob)
          Box(
            modifier =
              Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 18.dp, y = 18.dp)
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .pointerInput(item.id) {
                  detectDragGestures(
                    onDragEnd = {
                      onMoveResizeImage(item.id, liveX, liveY, liveW, liveH, true)
                    },
                    onDragCancel = {
                      onMoveResizeImage(item.id, liveX, liveY, liveW, liveH, true)
                    },
                    onDrag = { change, drag ->
                      change.consume()
                      val nextW = (liveW + drag.x).coerceIn(120f, 1600f)
                      val nextH = (liveH + drag.y).coerceIn(90f, 1600f)
                      liveW = nextW
                      liveH = nextH
                      onMoveResizeImage(item.id, liveX, liveY, liveW, liveH, false)
                    },
                  )
                },
            contentAlignment = Alignment.Center,
          ) {
            Box(
              modifier =
                Modifier
                  .size(24.dp)
                  .clip(CircleShape)
                  .background(Color(0xFF0EA5E9))
                  .border(2.dp, Color.White, CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Outlined.OpenInFull,
                contentDescription = "Resize image",
                tint = Color.White,
                modifier = Modifier.size(13.dp),
              )
            }
          }
        }
      }
    }
  }
}

/**
 * Renders floating Canvas Text Boxes.
 * - In Edit Mode (when layer is unlocked): draggable, resizable, inline formatting toolbar (size, color, bold, highlight, delete).
 * - In View Mode: read-only, selectable, non-draggable.
 */
@Composable
fun CanvasTextBoxesOverlay(
  textBoxes: List<CanvasTextBoxItem>,
  layerOpacity: Float,
  isLayerLocked: Boolean,
  isInteractive: Boolean,
  selectedTextBoxId: String?,
  editingTextBoxId: String?,
  onSelectTextBox: (String?) -> Unit,
  onStartEditingTextBox: (String?) -> Unit,
  onMoveResizeTextBox: (id: String, x: Float, y: Float, width: Float, height: Float, commitHistory: Boolean) -> Unit,
  onUpdateTextBoxStyle: (CanvasTextBoxItem) -> Unit,
  onDuplicateTextBox: (String) -> Unit = {},
  onDeleteTextBox: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val density = LocalDensity.current
  val visuals = LocalNoteAiVisuals.current

  Box(modifier = modifier.fillMaxSize().alpha(layerOpacity.coerceIn(0.05f, 1f))) {
    textBoxes.forEach { box ->
      val isSelected = isInteractive && !isLayerLocked && selectedTextBoxId == box.id
      val isEditingInline = isSelected && editingTextBoxId == box.id
      var liveX by remember(box.id, box.x) { mutableFloatStateOf(box.x) }
      var liveY by remember(box.id, box.y) { mutableFloatStateOf(box.y) }
      var liveW by remember(box.id, box.width) { mutableFloatStateOf(box.width.coerceAtLeast(180f)) }
      var liveH by remember(box.id, box.height) { mutableFloatStateOf(box.height.coerceAtLeast(90f)) }
      var draftText by remember(box.id, box.text) { mutableStateOf(box.text) }

      val widthDp = with(density) { liveW.toDp() }
      val heightDp = with(density) { liveH.toDp() }
      val textColor = parseHexColor(box.colorHex)
      val bgColor =
        if (box.isHighlighted) parseHexColor(box.highlightColorHex).copy(alpha = 0.62f)
        else if (isSelected) Color.White.copy(alpha = 0.45f)
        else Color.Transparent
      val canManipulate = isInteractive && !isLayerLocked

      Box(
        modifier =
          Modifier
            .offset { IntOffset(liveX.roundToInt(), liveY.roundToInt()) }
            .zIndex(if (isSelected) 25f else 5f),
      ) {
        Box(
          modifier =
            Modifier
              .size(width = widthDp, height = heightDp)
              .clip(RoundedCornerShape(10.dp))
              .background(bgColor)
              .then(
                if (isSelected) {
                  Modifier.border(
                    width = 1.8.dp,
                    brush = Brush.horizontalGradient(listOf(Color(0xFF22D3EE), Color(0xFF8B5CF6))),
                    shape = RoundedCornerShape(10.dp),
                  )
                } else {
                  Modifier
                }
              )
              .then(
                if (canManipulate) {
                  Modifier
                    .pointerInput(box.id, isSelected) {
                      detectTapGestures(
                        onTap = { onSelectTextBox(box.id) },
                        onDoubleTap = {
                          onSelectTextBox(box.id)
                          onStartEditingTextBox(box.id)
                        },
                      )
                    }
                    .pointerInput(box.id, isSelected, isEditingInline) {
                      if (isSelected && !isEditingInline) {
                        detectDragGestures(
                          onDragEnd = {
                            onMoveResizeTextBox(box.id, liveX, liveY, liveW, liveH, true)
                          },
                          onDragCancel = {
                            onMoveResizeTextBox(box.id, liveX, liveY, liveW, liveH, true)
                          },
                          onDrag = { change, drag ->
                            change.consume()
                            liveX += drag.x
                            liveY += drag.y
                            onMoveResizeTextBox(box.id, liveX, liveY, liveW, liveH, false)
                          },
                        )
                      }
                    }
                } else {
                  Modifier
                }
              )
              .padding(horizontal = 10.dp, vertical = 8.dp)
              .testTag("canvas_textbox_${box.id}"),
        ) {
          val textStyle =
            TextStyle(
              color = textColor,
              fontSize = box.fontSizeSp.sp,
              fontWeight = if (box.isBold) FontWeight.Bold else FontWeight.Normal,
              lineHeight = (box.fontSizeSp * 1.28f).sp,
            )

          if (isEditingInline) {
            BasicTextField(
              value = draftText,
              onValueChange = { next ->
                draftText = next
                onUpdateTextBoxStyle(box.copy(text = next))
              },
              textStyle = textStyle,
              cursorBrush = SolidColor(Color(0xFF0EA5E9)),
              modifier = Modifier.fillMaxSize().testTag("canvas_textbox_input_${box.id}"),
            )
          } else {
            val display = box.text.ifBlank {
              if (canManipulate) "Tap Edit to type…" else ""
            }
            val displayColor =
              if (box.text.isBlank()) textColor.copy(alpha = 0.45f) else textColor
            if (!isInteractive) {
              SelectionContainer {
                Text(text = display, style = textStyle.copy(color = displayColor))
              }
            } else {
              Text(text = display, style = textStyle.copy(color = displayColor))
            }
          }
        }

        // Floating glassmorphic formatting strip: pinned Move & Edit left, scrollable format options middle, pinned Duplicate + red Delete right
        if (isSelected) {
          val showBarBelow = liveY < with(density) { 64.dp.toPx() }
          Surface(
            modifier =
              Modifier
                .align(if (showBarBelow) Alignment.BottomStart else Alignment.TopStart)
                .offset(y = if (showBarBelow) 54.dp else (-54).dp)
                .widthIn(max = 356.dp),
            shape = RoundedCornerShape(16.dp),
            color = if (visuals.isDark) Color(0xFF0F182D).copy(alpha = 0.96f) else Color.White.copy(alpha = 0.96f),
            contentColor = if (visuals.isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A),
            shadowElevation = 8.dp,
            border = BorderStroke(
              1.dp,
              Brush.horizontalGradient(listOf(Color(0xFF22D3EE).copy(alpha = 0.55f), Color(0xFF8B5CF6).copy(alpha = 0.55f))),
            ),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              // Pinned Move drag handle
              Box(
                modifier = Modifier
                  .minimumInteractiveComponentSize()
                  .size(48.dp)
                  .pointerInput(box.id) {
                    detectDragGestures(
                      onDrag = { change, drag ->
                        change.consume()
                        liveX += drag.x
                        liveY += drag.y
                        onMoveResizeTextBox(box.id, liveX, liveY, liveW, liveH, false)
                      },
                      onDragEnd = { onMoveResizeTextBox(box.id, liveX, liveY, liveW, liveH, true) },
                      onDragCancel = { onMoveResizeTextBox(box.id, liveX, liveY, liveW, liveH, true) },
                    )
                  }
                  .testTag("canvas_textbox_move_${box.id}"),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Outlined.OpenWith,
                  contentDescription = "Move text box",
                  tint = if (visuals.isDark) Color(0xFF67E8F9) else Color(0xFF0284C7),
                  modifier = Modifier.size(18.dp),
                )
              }

              // Pinned Edit button
              IconButton(
                onClick = { onStartEditingTextBox(if (isEditingInline) null else box.id) },
                modifier = Modifier.testTag("canvas_textbox_edit_${box.id}"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Edit,
                  contentDescription = "Edit text",
                  tint = if (isEditingInline) Color(0xFF22D3EE) else LocalContentTint(visuals.isDark),
                  modifier = Modifier.size(18.dp),
                )
              }

              // Scrollable formatting controls
              Row(
                modifier = Modifier.weight(1f, fill = false).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                IconButton(onClick = {
                  onUpdateTextBoxStyle(box.copy(fontSizeSp = (box.fontSizeSp - 2f).coerceAtLeast(11f)))
                }) {
                  Icon(Icons.Rounded.Remove, contentDescription = "Smaller text", modifier = Modifier.size(18.dp))
                }
                Text(
                  text = "${box.fontSizeSp.roundToInt()}",
                  style = MaterialTheme.typography.labelMedium,
                )
                IconButton(onClick = {
                  onUpdateTextBoxStyle(box.copy(fontSizeSp = (box.fontSizeSp + 2f).coerceAtMost(44f)))
                }) {
                  Icon(Icons.Rounded.Add, contentDescription = "Larger text", modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { onUpdateTextBoxStyle(box.copy(isBold = !box.isBold)) }) {
                  Icon(
                    imageVector = Icons.Outlined.FormatBold,
                    contentDescription = "Toggle bold",
                    tint = if (box.isBold) Color(0xFF22D3EE) else LocalContentTint(visuals.isDark),
                    modifier = Modifier.size(19.dp),
                  )
                }
                IconButton(onClick = { onUpdateTextBoxStyle(box.copy(isHighlighted = !box.isHighlighted)) }) {
                  Icon(
                    imageVector = Icons.Outlined.Highlight,
                    contentDescription = "Toggle highlight",
                    tint = if (box.isHighlighted) Color(0xFFFACC15) else LocalContentTint(visuals.isDark),
                    modifier = Modifier.size(18.dp),
                  )
                }
                TextBoxColorOptions.forEach { hex ->
                  val c = parseHexColor(hex)
                  val active = box.colorHex.equals(hex, ignoreCase = true)
                  Box(
                    modifier =
                      Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable { onUpdateTextBoxStyle(box.copy(colorHex = hex)) }
                        .padding(6.dp),
                    contentAlignment = Alignment.Center,
                  ) {
                    Box(
                      modifier =
                        Modifier
                          .size(20.dp)
                          .clip(CircleShape)
                          .background(c)
                          .border(
                            width = if (active) 2.dp else 1.dp,
                            color = if (active) Color(0xFF22D3EE) else Color.White.copy(alpha = 0.7f),
                            shape = CircleShape,
                          ),
                    )
                  }
                }
                if (box.isHighlighted) {
                  TextBoxHighlightOptions.forEach { hHex ->
                    val c = parseHexColor(hHex)
                    val active = box.highlightColorHex.equals(hHex, ignoreCase = true)
                    Box(
                      modifier =
                        Modifier
                          .minimumInteractiveComponentSize()
                          .clip(RoundedCornerShape(6.dp))
                          .clickable { onUpdateTextBoxStyle(box.copy(highlightColorHex = hHex)) }
                          .padding(6.dp),
                      contentAlignment = Alignment.Center,
                    ) {
                      Box(
                        modifier =
                          Modifier
                            .size(18.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(c)
                            .border(
                              width = if (active) 2.dp else 1.dp,
                              color = if (active) Color(0xFF0F172A) else Color.Transparent,
                              shape = RoundedCornerShape(4.dp),
                            ),
                      )
                    }
                  }
                }
              }

              // Pinned Duplicate & red Delete (OUTSIDE horizontalScroll)
              IconButton(
                onClick = { onDuplicateTextBox(box.id) },
                modifier = Modifier.testTag("canvas_textbox_duplicate_${box.id}"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.ContentCopy,
                  contentDescription = "Duplicate text box",
                  tint = LocalContentTint(visuals.isDark),
                  modifier = Modifier.size(18.dp),
                )
              }
              IconButton(
                onClick = { onDeleteTextBox(box.id) },
                modifier = Modifier.testTag("canvas_textbox_delete_${box.id}"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.DeleteOutline,
                  contentDescription = stringResource(R.string.action_delete),
                  tint = Color(0xFFEF4444),
                  modifier = Modifier.size(19.dp),
                )
              }
            }
          }

          // Corner resize handle
          Box(
            modifier =
              Modifier
                .align(Alignment.BottomEnd)
                .offset(x = 18.dp, y = 18.dp)
                .minimumInteractiveComponentSize()
                .size(48.dp)
                .pointerInput(box.id) {
                  detectDragGestures(
                    onDragEnd = {
                      onMoveResizeTextBox(box.id, liveX, liveY, liveW, liveH, true)
                    },
                    onDragCancel = {
                      onMoveResizeTextBox(box.id, liveX, liveY, liveW, liveH, true)
                    },
                    onDrag = { change, drag ->
                      change.consume()
                      liveW = (liveW + drag.x).coerceIn(180f, 1400f)
                      liveH = (liveH + drag.y).coerceIn(90f, 1000f)
                      onMoveResizeTextBox(box.id, liveX, liveY, liveW, liveH, false)
                    },
                  )
                },
            contentAlignment = Alignment.Center,
          ) {
            Box(
              modifier =
                Modifier
                  .size(22.dp)
                  .clip(CircleShape)
                  .background(Color(0xFF8B5CF6))
                  .border(2.dp, Color.White, CircleShape),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Outlined.OpenInFull,
                contentDescription = "Resize text box",
                tint = Color.White,
                modifier = Modifier.size(12.dp),
              )
            }
          }
        }
      }
    }
  }
}

private fun LocalContentTint(isDark: Boolean): Color =
  if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)

@Composable
fun AddLayerDialog(
  onDismiss: () -> Unit,
  onConfirm: (String) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  val visuals = LocalNoteAiVisuals.current
  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(24.dp),
    containerColor = if (visuals.isDark) Color(0xFF0F182D) else MaterialTheme.colorScheme.surface,
    titleContentColor = if (visuals.isDark) Color(0xFFF1F5F9) else MaterialTheme.colorScheme.onSurface,
    textContentColor = if (visuals.isDark) Color(0xFFE2E8F0) else MaterialTheme.colorScheme.onSurface,
    title = { Text("New Drawing Layer", style = MaterialTheme.typography.headlineSmall) },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = name,
          onValueChange = { name = it },
          label = { Text("Layer name") },
          placeholder = { Text("e.g., Sketch, Highlights, Diagrams") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("new_layer_name_input"),
        )
      }
    },
    confirmButton = {
      TextButton(
        onClick = { onConfirm(name.trim().ifEmpty { "Layer" }) },
        modifier = Modifier.testTag("confirm_new_layer_button"),
      ) {
        Text(stringResource(R.string.action_create))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

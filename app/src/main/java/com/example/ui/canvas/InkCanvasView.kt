package com.example.ui.canvas

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import androidx.core.graphics.withSave
import androidx.ink.authoring.compose.InProgressStrokes
import androidx.ink.brush.Brush
import androidx.ink.brush.StockBrushes
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.NoteTapeEntity
import com.example.data.model.PaperTemplate

/**
 * Two-phase, flicker-free Jetpack Ink drawing surface layered over a [PaperBackground].
 *
 * - Layer 0: Archival paper background (Blank, Ruled, Grid, Dot-Grid)
 * - Layer 1 (Dry Ink): Compose [Canvas] rendering immutable [Stroke] objects via [CanvasStrokeRenderer]
 * - Layer 2 (Wet Ink / Eraser): [InProgressStrokes] for low-latency live drawing, replaced
 *   by a gesture overlay when [isEraserMode] is active.
 */
@Composable
fun InkCanvasView(
  template: PaperTemplate,
  strokes: List<Stroke>,
  currentBrush: Brush,
  onGetNextBrush: () -> Brush,
  onStrokesFinished: (List<Stroke>) -> Unit,
  isEraserMode: Boolean,
  eraserRadiusPx: Float,
  onEraseStart: (Float, Float) -> Unit,
  onErase: (Float, Float) -> Unit,
  onEraseEnd: () -> Unit,
  pdfPageBitmap: Bitmap? = null,
  tapes: List<NoteTapeEntity> = emptyList(),
  isTapeMode: Boolean = false,
  selectedTapeColorHex: String = TapeColorPresets.first().hex,
  onAddTape: (left: Float, top: Float, right: Float, bottom: Float) -> Unit = { _, _, _, _ -> },
  onToggleTapeReveal: (NoteTapeEntity) -> Unit = {},
  onDeleteTape: (String) -> Unit = {},
  onCanvasSizeMeasured: (Float, Float) -> Unit = { _, _ -> },
  isReadOnly: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val textureStore = LocalTextureStore.current
  val cacheGen by textureStore.generation.collectAsStateWithLifecycle()
  val canvasStrokeRenderer = remember(textureStore, cacheGen) {
    CanvasStrokeRenderer.create(textureStore)
  }

  // Synchronous UI-thread buffer to prevent the 1-frame wet-to-dry flicker while
  // StateFlow delivers the updated stroke list on the next frame.
  var pendingStrokes by remember { mutableStateOf<List<Stroke>>(emptyList()) }

  SideEffect {
    if (pendingStrokes.isNotEmpty()) {
      pendingStrokes =
        if (strokes.isEmpty()) {
          emptyList()
        } else {
          pendingStrokes.filter { pending -> strokes.none { it === pending } }
        }
    }
  }

  val strokesToDraw =
    remember(strokes, pendingStrokes) {
      if (pendingStrokes.isEmpty()) {
        strokes
      } else {
        strokes + pendingStrokes.filter { pending -> strokes.none { it === pending } }
      }
    }

  val identityMatrix = remember { Matrix() }
  val multiplyPaint = remember { Paint().apply { blendMode = BlendMode.Multiply } }
  val srcOverPaint = remember { Paint().apply { blendMode = BlendMode.SrcOver } }
  val highlighterFamily = remember { StockBrushes.highlighter() }

  val currentOnErase by rememberUpdatedState(onErase)
  val currentOnEraseStart by rememberUpdatedState(onEraseStart)
  val currentOnEraseEnd by rememberUpdatedState(onEraseEnd)
  val currentOnStrokesFinished by rememberUpdatedState(onStrokesFinished)
  val currentOnGetNextBrush by rememberUpdatedState(onGetNextBrush)

  var eraserCursorPos by remember { mutableStateOf<Offset?>(null) }
  var zoomScale by remember { mutableFloatStateOf(1f) }
  var panOffset by remember { mutableStateOf(Offset.Zero) }

  // Reset zoom cleanly whenever switching into Edit Mode so ink coordinates match 1:1
  LaunchedEffect(isReadOnly) {
    if (!isReadOnly) {
      zoomScale = 1f
      panOffset = Offset.Zero
    }
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .onSizeChanged { size ->
          if (size.width > 0 && size.height > 0) {
            onCanvasSizeMeasured(size.width.toFloat(), size.height.toFloat())
          }
        }
        .then(
          if (isReadOnly) {
            Modifier.pointerInput(Unit) {
              detectTransformGestures { _, pan, zoom, _ ->
                val nextScale = (zoomScale * zoom).coerceIn(1f, 3.5f)
                zoomScale = nextScale
                panOffset =
                  if (nextScale <= 1.01f) {
                    Offset.Zero
                  } else {
                    val maxPanX = (size.width * (nextScale - 1f)) / 2f
                    val maxPanY = (size.height * (nextScale - 1f)) / 2f
                    Offset(
                      x = (panOffset.x + pan.x).coerceIn(-maxPanX, maxPanX),
                      y = (panOffset.y + pan.y).coerceIn(-maxPanY, maxPanY),
                    )
                  }
              }
            }
          } else {
            Modifier
          }
        )
        .graphicsLayer {
          scaleX = zoomScale
          scaleY = zoomScale
          translationX = panOffset.x
          translationY = panOffset.y
        }
        .testTag("ink_canvas_surface")
  ) {
    // Layer 0: Imported PDF page bitmap OR archival Paper Template background
    if (pdfPageBitmap != null && !pdfPageBitmap.isRecycled) {
      val imageBitmap = remember(pdfPageBitmap) { pdfPageBitmap.asImageBitmap() }
      Box(
        modifier = Modifier.fillMaxSize().background(Color(0xFFECEAE4)),
        contentAlignment = Alignment.Center,
      ) {
        Image(
          bitmap = imageBitmap,
          contentDescription = "Imported PDF page",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize(),
        )
      }
    } else {
      PaperBackground(
        template = template,
        modifier = Modifier.fillMaxSize(),
      )
    }

    // Layer 1: Dry Ink (finished + synchronous pending strokes)
    Canvas(modifier = Modifier.fillMaxSize()) {
      val nativeCanvas = drawContext.canvas.nativeCanvas
      val bounds = drawContext.size.toRect()

      strokesToDraw.fastForEach { stroke ->
        val isHighlighter = stroke.brush.family == highlighterFamily
        if (isHighlighter) {
          drawContext.canvas.withSaveLayer(bounds, multiplyPaint) {
            nativeCanvas.withSave {
              canvasStrokeRenderer.draw(
                canvas = this,
                stroke = stroke,
                strokeToScreenTransform = identityMatrix,
              )
            }
          }
        } else {
          // Subtle fast path for opaque / pencil strokes
          nativeCanvas.withSave {
            canvasStrokeRenderer.draw(
              canvas = this,
              stroke = stroke,
              strokeToScreenTransform = identityMatrix,
            )
          }
        }
      }

      // Live circular reticle while dragging the eraser
      if (isEraserMode) {
        eraserCursorPos?.let { pos ->
          drawCircle(
            color = Color(0x28C4553F),
            radius = eraserRadiusPx,
            center = pos,
          )
          drawCircle(
            color = Color(0xAAC4553F),
            radius = eraserRadiusPx,
            center = pos,
            style = DrawStroke(width = 1.5.dp.toPx()),
          )
        }
      }
    }

    // Layer 2: Eraser gesture overlay OR low-latency wet ink composable (disabled in Read-Only View Mode)
    if (!isReadOnly) {
      if (isEraserMode) {
        Box(
          modifier =
            Modifier
              .fillMaxSize()
              .testTag("eraser_overlay")
              .pointerInput(Unit) {
                detectDragGestures(
                  onDragStart = { offset ->
                    eraserCursorPos = offset
                    currentOnEraseStart(offset.x, offset.y)
                  },
                  onDrag = { change, _ ->
                    eraserCursorPos = change.position
                    currentOnErase(change.position.x, change.position.y)
                    change.consume()
                  },
                  onDragEnd = {
                    eraserCursorPos = null
                    currentOnEraseEnd()
                  },
                  onDragCancel = {
                    eraserCursorPos = null
                    currentOnEraseEnd()
                  },
                )
              },
        )
      } else if (!isTapeMode) {
        key(cacheGen) {
          InProgressStrokes(
            defaultBrush = currentBrush,
            nextBrush = { currentOnGetNextBrush() },
            textureBitmapStore = textureStore,
            onStrokesFinished = { finished ->
              pendingStrokes = pendingStrokes + finished
              currentOnStrokesFinished(finished)
            },
          )
        }
      }
    }

    // Layer 3: Active Recall Tape strips (tap to reveal still works smoothly in View Mode)
    TapeOverlayLayer(
      tapes = tapes,
      isTapeMode = !isReadOnly && isTapeMode,
      isEraserMode = !isReadOnly && isEraserMode,
      selectedColorHex = selectedTapeColorHex,
      onAddTape = onAddTape,
      onToggleReveal = onToggleTapeReveal,
      onDeleteTape = onDeleteTape,
      modifier = Modifier.fillMaxSize(),
    )
  }
}

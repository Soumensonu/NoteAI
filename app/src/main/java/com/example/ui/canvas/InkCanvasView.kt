package com.example.ui.canvas

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.ui.draw.alpha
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import kotlin.math.hypot
import androidx.core.graphics.withSave
import androidx.ink.authoring.compose.InProgressStrokes
import androidx.ink.brush.Brush
import androidx.ink.brush.StockBrushes
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.NoteTapeEntity
import com.example.data.model.CanvasImageItem
import com.example.data.model.CanvasLayerKind
import com.example.data.model.CanvasLayerMeta
import com.example.data.model.CanvasShapeItem
import com.example.data.model.CanvasShapeKind
import com.example.data.model.CanvasTableItem
import com.example.data.model.CanvasTextBoxItem
import com.example.data.model.CanvasVideoItem
import com.example.data.model.PaperTemplate

/**
 * Two-phase, flicker-free Jetpack Ink drawing surface with full Layers support:
 * - Paper / PDF background
 * - Images marked "Send behind ink"
 * - Ordered layers (bottom-to-top from the Layers Panel list) with per-layer visibility, lock & opacity:
 *   * Recall Tape layer
 *   * Default + Custom Ink drawing layers
 *   * Text & Images layer (floating draggable/resizable Text Boxes & Images)
 * - Wet Ink (`InProgressStrokes`) / Eraser / Text Box tap-to-place overlay in Edit Mode
 */
@Composable
fun InkCanvasView(
  template: PaperTemplate,
  strokes: List<Stroke>,
  strokeLayerIds: Map<Stroke, String> = emptyMap(),
  layers: List<CanvasLayerMeta> = CanvasLayerMeta.defaultLayers(),
  activeLayerId: String = CanvasLayerMeta.DEFAULT_INK_LAYER_ID,
  textBoxes: List<CanvasTextBoxItem> = emptyList(),
  canvasImages: List<CanvasImageItem> = emptyList(),
  shapes: List<CanvasShapeItem> = emptyList(),
  tables: List<CanvasTableItem> = emptyList(),
  videos: List<CanvasVideoItem> = emptyList(),
  selectedTextBoxId: String? = null,
  editingTextBoxId: String? = null,
  selectedImageId: String? = null,
  selectedShapeId: String? = null,
  selectedTableId: String? = null,
  selectedVideoId: String? = null,
  isTextBoxMode: Boolean = false,
  isShapeMode: Boolean = false,
  selectedShapeKind: CanvasShapeKind = CanvasShapeKind.RECTANGLE,
  shapeColorHex: String = "#0EA5E9",
  shapeStrokeWidthDp: Float = 3f,
  shapeFilled: Boolean = false,
  isRulerActive: Boolean = false,
  rulerState: RulerState = RulerState(),
  onRulerChange: (RulerState) -> Unit = {},
  onCloseRuler: () -> Unit = {},
  isLassoMode: Boolean = false,
  selectionMode: SelectionMode = SelectionMode.FREEHAND,
  isTapMultiSelect: Boolean = false,
  snapToGridEnabled: Boolean = false,
  angleSnapEnabled: Boolean = false,
  lassoSelection: LassoSelectionState = LassoSelectionState(),
  onLassoLoopComplete: (List<Offset>) -> Unit = {},
  onRectSelectComplete: (androidx.compose.ui.geometry.Rect) -> Unit = {},
  onTapSelect: (Offset, Boolean) -> Unit = { _, _ -> },
  onMoveLassoSelection: (Float, Float, Boolean) -> Unit = { _, _, _ -> },
  onResizeLassoSelection: (Float, Boolean) -> Unit = { _, _ -> },
  onRotateLassoSelection: (Float, Boolean) -> Unit = { _, _ -> },
  onDuplicateLassoSelection: () -> Unit = {},
  onRecolorLassoSelection: (String) -> Unit = {},
  onDeleteLassoSelection: () -> Unit = {},
  onClearLassoSelection: () -> Unit = {},
  onAskCircleAi: () -> Unit = {},
  onConvertToText: () -> Unit = {},
  onSaveAsImage: () -> Unit = {},
  isPointerMode: Boolean = false,
  laserColorHex: String = "#FF2D55",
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
  onPlaceTextBox: (x: Float, y: Float) -> Unit = { _, _ -> },
  onSelectTextBox: (String?) -> Unit = {},
  onStartEditingTextBox: (String?) -> Unit = {},
  onMoveResizeTextBox: (id: String, x: Float, y: Float, width: Float, height: Float, commitHistory: Boolean) -> Unit = { _, _, _, _, _, _ -> },
  onUpdateTextBoxStyle: (CanvasTextBoxItem) -> Unit = {},
  onDuplicateTextBox: (String) -> Unit = {},
  onDeleteTextBox: (String) -> Unit = {},
  onSelectImage: (String?) -> Unit = {},
  onMoveResizeImage: (id: String, x: Float, y: Float, width: Float, height: Float, commitHistory: Boolean) -> Unit = { _, _, _, _, _, _ -> },
  onToggleImageBehindInk: (String) -> Unit = {},
  onDuplicateImage: (String) -> Unit = {},
  onDeleteImage: (String) -> Unit = {},
  onCommitShape: (CanvasShapeItem) -> Unit = {},
  onSelectShape: (String?) -> Unit = {},
  onMoveResizeShape: (String, Float, Float, Float, Float, Boolean) -> Unit = { _, _, _, _, _, _ -> },
  onUpdateShapeStyle: (CanvasShapeItem) -> Unit = {},
  onOpenShapeStyle: (String) -> Unit = {},
  onSpawnChildNode: (String, Int) -> Unit = { _, _ -> },
  onStyleSelectedShape: (() -> Unit)? = null,
  onDuplicateShape: (String) -> Unit = {},
  onDeleteShape: (String) -> Unit = {},
  onSelectTable: (String?) -> Unit = {},
  onMoveResizeTable: (String, Float, Float, Float, Float, Boolean) -> Unit = { _, _, _, _, _, _ -> },
  onUpdateTable: (CanvasTableItem, Boolean) -> Unit = { _, _ -> },
  onDuplicateTable: (String) -> Unit = {},
  onDeleteTable: (String) -> Unit = {},
  onSelectVideo: (String?) -> Unit = {},
  onPlayVideo: (CanvasVideoItem) -> Unit = {},
  onMoveResizeVideo: (String, Float, Float, Float, Float, Boolean) -> Unit = { _, _, _, _, _, _ -> },
  onDeleteVideo: (String) -> Unit = {},
  onLongPressSelectAt: (Offset) -> Boolean = { false },
  onCanvasSizeMeasured: (Float, Float) -> Unit = { _, _ -> },
  isReadOnly: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val textureStore = LocalTextureStore.current
  val cacheGen by textureStore.generation.collectAsStateWithLifecycle()
  val canvasStrokeRenderer = remember(textureStore, cacheGen) {
    CanvasStrokeRenderer.create(textureStore)
  }

  // Pair each pending wet stroke with the `strokes` list reference active when it finished.
  // When StrokeStabilizer returns a NEW Stroke instance, object identity (`===`) won't match,
  // so dropping entries once `strokes` advances ensures the raw stroke never ghosts over the smoothed stroke.
  var pendingStrokes by remember { mutableStateOf<List<Pair<Stroke, List<Stroke>>>>(emptyList()) }

  SideEffect {
    if (pendingStrokes.isNotEmpty()) {
      pendingStrokes =
        if (strokes.isEmpty()) {
          emptyList()
        } else {
          pendingStrokes.filter { (pending, baseRef) ->
            baseRef === strokes && strokes.none { it === pending }
          }
        }
    }
  }

  val pendingOnlyStrokes = remember(pendingStrokes) { pendingStrokes.map { it.first } }

  val strokesToDraw =
    remember(strokes, pendingOnlyStrokes) {
      if (pendingOnlyStrokes.isEmpty()) {
        strokes
      } else {
        strokes + pendingOnlyStrokes.filter { pending -> strokes.none { it === pending } }
      }
    }

  val identityMatrix = remember { Matrix() }
  val multiplyPaint = remember { Paint().apply { blendMode = BlendMode.Multiply } }
  val highlighterFamily = remember { StockBrushes.highlighter() }

  val currentOnErase by rememberUpdatedState(onErase)
  val currentOnEraseStart by rememberUpdatedState(onEraseStart)
  val currentOnEraseEnd by rememberUpdatedState(onEraseEnd)
  val currentOnStrokesFinished by rememberUpdatedState(onStrokesFinished)
  val currentOnGetNextBrush by rememberUpdatedState(onGetNextBrush)

  var eraserCursorPos by remember { mutableStateOf<Offset?>(null) }
  var zoomScale by remember { mutableFloatStateOf(1f) }
  var panOffset by remember { mutableStateOf(Offset.Zero) }

  LaunchedEffect(isReadOnly) {
    if (!isReadOnly) {
      zoomScale = 1f
      panOffset = Offset.Zero
    }
  }

  val mediaLayer = remember(layers) {
    layers.firstOrNull { it.kind == CanvasLayerKind.MEDIA }
      ?: CanvasLayerMeta(
        id = CanvasLayerMeta.DEFAULT_MEDIA_LAYER_ID,
        name = "Text & Images",
        kind = CanvasLayerKind.MEDIA,
      )
  }
  val activeLayer = remember(layers, activeLayerId) {
    layers.firstOrNull { it.id == activeLayerId }
  }
  val isActiveInkLayerLocked =
    activeLayer?.kind == CanvasLayerKind.INK && (activeLayer.isLocked || !activeLayer.isVisible)

  // Bottom-to-top render order (Layers panel displays top-to-bottom)
  val bottomToTopLayers = remember(layers) { layers.asReversed() }

  // Group strokes by layerId (fallback to default ink layer for legacy notes)
  val strokesByLayer = remember(strokesToDraw, strokeLayerIds, activeLayerId, pendingOnlyStrokes) {
    val map = HashMap<String, MutableList<Stroke>>()
    strokesToDraw.fastForEach { stroke ->
      val lid = strokeLayerIds[stroke]
        ?: if (pendingOnlyStrokes.any { it === stroke } && activeLayer?.kind == CanvasLayerKind.INK) activeLayerId
        else CanvasLayerMeta.DEFAULT_INK_LAYER_ID
      map.getOrPut(lid) { mutableListOf() }.add(stroke)
    }
    map
  }

  val shapesByLayer = remember(shapes) { shapes.groupBy { it.layerId } }
  val canInteractMedia =
    !isReadOnly && !isEraserMode && !isTapeMode && !isTextBoxMode && !isShapeMode && !isLassoMode && !isPointerMode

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
          if (isReadOnly && !isPointerMode) {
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
    // 1. Paper Template / Imported PDF background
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

    // 2. Images explicitly sent behind ink (always under dry ink strokes)
    if (mediaLayer.isVisible) {
      CanvasImagesOverlay(
        images = canvasImages,
        behindInkFilter = true,
        layerOpacity = mediaLayer.opacity,
        isLayerLocked = mediaLayer.isLocked,
        isInteractive = canInteractMedia,
        selectedImageId = selectedImageId,
        onSelectImage = onSelectImage,
        onMoveResizeImage = onMoveResizeImage,
        onToggleBehindInk = onToggleImageBehindInk,
        onDuplicateImage = onDuplicateImage,
        onDeleteImage = onDeleteImage,
      )
    }

    // 3. Render layers bottom-to-top honoring visibility & opacity
    bottomToTopLayers.forEach { layer ->
      if (!layer.isVisible) return@forEach
      val layerAlpha = layer.opacity.coerceIn(0.05f, 1f)

      when (layer.kind) {
        CanvasLayerKind.INK -> {
          val layerStrokes = strokesByLayer[layer.id].orEmpty()
          if (layerStrokes.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize().alpha(layerAlpha)) {
              val nativeCanvas = drawContext.canvas.nativeCanvas
              val bounds = drawContext.size.toRect()
              layerStrokes.fastForEach { stroke ->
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
                  nativeCanvas.withSave {
                    canvasStrokeRenderer.draw(
                      canvas = this,
                      stroke = stroke,
                      strokeToScreenTransform = identityMatrix,
                    )
                  }
                }
              }
            }
          }
          // Shapes placed on this ink layer honor its visibility, lock & opacity
          val inkShapes = shapesByLayer[layer.id].orEmpty()
          if (inkShapes.isNotEmpty()) {
            CanvasShapesOverlay(
              shapes = inkShapes,
              layerOpacity = layerAlpha,
              isLayerLocked = layer.isLocked,
              isInteractive = canInteractMedia,
              selectedShapeId = selectedShapeId,
              onSelectShape = onSelectShape,
              onMoveResizeShape = onMoveResizeShape,
              onUpdateShapeStyle = onUpdateShapeStyle,
              onOpenShapeStyle = onOpenShapeStyle,
              onSpawnChildNode = onSpawnChildNode,
              onDuplicateShape = onDuplicateShape,
              onDeleteShape = onDeleteShape,
            )
          }
        }

        CanvasLayerKind.MEDIA -> {
          // Shapes placed on the MEDIA layer
          val mediaShapes = shapesByLayer[layer.id].orEmpty()
          if (mediaShapes.isNotEmpty()) {
            CanvasShapesOverlay(
              shapes = mediaShapes,
              layerOpacity = layerAlpha,
              isLayerLocked = layer.isLocked,
              isInteractive = canInteractMedia,
              selectedShapeId = selectedShapeId,
              onSelectShape = onSelectShape,
              onMoveResizeShape = onMoveResizeShape,
              onUpdateShapeStyle = onUpdateShapeStyle,
              onOpenShapeStyle = onOpenShapeStyle,
              onSpawnChildNode = onSpawnChildNode,
              onDuplicateShape = onDuplicateShape,
              onDeleteShape = onDeleteShape,
            )
          }
          // Above-ink images
          CanvasImagesOverlay(
            images = canvasImages,
            behindInkFilter = false,
            layerOpacity = layerAlpha,
            isLayerLocked = layer.isLocked,
            isInteractive = canInteractMedia,
            selectedImageId = selectedImageId,
            onSelectImage = onSelectImage,
            onMoveResizeImage = onMoveResizeImage,
            onToggleBehindInk = onToggleImageBehindInk,
            onDuplicateImage = onDuplicateImage,
            onDeleteImage = onDeleteImage,
          )
          // Floating Canvas Text Boxes
          CanvasTextBoxesOverlay(
            textBoxes = textBoxes,
            layerOpacity = layerAlpha,
            isLayerLocked = layer.isLocked,
            isInteractive = canInteractMedia,
            selectedTextBoxId = selectedTextBoxId,
            editingTextBoxId = editingTextBoxId,
            onSelectTextBox = onSelectTextBox,
            onStartEditingTextBox = onStartEditingTextBox,
            onMoveResizeTextBox = onMoveResizeTextBox,
            onUpdateTextBoxStyle = onUpdateTextBoxStyle,
            onDuplicateTextBox = onDuplicateTextBox,
            onDeleteTextBox = onDeleteTextBox,
          )
          // Floating Editable Canvas Tables
          CanvasTablesOverlay(
            tables = tables,
            layerOpacity = layerAlpha,
            isLayerLocked = layer.isLocked,
            isInteractive = canInteractMedia,
            selectedTableId = selectedTableId,
            onSelectTable = onSelectTable,
            onMoveResizeTable = onMoveResizeTable,
            onUpdateTable = onUpdateTable,
            onDuplicateTable = onDuplicateTable,
            onDeleteTable = onDeleteTable,
          )
          // Floating Canvas Video Cards (Play works in both Edit & View Mode!)
          CanvasVideosOverlay(
            videos = videos,
            layerOpacity = layerAlpha,
            isLayerLocked = layer.isLocked,
            isInteractive = canInteractMedia,
            selectedVideoId = selectedVideoId,
            onSelectVideo = onSelectVideo,
            onPlayVideo = onPlayVideo,
            onMoveResizeVideo = onMoveResizeVideo,
            onDeleteVideo = onDeleteVideo,
          )
        }

        CanvasLayerKind.TAPE -> {
          // Tape visual strips render below wet ink/tape drag overlay so taps always work
          Box(modifier = Modifier.fillMaxSize().alpha(layerAlpha)) {
            TapeOverlayLayer(
              tapes = tapes,
              isTapeMode = !isReadOnly && isTapeMode && !layer.isLocked,
              isEraserMode = !isReadOnly && isEraserMode,
              selectedColorHex = selectedTapeColorHex,
              onAddTape = onAddTape,
              onToggleReveal = onToggleTapeReveal,
              onDeleteTape = onDeleteTape,
              modifier = Modifier.fillMaxSize(),
            )
          }
        }
      }
    }

    // 4. Live Eraser Reticle
    if (isEraserMode && !isReadOnly) {
      Canvas(modifier = Modifier.fillMaxSize()) {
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

    // 5. Interactive Input Overlay (disabled in Read-Only View Mode except Laser Pointer)
    if (!isReadOnly && !isPointerMode) {
      val hasFloatingSelection =
        selectedTextBoxId != null ||
          selectedImageId != null ||
          selectedShapeId != null ||
          selectedTableId != null ||
          selectedVideoId != null

      val currentOnLongPressSelectAt by rememberUpdatedState(onLongPressSelectAt)
      val haptics = LocalHapticFeedback.current

      when {
        isLassoMode && !hasFloatingSelection -> {
          LassoSelectionOverlay(
            selection = lassoSelection,
            selectionMode = selectionMode,
            isTapMultiSelect = isTapMultiSelect,
            paperTemplate = template,
            snapToGridEnabled = snapToGridEnabled,
            angleSnapEnabled = angleSnapEnabled,
            onLassoLoopComplete = onLassoLoopComplete,
            onRectSelectComplete = onRectSelectComplete,
            onTapSelect = onTapSelect,
            onMoveSelection = onMoveLassoSelection,
            onResizeSelection = onResizeLassoSelection,
            onRotateSelection = onRotateLassoSelection,
            onDuplicateSelection = onDuplicateLassoSelection,
            onRecolorSelection = onRecolorLassoSelection,
            onDeleteSelection = onDeleteLassoSelection,
            onClearSelection = onClearLassoSelection,
            onAskCircleAi = onAskCircleAi,
            onConvertToText = onConvertToText,
            onSaveAsImage = onSaveAsImage,
            onStyleSelectedShape = onStyleSelectedShape,
          )
        }

        isShapeMode && !hasFloatingSelection -> {
          ShapeDrawOverlay(
            shapeKind = selectedShapeKind,
            strokeColorHex = shapeColorHex,
            strokeWidthDp = shapeStrokeWidthDp,
            isFilled = shapeFilled,
            existingShapes = shapes,
            snapEnabled = snapToGridEnabled,
            onCommitShape = onCommitShape,
          )
        }

        isTextBoxMode && !hasFloatingSelection && !mediaLayer.isLocked && mediaLayer.isVisible -> {
          TextBoxPlacementOverlay(onTapPlace = onPlaceTextBox)
        }

        isEraserMode -> {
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
        }

        !isTapeMode && !isActiveInkLayerLocked -> {
          if (isRulerActive) {
            RulerEdgeSnapDrawer(
              ruler = rulerState,
              currentBrush = currentBrush,
              onStrokeFinished = { stroke ->
                pendingStrokes = pendingStrokes + (stroke to strokes)
                currentOnStrokesFinished(listOf(stroke))
              },
            )
          } else if (!hasFloatingSelection) {
            // Only attach Wet Ink when user hasn't selected a floating media item (keeps dragging super responsive!)
            // Also include a lightweight non-consuming long-press fallback to quickly select placed objects in pen mode.
            Box(
              modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                  awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val startPos = down.position
                    val completedOrCancelled = withTimeoutOrNull(480L) {
                      while (true) {
                        val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: return@withTimeoutOrNull true
                        if (!change.pressed) return@withTimeoutOrNull true
                        val dist = hypot(change.position.x - startPos.x, change.position.y - startPos.y)
                        if (dist > 14f) return@withTimeoutOrNull true
                      }
                    }
                    if (completedOrCancelled == null) {
                      if (currentOnLongPressSelectAt(startPos)) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                      }
                    }
                  }
                },
            ) {
              key(cacheGen) {
                InProgressStrokes(
                  defaultBrush = currentBrush,
                  nextBrush = { currentOnGetNextBrush() },
                  textureBitmapStore = textureStore,
                  onStrokesFinished = { finished ->
                    pendingStrokes = pendingStrokes + finished.map { it to strokes }
                    currentOnStrokesFinished(finished)
                  },
                )
              }
            }
          }
        }
      }
    }

    // 6. Virtual Ruler Overlay (non-destructive, auto-hidden in View Mode)
    if (!isReadOnly && isRulerActive) {
      VirtualRulerOverlay(
        ruler = rulerState,
        onRulerChange = onRulerChange,
        onClose = onCloseRuler,
      )
    }

    // 7. Ephemeral Laser Pointer Overlay (works in BOTH Edit & View Mode, never saved/undone!)
    if (isPointerMode) {
      LaserPointerOverlay(laserColorHex = laserColorHex)
    }
  }
}

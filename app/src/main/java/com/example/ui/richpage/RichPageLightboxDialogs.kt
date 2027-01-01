package com.example.ui.richpage

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.widget.MediaController
import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrokenImage
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.data.media.NoteImageHelper
import com.example.data.media.NoteVideoHelper
import com.example.data.model.CanvasVideoItem
import com.example.data.model.MindMapData
import com.example.data.model.RichBlock
import com.example.ui.canvas.CanvasSnapshotHelper
import com.example.ui.mindmap.InteractiveMindMapViewport
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val CyanAccent = Color(0xFF22D3EE)
private val VioletAccent = Color(0xFF8B5CF6)
private val LightboxBg = Color(0xFF050811)
private val GlassBarBg = Color(0xFF0A1120).copy(alpha = 0.78f)
private val CyanVioletBrush = Brush.linearGradient(
  colors = listOf(CyanAccent.copy(alpha = 0.85f), VioletAccent.copy(alpha = 0.85f))
)

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findHostActivity()
  else -> null
}

/**
 * Translucent glassmorphic cyan-to-violet expand button placed in the top-right corner
 * of Image, Video, and Mind Map / Flowchart blocks. Reserves a 48.dp touch target.
 */
@Composable
fun GlassmorphicExpandButton(
  onClick: () -> Unit,
  contentDescription: String,
  testTag: String,
  modifier: Modifier = Modifier,
) {
  IconButton(
    onClick = onClick,
    modifier = modifier
      .size(48.dp)
      .testTag(testTag),
  ) {
    Box(
      modifier = Modifier
        .size(34.dp)
        .clip(CircleShape)
        .background(Color(0xFF0A1120).copy(alpha = 0.72f))
        .border(1.2.dp, CyanVioletBrush, CircleShape),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Outlined.OpenInFull,
        contentDescription = contentDescription,
        tint = Color(0xFFE0F2FE),
        modifier = Modifier.size(17.dp),
      )
    }
  }
}

/**
 * Edge-to-edge full-screen Image Lightbox with smooth pinch-to-zoom, bounded pan,
 * double-tap zoom toggle, Share via FileProvider, and zero-permission Save to Gallery.
 */
@Composable
fun RichPageFullScreenImageDialog(
  block: RichBlock,
  onDismiss: () -> Unit,
  onShowMessage: (String) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  var bitmap by remember(block.mediaPath) { mutableStateOf<Bitmap?>(null) }
  var isLoading by remember(block.mediaPath) { mutableStateOf(true) }
  var isSaving by remember { mutableStateOf(false) }
  var showChrome by remember { mutableStateOf(true) }

  var scale by remember { mutableFloatStateOf(1f) }
  var offset by remember { mutableStateOf(Offset.Zero) }
  var containerSize by remember { mutableStateOf(IntSize.Zero) }

  LaunchedEffect(block.mediaPath) {
    isLoading = true
    val path = block.mediaPath
    bitmap = if (!path.isNullOrBlank()) {
      NoteImageHelper.loadThumbnail(path, maxDim = 2048)
    } else null
    isLoading = false
  }

  fun clampOffset(raw: Offset, targetScale: Float): Offset {
    if (targetScale <= 1f || containerSize.width <= 0 || containerSize.height <= 0) {
      return Offset.Zero
    }
    val maxX = (containerSize.width * (targetScale - 1f)) / 2f
    val maxY = (containerSize.height * (targetScale - 1f)) / 2f
    return Offset(
      x = raw.x.coerceIn(-maxX, maxX),
      y = raw.y.coerceIn(-maxY, maxY),
    )
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(
      usePlatformDefaultWidth = false,
      decorFitsSystemWindows = false,
    ),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(LightboxBg)
        .onSizeChanged { containerSize = it }
        .testTag("lightbox_image_root"),
    ) {
      val bmp = bitmap
      when {
        isLoading -> {
          CircularProgressIndicator(
            color = CyanAccent,
            modifier = Modifier.align(Alignment.Center),
          )
        }
        bmp != null -> {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .pointerInput(bmp) {
                detectTapGestures(
                  onTap = { showChrome = !showChrome },
                  onDoubleTap = { tapOffset ->
                    if (scale > 1.1f) {
                      scale = 1f
                      offset = Offset.Zero
                    } else {
                      val nextScale = 2.5f
                      val center = Offset(size.width / 2f, size.height / 2f)
                      val desired = (center - tapOffset) * (nextScale - 1f)
                      scale = nextScale
                      offset = clampOffset(desired, nextScale)
                    }
                  },
                )
              }
              .pointerInput(bmp) {
                awaitEachGesture {
                  awaitFirstDown(requireUnconsumed = false)
                  do {
                    val event = awaitPointerEvent()
                    val pointerCount = event.changes.count { it.pressed }
                    if (pointerCount >= 2 || scale > 1.01f) {
                      val zoomChange = event.calculateZoom()
                      val panChange = event.calculatePan()
                      val hasTransform = zoomChange != 1f || panChange != Offset.Zero
                      if (hasTransform && (pointerCount >= 2 || scale > 1.01f)) {
                        val nextScale = (scale * zoomChange).coerceIn(1f, 5f)
                        val nextOffset = if (nextScale <= 1.01f) {
                          Offset.Zero
                        } else {
                          clampOffset(offset + panChange, nextScale)
                        }
                        scale = nextScale
                        offset = nextOffset
                        event.changes.forEach { change ->
                          if (change.positionChanged()) change.consume()
                        }
                      }
                    }
                  } while (event.changes.any { it.pressed })
                }
              },
            contentAlignment = Alignment.Center,
          ) {
            Image(
              bitmap = bmp.asImageBitmap(),
              contentDescription = block.mediaTitle.ifBlank { "Full screen image" },
              contentScale = ContentScale.Fit,
              modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                  scaleX = scale
                  scaleY = scale
                  translationX = offset.x
                  translationY = offset.y
                },
            )
          }
        }
        else -> {
          Column(
            modifier = Modifier.align(Alignment.Center).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.BrokenImage,
              contentDescription = null,
              tint = Color(0xFF94A3B8),
              modifier = Modifier.size(48.dp),
            )
            Text(
              text = "Image unavailable",
              color = Color(0xFFCBD5E1),
              style = MaterialTheme.typography.titleMedium,
            )
          }
        }
      }

      // Top Glassmorphic Bar
      AnimatedVisibility(
        visible = showChrome,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.TopCenter),
      ) {
        Surface(
          color = GlassBarBg,
          border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .statusBarsPadding()
              .displayCutoutPadding()
              .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = onDismiss,
              modifier = Modifier.size(48.dp).testTag("lightbox_image_close"),
            ) {
              Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Close image viewer",
                tint = Color.White,
              )
            }
            Text(
              text = block.mediaTitle.ifBlank { "Image" },
              color = Color.White,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
            )
            if (bmp != null) {
              IconButton(
                onClick = {
                  if (isSaving) return@IconButton
                  isSaving = true
                  scope.launch {
                    val safeName = block.mediaTitle
                      .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                      .take(36)
                      .ifBlank { "NoteAI_Image" }
                    val res = CanvasSnapshotHelper.saveBitmapToGallery(
                      context = context,
                      bitmap = bmp,
                      displayName = "${safeName}_${System.currentTimeMillis()}.png",
                    )
                    isSaving = false
                    res.onSuccess { onShowMessage("Saved to Gallery") }
                      .onFailure { err -> onShowMessage(err.message ?: "Could not save image") }
                  }
                },
                enabled = !isSaving,
                modifier = Modifier.size(48.dp).testTag("lightbox_image_save"),
              ) {
                if (isSaving) {
                  CircularProgressIndicator(
                    color = CyanAccent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp),
                  )
                } else {
                  Icon(
                    imageVector = Icons.Outlined.Download,
                    contentDescription = "Save to gallery",
                    tint = Color(0xFF67E8F9),
                  )
                }
              }
              IconButton(
                onClick = {
                  scope.launch {
                    shareImageViaFileProvider(context, block.mediaPath, bmp, block.mediaTitle)
                      .onFailure { onShowMessage("Could not share image") }
                  }
                },
                modifier = Modifier.size(48.dp).testTag("lightbox_image_share"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Share,
                  contentDescription = "Share image",
                  tint = Color.White,
                )
              }
            }
          }
        }
      }

      // Bottom Zoom Pill
      AnimatedVisibility(
        visible = showChrome && bmp != null && scale > 1.05f,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .navigationBarsPadding()
          .padding(bottom = 18.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(50),
          color = GlassBarBg,
          border = BorderStroke(1.dp, CyanVioletBrush),
          onClick = {
            scale = 1f
            offset = Offset.Zero
          },
          modifier = Modifier.testTag("lightbox_image_zoom_reset"),
        ) {
          Text(
            text = "${(scale * 100).toInt()}% • Tap to reset",
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
          )
        }
      }
    }
  }
}

private suspend fun shareImageViaFileProvider(
  context: Context,
  mediaPath: String?,
  fallbackBitmap: Bitmap,
  title: String,
): Result<Unit> = withContext(Dispatchers.IO) {
  runCatching {
    val fileToShare: File = run {
      val existing = mediaPath?.let { File(it) }?.takeIf { it.exists() && it.isFile }
      val noteImagesDir = NoteImageHelper.getNoteImagesDir(context).canonicalPath
      if (existing != null && existing.canonicalPath.startsWith(noteImagesDir)) {
        existing
      } else {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val temp = File(exportDir, "shared_image_${System.currentTimeMillis()}.png")
        FileOutputStream(temp).use { out ->
          fallbackBitmap.compress(Bitmap.CompressFormat.PNG, 96, out)
        }
        temp
      }
    }
    val mime = if (fileToShare.extension.equals("png", ignoreCase = true)) "image/png" else "image/jpeg"
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", fileToShare)
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = mime
      putExtra(Intent.EXTRA_STREAM, uri)
      if (title.isNotBlank()) putExtra(Intent.EXTRA_TEXT, title)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(intent, "Share image").apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    withContext(Dispatchers.Main) {
      context.startActivity(chooser)
    }
  }
}

/**
 * True edge-to-edge Full-Screen Video Player with proper aspect ratio preservation,
 * play/pause, seek bar, landscape rotation toggle, and guaranteed background pause/cleanup.
 */
@Composable
fun RichPageFullScreenVideoDialog(
  video: CanvasVideoItem,
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  val hostActivity = remember(context) { context.findHostActivity() }

  var isPlaying by remember { mutableStateOf(true) }
  var isPrepared by remember { mutableStateOf(false) }
  var hasError by remember { mutableStateOf(false) }
  var positionMs by remember { mutableLongStateOf(0L) }
  var totalMs by remember { mutableLongStateOf(video.durationMs.coerceAtLeast(1L)) }
  var videoAspect by remember { mutableFloatStateOf(16f / 9f) }
  var showControls by remember { mutableStateOf(true) }
  var isLandscapeForced by remember { mutableStateOf(false) }
  var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

  // Restore original orientation and release VideoView cleanly on exit.
  DisposableEffect(hostActivity) {
    val previousOrientation = hostActivity?.requestedOrientation
      ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    onDispose {
      runCatching {
        videoViewRef?.pause()
        videoViewRef?.stopPlayback()
      }
      videoViewRef = null
      hostActivity?.requestedOrientation = previousOrientation
    }
  }

  // Pause immediately when app/screen pauses so audio never leaks in the background.
  DisposableEffect(lifecycleOwner, videoViewRef) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
        runCatching {
          videoViewRef?.takeIf { it.isPlaying }?.pause()
        }
        isPlaying = false
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose {
      lifecycleOwner.lifecycle.removeObserver(observer)
    }
  }

  // Poll playback position while prepared.
  LaunchedEffect(isPrepared, videoViewRef) {
    while (isPrepared) {
      val vv = videoViewRef
      if (vv != null) {
        runCatching {
          positionMs = vv.currentPosition.toLong().coerceAtLeast(0L)
          if (vv.duration > 0) totalMs = vv.duration.toLong()
          isPlaying = vv.isPlaying
        }
      }
      delay(250L)
    }
  }

  // Auto-hide controls gently after playback starts; user can tap anytime to bring them back.
  LaunchedEffect(showControls, isPlaying, isPrepared) {
    if (showControls && isPlaying && isPrepared) {
      delay(3500L)
      showControls = false
    }
  }

  Dialog(
    onDismissRequest = {
      runCatching {
        videoViewRef?.pause()
        videoViewRef?.stopPlayback()
      }
      onDismiss()
    },
    properties = DialogProperties(
      usePlatformDefaultWidth = false,
      decorFitsSystemWindows = false,
    ),
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black)
        .pointerInput(Unit) {
          detectTapGestures(onTap = { showControls = !showControls })
        }
        .testTag("lightbox_video_root"),
      contentAlignment = Alignment.Center,
    ) {
      if (hasError) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.padding(24.dp),
        ) {
          Icon(Icons.Outlined.BrokenImage, contentDescription = null, tint = Color(0xFF94A3B8), modifier = Modifier.size(48.dp))
          Text("Could not play this video", color = Color(0xFFCBD5E1), style = MaterialTheme.typography.titleMedium)
        }
      } else {
        AndroidView(
          factory = { ctx ->
            VideoView(ctx).apply {
              val uri = if (video.isContentUri) {
                Uri.parse(video.videoPathOrUri)
              } else {
                Uri.fromFile(File(video.videoPathOrUri))
              }
              setVideoURI(uri)
              setMediaController(null as MediaController?)
              setOnPreparedListener { mp ->
                isPrepared = true
                hasError = false
                totalMs = mp.duration.toLong().coerceAtLeast(1L)
                if (mp.videoWidth > 0 && mp.videoHeight > 0) {
                  videoAspect = (mp.videoWidth.toFloat() / mp.videoHeight.toFloat()).coerceIn(0.4f, 3.0f)
                }
                mp.isLooping = false
                start()
                isPlaying = true
              }
              setOnCompletionListener {
                isPlaying = false
                showControls = true
              }
              setOnErrorListener { _, _, _ ->
                hasError = true
                isPrepared = false
                isPlaying = false
                showControls = true
                true
              }
              videoViewRef = this
            }
          },
          modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(videoAspect),
        )

        if (!isPrepared) {
          CircularProgressIndicator(color = CyanAccent)
        }
      }

      // Top Glassmorphic Bar
      AnimatedVisibility(
        visible = showControls || hasError,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.TopCenter),
      ) {
        Surface(
          color = GlassBarBg,
          border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .statusBarsPadding()
              .displayCutoutPadding()
              .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            IconButton(
              onClick = {
                runCatching {
                  videoViewRef?.pause()
                  videoViewRef?.stopPlayback()
                }
                onDismiss()
              },
              modifier = Modifier.size(48.dp).testTag("lightbox_video_close"),
            ) {
              Icon(Icons.Outlined.Close, contentDescription = "Close video player", tint = Color.White)
            }
            Text(
              text = video.displayName.ifBlank { "Video" },
              color = Color.White,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.SemiBold,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
            )
            if (hostActivity != null) {
              IconButton(
                onClick = {
                  val nextLandscape = !isLandscapeForced
                  isLandscapeForced = nextLandscape
                  hostActivity.requestedOrientation = if (nextLandscape) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                  } else {
                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                  }
                },
                modifier = Modifier.size(48.dp).testTag("lightbox_video_rotate"),
              ) {
                Icon(
                  imageVector = Icons.Outlined.ScreenRotation,
                  contentDescription = if (isLandscapeForced) "Switch to portrait" else "Switch to landscape",
                  tint = if (isLandscapeForced) CyanAccent else Color.White,
                )
              }
            }
          }
        }
      }

      // Center Play / Pause Button Overlay
      AnimatedVisibility(
        visible = showControls && isPrepared && !hasError,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.Center),
      ) {
        IconButton(
          onClick = {
            val vv = videoViewRef ?: return@IconButton
            runCatching {
              if (vv.isPlaying) {
                vv.pause()
                isPlaying = false
              } else {
                vv.start()
                isPlaying = true
              }
            }
          },
          modifier = Modifier
            .size(72.dp)
            .clip(CircleShape)
            .background(Color(0xFF0A1120).copy(alpha = 0.72f))
            .border(1.5.dp, CyanVioletBrush, CircleShape)
            .testTag("lightbox_video_play_pause_center"),
        ) {
          Icon(
            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = if (isPlaying) "Pause video" else "Play video",
            tint = Color.White,
            modifier = Modifier.size(40.dp),
          )
        }
      }

      // Bottom Scrubber & Duration Bar
      AnimatedVisibility(
        visible = showControls && !hasError,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter),
      ) {
        Surface(
          color = GlassBarBg,
          border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .navigationBarsPadding()
              .displayCutoutPadding()
              .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            IconButton(
              onClick = {
                val vv = videoViewRef ?: return@IconButton
                runCatching {
                  if (vv.isPlaying) {
                    vv.pause()
                    isPlaying = false
                  } else {
                    vv.start()
                    isPlaying = true
                  }
                }
              },
              modifier = Modifier.size(48.dp).testTag("lightbox_video_play_pause"),
            ) {
              Icon(
                imageVector = if (isPlaying) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                contentDescription = if (isPlaying) "Pause" else "Play",
                tint = CyanAccent,
              )
            }
            Text(
              text = NoteVideoHelper.formatDuration(positionMs),
              color = Color(0xFFE2E8F0),
              fontSize = 12.sp,
            )
            Slider(
              value = (positionMs.toFloat() / totalMs.coerceAtLeast(1L).toFloat()).coerceIn(0f, 1f),
              onValueChange = { frac ->
                val target = (frac * totalMs).toInt()
                positionMs = target.toLong()
                runCatching { videoViewRef?.seekTo(target) }
              },
              colors = SliderDefaults.colors(
                thumbColor = CyanAccent,
                activeTrackColor = CyanAccent,
                inactiveTrackColor = Color.White.copy(alpha = 0.25f),
              ),
              modifier = Modifier.weight(1f).testTag("lightbox_video_seekbar"),
            )
            Text(
              text = NoteVideoHelper.formatDuration(totalMs),
              color = Color(0xFF94A3B8),
              fontSize = 12.sp,
            )
          }
        }
      }
    }
  }
}

/**
 * Full-screen interactive Mind Map / Flowchart viewer wrapping the live
 * InteractiveMindMapViewport so every edit (drag, +Child, +Sibling, text, collapse, Undo/Redo)
 * syncs immediately back to the Rich Page block and Room persistence.
 */
@Composable
fun RichPageFullScreenMindMapDialog(
  data: MindMapData,
  isEditing: Boolean,
  onUpdate: (MindMapData) -> Unit,
  onDismiss: () -> Unit,
) {
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(
      usePlatformDefaultWidth = false,
      decorFitsSystemWindows = false,
    ),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .background(LightboxBg)
        .statusBarsPadding()
        .navigationBarsPadding()
        .displayCutoutPadding()
        .testTag("lightbox_mindmap_root"),
    ) {
      Surface(
        color = GlassBarBg,
        border = BorderStroke(0.5.dp, Color.White.copy(alpha = 0.14f)),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.size(48.dp).testTag("lightbox_mindmap_close"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Close,
              contentDescription = "Close full-screen mind map",
              tint = Color.White,
            )
          }
          Icon(
            imageVector = Icons.Rounded.AccountTree,
            contentDescription = null,
            tint = CyanAccent,
            modifier = Modifier.size(20.dp),
          )
          Spacer(Modifier.width(8.dp))
          Text(
            text = data.title.ifBlank { "Mind Map" },
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
          )
          Surface(
            shape = RoundedCornerShape(50),
            color = CyanAccent.copy(alpha = 0.18f),
            border = BorderStroke(1.dp, CyanAccent.copy(alpha = 0.45f)),
            modifier = Modifier.padding(end = 6.dp),
          ) {
            Text(
              text = if (isEditing) "Editing" else "View",
              color = CyanAccent,
              fontSize = 11.sp,
              fontWeight = FontWeight.Bold,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            )
          }
        }
      }

      InteractiveMindMapViewport(
        data = data,
        isEditing = isEditing,
        fillAvailableHeight = true,
        onUpdate = onUpdate,
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f)
          .padding(horizontal = 8.dp, vertical = 8.dp),
      )
    }
  }
}

package com.example.ui.canvas

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FindReplace
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PostAdd
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalNoteAiVisuals

/**
 * Glassmorphic preview dialog for Gemini Vision handwriting-to-text conversion
 * triggered from the Selection Floating Action Bar.
 */
@Composable
fun ConvertToTextPreviewDialog(
  isLoading: Boolean,
  recognizedText: String,
  errorMessage: String?,
  onTextChange: (String) -> Unit,
  onReplaceSelection: () -> Unit,
  onCopyText: () -> Unit,
  onInsertAsNewBlock: () -> Unit,
  onDismiss: () -> Unit,
) {
  val isDark = LocalNoteAiVisuals.current.isDark
  val cyan = Color(0xFF22D3EE)
  val violet = Color(0xFF8B5CF6)
  val surfaceBg = if (isDark) Color(0xFF0C1528).copy(alpha = 0.97f) else MaterialTheme.colorScheme.surface
  val hasText = recognizedText.isNotBlank() && !isLoading

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 18.dp)
        .testTag("convert_to_text_dialog"),
      shape = RoundedCornerShape(24.dp),
      color = surfaceBg,
      border = BorderStroke(1.2.dp, Brush.horizontalGradient(listOf(cyan, violet))),
      shadowElevation = 16.dp,
    ) {
      Column(
        modifier = Modifier.padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Header
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(10.dp),
              color = cyan.copy(alpha = 0.16f),
            ) {
              Icon(
                imageVector = Icons.Outlined.TextFields,
                contentDescription = null,
                tint = Color(0xFF0EA5E9),
                modifier = Modifier.padding(6.dp).size(18.dp),
              )
            }
            Column {
              Text(
                text = "Convert to Text",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "NoteAI Assistant • Handwriting OCR",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          IconButton(onClick = onDismiss, modifier = Modifier.testTag("convert_text_close_btn")) {
            Icon(Icons.Outlined.Close, contentDescription = "Close Convert to Text")
          }
        }

        // Body
        when {
          isLoading -> {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
              contentAlignment = Alignment.Center,
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                CircularProgressIndicator(color = Color(0xFF0EA5E9), strokeWidth = 3.dp)
                Text(
                  text = "Transcribing selected handwriting…",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }

          errorMessage != null -> {
            Surface(
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
            ) {
              Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.padding(14.dp),
              )
            }
          }

          else -> {
            OutlinedTextField(
              value = recognizedText,
              onValueChange = onTextChange,
              label = { Text("Recognized text (editable)") },
              minLines = 3,
              maxLines = 8,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 120.dp, max = 260.dp)
                .testTag("convert_text_editable_field"),
            )
          }
        }

        // 3 direct actions: Replace Selection, Copy Text, Insert as New Block
        if (!isLoading && errorMessage == null) {
          Button(
            onClick = onReplaceSelection,
            enabled = hasText,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 48.dp)
              .testTag("convert_text_replace_btn"),
          ) {
            Icon(Icons.Outlined.FindReplace, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Replace Selection", fontWeight = FontWeight.SemiBold)
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            OutlinedButton(
              onClick = onCopyText,
              enabled = hasText,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("convert_text_copy_btn"),
            ) {
              Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("Copy Text", maxLines = 1)
            }
            OutlinedButton(
              onClick = onInsertAsNewBlock,
              enabled = hasText,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .testTag("convert_text_insert_block_btn"),
            ) {
              Icon(Icons.Outlined.PostAdd, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(6.dp))
              Text("New Block", maxLines = 1)
            }
          }
        }
      }
    }
  }
}

/**
 * Compact glassmorphic bottom sheet for `Save as Image`:
 * Live preview with Transparent vs Theme Match toggle, Save to Gallery (`MediaStore`), and Share PNG (`FileProvider`).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveSelectionImageSheet(
  previewBitmap: Bitmap?,
  isRendering: Boolean,
  isSaving: Boolean,
  transparentBackground: Boolean,
  onToggleBackground: (Boolean) -> Unit,
  onSaveToGallery: () -> Unit,
  onSharePng: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val isDark = LocalNoteAiVisuals.current.isDark
  val cyan = Color(0xFF22D3EE)
  val violet = Color(0xFF8B5CF6)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = if (isDark) Color(0xFF0C1528) else MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .padding(bottom = 26.dp)
        .testTag("save_selection_image_sheet"),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Outlined.Image,
            contentDescription = null,
            tint = Color(0xFF0EA5E9),
            modifier = Modifier.size(22.dp),
          )
          Text(
            text = "Save Selection as Image",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Outlined.Close, contentDescription = "Close")
        }
      }

      // Background Toggle Pill (Transparent vs Theme Match)
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        BgTogglePill(
          label = "Transparent PNG",
          selected = transparentBackground,
          onClick = { onToggleBackground(true) },
          modifier = Modifier.weight(1f).testTag("save_img_bg_transparent"),
        )
        BgTogglePill(
          label = "Theme Match",
          selected = !transparentBackground,
          onClick = { onToggleBackground(false) },
          modifier = Modifier.weight(1f).testTag("save_img_bg_theme"),
        )
      }

      // Live Preview with subtle checkerboard when transparent
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(210.dp)
          .clip(RoundedCornerShape(18.dp))
          .border(1.dp, Brush.horizontalGradient(listOf(cyan.copy(alpha = 0.55f), violet.copy(alpha = 0.55f))), RoundedCornerShape(18.dp)),
        contentAlignment = Alignment.Center,
      ) {
        if (transparentBackground) {
          CheckerboardBackground(isDark = isDark)
        } else {
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(if (isDark) Color(0xFF0B1325) else Color(0xFFFFFDF8)),
          )
        }

        if (isRendering || previewBitmap == null) {
          CircularProgressIndicator(color = Color(0xFF0EA5E9), strokeWidth = 2.5.dp)
        } else {
          Image(
            bitmap = previewBitmap.asImageBitmap(),
            contentDescription = "Cropped selection preview",
            contentScale = ContentScale.Fit,
            modifier = Modifier
              .fillMaxSize()
              .padding(10.dp),
          )
        }
      }

      // Direct Actions: Save to Gallery + Share PNG
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Button(
          onClick = onSaveToGallery,
          enabled = previewBitmap != null && !isSaving && !isRendering,
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0EA5E9)),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("save_img_gallery_btn"),
        ) {
          Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text(if (isSaving) "Saving…" else "Save to Gallery", maxLines = 1)
        }
        OutlinedButton(
          onClick = onSharePng,
          enabled = previewBitmap != null && !isSaving && !isRendering,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 48.dp)
            .testTag("save_img_share_btn"),
        ) {
          Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(6.dp))
          Text("Share PNG", maxLines = 1)
        }
      }
    }
  }
}

@Composable
private fun BgTogglePill(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = RoundedCornerShape(50),
    color = if (selected) Color(0xFF0EA5E9).copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
    border = BorderStroke(
      width = if (selected) 1.4.dp else 1.dp,
      color = if (selected) Color(0xFF22D3EE) else MaterialTheme.colorScheme.outlineVariant,
    ),
    modifier = modifier
      .minimumInteractiveComponentSize()
      .clip(RoundedCornerShape(50))
      .clickable(onClick = onClick),
  ) {
    Box(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) Color(0xFF0EA5E9) else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun CheckerboardBackground(isDark: Boolean) {
  val lightSquare = if (isDark) Color(0xFF1E293B) else Color(0xFFF1F5F9)
  val darkSquare = if (isDark) Color(0xFF0F172A) else Color(0xFFE2E8F0)
  Canvas(modifier = Modifier.fillMaxSize()) {
    val cell = 14.dp.toPx()
    val cols = (size.width / cell).toInt() + 1
    val rows = (size.height / cell).toInt() + 1
    for (r in 0 until rows) {
      for (c in 0 until cols) {
        drawRect(
          color = if ((r + c) % 2 == 0) lightSquare else darkSquare,
          topLeft = Offset(c * cell, r * cell),
          size = Size(cell, cell),
        )
      }
    }
  }
}

package com.example.ui.canvas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * Configures clean vector PDF export (current page vs all pages, and tape visibility)
 * before launching SAF CreateDocument or FileProvider Share.
 */
@Composable
fun PdfExportDialog(
  totalPages: Int,
  hasTapes: Boolean,
  onDismiss: () -> Unit,
  onSaveToDevice: (allPages: Boolean, includeUnrevealedTapes: Boolean, includeRevealedTapes: Boolean) -> Unit,
  onSharePdf: (allPages: Boolean, includeUnrevealedTapes: Boolean, includeRevealedTapes: Boolean) -> Unit,
) {
  var exportAllPages by remember { mutableStateOf(totalPages > 1) }
  var includeUnrevealed by remember { mutableStateOf(true) }
  var includeRevealed by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(24.dp),
    title = { Text("Export Clean PDF") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
          text = "Combines background sheets or imported PDF pages with crisp vector ink strokes.",
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (totalPages > 1) {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
              selected = !exportAllPages,
              onClick = { exportAllPages = false },
              label = { Text("Current Page") },
            )
            FilterChip(
              selected = exportAllPages,
              onClick = { exportAllPages = true },
              label = { Text("All Pages ($totalPages)") },
            )
          }
        }

        if (hasTapes) {
          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(
                checked = includeUnrevealed,
                onCheckedChange = { includeUnrevealed = it },
              )
              Text("Include hidden recall tapes", style = MaterialTheme.typography.bodyMedium)
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Checkbox(
                checked = includeRevealed,
                onCheckedChange = { includeRevealed = it },
              )
              Text("Show outline for revealed tapes", style = MaterialTheme.typography.bodyMedium)
            }
          }
        }

        OutlinedButton(
          onClick = { onSharePdf(exportAllPages, includeUnrevealed, includeRevealed) },
          modifier = Modifier.fillMaxWidth().testTag("pdf_export_share_button"),
        ) {
          Text("Share PDF")
        }
      }
    },
    confirmButton = {
      Button(
        onClick = { onSaveToDevice(exportAllPages, includeUnrevealed, includeRevealed) },
        modifier = Modifier.testTag("pdf_export_save_button"),
      ) {
        Text("Save PDF")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

package com.example.ui.components

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DataObject
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.VerifiedUser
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSecurityStorage
import com.example.data.media.ShareExportFormat
import com.example.data.media.ShareableContent
import com.example.data.media.UnifiedExportFormatters
import com.example.data.media.UnifiedExportRenderer
import com.example.ui.theme.LocalNoteAiVisuals
import kotlinx.coroutines.launch

/**
 * Single flat glassmorphic "Share & Export" bottom sheet for all content types
 * (Simple Note, Rich Page, Ink Canvas, Sticky Note, Study Kit / Quiz).
 * Enforces explicit unlock/confirmation before exporting Secret Vault items.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareExportSheet(
  content: ShareableContent,
  onDismiss: () -> Unit,
  onShowMessage: ((String) -> Unit)? = null,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val visuals = LocalNoteAiVisuals.current
  val context = LocalContext.current
  val scope = rememberCoroutineScope()

  val securityStorage = remember(context) { AppSecurityStorage(context) }
  val hasPin = remember(securityStorage) { securityStorage.settingsFlow.value.hasPin }
  var vaultConfirmed by remember(content) { mutableStateOf(!content.isLocked) }
  var pinInput by remember { mutableStateOf("") }
  var pinError by remember { mutableStateOf<String?>(null) }

  var includeAnswers by remember { mutableStateOf(true) }
  var busyLabel by remember { mutableStateOf<String?>(null) }

  val cyan = Color(0xFF22D3EE)
  val violet = Color(0xFF8B5CF6)
  val sheetBg = if (visuals.isDark) Color(0xFF0D1629) else MaterialTheme.colorScheme.surface
  val cardBg = if (visuals.isDark) Color(0xFF15223E) else MaterialTheme.colorScheme.surfaceContainerLow
  val cardBorder = if (visuals.isDark) Color.White.copy(alpha = 0.14f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)

  fun notify(msg: String) {
    if (onShowMessage != null) onShowMessage(msg)
    else Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
  }

  fun runExport(format: ShareExportFormat) {
    if (busyLabel != null) return
    scope.launch {
      try {
        when (format) {
          ShareExportFormat.TEXT -> {
            val text = UnifiedExportFormatters.buildPlainText(content, includeAnswers)
            onDismiss()
            UnifiedExportFormatters.sharePlainText(context, content.displayTitle, text)
          }

          ShareExportFormat.TXT -> {
            busyLabel = "Creating .txt file…"
            val text = UnifiedExportFormatters.buildPlainText(content, includeAnswers)
            val file = UnifiedExportFormatters.writeTempTextFile(context, content.displayTitle, "txt", text)
            busyLabel = null
            onDismiss()
            UnifiedExportFormatters.shareFileViaProvider(context, file, content.displayTitle, "text/plain", "Share .txt")
          }

          ShareExportFormat.MARKDOWN -> {
            busyLabel = "Generating Markdown…"
            val md = UnifiedExportFormatters.buildMarkdown(content, includeAnswers)
            val file = UnifiedExportFormatters.writeTempTextFile(context, content.displayTitle, "md", md)
            busyLabel = null
            onDismiss()
            UnifiedExportFormatters.shareFileViaProvider(context, file, content.displayTitle, "text/markdown", "Share Markdown")
          }

          ShareExportFormat.PNG -> {
            busyLabel = "Rendering PNG image…"
            val file = UnifiedExportRenderer.renderToPngFile(context, content, includeAnswers, visuals.isDark)
            busyLabel = null
            if (file != null) {
              onDismiss()
              UnifiedExportFormatters.shareFileViaProvider(context, file, content.displayTitle, "image/png", "Share Image")
            } else {
              notify("Could not render PNG image.")
            }
          }

          ShareExportFormat.PDF -> {
            busyLabel = "Generating A4 PDF…"
            val file = UnifiedExportRenderer.renderToPdfFile(context, content, includeAnswers)
            busyLabel = null
            if (file != null) {
              onDismiss()
              UnifiedExportFormatters.shareFileViaProvider(context, file, content.displayTitle, "application/pdf", "Share PDF")
            } else {
              notify("Could not generate PDF.")
            }
          }

          ShareExportFormat.DOC -> {
            busyLabel = "Building Word .doc…"
            val html = UnifiedExportFormatters.buildWordDocHtml(content, includeAnswers)
            val file = UnifiedExportFormatters.writeTempTextFile(context, content.displayTitle, "doc", html)
            busyLabel = null
            onDismiss()
            UnifiedExportFormatters.shareFileViaProvider(context, file, content.displayTitle, "application/msword", "Share .doc")
          }

          ShareExportFormat.BACKUP_JSON -> {
            busyLabel = "Exporting backup…"
            val json = UnifiedExportFormatters.buildBackupJson(content)
            val file = UnifiedExportFormatters.writeTempTextFile(context, content.displayTitle, "noteai.json", json)
            busyLabel = null
            onDismiss()
            UnifiedExportFormatters.shareFileViaProvider(context, file, content.displayTitle, "application/json", "Share NoteAI Backup")
          }
        }
      } catch (_: Exception) {
        busyLabel = null
        notify("Export failed. Please try again.")
      }
    }
  }

  ModalBottomSheet(
    onDismissRequest = { if (busyLabel == null) onDismiss() },
    sheetState = sheetState,
    containerColor = sheetBg,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 18.dp)
        .padding(bottom = 22.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(cyan.copy(alpha = 0.25f), violet.copy(alpha = 0.30f)))),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = if (!vaultConfirmed) Icons.Outlined.Lock else Icons.Outlined.Share,
            contentDescription = null,
            tint = if (!vaultConfirmed) Color(0xFFFFD166) else cyan,
            modifier = Modifier.size(20.dp),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Share & Export",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = content.displayTitle,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        IconButton(
          onClick = onDismiss,
          enabled = busyLabel == null,
          modifier = Modifier.testTag("share_sheet_close_button"),
        ) {
          Icon(Icons.Outlined.Close, contentDescription = "Close", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
      }

      // Secret Vault Protection Gate
      if (!vaultConfirmed) {
        Surface(
          shape = RoundedCornerShape(20.dp),
          color = Color(0xFFFFD166).copy(alpha = if (visuals.isDark) 0.12f else 0.18f),
          border = BorderStroke(1.dp, Color(0xFFFFD166).copy(alpha = 0.5f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Icon(
              imageVector = Icons.Outlined.VerifiedUser,
              contentDescription = null,
              tint = Color(0xFFF59E0B),
              modifier = Modifier.size(34.dp),
            )
            Text(
              text = "Protected by Secret Vault",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.Center,
            )
            Text(
              text = if (hasPin) {
                "This item is locked. Enter your App Lock PIN before sharing or exporting it outside NoteAI."
              } else {
                "This item is locked inside Secret Vault. Confirm that you want to share or export its contents."
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
            if (hasPin) {
              OutlinedTextField(
                value = pinInput,
                onValueChange = {
                  pinInput = it.filter { ch -> ch.isDigit() }.take(8)
                  pinError = null
                },
                label = { Text("Vault PIN") },
                visualTransformation = PasswordVisualTransformation(),
                isError = pinError != null,
                supportingText = pinError?.let { msg -> { Text(msg) } },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("share_vault_pin_input"),
              )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp),
              ) {
                Text("Cancel")
              }
              Button(
                onClick = {
                  if (hasPin) {
                    if (securityStorage.verifyPin(pinInput)) {
                      vaultConfirmed = true
                      pinError = null
                    } else {
                      pinError = "Incorrect PIN. Try again."
                    }
                  } else {
                    vaultConfirmed = true
                  }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF59E0B), contentColor = Color.Black),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("share_vault_confirm_button"),
                shape = RoundedCornerShape(14.dp),
              ) {
                Text("Unlock & Share", fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }
      } else {
        // Loading banner while rendering PNG / PDF / DOC
        AnimatedVisibility(visible = busyLabel != null) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = cyan.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, cyan.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.2.dp, color = cyan)
              Text(
                text = busyLabel.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }

        // Top Quick Actions Row: Copy & Print
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          QuickActionPill(
            icon = Icons.Outlined.ContentCopy,
            label = "Copy",
            accent = cyan,
            bgColor = cardBg,
            borderColor = cardBorder,
            enabled = busyLabel == null,
            modifier = Modifier.weight(1f).testTag("share_copy_button"),
            onClick = {
              val plain = UnifiedExportFormatters.buildPlainText(content, includeAnswers)
              UnifiedExportFormatters.copyToClipboard(context, content.displayTitle, plain)
              Toast.makeText(context, "Copied formatted text", Toast.LENGTH_SHORT).show()
              onDismiss()
            },
          )
          QuickActionPill(
            icon = Icons.Outlined.Print,
            label = "Print",
            accent = violet,
            bgColor = cardBg,
            borderColor = cardBorder,
            enabled = busyLabel == null,
            modifier = Modifier.weight(1f).testTag("share_print_button"),
            onClick = {
              scope.launch {
                busyLabel = "Preparing print preview…"
                val pdf = UnifiedExportRenderer.renderToPdfFile(context, content, includeAnswers)
                busyLabel = null
                if (pdf != null) {
                  val started = UnifiedExportRenderer.printPdfFile(context, content.displayTitle, pdf)
                  if (started) onDismiss() else notify("Print service unavailable.")
                } else {
                  notify("Could not prepare document for printing.")
                }
              }
            },
          )
        }

        // MCQ Export Toggle (shown ONLY when content contains MCQs)
        if (content.hasMcqs) {
          Surface(
            shape = RoundedCornerShape(16.dp),
            color = cardBg,
            border = BorderStroke(1.dp, cardBorder),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(4.dp),
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              McqModePill(
                label = "Include Answers",
                selected = includeAnswers,
                activeColor = Color(0xFF10B981),
                modifier = Modifier.weight(1f).testTag("share_mcq_include_answers"),
                onClick = { includeAnswers = true },
              )
              McqModePill(
                label = "Question Paper Only",
                selected = !includeAnswers,
                activeColor = violet,
                modifier = Modifier.weight(1f).testTag("share_mcq_questions_only"),
                onClick = { includeAnswers = false },
              )
            }
          }
        }

        // 2×3 Grid of 6 Clear Export Format Cards
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ExportFormatCard(
              icon = Icons.Outlined.TextFields,
              title = "Text Only",
              subtitle = "WhatsApp / Apps",
              tint = Color(0xFF22D3EE),
              bg = cardBg,
              border = cardBorder,
              enabled = busyLabel == null,
              modifier = Modifier.weight(1f).testTag("export_format_text"),
              onClick = { runExport(ShareExportFormat.TEXT) },
            )
            ExportFormatCard(
              icon = Icons.Outlined.Article,
              title = ".txt File",
              subtitle = "UTF-8 plain text",
              tint = Color(0xFF38BDF8),
              bg = cardBg,
              border = cardBorder,
              enabled = busyLabel == null,
              modifier = Modifier.weight(1f).testTag("export_format_txt"),
              onClick = { runExport(ShareExportFormat.TXT) },
            )
            ExportFormatCard(
              icon = Icons.Outlined.Code,
              title = ".md",
              subtitle = "Markdown",
              tint = Color(0xFFA78BFA),
              bg = cardBg,
              border = cardBorder,
              enabled = busyLabel == null,
              modifier = Modifier.weight(1f).testTag("export_format_md"),
              onClick = { runExport(ShareExportFormat.MARKDOWN) },
            )
          }
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            ExportFormatCard(
              icon = Icons.Outlined.Image,
              title = "Image (PNG)",
              subtitle = "Full visual card",
              tint = Color(0xFF34D399),
              bg = cardBg,
              border = cardBorder,
              enabled = busyLabel == null,
              modifier = Modifier.weight(1f).testTag("export_format_png"),
              onClick = { runExport(ShareExportFormat.PNG) },
            )
            ExportFormatCard(
              icon = Icons.Outlined.PictureAsPdf,
              title = "PDF",
              subtitle = "Multi-page A4",
              tint = Color(0xFFFB7185),
              bg = cardBg,
              border = cardBorder,
              enabled = busyLabel == null,
              modifier = Modifier.weight(1f).testTag("export_format_pdf"),
              onClick = { runExport(ShareExportFormat.PDF) },
            )
            ExportFormatCard(
              icon = Icons.Outlined.Description,
              title = ".doc",
              subtitle = "MS Word / Docs",
              tint = Color(0xFF60A5FA),
              bg = cardBg,
              border = cardBorder,
              enabled = busyLabel == null,
              modifier = Modifier.weight(1f).testTag("export_format_doc"),
              onClick = { runExport(ShareExportFormat.DOC) },
            )
          }
        }

        // Bonus Safe Option: Editable Backup (.noteai.json)
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = cardBg,
          border = BorderStroke(
            1.dp,
            Brush.horizontalGradient(listOf(cyan.copy(alpha = 0.42f), violet.copy(alpha = 0.42f))),
          ),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(enabled = busyLabel == null) { runExport(ShareExportFormat.BACKUP_JSON) }
            .testTag("export_format_backup_json"),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.DataObject,
              contentDescription = null,
              tint = cyan,
              modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Export Backup (.noteai.json)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Full editable structure, tables, MCQs & metadata",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun QuickActionPill(
  icon: ImageVector,
  label: String,
  accent: Color,
  bgColor: Color,
  borderColor: Color,
  enabled: Boolean,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(16.dp),
    color = bgColor,
    border = BorderStroke(1.dp, borderColor),
    modifier = modifier
      .heightIn(min = 48.dp)
      .clip(RoundedCornerShape(16.dp))
      .clickable(enabled = enabled, onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(19.dp))
      Spacer(Modifier.width(8.dp))
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
      )
    }
  }
}

@Composable
private fun McqModePill(
  label: String,
  selected: Boolean,
  activeColor: Color,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(12.dp),
    color = if (selected) activeColor.copy(alpha = 0.22f) else Color.Transparent,
    border = if (selected) BorderStroke(1.dp, activeColor.copy(alpha = 0.7f)) else null,
    modifier = modifier
      .heightIn(min = 48.dp)
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick),
  ) {
    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun ExportFormatCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  tint: Color,
  bg: Color,
  border: Color,
  enabled: Boolean,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(18.dp),
    color = bg,
    border = BorderStroke(1.dp, border),
    modifier = modifier
      .heightIn(min = 96.dp)
      .clip(RoundedCornerShape(18.dp))
      .clickable(enabled = enabled, onClick = onClick),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center,
    ) {
      Box(
        modifier = Modifier
          .size(38.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(tint.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
      }
      Spacer(Modifier.height(8.dp))
      Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurface,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

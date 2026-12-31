package com.example.ui.canvas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AiChatMessageEntity
import com.example.data.remote.AiActionType
import com.example.data.remote.AiResponse
import com.example.data.remote.AutoOrganizeSuggestion

/**
 * Live Canvas AI Sparkle bottom sheet (Group 3):
 * 1. Handwriting OCR (EN / BN / HI) — saves to `notes.ocrText` with Copy & Edit actions
 * 2. Summarize & Checklist — saves to `note_pages.aiSummary`
 * 3. Auto-Category & Auto-Tag — structured JSON with one-tap apply chips
 * 4. Ask AI (Single-Note Context) — persisted in `ai_chat_messages`
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiAssistantSheet(
  noteTitle: String,
  strokeCount: Int,
  isAiConfigured: Boolean,
  selectedAction: AiActionType,
  prompt: String,
  isRunning: Boolean,
  response: AiResponse?,
  savedOcrText: String,
  savedAiSummary: String,
  noteMessages: List<AiChatMessageEntity>,
  appliedCategoryName: String?,
  appliedTagNames: Set<String>,
  onSelectAction: (AiActionType) -> Unit,
  onPromptChange: (String) -> Unit,
  onRunAction: (AiActionType) -> Unit,
  onSaveOcrText: (String) -> Unit,
  onApplySuggestedCategory: (String) -> Unit,
  onApplySuggestedTag: (String) -> Unit,
  onClearNoteChat: () -> Unit,
  onOpenStudyKit: (() -> Unit)? = null,
  onOpenInfographic: (() -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val clipboardManager = LocalClipboardManager.current
  val focusManager = LocalFocusManager.current

  var isEditingOcr by remember { mutableStateOf(false) }
  var ocrDraft by remember(savedOcrText) { mutableStateOf(savedOcrText) }
  var showClearChatConfirm by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = MaterialTheme.colorScheme.surface,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
  ) {
    Column(
      modifier =
        Modifier
          .fillMaxWidth()
          .heightIn(max = 620.dp)
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
          ) {
            focusManager.clearFocus()
          }
          .padding(horizontal = 20.dp)
          .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier =
            Modifier
              .size(42.dp)
              .clip(CircleShape)
              .background(MaterialTheme.colorScheme.secondaryContainer),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSecondaryContainer,
            modifier = Modifier.size(22.dp),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.ai_sheet_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
          val strokeLabel =
            if (strokeCount == 1) stringResource(R.string.stroke_singular, strokeCount)
            else stringResource(R.string.stroke_plural, strokeCount)
          Text(
            text = if (isAiConfigured) "$noteTitle • $strokeLabel" else "Add API key in Settings → Gemini AI",
            style = MaterialTheme.typography.bodySmall,
            color = if (isAiConfigured) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
          )
        }
        Surface(
          shape = RoundedCornerShape(50),
          color =
            if (isAiConfigured) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.errorContainer,
        ) {
          Text(
            text = if (isAiConfigured) "Live" else "Setup",
            style = MaterialTheme.typography.labelSmall,
            color =
              if (isAiConfigured) MaterialTheme.colorScheme.onPrimaryContainer
              else MaterialTheme.colorScheme.onErrorContainer,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
          )
        }
      }

      // Action Chips: OCR, Summarize, Auto-Tag, Ask AI
      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AiActionType.entries.forEach { action ->
          val selected = selectedAction == action
          FilterChip(
            selected = selected,
            onClick = { onSelectAction(action) },
            label = { Text(action.label) },
            leadingIcon = {
              Icon(
                imageVector =
                  when (action) {
                    AiActionType.OCR -> Icons.Outlined.DocumentScanner
                    AiActionType.SUMMARIZE -> Icons.Outlined.Summarize
                    AiActionType.AUTO_ORGANIZE -> Icons.Outlined.LocalOffer
                    AiActionType.ASK_AI -> Icons.Outlined.AutoAwesome
                  },
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            modifier = Modifier.testTag("ai_chip_${action.name.lowercase()}"),
          )
        }
        if (onOpenStudyKit != null) {
          FilterChip(
            selected = true,
            onClick = {
              onDismiss()
              onOpenStudyKit()
            },
            label = { Text("Study Kit") },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = androidx.compose.ui.graphics.Color(0xFF8B5CF6).copy(alpha = 0.24f),
              selectedLabelColor = MaterialTheme.colorScheme.onSurface,
              selectedLeadingIconColor = androidx.compose.ui.graphics.Color(0xFF22D3EE),
            ),
            modifier = Modifier.testTag("ai_chip_open_study_kit"),
          )
        }
        if (onOpenInfographic != null) {
          FilterChip(
            selected = true,
            onClick = {
              onDismiss()
              onOpenInfographic()
            },
            label = { Text("Infographic") },
            leadingIcon = {
              Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = androidx.compose.ui.graphics.Color(0xFF22D3EE).copy(alpha = 0.22f),
              selectedLabelColor = MaterialTheme.colorScheme.onSurface,
              selectedLeadingIconColor = androidx.compose.ui.graphics.Color(0xFF22D3EE),
            ),
            modifier = Modifier.testTag("ai_chip_open_infographic"),
          )
        }
      }

      // Primary Run Button for non-chat actions
      if (selectedAction != AiActionType.ASK_AI) {
        Button(
          onClick = { onRunAction(selectedAction) },
          enabled = !isRunning,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("ai_run_action_button"),
        ) {
          if (isRunning) {
            CircularProgressIndicator(
              modifier = Modifier.size(18.dp),
              strokeWidth = 2.dp,
              color = MaterialTheme.colorScheme.onPrimary,
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text("Running ${selectedAction.label}…")
          } else {
            Text(
              text =
                when (selectedAction) {
                  AiActionType.OCR -> if (savedOcrText.isBlank()) "Scan Handwriting (EN / BN / HI)" else "Re-scan Handwriting"
                  AiActionType.SUMMARIZE -> if (savedAiSummary.isBlank()) "Generate Summary & Checklist" else "Refresh Summary"
                  AiActionType.AUTO_ORGANIZE -> "Suggest Section & Tags"
                  AiActionType.ASK_AI -> "Ask"
                }
            )
          }
        }
      }

      // Error banner if last request failed
      if (response != null && response.isError) {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f)),
        ) {
          Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = response.title,
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
              text = response.body,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
            )
          }
        }
      }

      // Action-specific Content
      when (selectedAction) {
        AiActionType.OCR -> {
          if (savedOcrText.isNotBlank() || isEditingOcr) {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.colorScheme.surfaceContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
              Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Saved OCR Text (Searchable)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                  )
                  Row {
                    IconButton(
                      onClick = {
                        clipboardManager.setText(AnnotatedString(ocrDraft.ifBlank { savedOcrText }))
                      },
                    ) {
                      Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy OCR text", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { isEditingOcr = !isEditingOcr }) {
                      Icon(Icons.Outlined.Edit, contentDescription = "Edit OCR text", modifier = Modifier.size(18.dp))
                    }
                  }
                }

                if (isEditingOcr) {
                  OutlinedTextField(
                    value = ocrDraft,
                    onValueChange = { ocrDraft = it },
                    minLines = 3,
                    maxLines = 8,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                  )
                  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                      onClick = {
                        onSaveOcrText(ocrDraft)
                        isEditingOcr = false
                        focusManager.clearFocus()
                      },
                      shape = RoundedCornerShape(12.dp),
                    ) {
                      Text("Save Text")
                    }
                    OutlinedButton(
                      onClick = {
                        ocrDraft = savedOcrText
                        isEditingOcr = false
                      },
                      shape = RoundedCornerShape(12.dp),
                    ) {
                      Text("Cancel")
                    }
                  }
                } else {
                  Text(
                    text = savedOcrText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                }
              }
            }
          } else if (!isRunning) {
            InfoCard(
              title = "Multilingual Handwriting OCR",
              body = "Renders your vector strokes to a compact snapshot and transcribes English, Bengali (বাংলা), or Hindi (हिन्दी) directly into searchable note text.",
            )
          }
        }

        AiActionType.SUMMARIZE -> {
          if (savedAiSummary.isNotBlank()) {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.colorScheme.surfaceContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
              Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Saved Summary & Checklist",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                  )
                  IconButton(
                    onClick = { clipboardManager.setText(AnnotatedString(savedAiSummary)) },
                  ) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy summary", modifier = Modifier.size(18.dp))
                  }
                }
                Text(
                  text = savedAiSummary,
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          } else if (!isRunning) {
            InfoCard(
              title = "Summary & Action Items",
              body = "Creates concise bullet takeaways and a to-do checklist from this page snapshot and OCR text, saved inside note_pages.aiSummary.",
            )
          }
        }

        AiActionType.AUTO_ORGANIZE -> {
          val suggestion: AutoOrganizeSuggestion? = response?.suggestion
          if (suggestion != null) {
            Surface(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(18.dp),
              color = MaterialTheme.colorScheme.surfaceContainer,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
              Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Text(
                  text = suggestion.reason.ifBlank { "Tap to apply suggested organization:" },
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                suggestion.categoryPath?.let { path ->
                  val isApplied = appliedCategoryName?.equals(path, ignoreCase = true) == true
                  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                      text = "SUGGESTED SECTION",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    AssistChip(
                      onClick = { onApplySuggestedCategory(path) },
                      label = { Text(path) },
                      leadingIcon = {
                        Icon(
                          imageVector = if (isApplied) Icons.Outlined.Check else Icons.Outlined.Folder,
                          contentDescription = null,
                          modifier = Modifier.size(16.dp),
                        )
                      },
                    )
                  }
                }

                if (suggestion.tags.isNotEmpty()) {
                  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                      text = "SUGGESTED TAGS (TAP TO APPLY)",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                      horizontalArrangement = Arrangement.spacedBy(8.dp),
                      verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                      suggestion.tags.forEach { tagName ->
                        val isApplied = tagName.lowercase() in appliedTagNames
                        FilterChip(
                          selected = isApplied,
                          onClick = { onApplySuggestedTag(tagName) },
                          label = { Text("#$tagName") },
                          leadingIcon = if (isApplied) {
                            { Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(15.dp)) }
                          } else {
                            null
                          },
                        )
                      }
                    }
                  }
                }
              }
            }
          } else if (!isRunning) {
            InfoCard(
              title = "Smart Section & Tag Suggestions",
              body = "Reads your existing nested sections and tags, then suggests the best matching path and up to 5 tags for one-tap filing.",
            )
          }
        }

        AiActionType.ASK_AI -> {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Single-Note Chat (${noteMessages.size})",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (noteMessages.isNotEmpty()) {
              TextButton(onClick = { showClearChatConfirm = true }) {
                Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.size(4.dp))
                Text("Clear")
              }
            }
          }

          if (noteMessages.isEmpty()) {
            InfoCard(
              title = "Ask About This Page",
              body = "Ask NoteAI Assistant to explain sketches, diagrams, or math/science equations from this canvas. Conversation turns are saved to this note.",
            )
          } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              noteMessages.forEach { msg ->
                val isUser = msg.role == "user"
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
                ) {
                  Surface(
                    modifier = Modifier.fillMaxWidth(0.88f),
                    shape = RoundedCornerShape(16.dp),
                    color =
                      if (isUser) MaterialTheme.colorScheme.primary
                      else MaterialTheme.colorScheme.surfaceContainer,
                  ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                      Text(
                        text = msg.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color =
                          if (isUser) MaterialTheme.colorScheme.onPrimary
                          else MaterialTheme.colorScheme.onSurface,
                      )
                      if (!isUser) {
                        Row(
                          modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                          horizontalArrangement = Arrangement.SpaceBetween,
                          verticalAlignment = Alignment.CenterVertically,
                        ) {
                          Text(
                            text = msg.modelUsed,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                          )
                          IconButton(
                            onClick = { clipboardManager.setText(AnnotatedString(msg.content)) },
                          ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy reply", modifier = Modifier.size(15.dp))
                          }
                        }
                      }
                    }
                  }
                }
              }
            }
          }

          if (isRunning) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
              Text("Analyzing page…", style = MaterialTheme.typography.bodySmall)
            }
          }

          OutlinedTextField(
            value = prompt,
            onValueChange = onPromptChange,
            placeholder = { Text("Ask about this diagram, text, or equation…") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            trailingIcon = {
              IconButton(
                onClick = {
                  if (prompt.isNotBlank() && !isRunning) {
                    onRunAction(AiActionType.ASK_AI)
                    focusManager.clearFocus()
                  }
                },
                enabled = prompt.isNotBlank() && !isRunning,
                modifier = Modifier.testTag("ai_send_button"),
              ) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.Send,
                  contentDescription = stringResource(R.string.ai_send),
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            },
            modifier = Modifier.fillMaxWidth().testTag("ai_prompt_input"),
          )
        }
      }

      Spacer(modifier = Modifier.height(4.dp))
    }
  }

  if (showClearChatConfirm) {
    AlertDialog(
      onDismissRequest = { showClearChatConfirm = false },
      title = { Text("Clear note chat?") },
      text = { Text("Remove all saved AI messages for this note?") },
      confirmButton = {
        TextButton(
          onClick = {
            onClearNoteChat()
            showClearChatConfirm = false
          },
        ) {
          Text("Clear", color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearChatConfirm = false }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun InfoCard(title: String, body: String) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    color = MaterialTheme.colorScheme.surfaceContainer,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
      Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
  }
}

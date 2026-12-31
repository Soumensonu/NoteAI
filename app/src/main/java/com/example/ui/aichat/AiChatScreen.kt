package com.example.ui.aichat

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Summarize
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AiChatMessageEntity
import com.example.data.model.NoteItem
import com.example.data.remote.AiActionType
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.theme.LocalNoteAiVisuals

private val StarterPrompts =
  listOf(
    "Summarize my recent notes",
    "Find all action items",
    "Explain key concepts simply",
  )

@Composable
fun AiChatScreen(
  messages: List<AiChatMessageEntity>,
  notes: List<NoteItem>,
  selectedNoteId: String?,
  isAiConfigured: Boolean,
  activeModelName: String,
  isLoading: Boolean,
  errorMessage: String?,
  categoryCount: Int,
  onSelectContextNote: (String?) -> Unit,
  onSendMessage: (String, AiActionType) -> Unit,
  onClearChat: () -> Unit,
  onDismissError: () -> Unit,
  onOpenSettings: () -> Unit,
  onOpenNote: (String) -> Unit = {},
  onOpenStudyKit: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val visuals = LocalNoteAiVisuals.current
  val focusManager = LocalFocusManager.current
  val clipboardManager = LocalClipboardManager.current
  val listState = rememberLazyListState()

  var prompt by remember { mutableStateOf("") }
  var showContextMenu by remember { mutableStateOf(false) }
  var showClearConfirm by remember { mutableStateOf(false) }
  var copiedMessageId by remember { mutableStateOf<Long?>(null) }

  val selectedNote = remember(selectedNoteId, notes) {
    selectedNoteId?.let { id -> notes.firstOrNull { it.id == id } }
  }

  LaunchedEffect(messages.size, isLoading) {
    val target = messages.size + (if (isLoading) 1 else 0) - 1
    if (target >= 0) {
      listState.animateScrollToItem(target)
    }
  }

  Box(
    modifier =
      modifier
        .fillMaxSize()
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
        ) {
          focusManager.clearFocus()
        },
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 840.dp)) {
      // Glowing Header Banner
      Box(
        modifier =
          Modifier
            .fillMaxWidth()
            .background(
              Brush.horizontalGradient(
                colors =
                  listOf(
                    visuals.aiGlowStart.copy(alpha = 0.25f),
                    visuals.aiGlowEnd.copy(alpha = 0.18f),
                    Color.Transparent,
                  )
              )
            )
            .padding(start = 16.dp, end = 8.dp, top = 14.dp, bottom = 10.dp)
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Box(
            modifier =
              Modifier
                .size(44.dp)
                .shadow(
                  elevation = 8.dp,
                  shape = CircleShape,
                  ambientColor = visuals.accentGold.copy(alpha = 0.4f),
                  spotColor = visuals.accentGold.copy(alpha = 0.4f),
                )
                .clip(CircleShape)
                .background(
                  Brush.linearGradient(
                    listOf(
                      visuals.accentGold.copy(alpha = 0.34f),
                      MaterialTheme.colorScheme.tertiary.copy(alpha = 0.32f),
                    )
                  )
                ),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.AutoAwesome,
              contentDescription = null,
              tint = visuals.accentGold,
              modifier = Modifier.size(22.dp),
            )
          }

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.ai_chat_title),
              style = MaterialTheme.typography.headlineSmall,
              color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
              text =
                if (selectedNote != null) "Focused on \"${selectedNote.title}\""
                else "${notes.size} notes • $categoryCount sections • $activeModelName",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }

          if (onOpenStudyKit != null) {
            Surface(
              shape = RoundedCornerShape(50),
              color = Color(0xFF8B5CF6).copy(alpha = if (visuals.isDark) 0.26f else 0.16f),
              border = BorderStroke(1.dp, Brush.horizontalGradient(listOf(Color(0xFF22D3EE), Color(0xFF8B5CF6)))),
              modifier =
                Modifier
                  .clip(RoundedCornerShape(50))
                  .clickable(onClick = onOpenStudyKit)
                  .testTag("ai_chat_study_kit_button"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.AutoAwesome,
                  contentDescription = null,
                  tint = if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(14.dp),
                )
                Text(
                  text = "Study Kit",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }

          Surface(
            shape = RoundedCornerShape(50),
            color =
              if (isAiConfigured) visuals.syncedBg
              else visuals.glassSurfaceElevated,
            border = BorderStroke(1.dp, visuals.glassBorderTop),
          ) {
            Text(
              text = if (isAiConfigured) "Ready" else "Setup",
              style = MaterialTheme.typography.labelSmall,
              color =
                if (isAiConfigured) visuals.syncedFg
                else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            )
          }

          if (messages.isNotEmpty()) {
            IconButton(
              onClick = { showClearConfirm = true },
              modifier = Modifier.testTag("ai_chat_clear_button"),
            ) {
              Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = "Clear conversation",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // Frosted Context Selector Pill + Elevated Starter Chips
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Box {
          Surface(
            modifier =
              Modifier
                .shadow(
                  elevation = 6.dp,
                  shape = RoundedCornerShape(50),
                  ambientColor = visuals.activeChipGlow,
                  spotColor = visuals.activeChipGlow,
                )
                .clip(RoundedCornerShape(50))
                .clickable { showContextMenu = true }
                .testTag("ai_chat_context_chip"),
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, visuals.glassBorderTop),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = if (selectedNote == null) Icons.Rounded.LibraryBooks else Icons.Outlined.Description,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(16.dp),
              )
              Text(
                text = selectedNote?.title ?: stringResource(R.string.ai_chat_all_notes, notes.size),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 170.dp),
              )
              Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Select context note",
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(16.dp),
              )
            }
          }

          DropdownMenu(
            expanded = showContextMenu,
            onDismissRequest = { showContextMenu = false },
          ) {
            DropdownMenuItem(
              text = { Text(stringResource(R.string.ai_chat_all_notes, notes.size)) },
              leadingIcon = { Icon(Icons.Rounded.LibraryBooks, contentDescription = null, modifier = Modifier.size(18.dp)) },
              trailingIcon = {
                if (selectedNoteId == null) Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
              },
              onClick = {
                onSelectContextNote(null)
                showContextMenu = false
              },
            )
            if (notes.isNotEmpty()) {
              HorizontalDivider()
              notes.forEach { note ->
                DropdownMenuItem(
                  text = { Text(note.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                  leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(18.dp)) },
                  trailingIcon = {
                    if (selectedNoteId == note.id) Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                  },
                  onClick = {
                    onSelectContextNote(note.id)
                    showContextMenu = false
                  },
                )
              }
            }
          }
        }

        StarterPrompts.forEach { starter ->
          GlassSurfaceCard(
            shape = RoundedCornerShape(50),
            elevation = 2.dp,
            modifier = Modifier.testTag("ai_starter_chip"),
            onClick = {
              if (!isLoading) {
                onSendMessage(starter, AiActionType.ASK_AI)
                focusManager.clearFocus()
              }
            },
          ) {
            Text(
              text = starter,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            )
          }
        }
      }

      // Friendly Setup Card if no API key configured yet
      if (!isAiConfigured) {
        GlassSurfaceCard(
          shape = RoundedCornerShape(18.dp),
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Icon(
              imageVector = Icons.Outlined.Key,
              contentDescription = null,
              tint = visuals.accentGold,
              modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Connect NoteAI Assistant",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
              Text(
                text = "Add your personal API key privately in Settings to unlock live answers.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            TextButton(
              onClick = onOpenSettings,
              modifier = Modifier.testTag("ai_chat_open_settings_button"),
            ) {
              Text("Open")
            }
          }
        }
      }

      if (!errorMessage.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.errorContainer,
          modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = errorMessage,
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onErrorContainer,
              modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismissError) {
              Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Dismiss error",
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }

      // Chat Messages
      LazyColumn(
        state = listState,
        modifier = Modifier.weight(1f).fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        if (messages.isEmpty()) {
          item(key = "ai_welcome") {
            GlassSurfaceCard(
              shape = RoundedCornerShape(22.dp),
              elevated = true,
              elevation = 5.dp,
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Text(
                  text =
                    if (selectedNote != null) "Chatting with \"${selectedNote.title}\""
                    else "Ask across your entire notebook",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text =
                    "Get grounded answers, summaries, and action items drawn from your note titles, sections, tags, and handwriting text. Chats stay privately on this device.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        } else {
          items(messages, key = { it.id }) { msg ->
            val isUser = msg.role == "user"
            val bubbleShape =
              RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (isUser) 20.dp else 6.dp,
                bottomEnd = if (isUser) 6.dp else 20.dp,
              )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            ) {
              if (isUser) {
                Surface(
                  modifier =
                    Modifier
                      .widthIn(max = 310.dp)
                      .shadow(
                        elevation = 5.dp,
                        shape = bubbleShape,
                        ambientColor = visuals.activeChipGlow,
                        spotColor = visuals.activeChipGlow,
                      ),
                  shape = bubbleShape,
                  color = MaterialTheme.colorScheme.primary,
                  border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                ) {
                  Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                  ) {
                    Text(
                      text = msg.content,
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Text(
                      text = "You",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.72f),
                    )
                  }
                }
              } else {
                GlassSurfaceCard(
                  modifier = Modifier.widthIn(max = 330.dp),
                  shape = bubbleShape,
                  elevated = true,
                  elevation = 4.dp,
                ) {
                  Column(
                    modifier = Modifier.padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                  ) {
                    Text(
                      text = msg.content,
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurface,
                    )

                    // Action Pills ("View Note", "Create Summary")
                    Row(
                      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                      horizontalArrangement = Arrangement.spacedBy(6.dp),
                      verticalAlignment = Alignment.CenterVertically,
                    ) {
                      val linkedNoteId = msg.noteId ?: selectedNoteId
                      if (linkedNoteId != null) {
                        BubbleActionPill(
                          label = stringResource(R.string.ai_view_note),
                          icon = Icons.Outlined.AutoStories,
                          onClick = { onOpenNote(linkedNoteId) },
                        )
                      }
                      BubbleActionPill(
                        label = stringResource(R.string.ai_create_summary),
                        icon = Icons.Outlined.Summarize,
                        onClick = {
                          if (!isLoading) {
                            onSendMessage("Create a concise bullet summary of this answer.", AiActionType.SUMMARIZE)
                          }
                        },
                      )
                      IconButton(
                        onClick = {
                          clipboardManager.setText(AnnotatedString(msg.content))
                          copiedMessageId = msg.id
                        },
                      ) {
                        Icon(
                          imageVector =
                            if (copiedMessageId == msg.id) Icons.Rounded.Check
                            else Icons.Outlined.ContentCopy,
                          contentDescription = "Copy message",
                          tint = MaterialTheme.colorScheme.onSurfaceVariant,
                          modifier = Modifier.size(16.dp),
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        }

        if (isLoading) {
          item(key = "ai_loading") {
            GlassSurfaceCard(shape = RoundedCornerShape(50), elevation = 2.dp) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
              ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Text(
                  text = "NoteAI Assistant is thinking…",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }
      }

      // Glowing Pill Composer Input Bar
      Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp)) {
        GlassSurfaceCard(
          shape = RoundedCornerShape(30.dp),
          elevated = true,
          elevation = 8.dp,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            OutlinedTextField(
              value = prompt,
              onValueChange = { prompt = it },
              placeholder = {
                Text(
                  if (selectedNote != null) "Ask about \"${selectedNote.title}\"…"
                  else stringResource(R.string.ai_chat_placeholder),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              },
              maxLines = 4,
              shape = RoundedCornerShape(26.dp),
              colors =
                OutlinedTextFieldDefaults.colors(
                  focusedContainerColor = Color.Transparent,
                  unfocusedContainerColor = Color.Transparent,
                  unfocusedBorderColor = Color.Transparent,
                  focusedBorderColor = Color.Transparent,
                ),
              modifier = Modifier.weight(1f).testTag("ai_chat_input"),
            )
            Surface(
              shape = CircleShape,
              color =
                if (prompt.isNotBlank() && !isLoading) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant,
              modifier =
                Modifier
                  .size(48.dp)
                  .clip(CircleShape)
                  .clickable(enabled = prompt.isNotBlank() && !isLoading) {
                    onSendMessage(prompt, AiActionType.ASK_AI)
                    prompt = ""
                    focusManager.clearFocus()
                  }
                  .testTag("ai_chat_send"),
            ) {
              Box(contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.Send,
                  contentDescription = "Send",
                  tint =
                    if (prompt.isNotBlank() && !isLoading) MaterialTheme.colorScheme.onPrimary
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }
      }
    }
  }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      title = { Text("Clear chat history?") },
      text = {
        Text(
          if (selectedNote != null)
            "Remove saved AI messages for \"${selectedNote.title}\"? Your notes and ink stay safe."
          else
            "Remove saved NoteAI Assistant messages? Your notes and ink stay safe."
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            onClearChat()
            showClearConfirm = false
          },
          modifier = Modifier.testTag("confirm_clear_ai_chat_button"),
        ) {
          Text("Clear", color = MaterialTheme.colorScheme.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) {
          Text(stringResource(R.string.action_cancel))
        }
      },
    )
  }
}

@Composable
private fun BubbleActionPill(
  label: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  onClick: () -> Unit,
) {
  Surface(
    shape = RoundedCornerShape(50),
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
    modifier = Modifier.clip(RoundedCornerShape(50)).clickable(onClick = onClick),
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.size(14.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onPrimaryContainer,
      )
    }
  }
}

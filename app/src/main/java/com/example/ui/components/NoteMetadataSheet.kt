package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddLink
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CategoryHierarchyHelper
import com.example.data.model.CategoryItem
import com.example.data.model.NoteItem
import com.example.data.model.NoteLinkItem
import com.example.data.model.SuggestedTagNames
import com.example.data.model.TagItem

/**
 * Note Details & Metadata bottom sheet accessible from the Drawing Canvas overflow menu
 * and from Note cards on Home / Category Detail / Notebooks.
 *
 * Manages category assignment, cover color, pinning, cross-category tags,
 * clickable outgoing internal links, and automatic backlinks.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteMetadataSheet(
  note: NoteItem,
  allNotes: List<NoteItem>,
  allCategories: List<CategoryItem>,
  allTags: List<TagItem>,
  outgoingLinks: List<NoteLinkItem>,
  backlinks: List<NoteLinkItem>,
  onRename: (String) -> Unit,
  onSelectCategory: (Long?) -> Unit,
  onSelectCoverColor: (String) -> Unit,
  onTogglePin: (Boolean) -> Unit,
  onToggleLock: ((Boolean) -> Unit)? = null,
  onAttachTag: (String) -> Unit,
  onDetachTag: (Long) -> Unit,
  onAddLink: (targetNoteId: String) -> Unit,
  onRemoveLink: (targetNoteId: String) -> Unit,
  onNavigateToNote: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val focusManager = LocalFocusManager.current

  var titleDraft by remember(note.id, note.title) { mutableStateOf(note.title) }
  var newTagText by remember { mutableStateOf("") }
  var showCategoryPicker by remember { mutableStateOf(false) }
  var showLinkPicker by remember { mutableStateOf(false) }

  val treeNodes = remember(allCategories) { CategoryHierarchyHelper.buildTree(allCategories, emptyList()) }
  val flatCategories = remember(treeNodes) { CategoryHierarchyHelper.flattenWithDepth(treeNodes) }
  val activeCategoryLabel =
    note.categoryId?.let { id ->
      CategoryHierarchyHelper.breadcrumbPath(id, allCategories).joinToString(" › ") { it.name }
    } ?: "Uncategorized"

  val attachedTagNames = remember(note.tags) { note.tags.map { it.name.lowercase() }.toSet() }
  val quickSuggestions =
    remember(allTags, attachedTagNames) {
      (allTags.map { it.name } + SuggestedTagNames)
        .distinctBy { it.lowercase() }
        .filterNot { it.lowercase() in attachedTagNames }
        .take(8)
    }

  val notesById = remember(allNotes) { allNotes.associateBy { it.id } }
  val linkedTargetIds = remember(outgoingLinks) { outgoingLinks.map { it.targetNoteId }.toSet() }
  val linkableNotes =
    remember(allNotes, note.id, linkedTargetIds) {
      allNotes.filter { it.id != note.id && it.id !in linkedTargetIds }
    }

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
          .verticalScroll(rememberScrollState())
          .navigationBarsPadding()
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
          ) {
            focusManager.clearFocus()
          }
          .padding(horizontal = 20.dp)
          .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = "Note Details",
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onSurface,
        )
        TextButton(
          onClick = {
            if (titleDraft.trim().isNotEmpty() && titleDraft.trim() != note.title) {
              onRename(titleDraft.trim())
            }
            onDismiss()
          },
        ) {
          Text("Done")
        }
      }

      // Title edit
      OutlinedTextField(
        value = titleDraft,
        onValueChange = { titleDraft = it },
        label = { Text("Title") },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        trailingIcon = {
          if (titleDraft.trim().isNotEmpty() && titleDraft.trim() != note.title) {
            IconButton(
              onClick = {
                onRename(titleDraft.trim())
                focusManager.clearFocus()
              },
            ) {
              Icon(Icons.Outlined.Check, contentDescription = "Save title")
            }
          }
        },
        modifier = Modifier.fillMaxWidth().testTag("metadata_title_input"),
      )

      // Pin Toggle Row
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = if (note.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
              contentDescription = null,
              tint = if (note.isPinned) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp),
            )
            Text("Pin to Home dashboard", style = MaterialTheme.typography.titleSmall)
          }
          Switch(
            checked = note.isPinned,
            onCheckedChange = onTogglePin,
            modifier = Modifier.testTag("metadata_pin_switch"),
          )
        }
      }

      // Lock Note Toggle Row
      if (onToggleLock != null) {
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surfaceContainerLow,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = if (note.isLocked) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                contentDescription = null,
                tint = if (note.isLocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
              )
              Text("Lock note with PIN / Biometric", style = MaterialTheme.typography.titleSmall)
            }
            Switch(
              checked = note.isLocked,
              onCheckedChange = onToggleLock,
              modifier = Modifier.testTag("metadata_lock_switch"),
            )
          }
        }
      }

      // Category Picker
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Category",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box {
          Surface(
            modifier =
              Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                  focusManager.clearFocus()
                  showCategoryPicker = true
                }
                .testTag("metadata_category_picker"),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                text = activeCategoryLabel,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              Icon(
                imageVector = Icons.Rounded.UnfoldMore,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
            }
          }

          DropdownMenu(
            expanded = showCategoryPicker,
            onDismissRequest = { showCategoryPicker = false },
          ) {
            DropdownMenuItem(
              text = { Text("Uncategorized") },
              leadingIcon = {
                Icon(Icons.Rounded.FolderOff, contentDescription = null, modifier = Modifier.size(18.dp))
              },
              onClick = {
                onSelectCategory(null)
                showCategoryPicker = false
              },
            )
            flatCategories.forEach { (cat, depth) ->
              DropdownMenuItem(
                text = { Text("${"  ".repeat(depth)}${cat.name}") },
                leadingIcon = {
                  CategoryBadgeIcon(
                    iconKey = cat.icon,
                    accentColor = parseHexColor(cat.colorHex),
                    boxSize = 24.dp,
                    cornerRadius = 6.dp,
                  )
                },
                onClick = {
                  onSelectCategory(cat.id)
                  showCategoryPicker = false
                },
              )
            }
          }
        }
      }

      // Cover Color Picker
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Cover accent",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          AccentColorPalette.forEach { choice ->
            val selected = note.coverColor.equals(choice.hex, ignoreCase = true)
            val color = parseHexColor(choice.hex)
            Box(
              modifier =
                Modifier
                  .minimumInteractiveComponentSize()
                  .clip(CircleShape)
                  .clickable { onSelectCoverColor(choice.hex) },
              contentAlignment = Alignment.Center,
            ) {
              Box(
                modifier =
                  Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(
                      width = if (selected) 2.5.dp else 1.dp,
                      color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                      shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
              ) {
                if (selected) {
                  Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                  )
                }
              }
            }
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      // Tags Section
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Tags",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (note.tags.isNotEmpty()) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            note.tags.forEach { tag ->
              InputChip(
                selected = true,
                onClick = { onDetachTag(tag.id) },
                label = { Text("#${tag.name}") },
                trailingIcon = {
                  Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Remove ${tag.name}",
                    modifier = Modifier.size(15.dp),
                  )
                },
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = newTagText,
            onValueChange = { newTagText = it },
            placeholder = { Text("Add custom tag…") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f).testTag("metadata_tag_input"),
          )
          IconButton(
            onClick = {
              val trimmed = newTagText.trim()
              if (trimmed.isNotEmpty()) {
                onAttachTag(trimmed)
                newTagText = ""
                focusManager.clearFocus()
              }
            },
            modifier = Modifier.testTag("metadata_add_tag_button"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add tag")
          }
        }

        if (quickSuggestions.isNotEmpty()) {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            quickSuggestions.forEach { suggestion ->
              FilterChip(
                selected = false,
                onClick = { onAttachTag(suggestion) },
                label = { Text("+ $suggestion") },
              )
            }
          }
        }
      }

      HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

      // Outgoing Links & Automatic Backlinks
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "Linked Notes & Backlinks",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Box {
            TextButton(
              onClick = { showLinkPicker = true },
              enabled = linkableNotes.isNotEmpty(),
              modifier = Modifier.testTag("metadata_add_link_button"),
            ) {
              Icon(Icons.Rounded.AddLink, contentDescription = null, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.size(4.dp))
              Text("Link note")
            }

            DropdownMenu(
              expanded = showLinkPicker,
              onDismissRequest = { showLinkPicker = false },
            ) {
              linkableNotes.forEach { candidate ->
                DropdownMenuItem(
                  text = {
                    Text(candidate.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                  },
                  leadingIcon = {
                    Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                  },
                  onClick = {
                    onAddLink(candidate.id)
                    showLinkPicker = false
                  },
                )
              }
            }
          }
        }

        Text(
          text = "OUTGOING LINKS (${outgoingLinks.size})",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (outgoingLinks.isEmpty()) {
          Text(
            text = "No outgoing links yet.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          outgoingLinks.forEach { link ->
            val target = notesById[link.targetNoteId] ?: return@forEach
            LinkedNoteRow(
              title = target.title,
              accentHex = target.coverColor,
              isBacklink = false,
              onOpen = {
                onDismiss()
                onNavigateToNote(target.id)
              },
              onRemove = { onRemoveLink(target.id) },
            )
          }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
          text = "BACKLINKS (${backlinks.size})",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (backlinks.isEmpty()) {
          Text(
            text = "Notes linking to this page will appear here automatically.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          backlinks.forEach { link ->
            val source = notesById[link.sourceNoteId] ?: return@forEach
            LinkedNoteRow(
              title = source.title,
              accentHex = source.coverColor,
              isBacklink = true,
              onOpen = {
                onDismiss()
                onNavigateToNote(source.id)
              },
              onRemove = null,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LinkedNoteRow(
  title: String,
  accentHex: String,
  isBacklink: Boolean,
  onOpen: () -> Unit,
  onRemove: (() -> Unit)?,
) {
  Surface(
    modifier =
      Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(12.dp))
        .clickable(onClick = onOpen),
    shape = RoundedCornerShape(12.dp),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Box(
        modifier =
          Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(parseHexColor(accentHex)),
      )
      Icon(
        imageVector =
          if (isBacklink) Icons.AutoMirrored.Rounded.ArrowBack else Icons.AutoMirrored.Rounded.ArrowForward,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(16.dp),
      )
      Text(
        text = title,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      if (onRemove != null) {
        IconButton(onClick = onRemove) {
          Icon(
            imageVector = Icons.Outlined.Close,
            contentDescription = "Remove link",
            modifier = Modifier.size(16.dp),
          )
        }
      }
    }
  }
}

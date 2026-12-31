package com.example.ui.category

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CategoryHierarchyHelper
import com.example.data.model.CategoryItem
import com.example.data.model.NoteItem
import com.example.ui.components.CategoryBadgeIcon
import com.example.ui.components.parseHexColor
import com.example.ui.home.CompactNoteRow

/**
 * Filtered Category Detail view with interactive Breadcrumb navigation
 * (e.g., Home › Engineering › Mobile Apps › Canvas Drawing Layer),
 * child subcategories, and notes inside this category.
 */
@Composable
fun CategoryDetailScreen(
  categoryId: Long,
  allCategories: List<CategoryItem>,
  allNotes: List<NoteItem>,
  onNavigateBack: () -> Unit,
  onNavigateHome: () -> Unit,
  onOpenCategory: (Long) -> Unit,
  onOpenNote: (String) -> Unit,
  onOpenNoteMetadata: (NoteItem) -> Unit,
  onRequestDeleteNote: (NoteItem) -> Unit,
  onToggleNotePin: (NoteItem) -> Unit,
  onRequestCreateNoteHere: (Long) -> Unit,
  onRequestCreateSubcategory: (Long) -> Unit,
  onRequestEditCategory: (CategoryItem) -> Unit,
  onRequestMoveCategory: (CategoryItem) -> Unit,
  onToggleCategoryPin: (CategoryItem) -> Unit,
  onLockHideCategory: (CategoryItem) -> Unit = {},
  onLockHideNote: (NoteItem) -> Unit = {},
  onRequestDeleteCategory: (CategoryItem) -> Unit,
  modifier: Modifier = Modifier,
) {
  val category = remember(categoryId, allCategories) {
    allCategories.firstOrNull { it.id == categoryId }
  }
  val breadcrumbs = remember(categoryId, allCategories) {
    CategoryHierarchyHelper.breadcrumbPath(categoryId, allCategories)
  }
  val childCategories = remember(categoryId, allCategories) {
    allCategories.filter { it.parentId == categoryId }.sortedBy { it.name.lowercase() }
  }
  val topLevelNotes = remember(allNotes) {
    allNotes.filter { it.parentNoteId.isNullOrBlank() }
  }
  val directNotes = remember(categoryId, topLevelNotes) {
    topLevelNotes.filter { it.categoryId == categoryId }
  }
  val notesCountByCategory = remember(allCategories, topLevelNotes) {
    allCategories.associate { cat ->
      val ids = CategoryHierarchyHelper.collectSelfAndDescendantIds(cat.id, allCategories)
      cat.id to topLevelNotes.count { it.categoryId in ids }
    }
  }

  var showMenu by remember { mutableStateOf(false) }

  if (category == null) {
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
      Text("Section not found", style = MaterialTheme.typography.titleMedium)
    }
    return
  }

  val accentColor = parseHexColor(category.colorHex)

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 840.dp)) {
      // Top Bar
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onNavigateBack,
          modifier = Modifier.testTag("category_detail_back"),
        ) {
          Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
        }

        CategoryBadgeIcon(
          iconKey = category.icon,
          accentColor = accentColor,
          boxSize = 36.dp,
          cornerRadius = 10.dp,
        )

        Spacer(modifier = Modifier.width(10.dp))

        Text(
          text = category.name,
          style = MaterialTheme.typography.headlineSmall,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f),
        )

        IconButton(onClick = { onToggleCategoryPin(category) }) {
          Icon(
            imageVector = if (category.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
            contentDescription = if (category.isPinned) "Unpin" else "Pin",
            tint = if (category.isPinned) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        Box {
          IconButton(onClick = { showMenu = true }) {
            Icon(Icons.Outlined.MoreVert, contentDescription = "More options")
          }
          DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            DropdownMenuItem(
              text = { Text("New Note Here") },
              leadingIcon = { Icon(Icons.Outlined.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp)) },
              onClick = {
                showMenu = false
                onRequestCreateNoteHere(category.id)
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.section_add_subsection)) },
              leadingIcon = { Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp)) },
              onClick = {
                showMenu = false
                onRequestCreateSubcategory(category.id)
              },
            )
            DropdownMenuItem(
              text = { Text("Rename / Color / Icon") },
              leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
              onClick = {
                showMenu = false
                onRequestEditCategory(category)
              },
            )
            DropdownMenuItem(
              text = { Text("Move") },
              leadingIcon = { Icon(Icons.Outlined.DriveFileMove, contentDescription = null, modifier = Modifier.size(18.dp)) },
              onClick = {
                showMenu = false
                onRequestMoveCategory(category)
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.vault_lock_and_hide)) },
              leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp)) },
              onClick = {
                showMenu = false
                onLockHideCategory(category)
              },
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
            DropdownMenuItem(
              text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
              leadingIcon = {
                Icon(
                  Icons.Outlined.DeleteOutline,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.error,
                  modifier = Modifier.size(18.dp),
                )
              },
              onClick = {
                showMenu = false
                onRequestDeleteCategory(category)
              },
            )
          }
        }
      }

      // Interactive Breadcrumb Bar
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .testTag("category_breadcrumbs"),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = "Home",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
          modifier =
            Modifier
              .clip(RoundedCornerShape(8.dp))
              .clickable(onClick = onNavigateHome)
              .padding(horizontal = 6.dp, vertical = 4.dp),
        )
        breadcrumbs.forEachIndexed { index, crumb ->
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
          )
          val isLast = index == breadcrumbs.lastIndex
          Text(
            text = crumb.name,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (isLast) FontWeight.SemiBold else FontWeight.Normal,
            color = if (isLast) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.primary,
            modifier =
              Modifier
                .clip(RoundedCornerShape(8.dp))
                .clickable(enabled = !isLast) { onOpenCategory(crumb.id) }
                .padding(horizontal = 6.dp, vertical = 4.dp),
          )
        }
      }

      // Quick Action Chips
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        AssistChip(
          onClick = { onRequestCreateNoteHere(category.id) },
          label = { Text("New Note") },
          leadingIcon = {
            Icon(Icons.Outlined.NoteAdd, contentDescription = null, modifier = Modifier.size(17.dp))
          },
          modifier = Modifier.testTag("category_add_note_chip"),
        )
        AssistChip(
          onClick = { onRequestCreateSubcategory(category.id) },
          label = { Text("Subsection") },
          leadingIcon = {
            Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(17.dp))
          },
          modifier = Modifier.testTag("category_add_sub_chip"),
        )
      }

      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        if (childCategories.isNotEmpty()) {
          item(key = "subcats_header") {
            Text(
              text = "SUBSECTIONS (${childCategories.size})",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          items(childCategories, key = { "child_${it.id}" }) { child ->
            val childAccent = parseHexColor(child.colorHex)
            val count = notesCountByCategory[child.id] ?: 0
            Surface(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(16.dp))
                  .clickable { onOpenCategory(child.id) },
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surface,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                CategoryBadgeIcon(iconKey = child.icon, accentColor = childAccent)
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = child.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "$count ${if (count == 1) "note" else "notes"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        }

        item(key = "notes_header") {
          Text(
            text = "NOTES (${directNotes.size})",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = if (childCategories.isNotEmpty()) 6.dp else 0.dp),
          )
        }

        if (directNotes.isEmpty()) {
          item(key = "empty_notes") {
            Surface(
              shape = RoundedCornerShape(16.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
              Text(
                text = "No notes inside \"${category.name}\" yet. Tap New Note to start writing.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(16.dp),
              )
            }
          }
        } else {
          items(directNotes, key = { it.id }) { note ->
            CompactNoteRow(
              note = note,
              onOpen = { onOpenNote(note.id) },
              onOpenMetadata = { onOpenNoteMetadata(note) },
              onTogglePin = { onToggleNotePin(note) },
              onLockHide = { onLockHideNote(note) },
              onDelete = { onRequestDeleteNote(note) },
            )
          }
        }
      }
    }
  }
}

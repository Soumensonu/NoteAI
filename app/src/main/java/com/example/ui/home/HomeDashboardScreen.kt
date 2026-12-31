package com.example.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tag
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PushPin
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CategoryItem
import com.example.data.model.CategoryTreeNode
import com.example.data.model.NoteContentJsonHelper
import com.example.data.model.NoteItem
import com.example.data.model.PinnedEntry
import com.example.data.model.SearchFilter
import com.example.data.sync.DriveSyncStatus
import com.example.ui.components.CategoryBadgeIcon
import com.example.ui.components.CustomTagDeleteDialog
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.GlassTagChip
import com.example.ui.components.SparkleBrandBadge
import com.example.ui.components.formatNoteDate
import com.example.ui.components.isCustomTagName
import com.example.ui.components.mergeTagChoices
import com.example.ui.components.parseHexColor
import com.example.ui.components.resolveAccentForTheme
import com.example.ui.theme.LocalNoteAiVisuals

@Composable
fun HomeDashboardScreen(
  uiState: WorkspaceUiState,
  driveSyncStatus: DriveSyncStatus,
  expandedCategoryIds: Set<Long>,
  onSearchQueryChange: (String) -> Unit,
  onSearchFilterChange: (SearchFilter) -> Unit,
  onClearSearch: () -> Unit,
  onToggleCategoryExpanded: (Long) -> Unit,
  onOpenCategory: (Long) -> Unit,
  onOpenNote: (String) -> Unit,
  onOpenNoteMetadata: (NoteItem) -> Unit,
  onRequestDeleteNote: (NoteItem) -> Unit,
  onToggleNotePin: (NoteItem) -> Unit,
  onLockHideNote: (NoteItem) -> Unit = {},
  onRequestCreateSubcategory: (parentId: Long) -> Unit,
  onRequestEditCategory: (CategoryItem) -> Unit,
  onRequestMoveCategory: (CategoryItem) -> Unit,
  onRequestDeleteCategory: (CategoryItem) -> Unit,
  onToggleCategoryPin: (CategoryItem) -> Unit,
  onLockHideCategory: (CategoryItem) -> Unit = {},
  onReorderPinned: (PinnedEntry, Int) -> Unit,
  onQuickInkSketch: () -> Unit,
  onQuickAiNote: () -> Unit,
  onQuickNewCategory: () -> Unit,
  onQuickTextNote: () -> Unit,
  onOpenStickyNotes: () -> Unit = {},
  onOpenRecycleBin: () -> Unit = {},
  onRemoveCustomTag: (String) -> Unit = {},
  onCloudSyncClick: () -> Unit,
  onProfileClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val visuals = LocalNoteAiVisuals.current
  val focusManager = LocalFocusManager.current
  val isSearchingOrFiltering =
    uiState.searchQuery.isNotBlank() || uiState.searchFilter != SearchFilter.ALL

  var showFilterMenu by remember { mutableStateOf(false) }
  var pendingDeleteTag by remember { mutableStateOf<String?>(null) }
  val parentTitleById = remember(uiState.notes) {
    uiState.notes.associate { it.id to it.title.ifBlank { "Untitled" } }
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
    LazyColumn(
      modifier = Modifier.fillMaxSize().widthIn(max = 840.dp),
      contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 112.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // 1. Modern Header: Brand + glowing sparkle badge (left), Cloud Sync + Account glass circles (right)
      item(key = "home_header") {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground,
              )
              SparkleBrandBadge()
            }
            Text(
              text = stringResource(R.string.home_subtitle),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }

          Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            // Circular Cloud Sync button
            GlassSurfaceCard(
              modifier = Modifier.testTag("home_cloud_sync_button"),
              shape = CircleShape,
              elevation = 4.dp,
              onClick = onCloudSyncClick,
            ) {
              Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center,
              ) {
                when {
                  driveSyncStatus.isSyncing || driveSyncStatus.isRestoring -> {
                    CircularProgressIndicator(
                      modifier = Modifier.size(19.dp),
                      strokeWidth = 2.dp,
                      color = Color(0xFF22D3EE),
                    )
                  }
                  driveSyncStatus.isConnected -> {
                    Icon(
                      imageVector = Icons.Outlined.CloudDone,
                      contentDescription = "Google Drive synced",
                      tint = visuals.syncedFg,
                      modifier = Modifier.size(21.dp),
                    )
                  }
                  else -> {
                    Icon(
                      imageVector = Icons.Outlined.CloudQueue,
                      contentDescription = "Connect Google Drive",
                      tint = if (visuals.isDark) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(21.dp),
                    )
                  }
                }
              }
            }

            // Circular Profile / Account button
            GlassSurfaceCard(
              modifier = Modifier.testTag("home_profile_account_button"),
              shape = CircleShape,
              elevation = 4.dp,
              onClick = onProfileClick,
            ) {
              Box(
                modifier = Modifier.size(48.dp),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Outlined.PersonOutline,
                  contentDescription = "Account and settings",
                  tint = if (visuals.isDark) Color(0xFFC4B5FD) else MaterialTheme.colorScheme.primary,
                  modifier = Modifier.size(22.dp),
                )
              }
            }
          }
        }
      }

      // 2. Dark Glass Search Bar + Separate Rounded Square Filter Button + Glowing Filter Chips
      item(key = "home_search") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            GlassSurfaceCard(
              modifier = Modifier.weight(1f),
              shape = RoundedCornerShape(18.dp),
              elevated = true,
              elevation = 5.dp,
            ) {
              OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                  Text(
                    text = stringResource(R.string.home_search_hint),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                },
                leadingIcon = {
                  Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = if (visuals.isDark) Color(0xFF38BDF8) else MaterialTheme.colorScheme.primary,
                  )
                },
                trailingIcon = {
                  if (uiState.searchQuery.isNotEmpty()) {
                    IconButton(
                      onClick = {
                        onClearSearch()
                        focusManager.clearFocus()
                      },
                    ) {
                      Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Clear search",
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors =
                  OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedBorderColor =
                      if (visuals.isDark) Color(0xFF38BDF8).copy(alpha = 0.55f)
                      else MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                  ),
                modifier = Modifier.fillMaxWidth().testTag("home_search_input"),
              )
            }

            // Separate rounded square Filter button
            Box {
              val isFiltered = uiState.searchFilter != SearchFilter.ALL
              Surface(
                modifier =
                  Modifier
                    .size(54.dp)
                    .then(
                      if (isFiltered) {
                        Modifier.shadow(
                          elevation = 10.dp,
                          shape = RoundedCornerShape(16.dp),
                          ambientColor = Color(0xFF22D3EE).copy(alpha = 0.45f),
                          spotColor = Color(0xFF8B5CF6).copy(alpha = 0.45f),
                        )
                      } else Modifier
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { showFilterMenu = true }
                    .testTag("home_filter_square_button"),
                shape = RoundedCornerShape(16.dp),
                color =
                  if (isFiltered && visuals.isDark) Color(0xFF1A2847)
                  else visuals.glassSurfaceElevated,
                border =
                  BorderStroke(
                    width = 1.dp,
                    brush =
                      if (isFiltered) {
                        Brush.linearGradient(listOf(Color(0xFF22D3EE), Color(0xFF8B5CF6)))
                      } else {
                        Brush.verticalGradient(listOf(visuals.glassBorderTop, visuals.glassBorderBottom))
                      },
                  ),
              ) {
                Box(contentAlignment = Alignment.Center) {
                  Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = "Filter results",
                    tint =
                      if (isFiltered) Color(0xFF22D3EE)
                      else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(21.dp),
                  )
                }
              }

              DropdownMenu(
                expanded = showFilterMenu,
                onDismissRequest = { showFilterMenu = false },
              ) {
                SearchFilter.entries.forEach { filter ->
                  DropdownMenuItem(
                    text = { Text(localizedFilterLabel(filter)) },
                    onClick = {
                      onSearchFilterChange(filter)
                      showFilterMenu = false
                    },
                  )
                }
              }
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            SearchFilter.entries.forEach { filter ->
              val selected = uiState.searchFilter == filter
              GlowingFilterPill(
                label = localizedFilterLabel(filter),
                selected = selected,
                onClick = {
                  focusManager.clearFocus()
                  onSearchFilterChange(filter)
                },
                testTag = "filter_chip_${filter.name.lowercase()}",
              )
            }
            GlowingFilterPill(
              label = "${stringResource(R.string.sticky_board_title)} (${uiState.stickyNotes.size})",
              selected = false,
              onClick = {
                focusManager.clearFocus()
                onOpenStickyNotes()
              },
              testTag = "home_quick_sticky_notes",
            )
            if (uiState.trashCount > 0) {
              GlowingFilterPill(
                label = "${stringResource(R.string.trash_title)} (${uiState.trashCount})",
                selected = false,
                onClick = {
                  focusManager.clearFocus()
                  onOpenRecycleBin()
                },
                testTag = "home_quick_recycle_bin",
              )
            }
          }
        }
      }

      if (uiState.searchFilter == SearchFilter.TAGS) {
        item(key = "home_tag_filter_strip") {
          val allTagChoices =
            remember(uiState.customTags, uiState.tags) {
              mergeTagChoices(
                customTags = uiState.customTags,
                existingRoomTags = uiState.tags.map { it.name },
              )
            }
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            allTagChoices.forEach { tagName ->
              val isSelected = uiState.searchQuery.trim().equals(tagName, ignoreCase = true)
              val isCustom = isCustomTagName(tagName, uiState.customTags)
              GlassTagChip(
                label = "#$tagName",
                selected = isSelected,
                isCustom = isCustom,
                onClick = {
                  focusManager.clearFocus()
                  onSearchQueryChange(if (isSelected) "" else tagName)
                },
                onDeleteCustom = if (isCustom) ({ pendingDeleteTag = tagName }) else null,
                modifier = Modifier.testTag("home_tag_pill_${tagName.lowercase()}"),
              )
            }
          }
        }
      }

      if (isSearchingOrFiltering) {
        val matchingCats = uiState.filteredCategories
        val matchingNotes = uiState.filteredNotes

        if (matchingCats.isEmpty() && matchingNotes.isEmpty()) {
          item(key = "search_empty") {
            GlassSurfaceCard(
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(22.dp),
            ) {
              Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Search,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                  modifier = Modifier.size(34.dp),
                )
                Text(
                  text = stringResource(R.string.home_no_search_matches),
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = stringResource(R.string.home_no_search_body),
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center,
                )
              }
            }
          }
        } else {
          if (matchingCats.isNotEmpty()) {
            item(key = "search_cat_header") {
              SectionHeading(title = "${stringResource(R.string.filter_categories)} (${matchingCats.size})")
            }
            items(matchingCats, key = { "scat_${it.id}" }) { cat ->
              FlatCategoryResultRow(
                category = cat,
                onClick = { onOpenCategory(cat.id) },
                onTogglePin = { onToggleCategoryPin(cat) },
              )
            }
          }

          if (matchingNotes.isNotEmpty()) {
            item(key = "search_note_header") {
              SectionHeading(title = "${stringResource(R.string.filter_notes)} (${matchingNotes.size})")
            }
            items(matchingNotes, key = { "snote_${it.id}" }) { note ->
              val parentBreadcrumb =
                if (!note.parentNoteId.isNullOrBlank()) {
                  parentTitleById[note.parentNoteId] ?: "Parent page"
                } else null
              CompactNoteRow(
                note = note,
                parentPageTitle = parentBreadcrumb,
                onOpen = { onOpenNote(note.id) },
                onOpenMetadata = { onOpenNoteMetadata(note) },
                onTogglePin = { onToggleNotePin(note) },
                onLockHide = { onLockHideNote(note) },
                onDelete = { onRequestDeleteNote(note) },
              )
            }
          }
        }
      } else if (uiState.isLoaded && uiState.categories.isEmpty() && uiState.notes.isEmpty()) {
        item(key = "empty_home") {
          EmptyIdeaCard(
            onInkSketchClick = onQuickInkSketch,
            onAiNoteClick = onQuickAiNote,
            onNewCategoryClick = onQuickNewCategory,
            onQuickNoteClick = onQuickTextNote,
          )
        }
      } else {
        // 3. Pinned Horizontal Mini-Notebooks with colored left spine bars
        if (uiState.pinnedEntries.isNotEmpty()) {
          item(key = "pinned_header") {
            SectionHeading(title = stringResource(R.string.home_pinned_section))
          }
          item(key = "pinned_carousel") {
            LazyRow(
              horizontalArrangement = Arrangement.spacedBy(12.dp),
              contentPadding = PaddingValues(end = 6.dp, bottom = 4.dp),
            ) {
              itemsIndexed(uiState.pinnedEntries, key = { _, item -> item.stableKey }) { index, entry ->
                PinnedMiniNotebookCard(
                  entry = entry,
                  canMoveLeft = index > 0,
                  canMoveRight = index < uiState.pinnedEntries.lastIndex,
                  onClick = {
                    when (entry) {
                      is PinnedEntry.CategoryEntry -> onOpenCategory(entry.category.id)
                      is PinnedEntry.NoteEntry -> onOpenNote(entry.note.id)
                    }
                  },
                  onUnpin = {
                    when (entry) {
                      is PinnedEntry.CategoryEntry -> onToggleCategoryPin(entry.category)
                      is PinnedEntry.NoteEntry -> onToggleNotePin(entry.note)
                    }
                  },
                  onMoveLeft = { onReorderPinned(entry, -1) },
                  onMoveRight = { onReorderPinned(entry, 1) },
                  onOpenDetails = {
                    if (entry is PinnedEntry.NoteEntry) onOpenNoteMetadata(entry.note)
                    else if (entry is PinnedEntry.CategoryEntry) onRequestEditCategory(entry.category)
                  },
                )
              }
            }
          }
        }

        // 4. Stylized Nested Category Tree Cards
        item(key = "tree_header") {
          SectionHeading(title = stringResource(R.string.home_categories_section))
        }

        if (uiState.categoryTree.isEmpty()) {
          item(key = "no_categories_hint") {
            GlassSurfaceCard(shape = RoundedCornerShape(18.dp)) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.FolderOpen,
                  contentDescription = null,
                  tint = MaterialTheme.colorScheme.primary,
                )
                Text(
                  text = "Tap + to create nested sections like Study → Physics → Formulas.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
            }
          }
        } else {
          items(uiState.categoryTree, key = { "tree_${it.category.id}" }) { rootNode ->
            CategoryTreeBranch(
              node = rootNode,
              expandedIds = expandedCategoryIds,
              onToggleExpanded = onToggleCategoryExpanded,
              onOpenCategory = onOpenCategory,
              onOpenNote = onOpenNote,
              onAddSubcategory = onRequestCreateSubcategory,
              onEditCategory = onRequestEditCategory,
              onMoveCategory = onRequestMoveCategory,
              onTogglePin = onToggleCategoryPin,
              onLockHideCategory = onLockHideCategory,
              onDeleteCategory = onRequestDeleteCategory,
            )
          }
        }

        // 5. Uncategorized Notes Section
        if (uiState.uncategorizedNotes.isNotEmpty()) {
          item(key = "uncategorized_header") {
            Row(
              modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              SectionHeading(title = stringResource(R.string.home_uncategorized_section))
              Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
              ) {
                Text(
                  text = "${uiState.uncategorizedNotes.size}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                  modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                )
              }
            }
          }
          items(uiState.uncategorizedNotes, key = { "uncat_${it.id}" }) { note ->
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

  pendingDeleteTag?.let { tagToRemove ->
    CustomTagDeleteDialog(
      tagName = tagToRemove,
      onDismiss = { pendingDeleteTag = null },
      onConfirm = {
        onRemoveCustomTag(tagToRemove)
        if (uiState.searchQuery.trim().equals(tagToRemove, ignoreCase = true)) {
          onSearchQueryChange("")
        }
        pendingDeleteTag = null
      },
    )
  }
}

@Composable
private fun localizedFilterLabel(filter: SearchFilter): String =
  when (filter) {
    SearchFilter.ALL -> stringResource(R.string.filter_all)
    SearchFilter.NOTES -> stringResource(R.string.filter_notes)
    SearchFilter.CATEGORIES -> stringResource(R.string.filter_categories)
    SearchFilter.TAGS -> stringResource(R.string.filter_tags)
    SearchFilter.PINNED -> stringResource(R.string.filter_pinned)
  }

@Composable
private fun GlowingFilterPill(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  testTag: String,
) {
  val visuals = LocalNoteAiVisuals.current
  val shape = RoundedCornerShape(50)
  val cyanBlue = Color(0xFF0EA5E9)
  val violet = Color(0xFF7C3AED)

  Surface(
    modifier =
      Modifier
        .then(
          if (selected) {
            Modifier.shadow(
              elevation = 10.dp,
              shape = shape,
              ambientColor = cyanBlue.copy(alpha = 0.55f),
              spotColor = violet.copy(alpha = 0.55f),
            )
          } else {
            Modifier
          }
        )
        .clip(shape)
        .clickable(onClick = onClick)
        .testTag(testTag),
    shape = shape,
    color = Color.Transparent,
    border =
      BorderStroke(
        width = 1.dp,
        brush =
          if (selected) {
            Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFFA78BFA)))
          } else {
            Brush.horizontalGradient(
              listOf(
                visuals.glassBorderTop.copy(alpha = if (visuals.isDark) 0.22f else 0.7f),
                visuals.glassBorderBottom.copy(alpha = if (visuals.isDark) 0.14f else 0.5f),
              )
            )
          },
      ),
  ) {
    Box(
      modifier =
        Modifier
          .then(
            if (selected) {
              Modifier.background(
                Brush.horizontalGradient(listOf(cyanBlue, Color(0xFF4F46E5), violet))
              )
            } else {
              Modifier.background(
                if (visuals.isDark) Color(0xFF131C30).copy(alpha = 0.80f)
                else visuals.glassSurface
              )
            }
          )
          .padding(horizontal = 16.dp, vertical = 10.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        color =
          if (selected) Color.White
          else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun SectionHeading(title: String) {
  Text(
    text = title,
    style = MaterialTheme.typography.titleMedium,
    color = MaterialTheme.colorScheme.onBackground,
  )
}

/**
 * Physical mini-notebook style card with a tactile left spine binding bar,
 * subtle gloss sheen, and crisp drop shadow.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinnedMiniNotebookCard(
  entry: PinnedEntry,
  canMoveLeft: Boolean,
  canMoveRight: Boolean,
  onClick: () -> Unit,
  onUnpin: () -> Unit,
  onMoveLeft: () -> Unit,
  onMoveRight: () -> Unit,
  onOpenDetails: () -> Unit,
) {
  val visuals = LocalNoteAiVisuals.current
  var showMenu by remember { mutableStateOf(false) }
  val accentColor = parseHexColor(entry.accentHex)
  val cardShape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 18.dp, bottomEnd = 18.dp)

  Box {
    Surface(
      modifier =
        Modifier
          .width(140.dp)
          .height(142.dp)
          .shadow(
            elevation = 6.dp,
            shape = cardShape,
            ambientColor = accentColor.copy(alpha = 0.28f),
            spotColor = Color.Black.copy(alpha = if (visuals.isDark) 0.55f else 0.18f),
          )
          .clip(cardShape)
          .combinedClickable(
            onClick = onClick,
            onLongClick = { showMenu = true },
          )
          .testTag("pinned_card_${entry.stableKey}"),
      shape = cardShape,
      color = visuals.glassSurfaceElevated,
      border =
        BorderStroke(
          1.dp,
          Brush.verticalGradient(listOf(visuals.glassBorderTop, visuals.glassBorderBottom)),
        ),
    ) {
      Row(modifier = Modifier.fillMaxSize()) {
        // Tactile physical notebook spine on the left
        Box(
          modifier =
            Modifier
              .width(12.dp)
              .fillMaxHeight()
              .background(
                Brush.verticalGradient(
                  listOf(accentColor, accentColor.copy(alpha = 0.78f))
                )
              )
        ) {
          Box(
            modifier =
              Modifier
                .width(1.5.dp)
                .fillMaxHeight()
                .align(Alignment.CenterEnd)
                .background(Color.White.copy(alpha = 0.26f))
          )
        }

        Column(
          modifier = Modifier.fillMaxSize().padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 10.dp),
          verticalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            when (entry) {
              is PinnedEntry.CategoryEntry ->
                CategoryBadgeIcon(
                  iconKey = entry.category.icon,
                  accentColor = accentColor,
                  boxSize = 34.dp,
                  cornerRadius = 10.dp,
                )
              is PinnedEntry.NoteEntry ->
                Box(
                  modifier =
                    Modifier
                      .size(34.dp)
                      .clip(RoundedCornerShape(10.dp))
                      .background(accentColor.copy(alpha = 0.18f)),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Description,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp),
                  )
                }
            }

            IconButton(onClick = { showMenu = true }) {
              Icon(
                imageVector = Icons.Outlined.MoreVert,
                contentDescription = "Pinned options",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp),
              )
            }
          }

          Column(
            modifier = Modifier.padding(end = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            Text(
              text = entry.title,
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            val subLabel =
              when (entry) {
                is PinnedEntry.CategoryEntry ->
                  "${entry.noteCount} ${if (entry.noteCount == 1) "note" else "notes"}"
                is PinnedEntry.NoteEntry -> if (entry.note.isRichPage) "Page" else entry.note.template.shortLabel
              }
            Text(
              text = subLabel,
              style = MaterialTheme.typography.labelSmall,
              color = accentColor,
              maxLines = 1,
            )
          }
        }
      }
    }

    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
      DropdownMenuItem(
        text = { Text("Details") },
        leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(18.dp)) },
        onClick = {
          showMenu = false
          onOpenDetails()
        },
      )
      if (canMoveLeft) {
        DropdownMenuItem(
          text = { Text("Move left") },
          leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp)) },
          onClick = {
            showMenu = false
            onMoveLeft()
          },
        )
      }
      if (canMoveRight) {
        DropdownMenuItem(
          text = { Text("Move right") },
          leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(18.dp)) },
          onClick = {
            showMenu = false
            onMoveRight()
          },
        )
      }
      DropdownMenuItem(
        text = { Text("Unpin") },
        leadingIcon = { Icon(Icons.Outlined.PushPin, contentDescription = null, modifier = Modifier.size(18.dp)) },
        onClick = {
          showMenu = false
          onUnpin()
        },
      )
    }
  }
}

@Composable
private fun CategoryTreeBranch(
  node: CategoryTreeNode,
  expandedIds: Set<Long>,
  onToggleExpanded: (Long) -> Unit,
  onOpenCategory: (Long) -> Unit,
  onOpenNote: (String) -> Unit,
  onAddSubcategory: (Long) -> Unit,
  onEditCategory: (CategoryItem) -> Unit,
  onMoveCategory: (CategoryItem) -> Unit,
  onTogglePin: (CategoryItem) -> Unit,
  onLockHideCategory: (CategoryItem) -> Unit,
  onDeleteCategory: (CategoryItem) -> Unit,
) {
  val isExpanded = node.category.id in expandedIds
  val hasExpandableContent = node.children.isNotEmpty() || node.directNotes.isNotEmpty()
  val arrowRotation by animateFloatAsState(
    targetValue = if (isExpanded) 90f else 0f,
    label = "tree_chevron",
  )
  val visuals = LocalNoteAiVisuals.current
  val accentColor = parseHexColor(node.category.colorHex)
  val displayAccent = resolveAccentForTheme(accentColor, visuals.isDark)
  var showMenu by remember { mutableStateOf(false) }

  GlassSurfaceCard(
    modifier = Modifier.fillMaxWidth().padding(start = (node.depth * 14).dp),
    shape = RoundedCornerShape(18.dp),
    elevated = node.depth == 0,
    elevation = if (node.depth == 0) 4.dp else 1.dp,
  ) {
    Column {
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .clickable { onOpenCategory(node.category.id) }
            .padding(start = 2.dp, end = 4.dp, top = 5.dp, bottom = 5.dp)
            .testTag("category_row_${node.category.id}"),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = { onToggleExpanded(node.category.id) },
          enabled = hasExpandableContent,
          modifier = Modifier.testTag("expand_category_${node.category.id}"),
        ) {
          if (hasExpandableContent) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
              contentDescription = if (isExpanded) "Collapse" else "Expand",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp).rotate(arrowRotation),
            )
          }
        }

        CategoryBadgeIcon(
          iconKey = node.category.icon,
          accentColor = accentColor,
          boxSize = 38.dp,
          cornerRadius = 11.dp,
        )

        Spacer(modifier = Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Text(
              text = node.category.name,
              style = MaterialTheme.typography.titleSmall,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (node.category.isPinned) {
              Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = "Pinned",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(13.dp),
              )
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(
              shape = RoundedCornerShape(50),
              color = displayAccent.copy(alpha = if (visuals.isDark) 0.22f else 0.14f),
            ) {
              Text(
                text = "${node.totalNoteCount} ${if (node.totalNoteCount == 1) "note" else "notes"}",
                style = MaterialTheme.typography.labelSmall,
                color = displayAccent,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
              )
            }
            if (node.children.isNotEmpty()) {
              Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
              ) {
                Text(
                  text = "${node.children.size} sub",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                )
              }
            }
          }
        }

        Box {
          IconButton(
            onClick = { showMenu = true },
            modifier = Modifier.testTag("category_menu_${node.category.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.MoreVert,
              contentDescription = "Section options",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(20.dp),
            )
          }

          DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            DropdownMenuItem(
              text = { Text(stringResource(R.string.section_add_subsection)) },
              leadingIcon = { Icon(Icons.Outlined.CreateNewFolder, contentDescription = null, modifier = Modifier.size(18.dp)) },
              onClick = {
                showMenu = false
                onAddSubcategory(node.category.id)
              },
            )
            DropdownMenuItem(
              text = { Text("Rename / Color / Icon") },
              leadingIcon = { Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(18.dp)) },
              onClick = {
                showMenu = false
                onEditCategory(node.category)
              },
            )
            DropdownMenuItem(
              text = { Text(if (node.category.isPinned) "Unpin" else "Pin to top") },
              leadingIcon = { Icon(Icons.Outlined.PushPin, contentDescription = null, modifier = Modifier.size(18.dp)) },
              onClick = {
                showMenu = false
                onTogglePin(node.category)
              },
            )
            DropdownMenuItem(
              text = { Text("Move") },
              leadingIcon = { Icon(Icons.Outlined.DriveFileMove, contentDescription = null, modifier = Modifier.size(18.dp)) },
              onClick = {
                showMenu = false
                onMoveCategory(node.category)
              },
            )
            DropdownMenuItem(
              text = { Text(stringResource(R.string.vault_lock_and_hide)) },
              leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp)) },
              onClick = {
                showMenu = false
                onLockHideCategory(node.category)
              },
              modifier = Modifier.testTag("lock_hide_section_${node.category.id}"),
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
                onDeleteCategory(node.category)
              },
            )
          }
        }
      }

      AnimatedVisibility(visible = isExpanded && hasExpandableContent) {
        Column(
          modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 8.dp, bottom = 10.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          node.children.forEach { childNode ->
            CategoryTreeBranch(
              node = childNode,
              expandedIds = expandedIds,
              onToggleExpanded = onToggleExpanded,
              onOpenCategory = onOpenCategory,
              onOpenNote = onOpenNote,
              onAddSubcategory = onAddSubcategory,
              onEditCategory = onEditCategory,
              onMoveCategory = onMoveCategory,
              onTogglePin = onTogglePin,
              onLockHideCategory = onLockHideCategory,
              onDeleteCategory = onDeleteCategory,
            )
          }

          node.directNotes.forEach { note ->
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .padding(start = ((node.depth + 1) * 12).dp)
                  .clip(RoundedCornerShape(12.dp))
                  .clickable { onOpenNote(note.id) }
                  .padding(horizontal = 10.dp, vertical = 9.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Box(
                modifier =
                  Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(parseHexColor(note.coverColor)),
              )
              Text(
                text = note.title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
              )
              Text(
                text = if (note.isRichPage) "Page" else note.template.shortLabel,
                style = MaterialTheme.typography.labelSmall,
                color = if (note.isRichPage) Color(0xFFA78BFA) else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun FlatCategoryResultRow(
  category: CategoryItem,
  onClick: () -> Unit,
  onTogglePin: () -> Unit,
) {
  val accent = parseHexColor(category.colorHex)
  GlassSurfaceCard(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    onClick = onClick,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      CategoryBadgeIcon(iconKey = category.icon, accentColor = accent)
      Text(
        text = category.name,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1f),
      )
      IconButton(onClick = onTogglePin) {
        Icon(
          imageVector = if (category.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
          contentDescription = if (category.isPinned) "Unpin" else "Pin",
          tint =
            if (category.isPinned) MaterialTheme.colorScheme.secondary
            else MaterialTheme.colorScheme.onSurfaceVariant,
          modifier = Modifier.size(18.dp),
        )
      }
    }
  }
}

@Composable
fun CompactNoteRow(
  note: NoteItem,
  onOpen: () -> Unit,
  onOpenMetadata: () -> Unit,
  onTogglePin: () -> Unit,
  onLockHide: () -> Unit = {},
  onDelete: () -> Unit,
  modifier: Modifier = Modifier,
  parentPageTitle: String? = null,
) {
  var showMenu by remember { mutableStateOf(false) }
  val accent = parseHexColor(note.coverColor)
  val checklist = remember(note.checklistJson) {
    NoteContentJsonHelper.parseChecklist(note.checklistJson)
  }
  val bodySnippet = remember(note.bodyText) {
    note.bodyText.trim().replace(Regex("\\s+"), " ")
  }
  val doneCount = remember(checklist) { checklist.count { it.isChecked } }

  GlassSurfaceCard(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    onClick = onOpen,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier =
          Modifier
            .width(6.dp)
            .height(48.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(
              Brush.verticalGradient(listOf(accent, accent.copy(alpha = 0.65f)))
            ),
      )
      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Text(
            text = note.title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          if (note.isLocked) {
            Icon(
              imageVector = Icons.Outlined.Lock,
              contentDescription = stringResource(R.string.action_lock),
              tint = Color(0xFFFFD166),
              modifier = Modifier.size(13.dp),
            )
          }
          if (note.isPinned) {
            Icon(
              imageVector = Icons.Rounded.PushPin,
              contentDescription = "Pinned",
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(13.dp),
            )
          }
        }
        if (checklist.isNotEmpty()) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.CheckBoxOutlineBlank,
              contentDescription = null,
              tint = Color(0xFF38BDF8),
              modifier = Modifier.size(12.dp),
            )
            Text(
              text = stringResource(R.string.checklist_progress, doneCount, checklist.size),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        } else if (bodySnippet.isNotEmpty()) {
          Text(
            text = bodySnippet,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.88f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "${if (note.isRichPage) "Page" else note.template.shortLabel} • ${formatNoteDate(note.updatedAt)}",
            style = MaterialTheme.typography.labelSmall,
            color = if (note.isRichPage) Color(0xFFA78BFA) else MaterialTheme.colorScheme.onSurfaceVariant,
          )
          if (parentPageTitle != null || !note.parentNoteId.isNullOrBlank()) {
            Surface(
              shape = RoundedCornerShape(6.dp),
              color = Color(0xFF8B5CF6).copy(alpha = 0.18f),
              border = BorderStroke(1.dp, Color(0xFF8B5CF6).copy(alpha = 0.4f)),
            ) {
              Text(
                text = if (!parentPageTitle.isNullOrBlank()) "Sub-page • $parentPageTitle" else "Sub-page",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
              )
            }
          }
          if (note.tags.isNotEmpty()) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              Icon(
                imageVector = Icons.Outlined.Tag,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(12.dp),
              )
              Text(
                text = note.tags.take(2).joinToString(", ") { it.name },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      Box {
        IconButton(onClick = { showMenu = true }) {
          Icon(
            imageVector = Icons.Outlined.MoreVert,
            contentDescription = "Note options",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
          )
        }
        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
          DropdownMenuItem(
            text = { Text("Details, Tags & Links") },
            leadingIcon = { Icon(Icons.Outlined.Palette, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = {
              showMenu = false
              onOpenMetadata()
            },
          )
          DropdownMenuItem(
            text = { Text(if (note.isPinned) "Unpin" else "Pin to Home") },
            leadingIcon = { Icon(Icons.Outlined.PushPin, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = {
              showMenu = false
              onTogglePin()
            },
          )
          DropdownMenuItem(
            text = { Text(stringResource(R.string.vault_lock_and_hide)) },
            leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp)) },
            onClick = {
              showMenu = false
              onLockHide()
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
              onDelete()
            },
          )
        }
      }
    }
  }
}

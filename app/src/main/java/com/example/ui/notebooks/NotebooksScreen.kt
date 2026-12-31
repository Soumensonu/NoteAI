package com.example.ui.notebooks

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.PushPin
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.NoteItem
import com.example.data.model.PaperTemplate
import com.example.data.model.StickyNoteColor
import com.example.data.model.StickyNoteItem
import com.example.data.model.TagItem
import com.example.ui.canvas.PaperTemplatePreview
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.formatNoteDate
import com.example.ui.components.parseHexColor
import com.example.ui.home.CompactNoteRow
import com.example.ui.sticky.StickyNotesBoardContent
import com.example.ui.theme.LocalNoteAiVisuals

private val CuratedCoverPalettes =
  listOf(
    Color(0xFF14565E) to Color(0xFF0D3A40), // Deep Teal
    Color(0xFF283E7D) to Color(0xFF192854), // Royal Indigo
    Color(0xFF9C4633) to Color(0xFF6B2D20), // Warm Terracotta
    Color(0xFF2C634C) to Color(0xFF1B4031), // Sage Green
  )

@Composable
fun NotebooksScreen(
  notes: List<NoteItem>,
  tags: List<TagItem>,
  customTags: List<String> = emptyList(),
  stickyNotes: List<StickyNoteItem> = emptyList(),
  trashCount: Int = 0,
  initialShowStickyTab: Boolean = false,
  onOpenNote: (String) -> Unit,
  onOpenNoteMetadata: (NoteItem) -> Unit,
  onTogglePin: (NoteItem) -> Unit,
  onLockHideNote: (NoteItem) -> Unit = {},
  onRequestDeleteNote: (NoteItem) -> Unit,
  onOpenRecycleBin: () -> Unit = {},
  onRemoveCustomTag: (String) -> Unit = {},
  onCreateSticky: (StickyNoteColor) -> Unit = {},
  onSaveSticky: (StickyNoteItem) -> Unit = {},
  onChangeStickyColor: (String, StickyNoteColor) -> Unit = { _, _ -> },
  onToggleStickyPin: (StickyNoteItem) -> Unit = {},
  onToggleStickyWidgetPin: (StickyNoteItem) -> Unit = {},
  onMoveSticky: (Int, Int) -> Unit = { _, _ -> },
  onSetStickyReminder: (StickyNoteItem, Long?) -> Unit = { _, _ -> },
  onLockHideSticky: (StickyNoteItem) -> Unit = {},
  onDeleteStickyToTrash: (StickyNoteItem) -> Unit = {},
  initialEditStickyId: String? = null,
  onInitialEditConsumed: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val visuals = LocalNoteAiVisuals.current
  var showStickyTab by remember(initialShowStickyTab) { mutableStateOf(initialShowStickyTab) }
  var isGridView by remember { mutableStateOf(true) }
  var selectedTemplate by remember { mutableStateOf<PaperTemplate?>(null) }
  var selectedTagName by remember { mutableStateOf<String?>(null) }
  var pendingDeleteTag by remember { mutableStateOf<String?>(null) }

  val mergedTagNames =
    remember(customTags, tags) {
      com.example.ui.components.mergeTagChoices(
        customTags = customTags,
        existingRoomTags = tags.map { it.name },
      )
    }

  val topLevelNotes = remember(notes) {
    notes.filter { it.parentNoteId.isNullOrBlank() }
  }
  val filteredNotes = remember(topLevelNotes, selectedTemplate, selectedTagName) {
    topLevelNotes.filter { note ->
      val templateOk = selectedTemplate == null || note.template == selectedTemplate
      val tagOk =
        selectedTagName == null ||
          note.tags.any { it.name.equals(selectedTagName, ignoreCase = true) }
      templateOk && tagOk
    }
  }

  Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(modifier = Modifier.fillMaxSize().widthIn(max = 840.dp)) {
      // Header + Glass Layout Toggle
      Row(
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 14.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Text(
            text = if (showStickyTab) stringResource(R.string.sticky_board_title) else stringResource(R.string.nav_notebooks),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
          )
          Text(
            text =
              if (showStickyTab) "${stickyNotes.size} sticky notes"
              else "${filteredNotes.size} of ${topLevelNotes.size} notebooks",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          GlassSurfaceCard(
            shape = RoundedCornerShape(14.dp),
            elevation = 3.dp,
            modifier = Modifier.testTag("notebooks_trash_button"),
            onClick = onOpenRecycleBin,
          ) {
            Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
              Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = stringResource(R.string.trash_title),
                tint = if (trashCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
          if (!showStickyTab) {
            GlassSurfaceCard(
              shape = RoundedCornerShape(14.dp),
              elevation = 3.dp,
              modifier = Modifier.testTag("notebooks_layout_toggle"),
              onClick = { isGridView = !isGridView },
            ) {
              Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                Icon(
                  imageVector = if (isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Outlined.GridView,
                  contentDescription = if (isGridView) "Switch to list view" else "Switch to grid view",
                  tint = MaterialTheme.colorScheme.primary,
                )
              }
            }
          }
        }
      }

      // Segmented toggle: Notebooks | Sticky Notes
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        CoverFilterPill(
          label = stringResource(R.string.nav_notebooks),
          selected = !showStickyTab,
          onClick = { showStickyTab = false },
        )
        CoverFilterPill(
          label = "${stringResource(R.string.sticky_board_title)} (${stickyNotes.size})",
          selected = showStickyTab,
          onClick = { showStickyTab = true },
        )
      }

      if (showStickyTab) {
        StickyNotesBoardContent(
          stickyNotes = stickyNotes,
          onCreateSticky = onCreateSticky,
          onSaveSticky = onSaveSticky,
          onChangeColor = onChangeStickyColor,
          onTogglePin = onToggleStickyPin,
          onToggleWidgetPin = onToggleStickyWidgetPin,
          onMoveSticky = onMoveSticky,
          onSetReminder = onSetStickyReminder,
          onLockHideSticky = onLockHideSticky,
          onDeleteToTrash = onDeleteStickyToTrash,
          initialEditStickyId = initialEditStickyId,
          onInitialEditConsumed = onInitialEditConsumed,
          modifier = Modifier.fillMaxSize().weight(1f),
        )
      } else {

      // Template & Tag Glowing Filter Pills
      Row(
        modifier =
          Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        CoverFilterPill(
          label = stringResource(R.string.filter_all),
          selected = selectedTemplate == null && selectedTagName == null,
          onClick = {
            selectedTemplate = null
            selectedTagName = null
          },
        )
        PaperTemplate.entries.forEach { template ->
          CoverFilterPill(
            label = template.displayName,
            selected = selectedTemplate == template,
            onClick = {
              selectedTemplate = if (selectedTemplate == template) null else template
            },
          )
        }
        mergedTagNames.forEach { tagName ->
          val isCustom = com.example.ui.components.isCustomTagName(tagName, customTags)
          val isSelected = selectedTagName?.equals(tagName, ignoreCase = true) == true
          com.example.ui.components.GlassTagChip(
            label = "#$tagName",
            selected = isSelected,
            isCustom = isCustom,
            onClick = {
              selectedTagName = if (isSelected) null else tagName
            },
            onDeleteCustom = if (isCustom) ({ pendingDeleteTag = tagName }) else null,
            modifier = Modifier.testTag("notebooks_tag_pill_${tagName.lowercase()}"),
          )
        }
      }

      if (filteredNotes.isEmpty()) {
        Box(
          modifier = Modifier.fillMaxSize().padding(24.dp),
          contentAlignment = Alignment.Center,
        ) {
          GlassSurfaceCard(shape = RoundedCornerShape(22.dp)) {
            Text(
              text =
                when {
                  notes.isEmpty() -> "No notebooks yet. Tap + to create your first cover."
                  selectedTagName != null -> stringResource(R.string.tag_empty_filter, selectedTagName.orEmpty())
                  else -> "No notebooks match the selected filters."
                },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
            )
          }
        }
      } else if (isGridView) {
        LazyVerticalGrid(
          columns = GridCells.Fixed(2),
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 108.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          verticalArrangement = Arrangement.spacedBy(14.dp),
          modifier = Modifier.fillMaxSize().testTag("notebooks_grid"),
        ) {
          itemsIndexed(filteredNotes, key = { _, it -> it.id }) { index, note ->
            val palette = CuratedCoverPalettes[index % CuratedCoverPalettes.size]
            val baseCover = parseHexColor(note.coverColor)
            val coverTop = if (index % 4 == 0) palette.first else baseCover
            val coverBottom =
              if (index % 4 == 0) palette.second
              else Color(
                red = (baseCover.red * 0.72f).coerceIn(0f, 1f),
                green = (baseCover.green * 0.72f).coerceIn(0f, 1f),
                blue = (baseCover.blue * 0.72f).coerceIn(0f, 1f),
                alpha = 1f,
              )

            TexturedNotebookCoverCard(
              note = note,
              coverTop = coverTop,
              coverBottom = coverBottom,
              isDark = visuals.isDark,
              onOpen = { onOpenNote(note.id) },
              onOpenMetadata = { onOpenNoteMetadata(note) },
              onTogglePin = { onTogglePin(note) },
              onLockHide = { onLockHideNote(note) },
              onDelete = { onRequestDeleteNote(note) },
            )
          }
        }
      } else {
        LazyColumn(
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 108.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxSize().testTag("notebooks_list"),
        ) {
          items(filteredNotes, key = { it.id }) { note ->
            CompactNoteRow(
              note = note,
              onOpen = { onOpenNote(note.id) },
              onOpenMetadata = { onOpenNoteMetadata(note) },
              onTogglePin = { onTogglePin(note) },
              onLockHide = { onLockHideNote(note) },
              onDelete = { onRequestDeleteNote(note) },
            )
          }
        }
      }
      }
    }
  }

  pendingDeleteTag?.let { tagToRemove ->
    com.example.ui.components.CustomTagDeleteDialog(
      tagName = tagToRemove,
      onDismiss = { pendingDeleteTag = null },
      onConfirm = {
        onRemoveCustomTag(tagToRemove)
        if (selectedTagName?.equals(tagToRemove, ignoreCase = true) == true) {
          selectedTagName = null
        }
        pendingDeleteTag = null
      },
    )
  }
}

@Composable
private fun CoverFilterPill(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val visuals = LocalNoteAiVisuals.current
  val shape = RoundedCornerShape(50)
  Surface(
    modifier =
      Modifier
        .then(
          if (selected) {
            Modifier.shadow(6.dp, shape, ambientColor = visuals.activeChipGlow, spotColor = visuals.activeChipGlow)
          } else Modifier
        )
        .clip(shape)
        .clickable(onClick = onClick),
    shape = shape,
    color = if (selected) MaterialTheme.colorScheme.primary else visuals.glassSurface,
    border = BorderStroke(1.dp, if (selected) Color.White.copy(alpha = 0.25f) else visuals.glassBorderTop),
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
    )
  }
}

@Composable
private fun TexturedNotebookCoverCard(
  note: NoteItem,
  coverTop: Color,
  coverBottom: Color,
  isDark: Boolean,
  onOpen: () -> Unit,
  onOpenMetadata: () -> Unit,
  onTogglePin: () -> Unit,
  onLockHide: () -> Unit,
  onDelete: () -> Unit,
) {
  var showMenu by remember { mutableStateOf(false) }
  val cardShape = RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 20.dp, bottomEnd = 20.dp)

  Surface(
    modifier =
      Modifier
        .fillMaxWidth()
        .height(216.dp)
        .shadow(
          elevation = 8.dp,
          shape = cardShape,
          ambientColor = coverTop.copy(alpha = 0.35f),
          spotColor = Color.Black.copy(alpha = if (isDark) 0.58f else 0.22f),
        )
        .clip(cardShape)
        .clickable(onClick = onOpen),
    shape = cardShape,
    color = coverTop,
    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.20f)),
  ) {
    Row(modifier = Modifier.fillMaxSize()) {
      // Tactile stitched spine strip
      Box(
        modifier =
          Modifier
            .width(15.dp)
            .fillMaxHeight()
            .background(
              Brush.verticalGradient(
                listOf(
                  Color.Black.copy(alpha = 0.26f),
                  Color.Black.copy(alpha = 0.38f),
                )
              )
            )
      ) {
        Box(
          modifier =
            Modifier
              .width(1.dp)
              .fillMaxHeight()
              .align(Alignment.CenterEnd)
              .background(Color.White.copy(alpha = 0.28f))
        )
      }

      // Main cover surface with subtle editorial sheen
      Box(
        modifier =
          Modifier
            .weight(1f)
            .fillMaxHeight()
            .background(
              Brush.verticalGradient(listOf(coverTop, coverBottom))
            )
      ) {
        Column(
          modifier = Modifier.fillMaxSize().padding(start = 10.dp, end = 8.dp, top = 10.dp, bottom = 8.dp),
          verticalArrangement = Arrangement.SpaceBetween,
        ) {
          // Miniature paper preview window inside the cover
          Box(
            modifier =
              Modifier
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(10.dp))
          ) {
            PaperTemplatePreview(
              template = note.template,
              cornerRadius = 10.dp,
              borderColor = Color.White.copy(alpha = 0.35f),
              modifier = Modifier.fillMaxSize(),
            )
            Surface(
              shape = RoundedCornerShape(50),
              color = if (note.isRichPage) Color(0xFF6D28D9).copy(alpha = 0.85f) else Color.Black.copy(alpha = 0.62f),
              modifier = Modifier.align(Alignment.BottomStart).padding(6.dp),
            ) {
              Text(
                text = if (note.isRichPage) "Page" else note.template.shortLabel,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
              )
            }
            if (note.isLocked) {
              Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.65f),
                modifier = Modifier.align(Alignment.TopStart).padding(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Outlined.Lock,
                  contentDescription = stringResource(R.string.action_lock),
                  tint = Color(0xFFFFD166),
                  modifier = Modifier.padding(4.dp).size(12.dp),
                )
              }
            }
            if (note.isPinned) {
              Surface(
                shape = RoundedCornerShape(50),
                color = Color(0xFFE8B056),
                modifier = Modifier.align(Alignment.TopEnd).padding(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.PushPin,
                  contentDescription = "Pinned",
                  tint = Color(0xFF2E1E04),
                  modifier = Modifier.padding(4.dp).size(12.dp),
                )
              }
            }
          }

          Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
              text = note.title,
              style = MaterialTheme.typography.titleSmall,
              color = Color.White,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Surface(
                shape = RoundedCornerShape(50),
                color = Color.White.copy(alpha = 0.16f),
              ) {
                Text(
                  text = formatNoteDate(note.updatedAt),
                  style = MaterialTheme.typography.labelSmall,
                  color = Color.White.copy(alpha = 0.92f),
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
              }
              Box {
                IconButton(onClick = { showMenu = true }) {
                  Icon(
                    imageVector = Icons.Outlined.MoreVert,
                    contentDescription = "Options",
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(18.dp),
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
                    text = { Text(if (note.isPinned) "Unpin" else "Pin") },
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
                    modifier = Modifier.testTag("lock_hide_note_${note.id}"),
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
      }
    }
  }
}

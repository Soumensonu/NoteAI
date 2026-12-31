package com.example.ui.sticky

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.media.ShareableContent
import com.example.data.model.ChecklistItem
import com.example.data.model.NoteContentJsonHelper
import com.example.data.model.StickyNoteColor
import com.example.data.model.StickyNoteItem
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.NoteAiAmbientBackground
import com.example.ui.components.ReminderPickerDialog
import com.example.ui.components.ShareExportSheet
import com.example.ui.theme.LocalNoteAiVisuals
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StickyNotesBoardContent(
  stickyNotes: List<StickyNoteItem>,
  onCreateSticky: (StickyNoteColor) -> Unit,
  onSaveSticky: (StickyNoteItem) -> Unit,
  onChangeColor: (String, StickyNoteColor) -> Unit,
  onTogglePin: (StickyNoteItem) -> Unit,
  onToggleWidgetPin: (StickyNoteItem) -> Unit,
  onMoveSticky: (fromIndex: Int, toIndex: Int) -> Unit,
  onSetReminder: (StickyNoteItem, Long?) -> Unit,
  onLockHideSticky: (StickyNoteItem) -> Unit = {},
  onDeleteToTrash: (StickyNoteItem) -> Unit,
  initialEditStickyId: String? = null,
  onInitialEditConsumed: () -> Unit = {},
  modifier: Modifier = Modifier,
) {
  val visuals = LocalNoteAiVisuals.current
  var filterColor by remember { mutableStateOf<StickyNoteColor?>(null) }
  var editingSticky by remember { mutableStateOf<StickyNoteItem?>(null) }
  var reminderTarget by remember { mutableStateOf<StickyNoteItem?>(null) }

  // Open deep-linked or newly created sticky note cleanly once present in state
  LaunchedEffect(initialEditStickyId, stickyNotes) {
    if (initialEditStickyId != null) {
      stickyNotes.firstOrNull { it.id == initialEditStickyId }?.let { found ->
        editingSticky = found
        onInitialEditConsumed()
      }
    }
  }

  val displayed = remember(stickyNotes, filterColor) {
    if (filterColor == null) stickyNotes
    else stickyNotes.filter { it.color == filterColor }
  }

  Column(modifier = modifier.fillMaxSize()) {
    // Quick color creation strip
    Row(
      modifier =
        Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState())
          .padding(horizontal = 16.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      FilterChip(
        selected = filterColor == null,
        onClick = { filterColor = null },
        label = { Text(stringResource(R.string.filter_all)) },
      )
      StickyNoteColor.entries.forEach { color ->
        val swatch = Color(color.accentHex)
        val isSelected = filterColor == color
        Surface(
          modifier =
            Modifier
              .clip(RoundedCornerShape(50))
              .clickable {
                filterColor = if (isSelected) null else color
              }
              .testTag("sticky_filter_${color.name.lowercase()}"),
          shape = RoundedCornerShape(50),
          color = swatch.copy(alpha = if (isSelected) 0.34f else if (visuals.isDark) 0.14f else 0.24f),
          border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = swatch.copy(alpha = if (isSelected) 0.9f else 0.4f),
          ),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(swatch))
            Text(
              text = color.displayName,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }

    // One-tap Quick Add bar
    GlassSurfaceCard(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 4.dp)
          .testTag("sticky_quick_add_bar"),
      shape = RoundedCornerShape(18.dp),
      elevated = true,
      onClick = { onCreateSticky(filterColor ?: StickyNoteColor.YELLOW) },
    ) {
      Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f),
        ) {
          Box(
            modifier =
              Modifier
                .size(30.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF0EA5E9), Color(0xFF7C3AED)))),
            contentAlignment = Alignment.Center,
          ) {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = stringResource(R.string.sticky_new),
              tint = Color.White,
              modifier = Modifier.size(18.dp),
            )
          }
          Text(
            text = stringResource(R.string.sticky_quick_add_hint),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(0.dp)) {
          StickyNoteColor.entries.take(4).forEach { color ->
            Box(
              modifier =
                Modifier
                  .minimumInteractiveComponentSize()
                  .clip(CircleShape)
                  .clickable { onCreateSticky(color) },
              contentAlignment = Alignment.Center,
            ) {
              Box(
                modifier =
                  Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color(color.accentHex))
                    .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape),
              )
            }
          }
        }
      }
    }

    if (stickyNotes.isEmpty()) {
      // Redesigned dark glassmorphic empty state with glowing Canvas illustration
      Box(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
      ) {
        StickyEmptyStateCard(
          isDark = visuals.isDark,
          onCreateClick = { onCreateSticky(StickyNoteColor.YELLOW) },
        )
      }
    } else if (displayed.isEmpty()) {
      // Color filter returned zero matches (distinct from truly empty board)
      Box(
        modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center,
      ) {
        GlassSurfaceCard(
          shape = RoundedCornerShape(24.dp),
          elevated = true,
          modifier = Modifier.fillMaxWidth().widthIn(max = 380.dp),
        ) {
          Column(
            modifier = Modifier.fillMaxWidth().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              text = stringResource(R.string.sticky_filter_empty_title),
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
              textAlign = TextAlign.Center,
            )
            Text(
              text = stringResource(R.string.sticky_filter_empty_body),
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              TextButton(onClick = { filterColor = null }) {
                Text(stringResource(R.string.sticky_show_all))
              }
              Button(
                onClick = { onCreateSticky(filterColor ?: StickyNoteColor.YELLOW) },
                shape = RoundedCornerShape(14.dp),
              ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(4.dp))
                Text(stringResource(R.string.sticky_new))
              }
            }
          }
        }
      }
    } else {
      LazyVerticalStaggeredGrid(
        columns = StaggeredGridCells.Fixed(2),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 112.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalItemSpacing = 12.dp,
        modifier = Modifier.fillMaxSize().testTag("sticky_notes_grid"),
      ) {
        itemsIndexed(displayed, key = { _, it -> it.id }) { index, item ->
          StickyNoteCard(
            item = item,
            isDark = visuals.isDark,
            canMoveLeft = filterColor == null && index > 0,
            canMoveRight = filterColor == null && index < displayed.lastIndex,
            onClick = { editingSticky = item },
            onTogglePin = { onTogglePin(item) },
            onToggleWidgetPin = { onToggleWidgetPin(item) },
            onCycleColor = {
              val nextIdx = (StickyNoteColor.entries.indexOf(item.color) + 1) % StickyNoteColor.entries.size
              onChangeColor(item.id, StickyNoteColor.entries[nextIdx])
            },
            onMoveLeft = { onMoveSticky(index, index - 1) },
            onMoveRight = { onMoveSticky(index, index + 1) },
            onLockHide = { onLockHideSticky(item) },
            onToggleChecklistItem = { checkId ->
              val current = NoteContentJsonHelper.parseChecklist(item.checklistJson)
              val updated = current.map {
                if (it.id == checkId) it.copy(isChecked = !it.isChecked) else it
              }
              onSaveSticky(item.copy(checklistJson = NoteContentJsonHelper.encodeChecklist(updated)))
            },
          )
        }
      }
    }
  }

  editingSticky?.let { target ->
    StickyNoteEditorDialog(
      item = target,
      onDismiss = { editingSticky = null },
      onSave = { updated ->
        onSaveSticky(updated)
        editingSticky = null
      },
      onRequestReminder = {
        reminderTarget = target
      },
      onLockHide = {
        onLockHideSticky(target)
        editingSticky = null
      },
      onDelete = {
        onDeleteToTrash(target)
        editingSticky = null
      },
    )
  }

  reminderTarget?.let { target ->
    ReminderPickerDialog(
      title = target.title.ifBlank { stringResource(R.string.sticky_untitled) },
      currentReminderAt = target.reminderAt,
      onDismiss = { reminderTarget = null },
      onSave = { ts ->
        onSetReminder(target, ts)
        editingSticky = editingSticky?.takeIf { it.id == target.id }?.copy(reminderAt = ts)
      },
    )
  }
}

@Composable
private fun StickyNoteCard(
  item: StickyNoteItem,
  isDark: Boolean,
  canMoveLeft: Boolean,
  canMoveRight: Boolean,
  onClick: () -> Unit,
  onTogglePin: () -> Unit,
  onToggleWidgetPin: () -> Unit,
  onCycleColor: () -> Unit,
  onMoveLeft: () -> Unit,
  onMoveRight: () -> Unit,
  onLockHide: () -> Unit,
  onToggleChecklistItem: (String) -> Unit,
) {
  val rawTint = Color(if (isDark) item.color.darkHex else item.color.lightHex)
  val accent = Color(item.color.accentHex)
  // Solid opaque dark-tinted glass base so underlying screens never bleed through
  val cardFill =
    if (isDark) lerp(Color(0xFF0E1629), rawTint, 0.55f)
    else lerp(Color.White, rawTint, 0.72f)
  val contentColor = if (isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
  val mutedColor = if (isDark) Color(0xFFCBD5E1) else Color(0xFF475569)
  val checklist = remember(item.checklistJson) { NoteContentJsonHelper.parseChecklist(item.checklistJson) }
  val reminderFmt = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }
  val shape = RoundedCornerShape(20.dp)

  Surface(
    modifier =
      Modifier
        .fillMaxWidth()
        .shadow(
          elevation = if (isDark) 10.dp else 4.dp,
          shape = shape,
          ambientColor = accent.copy(alpha = 0.30f),
          spotColor = Color.Black.copy(alpha = if (isDark) 0.55f else 0.18f),
        )
        .clip(shape)
        .clickable(onClick = onClick)
        .testTag("sticky_card_${item.id}"),
    shape = shape,
    color = cardFill,
    border =
      BorderStroke(
        width = 1.dp,
        brush =
          Brush.linearGradient(
            colors =
              listOf(
                accent.copy(alpha = if (isDark) 0.65f else 0.72f),
                if (isDark) Color.White.copy(alpha = 0.12f) else accent.copy(alpha = 0.30f),
              )
          ),
      ),
  ) {
    Column(
      modifier = Modifier.fillMaxWidth().padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      // Top accent strip + pin & widget icons
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Box(
          modifier =
            Modifier
              .size(width = 28.dp, height = 5.dp)
              .clip(RoundedCornerShape(50))
              .background(accent)
              .clickable(onClick = onCycleColor),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(
            onClick = onToggleWidgetPin,
            modifier = Modifier.testTag("sticky_widget_btn_${item.id}"),
          ) {
            Icon(
              imageVector = if (item.isWidgetPinned) Icons.Rounded.Widgets else Icons.Outlined.Widgets,
              contentDescription = stringResource(R.string.sticky_pin_widget),
              tint = if (item.isWidgetPinned) accent else mutedColor,
              modifier = Modifier.size(17.dp),
            )
          }
          IconButton(
            onClick = onLockHide,
            modifier = Modifier.testTag("sticky_lock_btn_${item.id}"),
          ) {
            Icon(
              imageVector = Icons.Outlined.Lock,
              contentDescription = stringResource(R.string.vault_lock_and_hide),
              tint = mutedColor,
              modifier = Modifier.size(16.dp),
            )
          }
          IconButton(
            onClick = onTogglePin,
            modifier = Modifier.testTag("sticky_pin_btn_${item.id}"),
          ) {
            Icon(
              imageVector = if (item.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
              contentDescription = stringResource(R.string.action_pin),
              tint = if (item.isPinned) accent else mutedColor,
              modifier = Modifier.size(17.dp),
            )
          }
        }
      }

      if (item.title.isNotBlank()) {
        Text(
          text = item.title,
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
          color = contentColor,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (item.content.isNotBlank()) {
        Text(
          text = item.content,
          style = MaterialTheme.typography.bodySmall,
          color = mutedColor,
          maxLines = 7,
          overflow = TextOverflow.Ellipsis,
        )
      }

      if (item.title.isBlank() && item.content.isBlank() && checklist.isEmpty()) {
        Text(
          text = stringResource(R.string.sticky_blank_placeholder),
          style = MaterialTheme.typography.bodySmall,
          fontStyle = FontStyle.Italic,
          color = mutedColor.copy(alpha = 0.72f),
          maxLines = 2,
        )
      }

      if (checklist.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
          checklist.take(5).forEach { ci ->
            Row(
              modifier =
                Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(6.dp))
                  .clickable { onToggleChecklistItem(ci.id) }
                  .padding(vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = if (ci.isChecked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                contentDescription = null,
                tint = if (ci.isChecked) accent else mutedColor,
                modifier = Modifier.size(15.dp),
              )
              Text(
                text = ci.text,
                style = MaterialTheme.typography.bodySmall,
                color = if (ci.isChecked) mutedColor.copy(alpha = 0.65f) else contentColor,
                textDecoration = if (ci.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      if (item.reminderAt != null) {
        Surface(
          shape = RoundedCornerShape(50),
          color = accent.copy(alpha = 0.20f),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(Icons.Outlined.Alarm, contentDescription = null, tint = accent, modifier = Modifier.size(12.dp))
            Text(
              text = reminderFmt.format(Date(item.reminderAt)),
              style = MaterialTheme.typography.labelSmall,
              color = contentColor,
            )
          }
        }
      }

      // Quick reorder row + instant color dot tap
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row {
          if (canMoveLeft) {
            IconButton(onClick = onMoveLeft) {
              Icon(
                Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Move earlier",
                tint = mutedColor,
                modifier = Modifier.size(15.dp),
              )
            }
          }
          if (canMoveRight) {
            IconButton(onClick = onMoveRight) {
              Icon(
                Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Move later",
                tint = mutedColor,
                modifier = Modifier.size(15.dp),
              )
            }
          }
        }
        Box(
          modifier =
            Modifier
              .minimumInteractiveComponentSize()
              .clip(CircleShape)
              .clickable(onClick = onCycleColor),
          contentAlignment = Alignment.Center,
        ) {
          Box(
            modifier =
              Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(accent),
          )
        }
      }
    }
  }
}

@Composable
fun StickyNoteEditorDialog(
  item: StickyNoteItem,
  onDismiss: () -> Unit,
  onSave: (StickyNoteItem) -> Unit,
  onRequestReminder: () -> Unit,
  onLockHide: () -> Unit = {},
  onDelete: () -> Unit,
) {
  var title by remember(item.id) { mutableStateOf(item.title) }
  var content by remember(item.id) { mutableStateOf(item.content) }
  var selectedColor by remember(item.id) { mutableStateOf(item.color) }
  var isPinned by remember(item.id) { mutableStateOf(item.isPinned) }
  var isWidgetPinned by remember(item.id) { mutableStateOf(item.isWidgetPinned) }
  var checklist by remember(item.id) {
    mutableStateOf(NoteContentJsonHelper.parseChecklist(item.checklistJson))
  }
  var newCheckText by remember { mutableStateOf("") }
  var showShareSheet by remember { mutableStateOf(false) }

  val visuals = LocalNoteAiVisuals.current
  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(26.dp),
    containerColor = if (visuals.isDark) Color(0xFF0E172B) else MaterialTheme.colorScheme.surface,
    title = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = stringResource(R.string.sticky_edit_title),
          style = MaterialTheme.typography.headlineSmall,
        )
        Row {
          IconButton(
            onClick = { showShareSheet = true },
            modifier = Modifier.testTag("sticky_editor_share_button"),
          ) {
            Icon(
              Icons.Outlined.Share,
              contentDescription = "Share & Export",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(onClick = onLockHide) {
            Icon(
              Icons.Outlined.Lock,
              contentDescription = stringResource(R.string.vault_lock_and_hide),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(onClick = onRequestReminder) {
            Icon(
              Icons.Outlined.Alarm,
              contentDescription = stringResource(R.string.reminder_set_title),
              tint = if (item.reminderAt != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          IconButton(onClick = onDelete) {
            Icon(
              Icons.Outlined.DeleteOutline,
              contentDescription = stringResource(R.string.action_delete),
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        // Color palette selector
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          StickyNoteColor.entries.forEach { color ->
            val swatch = Color(color.accentHex)
            val selected = selectedColor == color
            Box(
              modifier =
                Modifier
                  .minimumInteractiveComponentSize()
                  .clip(CircleShape)
                  .clickable { selectedColor = color },
              contentAlignment = Alignment.Center,
            ) {
              Box(
                modifier =
                  Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(swatch)
                    .border(
                      width = if (selected) 2.5.dp else 1.dp,
                      color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                      shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
              ) {
                if (selected) {
                  Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                }
              }
            }
          }
        }

        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text(stringResource(R.string.create_note_label)) },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("sticky_editor_title"),
        )

        OutlinedTextField(
          value = content,
          onValueChange = { content = it },
          label = { Text(stringResource(R.string.sticky_body_label)) },
          minLines = 3,
          maxLines = 7,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("sticky_editor_content"),
        )

        // Interactive checklist inside sticky note
        Text(
          text = stringResource(R.string.checklist_title),
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        checklist.forEach { ci ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Checkbox(
              checked = ci.isChecked,
              onCheckedChange = { checked ->
                checklist = checklist.map { if (it.id == ci.id) it.copy(isChecked = checked) else it }
              },
            )
            Text(
              text = ci.text,
              style = MaterialTheme.typography.bodyMedium,
              textDecoration = if (ci.isChecked) TextDecoration.LineThrough else TextDecoration.None,
              modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { checklist = checklist.filterNot { it.id == ci.id } }) {
              Icon(Icons.Outlined.Close, contentDescription = "Remove item", modifier = Modifier.size(16.dp))
            }
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          OutlinedTextField(
            value = newCheckText,
            onValueChange = { newCheckText = it },
            placeholder = { Text(stringResource(R.string.checklist_add_hint)) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
          )
          IconButton(
            onClick = {
              val clean = newCheckText.trim()
              if (clean.isNotEmpty()) {
                checklist = checklist + ChecklistItem(text = clean)
                newCheckText = ""
              }
            },
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add checklist item")
          }
        }

        // Pin & Widget toggles
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          FilterChip(
            selected = isPinned,
            onClick = { isPinned = !isPinned },
            leadingIcon = { Icon(Icons.Outlined.PushPin, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text(stringResource(R.string.action_pin)) },
          )
          FilterChip(
            selected = isWidgetPinned,
            onClick = { isWidgetPinned = !isWidgetPinned },
            leadingIcon = { Icon(Icons.Outlined.Widgets, contentDescription = null, modifier = Modifier.size(16.dp)) },
            label = { Text(stringResource(R.string.sticky_pin_widget)) },
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          onSave(
            item.copy(
              title = title.trim(),
              content = content,
              color = selectedColor,
              isPinned = isPinned,
              isWidgetPinned = isWidgetPinned,
              checklistJson = NoteContentJsonHelper.encodeChecklist(checklist),
            )
          )
        },
        modifier = Modifier.testTag("sticky_editor_save"),
      ) {
        Text(stringResource(R.string.action_save))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
    },
  )

  if (showShareSheet) {
    val draftSticky = item.copy(
      title = title,
      content = content,
      color = selectedColor,
      checklistJson = NoteContentJsonHelper.encodeChecklist(checklist),
    )
    ShareExportSheet(
      content = ShareableContent.StickyNoteContent(
        item = draftSticky,
        checklist = checklist,
      ),
      onDismiss = { showShareSheet = false },
    )
  }
}

@Composable
private fun StickyEmptyStateCard(
  isDark: Boolean,
  onCreateClick: () -> Unit,
) {
  val cardShape = RoundedCornerShape(24.dp)
  val cyan = Color(0xFF22D3EE)
  val blue = Color(0xFF3B82F6)
  val violet = Color(0xFF8B5CF6)

  Surface(
    modifier =
      Modifier
        .fillMaxWidth()
        .widthIn(max = 380.dp)
        .shadow(
          elevation = if (isDark) 18.dp else 8.dp,
          shape = cardShape,
          ambientColor = cyan.copy(alpha = 0.25f),
          spotColor = violet.copy(alpha = 0.28f),
        ),
    shape = cardShape,
    color = if (isDark) Color(0xFF0E172B).copy(alpha = 0.94f) else MaterialTheme.colorScheme.surface,
    border =
      BorderStroke(
        width = 1.25.dp,
        brush =
          Brush.linearGradient(
            listOf(cyan.copy(alpha = 0.65f), blue.copy(alpha = 0.40f), violet.copy(alpha = 0.65f))
          ),
      ),
  ) {
    Box(
      modifier =
        Modifier
          .fillMaxWidth()
          .background(
            Brush.radialGradient(
              colors =
                listOf(
                  violet.copy(alpha = if (isDark) 0.16f else 0.08f),
                  cyan.copy(alpha = if (isDark) 0.08f else 0.04f),
                  Color.Transparent,
                ),
              radius = 520f,
            )
          )
          .padding(horizontal = 28.dp, vertical = 32.dp),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        // Custom vector/Canvas illustration: layered sticky notes with push-pin & sparkles
        Canvas(modifier = Modifier.size(width = 136.dp, height = 112.dp)) {
          val w = size.width
          val h = size.height

          // Ambient glow halo behind illustration
          drawCircle(
            brush = Brush.radialGradient(
              colors = listOf(cyan.copy(alpha = 0.28f), violet.copy(alpha = 0.16f), Color.Transparent),
              center = Offset(w * 0.5f, h * 0.5f),
              radius = w * 0.48f,
            ),
            radius = w * 0.48f,
            center = Offset(w * 0.5f, h * 0.5f),
          )

          // Back left cyan sticky
          rotate(degrees = -11f, pivot = Offset(w * 0.38f, h * 0.58f)) {
            drawRoundRect(
              color = Color(0xFF0E7490),
              topLeft = Offset(w * 0.14f, h * 0.28f),
              size = Size(w * 0.44f, h * 0.52f),
              cornerRadius = CornerRadius(14f, 14f),
            )
            drawRoundRect(
              color = Color(0xFF38BDF8).copy(alpha = 0.55f),
              topLeft = Offset(w * 0.14f, h * 0.28f),
              size = Size(w * 0.44f, h * 0.52f),
              cornerRadius = CornerRadius(14f, 14f),
              style = Stroke(width = 2f),
            )
          }

          // Back right lavender sticky
          rotate(degrees = 10f, pivot = Offset(w * 0.66f, h * 0.55f)) {
            drawRoundRect(
              color = Color(0xFF5B21B6),
              topLeft = Offset(w * 0.44f, h * 0.26f),
              size = Size(w * 0.44f, h * 0.52f),
              cornerRadius = CornerRadius(14f, 14f),
            )
            drawRoundRect(
              color = Color(0xFFC4B5FD).copy(alpha = 0.55f),
              topLeft = Offset(w * 0.44f, h * 0.26f),
              size = Size(w * 0.44f, h * 0.52f),
              cornerRadius = CornerRadius(14f, 14f),
              style = Stroke(width = 2f),
            )
          }

          // Front center golden-amber sticky
          drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0xFFFCD34D), Color(0xFFF59E0B))),
            topLeft = Offset(w * 0.28f, h * 0.24f),
            size = Size(w * 0.44f, h * 0.56f),
            cornerRadius = CornerRadius(16f, 16f),
          )
          // Subtle note lines on front sticky
          drawLine(
            color = Color(0xFF78350F).copy(alpha = 0.38f),
            start = Offset(w * 0.36f, h * 0.44f),
            end = Offset(w * 0.64f, h * 0.44f),
            strokeWidth = 3f,
          )
          drawLine(
            color = Color(0xFF78350F).copy(alpha = 0.30f),
            start = Offset(w * 0.36f, h * 0.55f),
            end = Offset(w * 0.58f, h * 0.55f),
            strokeWidth = 3f,
          )
          drawLine(
            color = Color(0xFF78350F).copy(alpha = 0.24f),
            start = Offset(w * 0.36f, h * 0.66f),
            end = Offset(w * 0.52f, h * 0.66f),
            strokeWidth = 3f,
          )

          // Push-pin centered at top of front sticky
          drawCircle(
            color = Color(0xFF0F172A).copy(alpha = 0.30f),
            radius = 9f,
            center = Offset(w * 0.50f, h * 0.25f + 4f),
          )
          drawCircle(
            brush = Brush.radialGradient(listOf(Color(0xFFFB7185), Color(0xFFE11D48))),
            radius = 9f,
            center = Offset(w * 0.50f, h * 0.24f),
          )
          drawCircle(
            color = Color.White.copy(alpha = 0.70f),
            radius = 2.8f,
            center = Offset(w * 0.485f, h * 0.22f),
          )

          // Four-point sparkles
          fun drawSparkle(cx: Float, cy: Float, r: Float, c: Color) {
            val p = Path().apply {
              moveTo(cx, cy - r)
              quadraticTo(cx, cy, cx + r, cy)
              quadraticTo(cx, cy, cx, cy + r)
              quadraticTo(cx, cy, cx - r, cy)
              quadraticTo(cx, cy, cx, cy - r)
              close()
            }
            drawPath(p, color = c)
          }
          drawSparkle(w * 0.16f, h * 0.18f, 9f, cyan)
          drawSparkle(w * 0.86f, h * 0.20f, 7f, Color(0xFFA78BFA))
          drawSparkle(w * 0.82f, h * 0.82f, 6f, Color(0xFF34D399))
        }

        Text(
          text = stringResource(R.string.sticky_empty_title),
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
          color = if (isDark) Color.White else MaterialTheme.colorScheme.onSurface,
          textAlign = TextAlign.Center,
        )
        Text(
          text = stringResource(R.string.sticky_empty_body),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(2.dp))

        // Glowing cyan-to-violet gradient CTA pill
        Surface(
          modifier =
            Modifier
              .height(50.dp)
              .shadow(
                elevation = 12.dp,
                shape = RoundedCornerShape(25.dp),
                ambientColor = cyan.copy(alpha = 0.50f),
                spotColor = violet.copy(alpha = 0.50f),
              )
              .clip(RoundedCornerShape(25.dp))
              .clickable(onClick = onCreateClick)
              .testTag("sticky_empty_create_btn"),
          shape = RoundedCornerShape(25.dp),
          color = Color.Transparent,
          border = BorderStroke(1.dp, Color.White.copy(alpha = 0.26f)),
        ) {
          Row(
            modifier =
              Modifier
                .background(Brush.horizontalGradient(listOf(Color(0xFF0EA5E9), blue, Color(0xFF7C3AED))))
                .padding(horizontal = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            Text(
              text = stringResource(R.string.sticky_new),
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
              color = Color.White,
            )
          }
        }
      }
    }
  }
}

@Composable
fun StickyNotesStandaloneScreen(
  stickyNotes: List<StickyNoteItem>,
  onBack: () -> Unit,
  onCreateSticky: (StickyNoteColor) -> Unit,
  onSaveSticky: (StickyNoteItem) -> Unit,
  onChangeColor: (String, StickyNoteColor) -> Unit,
  onTogglePin: (StickyNoteItem) -> Unit,
  onToggleWidgetPin: (StickyNoteItem) -> Unit,
  onMoveSticky: (Int, Int) -> Unit,
  onSetReminder: (StickyNoteItem, Long?) -> Unit,
  onLockHideSticky: (StickyNoteItem) -> Unit = {},
  onDeleteToTrash: (StickyNoteItem) -> Unit,
  initialEditStickyId: String? = null,
  onInitialEditConsumed: () -> Unit = {},
) {
  androidx.activity.compose.BackHandler(onBack = onBack)
  NoteAiAmbientBackground(
    modifier =
      Modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background)
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
        ) {},
  ) {
    Box(
      modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
      contentAlignment = Alignment.TopCenter,
    ) {
      Column(modifier = Modifier.fillMaxSize().widthIn(max = 840.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("sticky_back_btn")) {
            Icon(
              Icons.AutoMirrored.Rounded.ArrowBack,
              contentDescription = stringResource(R.string.action_back),
              tint = MaterialTheme.colorScheme.onBackground,
            )
          }
          Text(
            text = stringResource(R.string.sticky_board_title),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
          )
          Surface(
            shape = RoundedCornerShape(50),
            color = Color(0xFF0EA5E9).copy(alpha = 0.16f),
            border = BorderStroke(1.dp, Color(0xFF22D3EE).copy(alpha = 0.35f)),
          ) {
            Text(
              text = "${stickyNotes.size}",
              style = MaterialTheme.typography.labelMedium,
              color = Color(0xFF38BDF8),
              modifier = Modifier.padding(horizontal = 11.dp, vertical = 4.dp),
            )
          }
        }
        StickyNotesBoardContent(
          stickyNotes = stickyNotes,
          onCreateSticky = onCreateSticky,
          onSaveSticky = onSaveSticky,
          onChangeColor = onChangeColor,
          onTogglePin = onTogglePin,
          onToggleWidgetPin = onToggleWidgetPin,
          onMoveSticky = onMoveSticky,
          onSetReminder = onSetReminder,
          onLockHideSticky = onLockHideSticky,
          onDeleteToTrash = onDeleteToTrash,
          initialEditStickyId = initialEditStickyId,
          onInitialEditConsumed = onInitialEditConsumed,
        )
      }
    }
  }
}

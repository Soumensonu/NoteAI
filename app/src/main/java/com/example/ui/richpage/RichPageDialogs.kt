package com.example.ui.richpage

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.material.icons.outlined.FormatQuote
import androidx.compose.material.icons.outlined.HorizontalRule
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.TextFields
import androidx.compose.material.icons.outlined.Title
import androidx.compose.material.icons.outlined.Toc
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CallToAction
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.NoteItem
import com.example.data.model.RichBlock
import com.example.data.model.RichBlockAccentPresets
import com.example.data.model.RichBlockType
import com.example.data.model.RichCoverBannerPresets
import com.example.data.model.RichLinkHelper
import com.example.data.model.RichPageDocument
import com.example.data.model.RichPageFontStyle
import com.example.data.model.RichPageIconPresets
import com.example.data.model.RichPageJsonHelper
import com.example.data.model.RichPageTheme
import com.example.ui.theme.LocalNoteAiVisuals

private data class BlockMenuEntry(
  val type: RichBlockType,
  val subtitle: String,
  val icon: ImageVector,
)

private val basicBlockEntries = listOf(
  BlockMenuEntry(RichBlockType.TEXT, "Plain paragraph", Icons.Outlined.TextFields),
  BlockMenuEntry(RichBlockType.H1, "Big section heading", Icons.Outlined.Title),
  BlockMenuEntry(RichBlockType.H2, "Medium heading", Icons.Outlined.Title),
  BlockMenuEntry(RichBlockType.H3, "Small heading", Icons.Outlined.Title),
  BlockMenuEntry(RichBlockType.H4, "Micro heading", Icons.Outlined.Title),
  BlockMenuEntry(RichBlockType.BULLET, "Simple bullet list", Icons.Outlined.FormatListBulleted),
  BlockMenuEntry(RichBlockType.NUMBERED, "Ordered numbered list", Icons.Outlined.FormatListNumbered),
  BlockMenuEntry(RichBlockType.TODO, "Interactive checkbox", Icons.Outlined.CheckBox),
  BlockMenuEntry(RichBlockType.TOGGLE, "Collapsible toggle item", Icons.Outlined.KeyboardArrowRight),
  BlockMenuEntry(RichBlockType.TOGGLE_H1, "Collapsible H1 section", Icons.Outlined.KeyboardArrowRight),
  BlockMenuEntry(RichBlockType.TOGGLE_H2, "Collapsible H2 section", Icons.Outlined.KeyboardArrowRight),
  BlockMenuEntry(RichBlockType.TOGGLE_H3, "Collapsible H3 section", Icons.Outlined.KeyboardArrowRight),
  BlockMenuEntry(RichBlockType.CALLOUT, "Highlighted callout box", Icons.Rounded.CallToAction),
  BlockMenuEntry(RichBlockType.QUOTE, "Quote with accent bar", Icons.Outlined.FormatQuote),
  BlockMenuEntry(RichBlockType.DIVIDER, "Horizontal separator line", Icons.Outlined.HorizontalRule),
  BlockMenuEntry(RichBlockType.CODE, "Monospace code snippet", Icons.Outlined.Code),
  BlockMenuEntry(RichBlockType.TOC, "Auto-generated headings index", Icons.Outlined.Toc),
)

private val visualBlockEntries = listOf(
  BlockMenuEntry(RichBlockType.CARD_GRID, "Responsive 1–3 col bento cards", Icons.Outlined.Dashboard),
  BlockMenuEntry(RichBlockType.STYLED_BOX, "Solid, dashed, gradient & 3D box", Icons.Outlined.Layers),
  BlockMenuEntry(RichBlockType.MATRIX_2X2, "4-quadrant labeled priority grid", Icons.Outlined.GridView),
  BlockMenuEntry(RichBlockType.STEP_FLOW, "Connected pills & 3D stack flow", Icons.Outlined.AccountTree),
  BlockMenuEntry(RichBlockType.MIND_MAP, "Interactive radial mind map & flowchart", Icons.Outlined.AccountTree),
)

private val studyBlockEntries = listOf(
  BlockMenuEntry(RichBlockType.TABLE, "Editable grid with header row", Icons.Outlined.TableChart),
  BlockMenuEntry(RichBlockType.MCQ, "4-option practice quiz card", Icons.Outlined.Quiz),
)

private val mediaBlockEntries = listOf(
  BlockMenuEntry(RichBlockType.IMAGE, "Photo from Gallery", Icons.Outlined.Image),
  BlockMenuEntry(RichBlockType.VIDEO, "Video clip embed", Icons.Outlined.SmartDisplay),
  BlockMenuEntry(RichBlockType.AUDIO, "Record a Voice Note", Icons.Outlined.AudioFile),
  BlockMenuEntry(RichBlockType.PDF, "Attach a PDF document", Icons.Outlined.PictureAsPdf),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RichPageBlockMenuSheet(
  onSelectType: (RichBlockType) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val visuals = LocalNoteAiVisuals.current
  val sheetBg = if (visuals.isDark) Color(0xFF0E172B) else MaterialTheme.colorScheme.surface

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = sheetBg,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp)
        .padding(bottom = 24.dp),
    ) {
      Text(
        text = "Add Block",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(bottom = 10.dp),
      )
      LazyColumn(
        modifier = Modifier.fillMaxWidth().heightIn(max = 460.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        item { SectionHeaderLabel("BASIC") }
        items(basicBlockEntries) { entry ->
          BlockMenuRow(entry = entry, accent = Color(0xFF22D3EE)) { onSelectType(entry.type) }
        }
        item {
          Spacer(Modifier.height(10.dp))
          SectionHeaderLabel("VISUAL & LAYOUT")
        }
        items(visualBlockEntries) { entry ->
          BlockMenuRow(entry = entry, accent = Color(0xFF38BDF8)) { onSelectType(entry.type) }
        }
        item {
          Spacer(Modifier.height(10.dp))
          SectionHeaderLabel("STRUCTURED STUDY")
        }
        items(studyBlockEntries) { entry ->
          BlockMenuRow(entry = entry, accent = Color(0xFFA78BFA)) { onSelectType(entry.type) }
        }
        item {
          Spacer(Modifier.height(10.dp))
          SectionHeaderLabel("MEDIA")
        }
        items(mediaBlockEntries) { entry ->
          BlockMenuRow(entry = entry, accent = Color(0xFF34D399)) { onSelectType(entry.type) }
        }
      }
    }
  }
}

@Composable
private fun SectionHeaderLabel(label: String) {
  Text(
    text = label,
    style = MaterialTheme.typography.labelSmall,
    fontWeight = FontWeight.Bold,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(vertical = 4.dp, horizontal = 4.dp),
  )
}

@Composable
private fun BlockMenuRow(
  entry: BlockMenuEntry,
  accent: Color,
  onClick: () -> Unit,
) {
  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .clickable(onClick = onClick)
      .testTag("add_block_${entry.type.name.lowercase()}"),
    shape = RoundedCornerShape(14.dp),
    color = Color.Transparent,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 9.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Box(
        modifier = Modifier
          .size(38.dp)
          .clip(RoundedCornerShape(11.dp))
          .background(accent.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center,
      ) {
        Icon(entry.icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
      }
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = entry.type.label,
          style = MaterialTheme.typography.bodyLarge,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = entry.subtitle,
          style = MaterialTheme.typography.bodySmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BlockActionsSheet(
  block: RichBlock,
  canMoveUp: Boolean,
  canMoveDown: Boolean,
  onTurnInto: (RichBlockType) -> Unit,
  onConvertToSubPage: () -> Unit = {},
  onSetColor: (String?) -> Unit,
  onDuplicate: () -> Unit,
  onMoveUp: () -> Unit,
  onMoveDown: () -> Unit,
  onAskAi: () -> Unit,
  onCopyLink: () -> Unit,
  onDelete: () -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val visuals = LocalNoteAiVisuals.current
  var showTurnInto by remember { mutableStateOf(false) }
  var showColorPicker by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = if (visuals.isDark) Color(0xFF0E172B) else MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp)
        .padding(bottom = 26.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = "Block Actions • ${block.type.label}",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.padding(bottom = 6.dp),
      )

      ActionSheetItem(Icons.Outlined.SwapHoriz, "Turn into", Color(0xFF22D3EE)) {
        showTurnInto = !showTurnInto
        showColorPicker = false
      }
      if (showTurnInto) {
        FlowRow(
          modifier = Modifier.fillMaxWidth().padding(start = 12.dp, bottom = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          val convertible = listOf(
            RichBlockType.TEXT, RichBlockType.H1, RichBlockType.H2, RichBlockType.H3,
            RichBlockType.BULLET, RichBlockType.NUMBERED, RichBlockType.TODO,
            RichBlockType.TOGGLE, RichBlockType.CALLOUT, RichBlockType.QUOTE, RichBlockType.CODE,
          )
          convertible.forEach { t ->
            FilterChip(
              selected = block.type == t,
              onClick = { onTurnInto(t); onDismiss() },
              label = { Text(t.label) },
            )
          }
          FilterChip(
            selected = false,
            onClick = { onConvertToSubPage(); onDismiss() },
            leadingIcon = {
              Icon(
                imageVector = Icons.Outlined.Description,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            label = { Text("Sub-page") },
            modifier = Modifier.testTag("turn_into_subpage_chip"),
          )
        }
      }

      ActionSheetItem(Icons.Outlined.Palette, "Color", Color(0xFFA78BFA)) {
        showColorPicker = !showColorPicker
        showTurnInto = false
      }
      if (showColorPicker) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(start = 12.dp, bottom = 6.dp),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          OutlinedButton(onClick = { onSetColor(null); onDismiss() }) { Text("Default") }
          RichBlockAccentPresets.forEach { hex ->
            val swatch = RichPageJsonHelper.parseHexColorSafe(hex)
            Box(
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .size(30.dp)
                .clip(CircleShape)
                .background(swatch)
                .border(
                  width = if (block.accentColorHex == hex) 2.5.dp else 1.dp,
                  color = Color.White,
                  shape = CircleShape,
                )
                .clickable { onSetColor(hex); onDismiss() },
            )
          }
        }
      }

      ActionSheetItem(Icons.Outlined.ContentCopy, "Duplicate", Color(0xFF38BDF8)) { onDuplicate(); onDismiss() }
      if (canMoveUp) {
        ActionSheetItem(Icons.Outlined.KeyboardArrowUp, "Move Up", Color(0xFF67E8F9)) { onMoveUp(); onDismiss() }
      }
      if (canMoveDown) {
        ActionSheetItem(Icons.Outlined.KeyboardArrowDown, "Move Down", Color(0xFF67E8F9)) { onMoveDown(); onDismiss() }
      }
      ActionSheetItem(Icons.Outlined.AutoAwesome, "Ask NoteAI Assistant about this block", Color(0xFFC084FC)) { onAskAi(); onDismiss() }
      ActionSheetItem(Icons.Outlined.Link, "Copy link to block", Color(0xFF34D399)) { onCopyLink(); onDismiss() }
      HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
      ActionSheetItem(Icons.Outlined.DeleteOutline, "Delete block", Color(0xFFFB7185)) { onDelete(); onDismiss() }
    }
  }
}

@Composable
private fun ActionSheetItem(
  icon: ImageVector,
  label: String,
  tint: Color,
  onClick: () -> Unit,
) {
  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .clickable(onClick = onClick),
    color = Color.Transparent,
  ) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 11.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
      Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurface)
    }
  }
}

@Composable
fun HyperlinkDialog(
  linkableNotes: List<NoteItem>,
  initialDisplayText: String,
  initialUrl: String = "",
  initialTab: Int = 0,
  onLinkNote: (note: NoteItem, displayText: String) -> Unit,
  onLinkUrl: (url: String, displayText: String) -> Unit,
  onDismiss: () -> Unit,
) {
  val visuals = LocalNoteAiVisuals.current
  var activeTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
  var searchQuery by remember { mutableStateOf("") }
  var urlInput by remember { mutableStateOf(initialUrl) }
  var displayText by remember { mutableStateOf(initialDisplayText) }

  val filteredNotes = remember(linkableNotes, searchQuery) {
    if (searchQuery.isBlank()) linkableNotes
    else linkableNotes.filter {
      it.title.contains(searchQuery, ignoreCase = true) ||
        it.bodyText.contains(searchQuery, ignoreCase = true)
    }
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
      shape = RoundedCornerShape(24.dp),
      color = if (visuals.isDark) Color(0xFF0E172B) else MaterialTheme.colorScheme.surface,
      border = BorderStroke(
        1.dp,
        Brush.horizontalGradient(listOf(Color(0xFF22D3EE).copy(alpha = 0.5f), Color(0xFF8B5CF6).copy(alpha = 0.5f))),
      ),
    ) {
      Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "Insert Hyperlink",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
          )
          IconButton(onClick = onDismiss) {
            Icon(Icons.Outlined.Close, contentDescription = "Close")
          }
        }

        TabRow(selectedTabIndex = activeTab, containerColor = Color.Transparent) {
          Tab(
            selected = activeTab == 0,
            onClick = { activeTab = 0 },
            text = { Text("Link to Note / Page", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            icon = { Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(16.dp)) },
          )
          Tab(
            selected = activeTab == 1,
            onClick = { activeTab = 1 },
            text = { Text("External URL", maxLines = 1, overflow = TextOverflow.Ellipsis) },
            icon = { Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(16.dp)) },
          )
        }

        if (activeTab == 0) {
          OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search notes & pages...") },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("hyperlink_search_input"),
          )
          if (filteredNotes.isEmpty()) {
            Text(
              text = "No matching notes found.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(vertical = 20.dp),
            )
          } else {
            LazyColumn(
              modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              items(filteredNotes, key = { it.id }) { target ->
                Surface(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                      onLinkNote(target, displayText.ifBlank { target.title })
                    },
                  color = if (visuals.isDark) Color(0xFF15223D) else MaterialTheme.colorScheme.surfaceContainerLow,
                  border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Outlined.Description,
                      contentDescription = null,
                      tint = Color(0xFF22D3EE),
                      modifier = Modifier.size(18.dp),
                    )
                    Text(
                      text = target.title.ifBlank { "Untitled" },
                      style = MaterialTheme.typography.bodyMedium,
                      fontWeight = FontWeight.Medium,
                      color = MaterialTheme.colorScheme.onSurface,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                    if (target.isRichPage) {
                      Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFF8B5CF6).copy(alpha = 0.22f),
                      ) {
                        Text(
                          text = "Page",
                          style = MaterialTheme.typography.labelSmall,
                          color = if (visuals.isDark) Color(0xFFC4B5FD) else Color(0xFF6D28D9),
                          modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                      }
                    }
                  }
                }
              }
            }
          }
        } else {
          var urlError by remember { mutableStateOf<String?>(null) }
          OutlinedTextField(
            value = urlInput,
            onValueChange = { urlInput = it; urlError = null },
            label = { Text("URL") },
            placeholder = { Text("https://en.wikipedia.org/...") },
            isError = urlError != null,
            supportingText = urlError?.let { msg -> { Text(msg) } },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("hyperlink_url_input"),
          )
          OutlinedTextField(
            value = displayText,
            onValueChange = { displayText = it },
            label = { Text("Display text (optional)") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth(),
          )
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onDismiss) { Text("Cancel") }
            Spacer(Modifier.width(8.dp))
            Button(
              onClick = {
                val normalized = RichLinkHelper.normalizeUrl(urlInput)
                if (normalized == null) {
                  urlError = "Enter a valid URL (e.g. example.com)"
                } else {
                  onLinkUrl(normalized, displayText.trim().ifBlank { normalized })
                }
              },
              enabled = urlInput.isNotBlank(),
            ) {
              Text("Apply Link")
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RichPageAppearanceSheet(
  document: RichPageDocument,
  onSelectEmoji: (String) -> Unit,
  onSelectCoverPreset: (String) -> Unit,
  onPickCoverImage: () -> Unit,
  onRemoveCover: () -> Unit,
  onSelectTheme: (RichPageTheme) -> Unit,
  onPickCustomBgImage: () -> Unit,
  onSelectFontStyle: (RichPageFontStyle) -> Unit,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val visuals = LocalNoteAiVisuals.current

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = if (visuals.isDark) Color(0xFF0E172B) else MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 18.dp)
        .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
        text = "Page Appearance",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )

      // Cover Photo / Banners
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text("Cover Banner", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onPickCoverImage) { Text("Gallery") }
            if (document.coverType != "NONE") {
              TextButton(onClick = onRemoveCover) { Text("Remove") }
            }
          }
        }
        Row(
          modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          RichCoverBannerPresets.forEach { preset ->
            val selected = document.coverType == "GRADIENT" && document.coverValue == preset.key
            val s = RichPageJsonHelper.parseHexColorSafe(preset.startHex)
            val e = RichPageJsonHelper.parseHexColorSafe(preset.endHex)
            Box(
              modifier = Modifier
                .size(width = 86.dp, height = 46.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Brush.horizontalGradient(listOf(s, e)))
                .border(
                  width = if (selected) 2.5.dp else 1.dp,
                  color = if (selected) Color(0xFF22D3EE) else Color.White.copy(alpha = 0.2f),
                  shape = RoundedCornerShape(12.dp),
                )
                .clickable { onSelectCoverPreset(preset.key) },
              contentAlignment = Alignment.Center,
            ) {
              if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
              }
            }
          }
        }
      }

      // Page Icon Emoji
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Page Icon", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
          RichPageIconPresets.forEach { emoji ->
            val selected = document.iconEmoji == emoji
            Surface(
              shape = RoundedCornerShape(12.dp),
              color = if (selected) Color(0xFF22D3EE).copy(alpha = 0.24f) else MaterialTheme.colorScheme.surfaceContainerLow,
              border = if (selected) BorderStroke(1.5.dp, Color(0xFF22D3EE)) else null,
              modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onSelectEmoji(emoji) },
            ) {
              Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
                Text(emoji, style = MaterialTheme.typography.titleMedium)
              }
            }
          }
        }
      }

      // Background Theme
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Background Theme", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
          RichPageTheme.entries.forEach { theme ->
            val selected = document.theme == theme
            FilterChip(
              selected = selected,
              onClick = {
                if (theme == RichPageTheme.CUSTOM_IMAGE) onPickCustomBgImage()
                else onSelectTheme(theme)
              },
              label = { Text(theme.displayName) },
            )
          }
        }
      }

      // Default Font Style
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Page Font Style", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          RichPageFontStyle.entries.forEach { style ->
            FilterChip(
              selected = document.defaultFontStyle == style,
              onClick = { onSelectFontStyle(style) },
              label = { Text(style.displayName) },
            )
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RichPageAiSheet(
  title: String,
  isLoading: Boolean,
  responseText: String?,
  isError: Boolean,
  isAiConfigured: Boolean,
  onQuickPrompt: (String) -> Unit,
  onInsertAsBlock: () -> Unit,
  onCopy: (String) -> Unit,
  onGenerateInfographic: (() -> Unit)? = null,
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val visuals = LocalNoteAiVisuals.current
  var customPrompt by remember { mutableStateOf("") }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = if (visuals.isDark) Color(0xFF0E172B) else MaterialTheme.colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 18.dp)
        .padding(bottom = 26.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = Color(0xFFA78BFA))
        Text(
          text = title.ifBlank { "NoteAI Assistant" },
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        if (onGenerateInfographic != null) {
          FilterChip(
            selected = true,
            onClick = { onGenerateInfographic() },
            label = { Text("Turn into Infographic") },
            leadingIcon = {
              Icon(
                imageVector = Icons.Outlined.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            modifier = Modifier.testTag("rich_ai_turn_into_infographic_chip"),
          )
        }
        if (isAiConfigured) {
          listOf(
            "Explain clearly",
            "Summarize in 5 bullets",
            "Create 3 MCQ questions",
            "Improve writing",
          ).forEach { prompt ->
            FilterChip(
              selected = false,
              onClick = { onQuickPrompt(prompt) },
              label = { Text(prompt) },
            )
          }
        }
      }
      if (!isAiConfigured) {
        Text(
          text = "Add your Gemini API key in Settings → Gemini AI to use Ask AI inside Rich Pages.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = customPrompt,
            onValueChange = { customPrompt = it },
            placeholder = { Text("Ask anything about this block...") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.weight(1f),
          )
          Button(
            onClick = {
              if (customPrompt.isNotBlank()) {
                onQuickPrompt(customPrompt.trim())
                customPrompt = ""
              }
            },
            enabled = customPrompt.isNotBlank() && !isLoading,
          ) {
            Text("Send")
          }
        }
      }

      if (isLoading) {
        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 22.dp), contentAlignment = Alignment.Center) {
          CircularProgressIndicator(color = Color(0xFF22D3EE))
        }
      } else if (!responseText.isNullOrBlank()) {
        Surface(
          shape = RoundedCornerShape(14.dp),
          color = if (isError) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.35f)
          else if (visuals.isDark) Color(0xFF15223D) else MaterialTheme.colorScheme.surfaceContainerLow,
          modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
        ) {
          Text(
            text = responseText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(14.dp),
          )
        }
        if (!isError) {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            OutlinedButton(onClick = { onCopy(responseText) }) { Text("Copy") }
            Spacer(Modifier.width(8.dp))
            Button(onClick = onInsertAsBlock) {
              Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Insert as Callout")
            }
          }
        }
      }
    }
  }
}

@Composable
fun CreateSubPageDialog(
  onCreate: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  var title by remember { mutableStateOf("") }
  val visuals = LocalNoteAiVisuals.current
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = if (visuals.isDark) Color(0xFF0E172B) else MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, Color(0xFF22D3EE).copy(alpha = 0.4f)),
    ) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("New Sub-page", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text("Sub-page title") },
          placeholder = { Text("e.g., Chapter 2 Summary") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("create_subpage_title_input"),
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          TextButton(onClick = onDismiss) { Text("Cancel") }
          Spacer(Modifier.width(8.dp))
          Button(onClick = { onCreate(title) }) { Text("Create Page") }
        }
      }
    }
  }
}

@Composable
fun DeleteRichPageDialog(
  pageTitle: String,
  onConfirm: () -> Unit,
  onDismiss: () -> Unit,
) {
  Dialog(onDismissRequest = onDismiss) {
    val visuals = LocalNoteAiVisuals.current
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = if (visuals.isDark) Color(0xFF0E172B) else MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, Color(0xFFFB7185).copy(alpha = 0.4f)),
    ) {
      Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Move Page to Recycle Bin?", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
          "\"${pageTitle.ifBlank { "Untitled Page" }}\" will be kept in the Recycle Bin for 30 days.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          TextButton(onClick = onDismiss) { Text("Cancel") }
          Spacer(Modifier.width(8.dp))
          Button(onClick = onConfirm) {
            Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Move to Bin")
          }
        }
      }
    }
  }
}

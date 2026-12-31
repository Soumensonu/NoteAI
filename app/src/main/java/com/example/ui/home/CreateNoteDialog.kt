package com.example.ui.home

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.model.CategoryHierarchyHelper
import com.example.data.model.CategoryItem
import com.example.data.model.ChecklistItem
import com.example.data.model.CreationMode
import com.example.data.model.NoteContentJsonHelper
import com.example.data.model.NoteType
import com.example.data.model.PaperTemplate
import com.example.data.model.StarterTemplate
import com.example.data.model.SuggestedTagNames
import com.example.data.model.TagItem
import com.example.ui.canvas.PaperTemplatePreview
import com.example.ui.components.AccentColorPalette
import com.example.ui.components.CategoryBadgeIcon
import com.example.ui.components.InlineTagPickerSection
import com.example.ui.components.parseHexColor
import com.example.ui.theme.LocalNoteAiVisuals

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateNoteDialog(
  categories: List<CategoryItem> = emptyList(),
  existingTags: List<TagItem> = emptyList(),
  customTags: List<String> = emptyList(),
  initialCategoryId: Long? = null,
  initialMode: CreationMode = CreationMode.SIMPLE_NOTE,
  defaultTemplate: PaperTemplate = PaperTemplate.DOT_GRID,
  onQuickCreateCategory: ((name: String, colorHex: String) -> Unit)? = null,
  onAddCustomTag: (String) -> Unit = {},
  onRemoveCustomTag: (String) -> Unit = {},
  onDismiss: () -> Unit,
  onCreate: (
    title: String,
    template: PaperTemplate,
    categoryId: Long?,
    coverColor: String,
    tagNames: List<String>,
    initialBodyText: String,
    initialChecklistJson: String,
    noteType: NoteType,
  ) -> Unit,
) {
  val visuals = LocalNoteAiVisuals.current
  val focusManager = LocalFocusManager.current

  var title by remember { mutableStateOf("") }
  var selectedMode by remember { mutableStateOf(initialMode) }
  var selectedStarter by remember { mutableStateOf(StarterTemplate.BLANK) }
  var selectedTemplate by remember { mutableStateOf(defaultTemplate) }
  var selectedCategoryId by remember { mutableStateOf(initialCategoryId) }
  var selectedCoverHex by remember { mutableStateOf(AccentColorPalette.first().hex) }
  var selectedTags by remember { mutableStateOf<Set<String>>(emptySet()) }
  var showCategoryDropdown by remember { mutableStateOf(false) }

  // Inline "+ Add Category" state
  var showInlineNewCategory by remember { mutableStateOf(false) }
  var inlineCategoryName by remember { mutableStateOf("") }
  var pendingCreatedCategoryName by remember { mutableStateOf<String?>(null) }

  // Auto-select newly created inline category as soon as Room emits the updated list
  LaunchedEffect(categories, pendingCreatedCategoryName) {
    val targetName = pendingCreatedCategoryName ?: return@LaunchedEffect
    val match = categories.lastOrNull { it.name.equals(targetName, ignoreCase = true) }
    if (match != null) {
      selectedCategoryId = match.id
      pendingCreatedCategoryName = null
    }
  }

  val treeNodes = remember(categories) { CategoryHierarchyHelper.buildTree(categories, emptyList()) }
  val flatCategories = remember(treeNodes) { CategoryHierarchyHelper.flattenWithDepth(treeNodes) }
  val selectedCategoryName =
    selectedCategoryId?.let { id -> categories.firstOrNull { it.id == id }?.name }
      ?: "No Section"
  val existingRoomTagNames = remember(existingTags) { existingTags.map { it.name } }

  val dialogShape = RoundedCornerShape(26.dp)
  val cyan = Color(0xFF22D3EE)
  val violet = Color(0xFF8B5CF6)

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Surface(
      modifier =
        Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 24.dp)
          .shadow(
            elevation = if (visuals.isDark) 20.dp else 10.dp,
            shape = dialogShape,
            ambientColor = cyan.copy(alpha = 0.25f),
            spotColor = violet.copy(alpha = 0.30f),
          ),
      shape = dialogShape,
      color = if (visuals.isDark) Color(0xFF0E172B) else MaterialTheme.colorScheme.surface,
      border =
        BorderStroke(
          width = 1.dp,
          brush =
            Brush.linearGradient(
              colors =
                if (visuals.isDark) listOf(cyan.copy(alpha = 0.45f), violet.copy(alpha = 0.45f))
                else listOf(visuals.glassBorderTop, visuals.glassBorderBottom)
            ),
        ),
    ) {
      Column(
        modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 14.dp),
      ) {
        // Header
        Text(
          text = stringResource(R.string.create_note_title),
          style = MaterialTheme.typography.headlineSmall,
          fontWeight = FontWeight.Bold,
          color = MaterialTheme.colorScheme.onSurface,
          modifier = Modifier.padding(horizontal = 20.dp),
        )

        Spacer(Modifier.height(12.dp))

        // Smoothly scrollable body
        Column(
          modifier =
            Modifier
              .fillMaxWidth()
              .heightIn(max = 500.dp)
              .verticalScroll(rememberScrollState())
              .padding(horizontal = 20.dp)
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
              ) {
                focusManager.clearFocus()
              },
          verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
          // Clear Note Type Selector: Simple Note | Ink Canvas | Rich Page
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "Note Type",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              CreationMode.entries.forEach { mode ->
                val isSelected = selectedMode == mode
                FilterChip(
                  selected = isSelected,
                  onClick = { selectedMode = mode },
                  label = { Text(mode.label, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                  modifier = Modifier.testTag("create_mode_${mode.name.lowercase()}"),
                )
              }
            }
          }

          OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text(stringResource(R.string.create_note_label)) },
            placeholder = { Text(stringResource(R.string.create_note_placeholder)) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth().testTag("create_note_title_input"),
          )

          // Starter Templates
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = stringResource(R.string.starter_templates_label),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              StarterTemplate.entries.forEach { starter ->
                val isSelected = selectedStarter == starter
                FilterChip(
                  selected = isSelected,
                  onClick = {
                    selectedStarter = starter
                    if (starter != StarterTemplate.BLANK) {
                      if (title.isBlank() || StarterTemplate.entries.any { it.defaultTitle == title }) {
                        title = starter.defaultTitle
                      }
                      selectedTemplate = starter.paperTemplate
                      selectedCoverHex = starter.defaultCoverHex
                      selectedTags = starter.defaultTags.toSet()
                    }
                  },
                  label = { Text(starter.displayName) },
                  modifier = Modifier.testTag("starter_template_${starter.name.lowercase()}"),
                )
              }
            }
          }

          // Category selector + compact inline "+" button
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = stringResource(R.string.create_note_category_label),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Box(modifier = Modifier.weight(1f)) {
                Surface(
                  modifier =
                    Modifier
                      .fillMaxWidth()
                      .clip(RoundedCornerShape(14.dp))
                      .clickable {
                        focusManager.clearFocus()
                        showCategoryDropdown = true
                      }
                      .testTag("create_note_category_picker"),
                  shape = RoundedCornerShape(14.dp),
                  color =
                    if (visuals.isDark) Color(0xFF15213B)
                    else MaterialTheme.colorScheme.surfaceContainerLow,
                  border = BorderStroke(1.dp, visuals.glassBorderTop.copy(alpha = 0.55f)),
                ) {
                  Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                  ) {
                    Text(
                      text = selectedCategoryName,
                      style = MaterialTheme.typography.bodyMedium,
                      color = MaterialTheme.colorScheme.onSurface,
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
                  expanded = showCategoryDropdown,
                  onDismissRequest = { showCategoryDropdown = false },
                ) {
                  if (onQuickCreateCategory != null) {
                    DropdownMenuItem(
                      text = {
                        Text(
                          text = stringResource(R.string.create_note_add_category),
                          color = if (visuals.isDark) cyan else MaterialTheme.colorScheme.primary,
                          fontWeight = FontWeight.SemiBold,
                        )
                      },
                      leadingIcon = {
                        Icon(
                          Icons.Rounded.CreateNewFolder,
                          contentDescription = null,
                          tint = if (visuals.isDark) cyan else MaterialTheme.colorScheme.primary,
                          modifier = Modifier.size(18.dp),
                        )
                      },
                      onClick = {
                        showCategoryDropdown = false
                        showInlineNewCategory = true
                      },
                      modifier = Modifier.testTag("dropdown_add_category_item"),
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                  }
                  DropdownMenuItem(
                    text = { Text("No Section") },
                    leadingIcon = {
                      Icon(Icons.Rounded.FolderOff, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                    onClick = {
                      selectedCategoryId = null
                      showCategoryDropdown = false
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
                        selectedCategoryId = cat.id
                        showCategoryDropdown = false
                      },
                    )
                  }
                }
              }

              if (onQuickCreateCategory != null) {
                Surface(
                  shape = RoundedCornerShape(14.dp),
                  color =
                    if (showInlineNewCategory) cyan.copy(alpha = 0.22f)
                    else if (visuals.isDark) Color(0xFF15213B)
                    else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                  border =
                    BorderStroke(
                      1.dp,
                      if (showInlineNewCategory) cyan else visuals.glassBorderTop.copy(alpha = 0.55f),
                    ),
                ) {
                  IconButton(
                    onClick = { showInlineNewCategory = !showInlineNewCategory },
                    modifier = Modifier.testTag("inline_add_category_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Add,
                      contentDescription = stringResource(R.string.create_note_add_category),
                      tint = if (visuals.isDark) cyan else MaterialTheme.colorScheme.primary,
                    )
                  }
                }
              }
            }

            // Inline Quick Create Category Row
            AnimatedVisibility(visible = showInlineNewCategory && onQuickCreateCategory != null) {
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (visuals.isDark) Color(0xFF121E36) else MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, cyan.copy(alpha = 0.40f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  OutlinedTextField(
                    value = inlineCategoryName,
                    onValueChange = { inlineCategoryName = it },
                    placeholder = { Text(stringResource(R.string.create_note_new_category_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("inline_category_name_input"),
                  )
                  Button(
                    onClick = {
                      val clean = inlineCategoryName.trim()
                      if (clean.isNotEmpty()) {
                        pendingCreatedCategoryName = clean
                        onQuickCreateCategory?.invoke(clean, selectedCoverHex)
                        inlineCategoryName = ""
                        showInlineNewCategory = false
                        focusManager.clearFocus()
                      }
                    },
                    enabled = inlineCategoryName.isNotBlank(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("inline_category_confirm_button"),
                  ) {
                    Text(stringResource(R.string.action_create))
                  }
                }
              }
            }
          }

          // Cover / Accent Color Picker (clearly labeled, never obscured by dropdown)
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = stringResource(R.string.create_note_cover_color_label),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
              horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
              AccentColorPalette.forEach { choice ->
                val isSelected = selectedCoverHex.equals(choice.hex, ignoreCase = true)
                val swatch = parseHexColor(choice.hex)
                Box(
                  modifier =
                    Modifier
                      .minimumInteractiveComponentSize()
                      .clip(CircleShape)
                      .clickable { selectedCoverHex = choice.hex },
                  contentAlignment = Alignment.Center,
                ) {
                  Box(
                    modifier =
                      Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(swatch)
                        .border(
                          width = if (isSelected) 2.5.dp else 1.dp,
                          color = if (isSelected) Color.White else Color.White.copy(alpha = 0.25f),
                          shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                  ) {
                    if (isSelected) {
                      Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(15.dp),
                      )
                    }
                  }
                }
              }
            }
          }

          // Paper Template 2x2 visual picker
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = stringResource(R.string.create_note_template_label),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            PaperTemplate.entries.chunked(2).forEach { rowItems ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                rowItems.forEach { template ->
                  val isSelected = selectedTemplate == template
                  Surface(
                    modifier =
                      Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { selectedTemplate = template }
                        .testTag("create_template_${template.name.lowercase()}"),
                    shape = RoundedCornerShape(16.dp),
                    color =
                      if (isSelected) {
                        if (visuals.isDark) Color(0xFF152946)
                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                      } else {
                        if (visuals.isDark) Color(0xFF131D33)
                        else MaterialTheme.colorScheme.surfaceContainerLow
                      },
                    border =
                      BorderStroke(
                        width = if (isSelected) 1.8.dp else 1.dp,
                        color =
                          if (isSelected) (if (visuals.isDark) cyan else MaterialTheme.colorScheme.primary)
                          else visuals.glassBorderBottom,
                      ),
                  ) {
                    Column(
                      modifier = Modifier.padding(10.dp),
                      horizontalAlignment = Alignment.CenterHorizontally,
                      verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                      PaperTemplatePreview(
                        template = template,
                        borderColor =
                          if (isSelected) (if (visuals.isDark) cyan.copy(alpha = 0.65f) else MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                          else MaterialTheme.colorScheme.outlineVariant,
                        isSelected = false,
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                      )
                      Text(
                        text = template.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color =
                          if (isSelected) (if (visuals.isDark) cyan else MaterialTheme.colorScheme.primary)
                          else MaterialTheme.colorScheme.onSurface,
                      )
                    }
                  }
                }
              }
            }
          }

          // Tags: 6 presets + saved custom tags + inline "+ Add Tag"
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = stringResource(R.string.create_note_tags_label),
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            InlineTagPickerSection(
              selectedTags = selectedTags,
              customTags = customTags,
              existingRoomTags = existingRoomTagNames,
              onToggleTag = { tagName ->
                val existing = selectedTags.firstOrNull { it.equals(tagName, ignoreCase = true) }
                selectedTags =
                  if (existing != null) selectedTags - existing else selectedTags + tagName
              },
              onAddCustomTag = onAddCustomTag,
              onRemoveCustomTag = { tagName ->
                onRemoveCustomTag(tagName)
                selectedTags = selectedTags.filterNot { it.equals(tagName, ignoreCase = true) }.toSet()
              },
            )
          }

          Spacer(Modifier.height(4.dp))
        }

        Spacer(Modifier.height(10.dp))

        // Action Buttons Row
        Row(
          modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
          horizontalArrangement = Arrangement.End,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          TextButton(onClick = onDismiss) {
            Text(stringResource(R.string.action_cancel))
          }
          Spacer(Modifier.width(8.dp))
          Surface(
            modifier =
              Modifier
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .clickable {
                  focusManager.clearFocus()
                  val checklistJson = NoteContentJsonHelper.encodeChecklist(
                    selectedStarter.checklistItems.map { ChecklistItem(text = it) }
                  )
                  onCreate(
                    title,
                    selectedTemplate,
                    selectedCategoryId,
                    selectedCoverHex,
                    selectedTags.toList(),
                    selectedStarter.bodyText,
                    checklistJson,
                    if (selectedMode == CreationMode.RICH_PAGE) NoteType.RICH_PAGE else NoteType.STANDARD,
                  )
                }
                .testTag("confirm_create_note_button"),
            shape = RoundedCornerShape(14.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
          ) {
            Box(
              modifier =
                Modifier
                  .background(
                    Brush.horizontalGradient(listOf(Color(0xFF0EA5E9), Color(0xFF2563EB), Color(0xFF7C3AED)))
                  )
                  .padding(horizontal = 22.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = stringResource(R.string.action_create),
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
}

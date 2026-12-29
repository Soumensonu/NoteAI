package com.example.ui.home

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CategoryHierarchyHelper
import com.example.data.model.CategoryItem
import com.example.data.model.ChecklistItem
import com.example.data.model.NoteContentJsonHelper
import com.example.data.model.PaperTemplate
import com.example.data.model.StarterTemplate
import com.example.data.model.SuggestedTagNames
import com.example.data.model.TagItem
import com.example.ui.canvas.PaperTemplatePreview
import com.example.ui.components.AccentColorPalette
import com.example.ui.components.CategoryBadgeIcon
import com.example.ui.components.parseHexColor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateNoteDialog(
  categories: List<CategoryItem> = emptyList(),
  existingTags: List<TagItem> = emptyList(),
  initialCategoryId: Long? = null,
  defaultTemplate: PaperTemplate = PaperTemplate.DOT_GRID,
  onDismiss: () -> Unit,
  onCreate: (
    title: String,
    template: PaperTemplate,
    categoryId: Long?,
    coverColor: String,
    tagNames: List<String>,
    initialBodyText: String,
    initialChecklistJson: String,
  ) -> Unit,
) {
  val focusManager = LocalFocusManager.current

  var title by remember { mutableStateOf("") }
  var selectedStarter by remember { mutableStateOf(StarterTemplate.BLANK) }
  var selectedTemplate by remember { mutableStateOf(defaultTemplate) }
  var selectedCategoryId by remember { mutableStateOf(initialCategoryId) }
  var selectedCoverHex by remember { mutableStateOf(AccentColorPalette.first().hex) }
  var selectedTags by remember { mutableStateOf<Set<String>>(emptySet()) }
  var showCategoryDropdown by remember { mutableStateOf(false) }

  val treeNodes = remember(categories) { CategoryHierarchyHelper.buildTree(categories, emptyList()) }
  val flatCategories = remember(treeNodes) { CategoryHierarchyHelper.flattenWithDepth(treeNodes) }
  val selectedCategoryName =
    selectedCategoryId?.let { id -> categories.firstOrNull { it.id == id }?.name }
      ?: "Uncategorized"
  val tagChoices =
    remember(existingTags) {
      (existingTags.map { it.name } + SuggestedTagNames)
        .distinctBy { it.lowercase() }
        .take(6)
    }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(26.dp),
    containerColor = MaterialTheme.colorScheme.surface,
    title = {
      Text(
        text = stringResource(R.string.create_note_title),
        style = MaterialTheme.typography.headlineSmall,
      )
    },
    text = {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(max = 460.dp)
            .verticalScroll(rememberScrollState())
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
            ) {
              focusManager.clearFocus()
            },
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        OutlinedTextField(
          value = title,
          onValueChange = { title = it },
          label = { Text(stringResource(R.string.create_note_label)) },
          placeholder = { Text(stringResource(R.string.create_note_placeholder)) },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("create_note_title_input"),
        )

        // Starter Templates quick row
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

        // Category assignment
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
                    showCategoryDropdown = true
                  }
                  .testTag("create_note_category_picker"),
              shape = RoundedCornerShape(14.dp),
              color = MaterialTheme.colorScheme.surfaceContainerLow,
              border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
              ) {
                Text(
                  text = selectedCategoryName,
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
              expanded = showCategoryDropdown,
              onDismissRequest = { showCategoryDropdown = false },
            ) {
              DropdownMenuItem(
                text = { Text("Uncategorized") },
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
        }

        // Cover Color
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                      .size(28.dp)
                      .clip(CircleShape)
                      .background(swatch)
                      .border(
                        width = if (isSelected) 2.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                        shape = CircleShape,
                      ),
                  contentAlignment = Alignment.Center,
                ) {
                  if (isSelected) {
                    Icon(
                      imageVector = Icons.Outlined.Check,
                      contentDescription = null,
                      tint = Color.White,
                      modifier = Modifier.size(14.dp),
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
                      .clip(RoundedCornerShape(14.dp))
                      .clickable { selectedTemplate = template }
                      .testTag("create_template_${template.name.lowercase()}"),
                  shape = RoundedCornerShape(14.dp),
                  color =
                    if (isSelected) {
                      MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                      MaterialTheme.colorScheme.surfaceContainerLow
                    },
                  border =
                    BorderStroke(
                      width = if (isSelected) 2.dp else 1.dp,
                      color =
                        if (isSelected) {
                          MaterialTheme.colorScheme.primary
                        } else {
                          MaterialTheme.colorScheme.outlineVariant
                        },
                    ),
                ) {
                  Column(
                    modifier = Modifier.padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                  ) {
                    PaperTemplatePreview(
                      template = template,
                      borderColor =
                        if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.outlineVariant,
                      isSelected = false,
                      modifier = Modifier.fillMaxWidth().height(48.dp),
                    )
                    Text(
                      text = template.displayName,
                      style = MaterialTheme.typography.labelMedium,
                      color =
                        if (isSelected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                    )
                  }
                }
              }
            }
          }
        }

        // Quick Tags
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Text(
            text = "Tags",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
          ) {
            tagChoices.forEach { tagName ->
              val isSelected = tagName in selectedTags
              FilterChip(
                selected = isSelected,
                onClick = {
                  selectedTags =
                    if (isSelected) selectedTags - tagName else selectedTags + tagName
                },
                label = { Text(tagName) },
              )
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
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
          )
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.testTag("confirm_create_note_button"),
      ) {
        Text(stringResource(R.string.action_create))
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

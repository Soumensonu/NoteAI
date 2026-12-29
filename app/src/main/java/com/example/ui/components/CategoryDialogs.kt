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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CategoryDeletionImpact
import com.example.data.model.CategoryHierarchyHelper
import com.example.data.model.CategoryItem

@Composable
fun CategoryEditorDialog(
  title: String,
  initialName: String = "",
  initialParentId: Long? = null,
  initialColorHex: String = AccentColorPalette.first().hex,
  initialIconKey: String = "folder",
  availableCategories: List<CategoryItem>,
  excludedParentIds: Set<Long> = emptySet(),
  allowParentSelection: Boolean = true,
  confirmLabel: String = "Save",
  onDismiss: () -> Unit,
  onConfirm: (name: String, parentId: Long?, colorHex: String, iconKey: String) -> Unit,
) {
  val focusManager = LocalFocusManager.current
  var name by remember { mutableStateOf(initialName) }
  var parentId by remember { mutableStateOf(initialParentId) }
  var colorHex by remember { mutableStateOf(initialColorHex) }
  var iconKey by remember { mutableStateOf(initialIconKey) }
  var showParentDropdown by remember { mutableStateOf(false) }

  val treeNodes = remember(availableCategories) {
    CategoryHierarchyHelper.buildTree(availableCategories, emptyList())
  }
  val flattenedParents = remember(treeNodes, excludedParentIds) {
    CategoryHierarchyHelper.flattenWithDepth(treeNodes)
      .filterNot { (cat, _) -> cat.id in excludedParentIds }
  }
  val selectedParentName =
    parentId?.let { id -> availableCategories.firstOrNull { it.id == id }?.name }
      ?: "Root (Reference Category)"

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(26.dp),
    containerColor = MaterialTheme.colorScheme.surface,
    title = { Text(text = title, style = MaterialTheme.typography.headlineSmall) },
    text = {
      Column(
        modifier =
          Modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp)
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
          value = name,
          onValueChange = { name = it },
          label = { Text("Category name") },
          placeholder = { Text("e.g., Engineering, Design") },
          singleLine = true,
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.fillMaxWidth().testTag("category_name_input"),
        )

        if (allowParentSelection) {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              text = "Parent category",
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
                      showParentDropdown = true
                    }
                    .testTag("category_parent_picker"),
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
                    text = selectedParentName,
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
                expanded = showParentDropdown,
                onDismissRequest = { showParentDropdown = false },
              ) {
                DropdownMenuItem(
                  text = { Text("Root (Reference Category)") },
                  leadingIcon = {
                    if (parentId == null) {
                      Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    } else {
                      Icon(Icons.Rounded.FolderOff, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                  },
                  onClick = {
                    parentId = null
                    showParentDropdown = false
                  },
                )
                flattenedParents.forEach { (cat, depth) ->
                  val indentPrefix = "  ".repeat(depth)
                  DropdownMenuItem(
                    text = { Text("$indentPrefix${cat.name}") },
                    leadingIcon = {
                      if (parentId == cat.id) {
                        Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                      } else {
                        CategoryBadgeIcon(
                          iconKey = cat.icon,
                          accentColor = parseHexColor(cat.colorHex),
                          boxSize = 24.dp,
                          cornerRadius = 6.dp,
                        )
                      }
                    },
                    onClick = {
                      parentId = cat.id
                      showParentDropdown = false
                    },
                  )
                }
              }
            }
          }
        }

        // Accent Color Palette
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Accent color",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            AccentColorPalette.forEach { choice ->
              val isSelected = colorHex.equals(choice.hex, ignoreCase = true)
              val swatchColor = parseHexColor(choice.hex)
              Box(
                modifier =
                  Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable { colorHex = choice.hex },
                contentAlignment = Alignment.Center,
              ) {
                Box(
                  modifier =
                    Modifier
                      .size(32.dp)
                      .clip(CircleShape)
                      .background(swatchColor)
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
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
              }
            }
          }
        }

        // Icon Picker
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Icon",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            val activeAccent = parseHexColor(colorHex)
            CategoryIconChoices.forEach { choice ->
              val isSelected = iconKey == choice.key
              Box(
                modifier =
                  Modifier
                    .minimumInteractiveComponentSize()
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                      if (isSelected) activeAccent.copy(alpha = 0.16f)
                      else MaterialTheme.colorScheme.surfaceContainerLow
                    )
                    .border(
                      width = if (isSelected) 1.5.dp else 1.dp,
                      color = if (isSelected) activeAccent else MaterialTheme.colorScheme.outlineVariant,
                      shape = RoundedCornerShape(12.dp),
                    )
                    .clickable { iconKey = choice.key },
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = choice.icon,
                  contentDescription = choice.label,
                  tint = if (isSelected) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(20.dp),
                )
              }
            }
          }
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          focusManager.clearFocus()
          onConfirm(name.trim().ifEmpty { "New Category" }, parentId, colorHex, iconKey)
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.testTag("confirm_category_button"),
      ) {
        Text(confirmLabel)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

@Composable
fun MoveCategoryDialog(
  category: CategoryItem,
  allCategories: List<CategoryItem>,
  onDismiss: () -> Unit,
  onSelectParent: (Long?) -> Unit,
) {
  val excludedIds = remember(category, allCategories) {
    CategoryHierarchyHelper.collectSelfAndDescendantIds(category.id, allCategories)
  }
  val treeNodes = remember(allCategories) {
    CategoryHierarchyHelper.buildTree(allCategories, emptyList())
  }
  val options = remember(treeNodes, excludedIds) {
    CategoryHierarchyHelper.flattenWithDepth(treeNodes).filterNot { (cat, _) -> cat.id in excludedIds }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(24.dp),
    title = { Text("Move \"${category.name}\"", style = MaterialTheme.typography.headlineSmall) },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Surface(
          modifier =
            Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .clickable { onSelectParent(null) },
          shape = RoundedCornerShape(12.dp),
          color =
            if (category.parentId == null) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(Icons.Rounded.FolderOff, contentDescription = null, modifier = Modifier.size(20.dp))
            Text("Root (Reference Category)", style = MaterialTheme.typography.bodyMedium)
          }
        }
        options.forEach { (candidate, depth) ->
          val isCurrent = category.parentId == candidate.id
          Surface(
            modifier =
              Modifier
                .fillMaxWidth()
                .padding(start = (depth * 14).dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable { onSelectParent(candidate.id) },
            shape = RoundedCornerShape(12.dp),
            color =
              if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
              else MaterialTheme.colorScheme.surfaceContainerLow,
          ) {
            Row(
              modifier = Modifier.padding(12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              CategoryBadgeIcon(
                iconKey = candidate.icon,
                accentColor = parseHexColor(candidate.colorHex),
                boxSize = 26.dp,
                cornerRadius = 7.dp,
              )
              Text(candidate.name, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
              if (isCurrent) {
                Icon(Icons.Outlined.Check, contentDescription = null, modifier = Modifier.size(18.dp))
              }
            }
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

@Composable
fun DeleteCategoryDialog(
  categoryName: String,
  impact: CategoryDeletionImpact,
  onDismiss: () -> Unit,
  onConfirmDelete: () -> Unit,
) {
  val impactSummary = buildString {
    append("Delete \"$categoryName\"?")
    if (impact.subcategoryCount > 0 || impact.affectedNoteCount > 0) {
      append("\n\n")
      if (impact.subcategoryCount > 0) {
        append("• ${impact.subcategoryCount} nested subcategor")
        append(if (impact.subcategoryCount == 1) "y" else "ies")
        append(" will be removed.\n")
      }
      if (impact.affectedNoteCount > 0) {
        append("• ${impact.affectedNoteCount} note")
        append(if (impact.affectedNoteCount == 1) "" else "s")
        append(" will be safely kept under Uncategorized.")
      }
    } else {
      append(" This empty category will be removed.")
    }
  }

  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(24.dp),
    title = { Text("Delete category?", style = MaterialTheme.typography.headlineSmall) },
    text = { Text(impactSummary, style = MaterialTheme.typography.bodyMedium) },
    confirmButton = {
      TextButton(
        onClick = onConfirmDelete,
        modifier = Modifier.testTag("confirm_delete_category_button"),
      ) {
        Text("Delete", color = MaterialTheme.colorScheme.error)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) { Text("Cancel") }
    },
  )
}

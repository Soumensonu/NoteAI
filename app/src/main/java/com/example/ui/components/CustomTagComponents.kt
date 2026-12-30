package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.PreferencesRepository
import com.example.data.model.SuggestedTagNames
import com.example.ui.theme.LocalNoteAiVisuals

/**
 * Builds the ordered, case-insensitively deduplicated list of tag choices:
 * 6 presets first, followed by saved custom tags, followed by any other existing Room tags.
 */
fun mergeTagChoices(
  presetTags: List<String> = SuggestedTagNames,
  customTags: List<String>,
  existingRoomTags: List<String> = emptyList(),
): List<String> {
  val seen = mutableSetOf<String>()
  return buildList {
    (presetTags + customTags + existingRoomTags).forEach { raw ->
      val clean = PreferencesRepository.normalizeTagName(raw)
      if (clean.isNotEmpty() && seen.add(clean.lowercase())) {
        add(clean)
      }
    }
  }
}

fun isCustomTagName(
  tagName: String,
  customTags: List<String>,
  presetTags: List<String> = SuggestedTagNames,
): Boolean {
  val isPreset = presetTags.any { it.equals(tagName, ignoreCase = true) }
  if (isPreset) return false
  return customTags.any { it.equals(tagName, ignoreCase = true) }
}

/**
 * Sleek glassmorphic tag chip that works cleanly in both Light and Dark Mode,
 * supports optional deletion for custom tags via `×` icon or long-press.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GlassTagChip(
  label: String,
  selected: Boolean,
  isCustom: Boolean = false,
  onClick: () -> Unit,
  onDeleteCustom: (() -> Unit)? = null,
  modifier: Modifier = Modifier,
) {
  val visuals = LocalNoteAiVisuals.current
  val cyan = Color(0xFF22D3EE)
  val violet = Color(0xFF8B5CF6)
  val shape = RoundedCornerShape(50)

  val borderBrush =
    when {
      selected && visuals.isDark -> Brush.horizontalGradient(listOf(cyan, violet))
      selected -> Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.secondary))
      visuals.isDark -> Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.12f)))
      else -> Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.outlineVariant, MaterialTheme.colorScheme.outlineVariant))
    }

  val backgroundBrush =
    when {
      selected && visuals.isDark -> Brush.horizontalGradient(listOf(Color(0xFF0EA5E9), Color(0xFF6366F1), Color(0xFF7C3AED)))
      selected -> Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary))
      visuals.isDark -> Brush.horizontalGradient(listOf(Color(0xFF15213B), Color(0xFF15213B)))
      else -> Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.surfaceContainerLow))
    }

  val textColor =
    when {
      selected -> Color.White
      visuals.isDark -> Color(0xFFE6EEFF)
      else -> MaterialTheme.colorScheme.onSurface
    }

  Surface(
    modifier =
      modifier
        .minimumInteractiveComponentSize()
        .clip(shape)
        .combinedClickable(
          onClick = onClick,
          onLongClick = if (isCustom && onDeleteCustom != null) onDeleteCustom else null,
        ),
    shape = shape,
    color = Color.Transparent,
    border = BorderStroke(width = if (selected) 1.2.dp else 0.9.dp, brush = borderBrush),
  ) {
    Row(
      modifier =
        Modifier
          .background(backgroundBrush)
          .padding(
            start = 12.dp,
            end = if (isCustom && onDeleteCustom != null) 6.dp else 12.dp,
            top = 7.dp,
            bottom = 7.dp,
          ),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
      if (selected) {
        Icon(
          imageVector = Icons.Rounded.Check,
          contentDescription = null,
          tint = Color.White,
          modifier = Modifier.size(14.dp),
        )
      }
      Text(
        text = label,
        style = MaterialTheme.typography.labelMedium,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        color = textColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      if (isCustom && onDeleteCustom != null) {
        Box(
          modifier =
            Modifier
              .size(20.dp)
              .clip(CircleShape)
              .background(
                if (selected) Color.White.copy(alpha = 0.22f)
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.16f)
              )
              .clickable(onClick = onDeleteCustom),
          contentAlignment = Alignment.Center,
        ) {
          Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.tag_remove_cd, label),
            tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(12.dp),
          )
        }
      }
    }
  }
}

/**
 * Interactive Tag Picker FlowRow containing the 6 presets, saved custom tags, and an inline
 * "+ Add Tag" chip that expands a compact input field with ImeAction.Done and Add/Check button.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InlineTagPickerSection(
  selectedTags: Set<String>,
  customTags: List<String>,
  existingRoomTags: List<String> = emptyList(),
  onToggleTag: (String) -> Unit,
  onAddCustomTag: (String) -> Unit,
  onRemoveCustomTag: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val visuals = LocalNoteAiVisuals.current
  val focusManager = LocalFocusManager.current
  val cyan = Color(0xFF22D3EE)
  val violet = Color(0xFF8B5CF6)

  var showInlineInput by remember { mutableStateOf(false) }
  var draftTag by remember { mutableStateOf("") }
  var pendingDeleteTag by remember { mutableStateOf<String?>(null) }

  val allChoices =
    remember(customTags, existingRoomTags) {
      mergeTagChoices(
        presetTags = SuggestedTagNames,
        customTags = customTags,
        existingRoomTags = existingRoomTags,
      )
    }

  fun submitDraft() {
    val clean = PreferencesRepository.normalizeTagName(draftTag)
    if (clean.isEmpty()) return
    val existing = allChoices.firstOrNull { it.equals(clean, ignoreCase = true) }
    val resolved = existing ?: clean
    if (existing == null) {
      onAddCustomTag(resolved)
    }
    if (selectedTags.none { it.equals(resolved, ignoreCase = true) }) {
      onToggleTag(resolved)
    }
    draftTag = ""
    showInlineInput = false
    focusManager.clearFocus()
  }

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(7.dp),
      verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
      allChoices.forEach { tagName ->
        val isSelected = selectedTags.any { it.equals(tagName, ignoreCase = true) }
        val isCustom = isCustomTagName(tagName, customTags)
        GlassTagChip(
          label = tagName,
          selected = isSelected,
          isCustom = isCustom,
          onClick = { onToggleTag(tagName) },
          onDeleteCustom = if (isCustom) ({ pendingDeleteTag = tagName }) else null,
          modifier = Modifier.testTag("tag_chip_${tagName.lowercase()}"),
        )
      }

      // "+ Add Tag" trigger chip right beside the tag choices
      Surface(
        modifier =
          Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(50))
            .clickable { showInlineInput = !showInlineInput }
            .testTag("add_tag_inline_chip"),
        shape = RoundedCornerShape(50),
        color =
          if (showInlineInput) {
            if (visuals.isDark) cyan.copy(alpha = 0.22f)
            else MaterialTheme.colorScheme.primaryContainer
          } else {
            Color.Transparent
          },
        border =
          BorderStroke(
            width = 1.dp,
            brush =
              if (visuals.isDark) Brush.horizontalGradient(listOf(cyan.copy(alpha = 0.75f), violet.copy(alpha = 0.75f)))
              else Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primary)),
          ),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Icon(
            imageVector = if (showInlineInput) Icons.Rounded.Close else Icons.Rounded.Add,
            contentDescription = null,
            tint = if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(15.dp),
          )
          Text(
            text = stringResource(R.string.tag_add_chip).removePrefix("+ "),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (visuals.isDark) Color(0xFF67E8F9) else MaterialTheme.colorScheme.primary,
            maxLines = 1,
          )
        }
      }
    }

    AnimatedVisibility(
      visible = showInlineInput,
      enter = expandVertically() + fadeIn(),
      exit = shrinkVertically() + fadeOut(),
    ) {
      Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (visuals.isDark) Color(0xFF121E36) else MaterialTheme.colorScheme.surfaceContainerLow,
        border =
          BorderStroke(
            width = 1.dp,
            brush =
              if (visuals.isDark) Brush.horizontalGradient(listOf(cyan.copy(alpha = 0.5f), violet.copy(alpha = 0.45f)))
              else Brush.horizontalGradient(listOf(MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), MaterialTheme.colorScheme.outlineVariant)),
          ),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          OutlinedTextField(
            value = draftTag,
            onValueChange = { draftTag = it },
            placeholder = {
              Text(
                text = stringResource(R.string.tag_input_placeholder),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submitDraft() }),
            modifier = Modifier.weight(1f).testTag("inline_custom_tag_input"),
          )
          Surface(
            modifier =
              Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(12.dp))
                .clickable(enabled = PreferencesRepository.normalizeTagName(draftTag).isNotEmpty()) {
                  submitDraft()
                }
                .testTag("inline_custom_tag_confirm_btn"),
            shape = RoundedCornerShape(12.dp),
            color =
              if (PreferencesRepository.normalizeTagName(draftTag).isNotEmpty()) MaterialTheme.colorScheme.primary
              else MaterialTheme.colorScheme.surfaceVariant,
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = stringResource(R.string.tag_add_action),
                tint =
                  if (PreferencesRepository.normalizeTagName(draftTag).isNotEmpty()) MaterialTheme.colorScheme.onPrimary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = stringResource(R.string.tag_add_action),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color =
                  if (PreferencesRepository.normalizeTagName(draftTag).isNotEmpty()) MaterialTheme.colorScheme.onPrimary
                  else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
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
        pendingDeleteTag = null
      },
    )
  }
}

@Composable
fun CustomTagDeleteDialog(
  tagName: String,
  onDismiss: () -> Unit,
  onConfirm: () -> Unit,
) {
  val visuals = LocalNoteAiVisuals.current
  AlertDialog(
    onDismissRequest = onDismiss,
    shape = RoundedCornerShape(24.dp),
    containerColor = if (visuals.isDark) Color(0xFF0E172B) else MaterialTheme.colorScheme.surface,
    titleContentColor = MaterialTheme.colorScheme.onSurface,
    textContentColor = MaterialTheme.colorScheme.onSurface,
    title = { Text(stringResource(R.string.tag_delete_title)) },
    text = { Text(stringResource(R.string.tag_delete_body, tagName)) },
    confirmButton = {
      TextButton(
        onClick = onConfirm,
        modifier = Modifier.testTag("confirm_delete_custom_tag_btn"),
      ) {
        Text(stringResource(R.string.action_delete), color = MaterialTheme.colorScheme.error)
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text(stringResource(R.string.action_cancel))
      }
    },
  )
}

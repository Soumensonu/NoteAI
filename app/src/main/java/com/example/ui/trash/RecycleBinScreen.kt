package com.example.ui.trash

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.NoteItem
import com.example.data.model.StickyNoteItem
import com.example.ui.components.GlassSurfaceCard
import com.example.ui.components.NoteAiAmbientBackground
import java.util.concurrent.TimeUnit

@Composable
fun RecycleBinScreen(
  trashedNotes: List<NoteItem>,
  trashedStickyNotes: List<StickyNoteItem>,
  onBack: () -> Unit,
  onRestoreNote: (String) -> Unit,
  onDeleteNoteForever: (String) -> Unit,
  onRestoreSticky: (String) -> Unit,
  onDeleteStickyForever: (String) -> Unit,
  onEmptyTrash: () -> Unit,
  modifier: Modifier = Modifier,
) {
  BackHandler(onBack = onBack)
  var showEmptyConfirm by remember { mutableStateOf(false) }
  val isEmpty = trashedNotes.isEmpty() && trashedStickyNotes.isEmpty()

  NoteAiAmbientBackground(
    modifier =
      modifier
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
          modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 12.dp, top = 10.dp, bottom = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = onBack, modifier = Modifier.testTag("trash_back_btn")) {
            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
          }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = stringResource(R.string.trash_title),
            style = MaterialTheme.typography.headlineSmall,
          )
          Text(
            text = stringResource(R.string.trash_auto_cleanup_note),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (!isEmpty) {
          IconButton(
            onClick = { showEmptyConfirm = true },
            modifier = Modifier.testTag("trash_empty_all_btn"),
          ) {
            Icon(
              Icons.Outlined.DeleteSweep,
              contentDescription = stringResource(R.string.trash_empty_all),
              tint = MaterialTheme.colorScheme.error,
            )
          }
        }
      }

      if (isEmpty) {
        Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
          GlassSurfaceCard(shape = RoundedCornerShape(24.dp)) {
            Column(
              modifier = Modifier.padding(28.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Text(
                text = stringResource(R.string.trash_empty_title),
                style = MaterialTheme.typography.titleLarge,
              )
              Text(
                text = stringResource(R.string.trash_empty_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        LazyColumn(
          contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.fillMaxSize().testTag("trash_list"),
        ) {
          if (trashedNotes.isNotEmpty()) {
            item(key = "header_notes") {
              Text(
                text = stringResource(R.string.filter_notes),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            items(trashedNotes, key = { "n_${it.id}" }) { note ->
              TrashItemRow(
                title = note.title,
                daysLeft = daysRemaining(note.trashedAt),
                isSticky = false,
                onRestore = { onRestoreNote(note.id) },
                onDeleteForever = { onDeleteNoteForever(note.id) },
              )
            }
          }
          if (trashedStickyNotes.isNotEmpty()) {
            item(key = "header_stickies") {
              Text(
                text = stringResource(R.string.sticky_board_title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp),
              )
            }
            items(trashedStickyNotes, key = { "s_${it.id}" }) { sticky ->
              TrashItemRow(
                title = sticky.title.ifBlank { sticky.content.take(36).ifBlank { stringResource(R.string.sticky_untitled) } },
                daysLeft = daysRemaining(sticky.trashedAt),
                isSticky = true,
                onRestore = { onRestoreSticky(sticky.id) },
                onDeleteForever = { onDeleteStickyForever(sticky.id) },
              )
            }
          }
        }
      }
    }
  }
  }

  if (showEmptyConfirm) {
    AlertDialog(
      onDismissRequest = { showEmptyConfirm = false },
      shape = RoundedCornerShape(24.dp),
      title = { Text(stringResource(R.string.trash_empty_all)) },
      text = { Text(stringResource(R.string.trash_empty_confirm_body)) },
      confirmButton = {
        Button(
          onClick = {
            showEmptyConfirm = false
            onEmptyTrash()
          },
          colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
        ) {
          Text(stringResource(R.string.trash_delete_forever))
        }
      },
      dismissButton = {
        TextButton(onClick = { showEmptyConfirm = false }) { Text(stringResource(R.string.action_cancel)) }
      },
    )
  }
}

@Composable
private fun TrashItemRow(
  title: String,
  daysLeft: Int,
  isSticky: Boolean,
  onRestore: () -> Unit,
  onDeleteForever: () -> Unit,
) {
  GlassSurfaceCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Icon(
        imageVector = if (isSticky) Icons.Outlined.StickyNote2 else Icons.Outlined.Description,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
      )
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = title,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = stringResource(R.string.trash_days_remaining, daysLeft),
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
      IconButton(onClick = onRestore) {
        Icon(
          Icons.Outlined.RestoreFromTrash,
          contentDescription = stringResource(R.string.trash_restore),
          tint = MaterialTheme.colorScheme.primary,
        )
      }
      IconButton(onClick = onDeleteForever) {
        Icon(
          Icons.Outlined.DeleteForever,
          contentDescription = stringResource(R.string.trash_delete_forever),
          tint = MaterialTheme.colorScheme.error,
        )
      }
    }
  }
}

private fun daysRemaining(trashedAtMs: Long?): Int {
  if (trashedAtMs == null) return 30
  val elapsedDays = TimeUnit.MILLISECONDS.toDays((System.currentTimeMillis() - trashedAtMs).coerceAtLeast(0L))
  return (30 - elapsedDays.toInt()).coerceIn(0, 30)
}

package com.example.ui.canvas

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.media.NoteImageHelper
import com.example.data.model.ChecklistItem
import com.example.data.model.NoteItem
import com.example.ui.components.GlassSurfaceCard
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteTextChecklistPanel(
  bodyText: String,
  checklist: List<ChecklistItem>,
  autoMoveCompleted: Boolean,
  imagePaths: List<String>,
  isExtractingOcr: Boolean,
  otherNotes: List<NoteItem>,
  onBodyTextChange: (String) -> Unit,
  onToggleChecklistItem: (String, Boolean) -> Unit,
  onAddChecklistItem: (String) -> Unit,
  onRemoveChecklistItem: (String) -> Unit,
  onToggleAutoMoveCompleted: (Boolean) -> Unit,
  onImageAdded: (String) -> Unit,
  onImageRemoved: (String) -> Unit,
  onExtractOcrFromImage: (String) -> Unit,
  onJumpToNote: (String) -> Unit,
  onShowMessage: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var newTaskText by remember { mutableStateOf("") }
  var showLinkMenu by remember { mutableStateOf(false) }

  val photoPicker = rememberLauncherForActivityResult(
    ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      scope.launch {
        val saved = NoteImageHelper.importImageFromUri(context, uri)
        if (saved != null) {
          onImageAdded(saved.absolutePath)
        } else {
          onShowMessage("Could not import image.")
        }
      }
    }
  }

  val dictationLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.StartActivityForResult()
  ) { result ->
    if (result.resultCode == Activity.RESULT_OK) {
      val spoken = result.data
        ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        ?.firstOrNull()
        ?.trim()
      if (!spoken.isNullOrEmpty()) {
        val next = if (bodyText.isBlank()) spoken else "$bodyText\n$spoken"
        onBodyTextChange(next)
      }
    }
  }

  val orderedChecklist = remember(checklist, autoMoveCompleted) {
    if (autoMoveCompleted) checklist.sortedBy { it.isChecked } else checklist
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .verticalScroll(rememberScrollState())
      .padding(start = 16.dp, end = 16.dp, top = 128.dp, bottom = 120.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Quick Tools Row: Voice Dictation, Insert [[Link]], Attach Photo
    Row(
      modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      FilterChip(
        selected = false,
        onClick = {
          val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, context.getString(R.string.voice_dictate_prompt))
          }
          runCatching { dictationLauncher.launch(intent) }
            .onFailure { onShowMessage(context.getString(R.string.voice_dictate_unavailable)) }
        },
        leadingIcon = { Icon(Icons.Outlined.Mic, contentDescription = null, modifier = Modifier.size(16.dp)) },
        label = { Text(stringResource(R.string.voice_dictate)) },
      )

      Box {
        FilterChip(
          selected = false,
          onClick = { showLinkMenu = true },
          leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(16.dp)) },
          label = { Text(stringResource(R.string.insert_note_link)) },
        )
        DropdownMenu(expanded = showLinkMenu, onDismissRequest = { showLinkMenu = false }) {
          if (otherNotes.isEmpty()) {
            DropdownMenuItem(
              text = { Text(stringResource(R.string.no_other_notes_to_link)) },
              onClick = { showLinkMenu = false },
            )
          } else {
            otherNotes.take(15).forEach { target ->
              DropdownMenuItem(
                text = { Text(target.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                onClick = {
                  showLinkMenu = false
                  val token = "[[${target.title}]]"
                  val next = if (bodyText.isBlank()) token else "$bodyText $token"
                  onBodyTextChange(next)
                },
              )
            }
          }
        }
      }

      FilterChip(
        selected = false,
        onClick = {
          photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        },
        leadingIcon = { Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp)) },
        label = { Text(stringResource(R.string.attach_image)) },
      )
    }

    // Body Text Card
    GlassSurfaceCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
      OutlinedTextField(
        value = bodyText,
        onValueChange = onBodyTextChange,
        placeholder = { Text(stringResource(R.string.note_text_placeholder)) },
        minLines = 6,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth().padding(10.dp).testTag("note_body_text_input"),
      )
    }

    // Clickable [[Note Title]] jump chips detected inside text
    val linkedMatches = remember(bodyText, otherNotes) {
      otherNotes.filter { bodyText.contains("[[${it.title}]]", ignoreCase = true) }
    }
    if (linkedMatches.isNotEmpty()) {
      FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        linkedMatches.forEach { target ->
          Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
            modifier = Modifier.clip(RoundedCornerShape(50)).clickable { onJumpToNote(target.id) },
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
              Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
              Text(target.title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
          }
        }
      }
    }

    // Interactive Checklist Card
    GlassSurfaceCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
      Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(stringResource(R.string.checklist_title), style = MaterialTheme.typography.titleMedium)
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(stringResource(R.string.checklist_auto_sort), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Switch(checked = autoMoveCompleted, onCheckedChange = onToggleAutoMoveCompleted)
          }
        }

        orderedChecklist.forEach { item ->
          Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Checkbox(
              checked = item.isChecked,
              onCheckedChange = { checked -> onToggleChecklistItem(item.id, checked) },
            )
            Text(
              text = item.text,
              style = MaterialTheme.typography.bodyMedium,
              textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
              color = if (item.isChecked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
              modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { onRemoveChecklistItem(item.id) }) {
              Icon(Icons.Outlined.Close, contentDescription = "Remove task", modifier = Modifier.size(18.dp))
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = newTaskText,
            onValueChange = { newTaskText = it },
            placeholder = { Text(stringResource(R.string.checklist_add_hint)) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f).testTag("note_checklist_input"),
          )
          IconButton(
            onClick = {
              val clean = newTaskText.trim()
              if (clean.isNotEmpty()) {
                onAddChecklistItem(clean)
                newTaskText = ""
              }
            },
            modifier = Modifier.testTag("note_checklist_add_btn"),
          ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add task", tint = MaterialTheme.colorScheme.primary)
          }
        }
      }
    }

    // Attached Images & OCR Card
    if (imagePaths.isNotEmpty()) {
      GlassSurfaceCard(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp)) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Text(stringResource(R.string.attached_images_title), style = MaterialTheme.typography.titleMedium)
          Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            imagePaths.forEach { path ->
              var bmp by remember(path) { mutableStateOf<Bitmap?>(null) }
              LaunchedEffect(path) { bmp = NoteImageHelper.loadThumbnail(path, 360) }
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Box(modifier = Modifier.size(120.dp).clip(RoundedCornerShape(14.dp))) {
                  bmp?.let {
                    Image(
                      bitmap = it.asImageBitmap(),
                      contentDescription = "Attached photo",
                      contentScale = ContentScale.Crop,
                      modifier = Modifier.fillMaxSize(),
                    )
                  }
                  Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
                  ) {
                    IconButton(onClick = { onImageRemoved(path) }) {
                      Icon(Icons.Outlined.Close, contentDescription = "Remove photo", modifier = Modifier.size(16.dp))
                    }
                  }
                }
                TextButton(
                  enabled = !isExtractingOcr,
                  onClick = { onExtractOcrFromImage(path) },
                ) {
                  if (isExtractingOcr) {
                    CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                  } else {
                    Icon(Icons.Outlined.DocumentScanner, contentDescription = null, modifier = Modifier.size(15.dp))
                  }
                  Spacer(Modifier.size(4.dp))
                  Text(stringResource(R.string.extract_ocr))
                }
              }
            }
          }
        }
      }
    }
  }
}

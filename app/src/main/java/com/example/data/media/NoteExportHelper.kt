package com.example.data.media

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.local.NoteAudioEntity
import com.example.data.model.NoteContentJsonHelper
import com.example.data.model.NoteItem
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Formats and exports notes into clean Markdown (.md) or Plain Text (.txt) files
 * and shares them securely via FileProvider.
 */
object NoteExportHelper {

  fun buildMarkdown(
    note: NoteItem,
    audioClips: List<NoteAudioEntity> = emptyList(),
  ): String = buildString {
    appendLine("# ${note.title}")
    val dateFmt = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
    appendLine("_Updated: ${dateFmt.format(Date(note.updatedAt))}_")
    if (note.tags.isNotEmpty()) {
      appendLine()
      appendLine(note.tags.joinToString(" ") { "#${it.name.replace(' ', '_')}" })
    }
    if (note.bodyText.isNotBlank()) {
      appendLine()
      appendLine(note.bodyText.trim())
    }
    val checklist = NoteContentJsonHelper.parseChecklist(note.checklistJson)
    if (checklist.isNotEmpty()) {
      appendLine()
      appendLine("## Checklist")
      checklist.forEach { item ->
        val mark = if (item.isChecked) "x" else " "
        appendLine("- [$mark] ${item.text}")
      }
    }
    if (note.ocrText.isNotBlank()) {
      appendLine()
      appendLine("## Extracted Text / OCR")
      appendLine(note.ocrText.trim())
    }
    val transcripts = audioClips.filter { it.transcript.isNotBlank() }
    if (transcripts.isNotEmpty()) {
      appendLine()
      appendLine("## Audio Transcripts")
      transcripts.forEachIndexed { idx, clip ->
        appendLine("### Clip ${idx + 1}")
        appendLine(clip.transcript.trim())
      }
    }
  }.trimEnd() + "\n"

  fun buildPlainText(
    note: NoteItem,
    audioClips: List<NoteAudioEntity> = emptyList(),
  ): String = buildString {
    appendLine(note.title)
    appendLine("=".repeat(note.title.length.coerceIn(6, 40)))
    if (note.tags.isNotEmpty()) {
      appendLine("Tags: ${note.tags.joinToString(", ") { it.name }}")
    }
    if (note.bodyText.isNotBlank()) {
      appendLine()
      appendLine(note.bodyText.trim())
    }
    val checklist = NoteContentJsonHelper.parseChecklist(note.checklistJson)
    if (checklist.isNotEmpty()) {
      appendLine()
      appendLine("Checklist:")
      checklist.forEach { item ->
        val mark = if (item.isChecked) "[✓]" else "[ ]"
        appendLine("$mark ${item.text}")
      }
    }
    if (note.ocrText.isNotBlank()) {
      appendLine()
      appendLine("Extracted Text:")
      appendLine(note.ocrText.trim())
    }
    val transcripts = audioClips.filter { it.transcript.isNotBlank() }
    if (transcripts.isNotEmpty()) {
      appendLine()
      appendLine("Audio Transcripts:")
      transcripts.forEachIndexed { idx, clip ->
        appendLine("Clip ${idx + 1}: ${clip.transcript.trim()}")
      }
    }
  }.trimEnd() + "\n"

  fun shareTextFile(
    context: Context,
    title: String,
    content: String,
    extension: String,
    mimeType: String,
  ) {
    val safeName = title.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(40).ifBlank { "note" }
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, "$safeName.$extension")
    file.writeText(content, Charsets.UTF_8)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = mimeType
      putExtra(Intent.EXTRA_STREAM, uri)
      putExtra(Intent.EXTRA_SUBJECT, title)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, "Share $extension file"))
  }
}

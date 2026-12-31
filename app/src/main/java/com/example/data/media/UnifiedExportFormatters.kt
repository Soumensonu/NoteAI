package com.example.data.media

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.data.model.ChecklistItem
import com.example.data.model.RichBlock
import com.example.data.model.RichBlockType
import com.example.data.model.RichLinkHelper
import com.example.data.model.RichMcqData
import com.example.data.model.RichPageDocument
import com.example.data.model.RichPageJsonHelper
import com.example.data.model.RichSpanStyle
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object UnifiedExportFormatters {

  private const val EXPORTS_DIR = "exports"
  private const val TEMP_TTL_MS = 24L * 60L * 60L * 1000L

  private val backupJson = Json {
    prettyPrint = true
    encodeDefaults = true
    ignoreUnknownKeys = true
  }

  fun getExportsDir(context: Context): File =
    File(context.cacheDir, EXPORTS_DIR).apply { if (!exists()) mkdirs() }

  fun sanitizeFileName(raw: String): String =
    raw.trim().replace(Regex("[^a-zA-Z0-9._-]+"), "_").trim('_').take(48).ifBlank { "NoteAI_Export" }

  suspend fun cleanupOldExports(context: Context) {
    withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      listOf(
        File(context.cacheDir, EXPORTS_DIR),
        File(context.cacheDir, "exported_pdfs"),
      ).forEach { dir ->
        if (!dir.exists() || !dir.isDirectory) return@forEach
        dir.listFiles()?.forEach { file ->
          if (file.isFile && now - file.lastModified() > TEMP_TTL_MS) {
            runCatching { file.delete() }
          }
        }
      }
    }
  }

  fun copyToClipboard(context: Context, label: String, text: String) {
    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cb.setPrimaryClip(ClipData.newPlainText(label, text))
  }

  fun sharePlainText(context: Context, title: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = "text/plain"
      putExtra(Intent.EXTRA_SUBJECT, title)
      putExtra(Intent.EXTRA_TEXT, text)
    }
    context.startActivity(Intent.createChooser(intent, "Share Note"))
  }

  fun shareFileViaProvider(
    context: Context,
    file: File,
    title: String,
    mimeType: String,
    chooserTitle: String = "Share $title",
  ) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
      type = mimeType
      putExtra(Intent.EXTRA_STREAM, uri)
      putExtra(Intent.EXTRA_SUBJECT, title)
      clipData = ClipData.newUri(context.contentResolver, title, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, chooserTitle))
  }

  suspend fun writeTempTextFile(
    context: Context,
    title: String,
    extension: String,
    content: String,
  ): File = withContext(Dispatchers.IO) {
    cleanupOldExports(context)
    val safeName = sanitizeFileName(title)
    val file = File(getExportsDir(context), "${safeName}.$extension")
    file.writeText(content, Charsets.UTF_8)
    file
  }

  // ---- Plain Text Export ----
  fun buildPlainText(content: ShareableContent, includeAnswers: Boolean): String = buildString {
    val dateFmt = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
    when (content) {
      is ShareableContent.RichPageContent -> {
        appendLine("${content.document.iconEmoji} ${content.displayTitle}")
        appendLine("Updated: ${dateFmt.format(Date(content.updatedAt))}")
        if (content.tags.isNotEmpty()) appendLine("Tags: ${content.tags.joinToString(", ")}")
        appendLine()
        var numIdx = 1
        content.document.blocks.forEach { block ->
          if (block.type != RichBlockType.NUMBERED) numIdx = 1
          when (block.type) {
            RichBlockType.H1, RichBlockType.TOGGLE_H1,
            RichBlockType.H2, RichBlockType.TOGGLE_H2,
            RichBlockType.H3, RichBlockType.TOGGLE_H3,
            RichBlockType.H4 -> {
              appendLine()
              appendLine(formatInlinePlain(block.text, block.spans))
              appendLine("-".repeat(block.text.length.coerceIn(4, 36)))
            }
            RichBlockType.BULLET -> appendLine("• ${formatInlinePlain(block.text, block.spans)}")
            RichBlockType.NUMBERED -> appendLine("${numIdx++}. ${formatInlinePlain(block.text, block.spans)}")
            RichBlockType.TODO -> appendLine("${if (block.isChecked) "[✓]" else "[ ]"} ${formatInlinePlain(block.text, block.spans)}")
            RichBlockType.CALLOUT -> appendLine("Note: ${formatInlinePlain(block.text, block.spans)}")
            RichBlockType.QUOTE -> appendLine("\"${formatInlinePlain(block.text, block.spans)}\"")
            RichBlockType.CODE -> appendLine(block.text)
            RichBlockType.DIVIDER -> appendLine("────────────")
            RichBlockType.TABLE -> {
              block.table?.normalizedCells()?.forEach { row ->
                appendLine(row.joinToString(" | "))
              }
              appendLine()
            }
            RichBlockType.MCQ -> {
              block.mcq?.let { appendMcqPlain(it, includeAnswers) }
            }
            RichBlockType.TOC -> {
              val headings = RichPageJsonHelper.headingsForToc(content.document)
              if (headings.isNotEmpty()) {
                appendLine("Contents:")
                headings.forEach { appendLine("• ${it.text.ifBlank { it.type.label }}") }
                appendLine()
              }
            }
            RichBlockType.IMAGE -> appendLine("[Image: ${block.mediaTitle.ifBlank { "Photo" }}]")
            RichBlockType.VIDEO -> appendLine("[Video: ${block.mediaTitle.ifBlank { "Clip" }}]")
            RichBlockType.AUDIO -> appendLine("[Audio: ${block.mediaTitle.ifBlank { "Voice Note" }}]")
            RichBlockType.PDF -> appendLine("[PDF: ${block.mediaTitle.ifBlank { "Document" }}]")
            RichBlockType.CARD_GRID -> {
              block.cardGrid?.cards?.forEach { c ->
                appendLine("${c.emoji} [${c.badge}] ${c.title}: ${c.body}".trim())
              }
              appendLine()
            }
            RichBlockType.STYLED_BOX -> {
              block.styledBox?.let { b ->
                appendLine("${b.emoji} ${b.title}".trim())
                if (b.body.isNotBlank()) appendLine(b.body)
                appendLine()
              }
            }
            RichBlockType.MATRIX_2X2 -> {
              block.matrix?.let { mx ->
                if (mx.title.isNotBlank()) appendLine(mx.title)
                mx.normalizedQuadrants().forEach { q ->
                  appendLine("[${q.label}] ${q.body.replace("\n", " | ")}")
                }
                appendLine()
              }
            }
            RichBlockType.STEP_FLOW -> {
              block.stepFlow?.let { sf ->
                if (sf.title.isNotBlank()) appendLine(sf.title)
                sf.steps.forEachIndexed { idx, s ->
                  appendLine("${s.label}. ${s.title} — ${s.body}")
                  if (idx < sf.steps.lastIndex) appendLine("  ↓")
                }
                appendLine()
              }
            }
            RichBlockType.MIND_MAP -> {
              block.mindMap?.let { mm ->
                appendLine(com.example.data.model.MindMapEngine.toPlainText(mm))
                appendLine()
              }
            }
            RichBlockType.TOGGLE -> appendLine("▸ ${formatInlinePlain(block.text, block.spans)}")
            RichBlockType.TEXT -> {
              val t = formatInlinePlain(block.text, block.spans)
              if (t.isNotBlank()) appendLine(t)
            }
          }
        }
      }

      is ShareableContent.SimpleNoteContent -> {
        appendLine(content.displayTitle)
        appendLine("=".repeat(content.displayTitle.length.coerceIn(6, 40)))
        if (content.tags.isNotEmpty()) appendLine("Tags: ${content.tags.joinToString(", ")}")
        val body = formatInlinePlain(content.bodyText, content.bodySpans).trim()
        if (body.isNotEmpty()) {
          appendLine()
          appendLine(body)
        }
        appendChecklistPlain(content.checklist)
        if (content.ocrText.isNotBlank()) {
          appendLine()
          appendLine("Extracted Text:")
          appendLine(content.ocrText.trim())
        }
        if (content.audioTranscripts.isNotEmpty()) {
          appendLine()
          appendLine("Audio Transcripts:")
          content.audioTranscripts.forEachIndexed { idx, t ->
            appendLine("Clip ${idx + 1}: ${t.trim()}")
          }
        }
      }

      is ShareableContent.InkCanvasContent -> {
        appendLine(content.displayTitle)
        appendLine("=".repeat(content.displayTitle.length.coerceIn(6, 40)))
        appendLine("Canvas • Page ${content.pageIndex + 1} of ${content.totalPageCount}")
        content.textBoxes.forEach { tb ->
          if (tb.text.isNotBlank()) {
            appendLine()
            appendLine(tb.text.trim())
          }
        }
        content.shapes.forEach { shape ->
          if (shape.labelText.isNotBlank()) {
            appendLine()
            appendLine("[${shape.kind.displayName}] ${shape.labelText.trim()}")
          }
        }
        content.tables.forEach { tbl ->
          appendLine()
          tbl.normalizedCells().forEach { row -> appendLine(row.joinToString(" | ")) }
        }
        if (content.bodyText.isNotBlank()) {
          appendLine()
          appendLine(content.bodyText.trim())
        }
        appendChecklistPlain(content.checklist)
      }

      is ShareableContent.StickyNoteContent -> {
        appendLine(content.displayTitle)
        if (content.item.content.isNotBlank()) {
          appendLine()
          appendLine(content.item.content.trim())
        }
        appendChecklistPlain(content.checklist)
      }

      is ShareableContent.StudyKitQuizContent -> {
        appendLine(content.displayTitle)
        if (content.subtitle.isNotBlank()) appendLine(content.subtitle)
        appendLine()
        if (content.mcqs.isNotEmpty()) {
          if (!includeAnswers) appendLine("Question Paper (Answers Hidden)")
          content.mcqs.forEachIndexed { idx, mcq ->
            appendMcqPlain(mcq, includeAnswers, questionNumber = idx + 1)
          }
        } else if (content.markdownContent.isNotBlank()) {
          appendLine(content.markdownContent.trim())
        }
      }
    }
  }.trimEnd() + "\n"

  private fun StringBuilder.appendChecklistPlain(checklist: List<ChecklistItem>) {
    if (checklist.isEmpty()) return
    appendLine()
    appendLine("Checklist:")
    checklist.forEach { item ->
      appendLine("${if (item.isChecked) "[✓]" else "[ ]"} ${item.text}")
    }
  }

  private fun StringBuilder.appendMcqPlain(
    mcq: RichMcqData,
    includeAnswers: Boolean,
    questionNumber: Int? = null,
  ) {
    val prefix = if (questionNumber != null) "Q$questionNumber. " else "Q: "
    appendLine("$prefix${mcq.question}")
    mcq.normalizedOptions().forEachIndexed { i, opt ->
      val mark = if (includeAnswers && i == mcq.correctIndex) "  ✓ (Correct)" else ""
      appendLine("  ${'A' + i}. $opt$mark")
    }
    if (includeAnswers && mcq.explanation.isNotBlank()) {
      appendLine("  Explanation: ${mcq.explanation}")
    }
    appendLine()
  }

  // ---- Markdown Export ----
  fun buildMarkdown(content: ShareableContent, includeAnswers: Boolean): String = buildString {
    val dateFmt = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
    when (content) {
      is ShareableContent.RichPageContent -> {
        appendLine("# ${content.document.iconEmoji} ${content.displayTitle}")
        appendLine("_Updated: ${dateFmt.format(Date(content.updatedAt))}_")
        if (content.tags.isNotEmpty()) {
          appendLine()
          appendLine(content.tags.joinToString(" ") { "#${it.replace(' ', '_')}" })
        }
        appendLine()
        var numIdx = 1
        content.document.blocks.forEach { block ->
          if (block.type != RichBlockType.NUMBERED) numIdx = 1
          val formatted = formatInlineMarkdown(block.text, block.spans)
          when (block.type) {
            RichBlockType.H1, RichBlockType.TOGGLE_H1 -> appendLine("# $formatted\n")
            RichBlockType.H2, RichBlockType.TOGGLE_H2 -> appendLine("## $formatted\n")
            RichBlockType.H3, RichBlockType.TOGGLE_H3 -> appendLine("### $formatted\n")
            RichBlockType.H4 -> appendLine("#### $formatted\n")
            RichBlockType.BULLET -> appendLine("- $formatted")
            RichBlockType.NUMBERED -> appendLine("${numIdx++}. $formatted")
            RichBlockType.TODO -> appendLine("- [${if (block.isChecked) "x" else " "}] $formatted")
            RichBlockType.TOGGLE -> appendLine("> **$formatted**\n")
            RichBlockType.CALLOUT -> appendLine("> 💡 $formatted\n")
            RichBlockType.QUOTE -> appendLine("> _${formatted}_\n")
            RichBlockType.CODE -> appendLine("```\n${block.text}\n```\n")
            RichBlockType.DIVIDER -> appendLine("---\n")
            RichBlockType.TABLE -> {
              val tbl = block.table ?: return@forEach
              val rows = tbl.normalizedCells()
              rows.forEachIndexed { idx, row ->
                appendLine("| ${row.joinToString(" | ") { it.replace("|", "\\|").replace("\n", " ") }} |")
                if (idx == 0 && tbl.hasHeaderRow) {
                  appendLine("| ${row.joinToString(" | ") { "---" }} |")
                }
              }
              appendLine()
            }
            RichBlockType.MCQ -> {
              block.mcq?.let { appendMcqMarkdown(it, includeAnswers) }
            }
            RichBlockType.TOC -> {
              val headings = RichPageJsonHelper.headingsForToc(content.document)
              if (headings.isNotEmpty()) {
                appendLine("**Table of Contents**")
                headings.forEach { appendLine("- ${it.text.ifBlank { it.type.label }}") }
                appendLine()
              }
            }
            RichBlockType.IMAGE -> appendLine("![${block.mediaTitle.ifBlank { "Image" }}](${block.mediaPath.orEmpty()})\n")
            RichBlockType.VIDEO -> appendLine("**[Video]** ${block.mediaTitle.ifBlank { "Clip" }}\n")
            RichBlockType.AUDIO -> appendLine("**[Audio]** ${block.mediaTitle.ifBlank { "Voice Note" }}\n")
            RichBlockType.PDF -> appendLine("**[PDF]** ${block.mediaTitle.ifBlank { "Document" }}\n")
            RichBlockType.CARD_GRID -> {
              block.cardGrid?.cards?.forEach { c ->
                appendLine("### ${c.emoji} `[${c.badge}]` ${c.title}")
                if (c.body.isNotBlank()) appendLine(c.body)
                appendLine()
              }
            }
            RichBlockType.STYLED_BOX -> {
              block.styledBox?.let { b ->
                appendLine("> **${b.emoji} ${b.title}**")
                if (b.body.isNotBlank()) appendLine("> ${b.body.replace("\n", "\n> ")}")
                appendLine()
              }
            }
            RichBlockType.MATRIX_2X2 -> {
              block.matrix?.let { mx ->
                if (mx.title.isNotBlank()) appendLine("### ${mx.title}\n")
                val qs = mx.normalizedQuadrants()
                appendLine("| ${qs[0].label} | ${qs[1].label} |")
                appendLine("| --- | --- |")
                appendLine("| ${qs[0].body.replace("\n", " • ")} | ${qs[1].body.replace("\n", " • ")} |")
                appendLine("| **${qs[2].label}** | **${qs[3].label}** |")
                appendLine("| ${qs[2].body.replace("\n", " • ")} | ${qs[3].body.replace("\n", " • ")} |")
                appendLine()
              }
            }
            RichBlockType.STEP_FLOW -> {
              block.stepFlow?.let { sf ->
                if (sf.title.isNotBlank()) appendLine("### ${sf.title}\n")
                sf.steps.forEachIndexed { idx, s ->
                  appendLine("- **${s.label}. ${s.title}** — ${s.body}")
                  if (idx < sf.steps.lastIndex) appendLine("  ↓")
                }
                appendLine()
              }
            }
            RichBlockType.MIND_MAP -> {
              block.mindMap?.let { mm ->
                appendLine(com.example.data.model.MindMapEngine.toMarkdown(mm))
                appendLine()
              }
            }
            RichBlockType.TEXT -> {
              if (formatted.isNotBlank()) appendLine("$formatted\n")
            }
          }
        }
      }

      is ShareableContent.SimpleNoteContent -> {
        appendLine("# ${content.displayTitle}")
        appendLine("_Updated: ${dateFmt.format(Date(content.updatedAt))}_")
        if (content.tags.isNotEmpty()) {
          appendLine()
          appendLine(content.tags.joinToString(" ") { "#${it.replace(' ', '_')}" })
        }
        val body = formatInlineMarkdown(content.bodyText, content.bodySpans).trim()
        if (body.isNotEmpty()) {
          appendLine()
          appendLine(body)
        }
        if (content.checklist.isNotEmpty()) {
          appendLine()
          appendLine("## Checklist")
          content.checklist.forEach { item ->
            appendLine("- [${if (item.isChecked) "x" else " "}] ${item.text}")
          }
        }
        if (content.ocrText.isNotBlank()) {
          appendLine()
          appendLine("## Extracted Text")
          appendLine(content.ocrText.trim())
        }
        if (content.audioTranscripts.isNotEmpty()) {
          appendLine()
          appendLine("## Audio Transcripts")
          content.audioTranscripts.forEachIndexed { idx, t ->
            appendLine("### Clip ${idx + 1}")
            appendLine(t.trim())
          }
        }
      }

      is ShareableContent.InkCanvasContent -> {
        appendLine("# ${content.displayTitle}")
        appendLine("_Canvas • Page ${content.pageIndex + 1} of ${content.totalPageCount}_")
        content.textBoxes.forEach { tb ->
          if (tb.text.isNotBlank()) {
            appendLine()
            appendLine(tb.text.trim())
          }
        }
        content.shapes.forEach { shape ->
          if (shape.labelText.isNotBlank()) {
            appendLine()
            appendLine("> **${shape.kind.displayName}:** ${shape.labelText.trim().replace("\n", " ")}")
          }
        }
        content.tables.forEach { tbl ->
          appendLine()
          tbl.normalizedCells().forEachIndexed { idx, row ->
            appendLine("| ${row.joinToString(" | ") { it.replace("|", "\\|").replace("\n", " ") }} |")
            if (idx == 0 && tbl.hasHeaderRow) {
              appendLine("| ${row.joinToString(" | ") { "---" }} |")
            }
          }
        }
        if (content.bodyText.isNotBlank()) {
          appendLine()
          appendLine(content.bodyText.trim())
        }
        if (content.checklist.isNotEmpty()) {
          appendLine()
          appendLine("## Checklist")
          content.checklist.forEach { item ->
            appendLine("- [${if (item.isChecked) "x" else " "}] ${item.text}")
          }
        }
      }

      is ShareableContent.StickyNoteContent -> {
        appendLine("# ${content.displayTitle}")
        if (content.item.content.isNotBlank()) {
          appendLine()
          appendLine(content.item.content.trim())
        }
        if (content.checklist.isNotEmpty()) {
          appendLine()
          content.checklist.forEach { item ->
            appendLine("- [${if (item.isChecked) "x" else " "}] ${item.text}")
          }
        }
      }

      is ShareableContent.StudyKitQuizContent -> {
        appendLine("# ${content.displayTitle}")
        if (content.subtitle.isNotBlank()) appendLine("_${content.subtitle}_")
        appendLine()
        if (content.mcqs.isNotEmpty()) {
          if (!includeAnswers) appendLine("> Question Paper Only (Answers Hidden)\n")
          content.mcqs.forEachIndexed { idx, mcq ->
            appendMcqMarkdown(mcq, includeAnswers, questionNumber = idx + 1)
          }
        } else if (content.markdownContent.isNotBlank()) {
          appendLine(content.markdownContent.trim())
        }
      }
    }
  }.trimEnd() + "\n"

  private fun StringBuilder.appendMcqMarkdown(
    mcq: RichMcqData,
    includeAnswers: Boolean,
    questionNumber: Int? = null,
  ) {
    val qPrefix = if (questionNumber != null) "**Q$questionNumber.** " else "**Q:** "
    appendLine("$qPrefix${mcq.question}\n")
    mcq.normalizedOptions().forEachIndexed { i, opt ->
      val marker = if (includeAnswers && i == mcq.correctIndex) " ✅ **(Correct)**" else ""
      appendLine("- **${'A' + i}.** $opt$marker")
    }
    if (includeAnswers && mcq.explanation.isNotBlank()) {
      appendLine("\n> _Explanation:_ ${mcq.explanation}")
    }
    appendLine()
  }

  // ---- Lightweight Word-Compatible .doc (HTML + Office XML namespaces) ----
  fun buildWordDocHtml(content: ShareableContent, includeAnswers: Boolean): String = buildString {
    val dateFmt = SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault())
    append(
      """
      <!DOCTYPE html>
      <html xmlns:o="urn:schemas-microsoft-com:office:office"
            xmlns:w="urn:schemas-microsoft-com:office:word"
            xmlns="http://www.w3.org/TR/REC-html40">
      <head>
        <meta charset="utf-8" />
        <title>${escapeHtml(content.displayTitle)}</title>
        <!--[if gte mso 9]><xml><w:WordDocument><w:View>Print</w:View><w:Zoom>100</w:Zoom></w:WordDocument></xml><![endif]-->
        <style>
          @page { size: A4; margin: 18mm 16mm; }
          body {
            font-family: "Noto Sans Bengali", "Noto Sans Devanagari", "Noto Sans", "Segoe UI", Arial, sans-serif;
            font-size: 11pt; line-height: 1.55; color: #0F172A;
          }
          h1 { font-size: 20pt; color: #0F172A; margin: 14pt 0 6pt 0; border-bottom: 1.5pt solid #0EA5E9; padding-bottom: 4pt; }
          h2 { font-size: 15pt; color: #0369A1; margin: 12pt 0 4pt 0; }
          h3 { font-size: 13pt; color: #1E293B; margin: 10pt 0 4pt 0; }
          h4 { font-size: 11.5pt; color: #334155; margin: 8pt 0 3pt 0; }
          .meta { font-size: 9pt; color: #64748B; margin-bottom: 12pt; }
          .callout { background: #E0F2FE; border-left: 4pt solid #0EA5E9; padding: 8pt 10pt; margin: 8pt 0; }
          .quote { border-left: 3pt solid #8B5CF6; padding-left: 10pt; color: #475569; font-style: italic; margin: 8pt 0; }
          pre { background: #F1F5F9; border: 1pt solid #CBD5E1; padding: 8pt; font-family: Consolas, monospace; font-size: 9.5pt; white-space: pre-wrap; }
          table { border-collapse: collapse; width: 100%; margin: 10pt 0; }
          th, td { border: 1pt solid #94A3B8; padding: 5pt 7pt; text-align: left; font-size: 10pt; }
          th { background: #E0F2FE; font-weight: bold; }
          .mcq { border: 1pt solid #CBD5E1; background: #F8FAFC; padding: 8pt 10pt; margin: 8pt 0; }
          .mcq-correct { color: #047857; font-weight: bold; }
          a { color: #0284C7; text-decoration: underline; }
          img { max-width: 100%; height: auto; margin: 6pt 0; }
          .tag { display: inline-block; background: #EDE9FE; color: #5B21B6; padding: 1pt 6pt; font-size: 8.5pt; margin-right: 4pt; }
        </style>
      </head>
      <body>
      """.trimIndent(),
    )
    appendLine()

    when (content) {
      is ShareableContent.RichPageContent -> {
        appendLine("<h1>${escapeHtml(content.document.iconEmoji)} ${escapeHtml(content.displayTitle)}</h1>")
        appendLine("<div class=\"meta\">Updated: ${escapeHtml(dateFmt.format(Date(content.updatedAt)))}</div>")
        if (content.tags.isNotEmpty()) {
          appendLine("<div>${content.tags.joinToString(" ") { "<span class=\"tag\">#${escapeHtml(it)}</span>" }}</div>")
        }
        var inListTag: String? = null
        fun closeList() {
          if (inListTag != null) {
            appendLine("</$inListTag>")
            inListTag = null
          }
        }
        content.document.blocks.forEach { block ->
          val neededList = when (block.type) {
            RichBlockType.BULLET, RichBlockType.TODO -> "ul"
            RichBlockType.NUMBERED -> "ol"
            else -> null
          }
          if (neededList != inListTag) {
            closeList()
            if (neededList != null) {
              appendLine("<$neededList>")
              inListTag = neededList
            }
          }
          val alignCss = " style=\"text-align:${block.textAlign.name.lowercase(Locale.US)};\""
          val htmlText = formatInlineHtml(block.text, block.spans)
          when (block.type) {
            RichBlockType.H1, RichBlockType.TOGGLE_H1 -> appendLine("<h1$alignCss>$htmlText</h1>")
            RichBlockType.H2, RichBlockType.TOGGLE_H2 -> appendLine("<h2$alignCss>$htmlText</h2>")
            RichBlockType.H3, RichBlockType.TOGGLE_H3 -> appendLine("<h3$alignCss>$htmlText</h3>")
            RichBlockType.H4 -> appendLine("<h4$alignCss>$htmlText</h4>")
            RichBlockType.BULLET -> appendLine("<li>$htmlText</li>")
            RichBlockType.NUMBERED -> appendLine("<li>$htmlText</li>")
            RichBlockType.TODO -> appendLine("<li style=\"list-style:none;\">${if (block.isChecked) "☑" else "☐"} $htmlText</li>")
            RichBlockType.TOGGLE -> appendLine("<p$alignCss><strong>▸ $htmlText</strong></p>")
            RichBlockType.CALLOUT -> appendLine("<div class=\"callout\"$alignCss>💡 $htmlText</div>")
            RichBlockType.QUOTE -> appendLine("<div class=\"quote\"$alignCss>$htmlText</div>")
            RichBlockType.CODE -> appendLine("<pre>${escapeHtml(block.text)}</pre>")
            RichBlockType.DIVIDER -> appendLine("<hr />")
            RichBlockType.TABLE -> {
              val tbl = block.table ?: return@forEach
              appendLine("<table>")
              tbl.normalizedCells().forEachIndexed { r, row ->
                append("<tr>")
                row.forEach { cell ->
                  val tag = if (r == 0 && tbl.hasHeaderRow) "th" else "td"
                  append("<$tag>${escapeHtml(cell).replace("\n", "<br/>")}</$tag>")
                }
                appendLine("</tr>")
              }
              appendLine("</table>")
            }
            RichBlockType.MCQ -> block.mcq?.let { appendMcqHtml(it, includeAnswers) }
            RichBlockType.IMAGE -> {
              val src = encodeImageDataUri(block.mediaPath)
              if (src != null) appendLine("<p><img src=\"$src\" alt=\"${escapeHtml(block.mediaTitle)}\" /></p>")
              else appendLine("<p><em>[Image: ${escapeHtml(block.mediaTitle.ifBlank { "Photo" })}]</em></p>")
            }
            RichBlockType.VIDEO -> appendLine("<p><em>[Video: ${escapeHtml(block.mediaTitle.ifBlank { "Clip" })}]</em></p>")
            RichBlockType.AUDIO -> appendLine("<p><em>[Audio: ${escapeHtml(block.mediaTitle.ifBlank { "Voice Note" })}]</em></p>")
            RichBlockType.PDF -> appendLine("<p><em>[PDF: ${escapeHtml(block.mediaTitle.ifBlank { "Document" })}]</em></p>")
            RichBlockType.TOC -> {
              val hs = RichPageJsonHelper.headingsForToc(content.document)
              if (hs.isNotEmpty()) {
                appendLine("<div class=\"callout\"><strong>Contents</strong><ul>")
                hs.forEach { appendLine("<li>${escapeHtml(it.text.ifBlank { it.type.label })}</li>") }
                appendLine("</ul></div>")
              }
            }
            RichBlockType.CARD_GRID -> {
              val grid = block.cardGrid ?: return@forEach
              val cols = grid.normalizedColumns()
              appendLine("<table style=\"border:none;border-collapse:separate;border-spacing:6pt;\">")
              grid.cards.chunked(cols).forEach { row ->
                append("<tr>")
                row.forEach { card ->
                  append(
                    "<td style=\"vertical-align:top;border:1pt solid ${card.accentHex};background:#F8FAFC;padding:8pt;\">" +
                      "<div style=\"font-size:8pt;font-weight:bold;color:${card.accentHex};\">${escapeHtml(card.emoji)} ${escapeHtml(card.badge)}</div>" +
                      "<div style=\"font-size:11pt;font-weight:bold;margin:3pt 0;\">${escapeHtml(card.title)}</div>" +
                      "<div style=\"font-size:9.5pt;color:#334155;\">${escapeHtml(card.body).replace("\n", "<br/>")}</div></td>",
                  )
                }
                repeat(cols - row.size) { append("<td style=\"border:none;\"></td>") }
                appendLine("</tr>")
              }
              appendLine("</table>")
            }
            RichBlockType.STYLED_BOX -> {
              val box = block.styledBox ?: return@forEach
              val borderCss = when (box.borderStyle) {
                com.example.data.model.VisualBoxBorderStyle.DASHED -> "2pt dashed ${box.gradientPreset.accentHex}"
                else -> "1.5pt solid ${box.gradientPreset.accentHex}"
              }
              val bgCss = if (box.borderStyle == com.example.data.model.VisualBoxBorderStyle.GRADIENT) {
                "background:${box.gradientPreset.startHex};color:#FFFFFF;"
              } else {
                "background:${box.gradientPreset.lightBgHex};color:#0F172A;"
              }
              appendLine(
                "<div style=\"$bgCss border:$borderCss;padding:10pt 12pt;margin:8pt 0;\">" +
                  "<strong>${escapeHtml(box.emoji)} ${escapeHtml(box.title)}</strong><br/>" +
                  "${escapeHtml(box.body).replace("\n", "<br/>")}</div>",
              )
            }
            RichBlockType.MATRIX_2X2 -> {
              val mx = block.matrix ?: return@forEach
              if (mx.title.isNotBlank()) appendLine("<h3>${escapeHtml(mx.title)}</h3>")
              val qs = mx.normalizedQuadrants()
              appendLine("<table style=\"border-collapse:separate;border-spacing:5pt;border:none;\">")
              listOf(0 to 1, 2 to 3).forEach { (li, ri) ->
                append("<tr>")
                listOf(qs[li], qs[ri]).forEach { q ->
                  append(
                    "<td style=\"width:50%;vertical-align:top;border:1.5pt solid ${q.accentHex};padding:8pt;background:#F8FAFC;\">" +
                      "<div style=\"font-weight:bold;color:${q.accentHex};font-size:9pt;\">${escapeHtml(q.label)}</div>" +
                      "<div style=\"margin-top:4pt;font-size:9.5pt;\">${escapeHtml(q.body).replace("\n", "<br/>")}</div></td>",
                  )
                }
                appendLine("</tr>")
              }
              appendLine("</table>")
            }
            RichBlockType.STEP_FLOW -> {
              val sf = block.stepFlow ?: return@forEach
              if (sf.title.isNotBlank()) appendLine("<h3>${escapeHtml(sf.title)}</h3>")
              appendLine("<table style=\"border:none;border-collapse:collapse;\">")
              sf.steps.forEachIndexed { idx, s ->
                appendLine(
                  "<tr><td style=\"width:36pt;text-align:center;font-weight:bold;color:#FFFFFF;background:${s.accentHex};border:1pt solid ${s.accentHex};padding:6pt;\">${escapeHtml(s.label)}</td>" +
                    "<td style=\"border:1pt solid ${s.accentHex};padding:6pt 10pt;background:#F8FAFC;\"><strong>${escapeHtml(s.title)}</strong><br/>${escapeHtml(s.body).replace("\n", "<br/>")}</td></tr>",
                )
                if (idx < sf.steps.lastIndex) {
                  appendLine("<tr><td style=\"text-align:center;border:none;color:${s.accentHex};font-size:12pt;\">↓</td><td style=\"border:none;\"></td></tr>")
                }
              }
              appendLine("</table>")
            }
            RichBlockType.MIND_MAP -> {
              block.mindMap?.let { mm ->
                appendLine(com.example.data.model.MindMapEngine.toHtml(mm) { escapeHtml(it) })
              }
            }
            RichBlockType.TEXT -> {
              if (block.text.isNotBlank()) appendLine("<p$alignCss>$htmlText</p>")
            }
          }
        }
        closeList()
      }

      is ShareableContent.SimpleNoteContent -> {
        appendLine("<h1>${escapeHtml(content.displayTitle)}</h1>")
        appendLine("<div class=\"meta\">Updated: ${escapeHtml(dateFmt.format(Date(content.updatedAt)))}</div>")
        if (content.tags.isNotEmpty()) {
          appendLine("<div>${content.tags.joinToString(" ") { "<span class=\"tag\">#${escapeHtml(it)}</span>" }}</div>")
        }
        if (content.bodyText.isNotBlank()) {
          val align = content.bodyTextAlign.name.lowercase(Locale.US)
          appendLine("<p style=\"text-align:$align;\">${formatInlineHtml(content.bodyText, content.bodySpans).replace("\n", "<br/>")}</p>")
        }
        appendChecklistHtml(content.checklist)
        if (content.ocrText.isNotBlank()) {
          appendLine("<h2>Extracted Text</h2><p>${escapeHtml(content.ocrText).replace("\n", "<br/>")}</p>")
        }
        if (content.audioTranscripts.isNotEmpty()) {
          appendLine("<h2>Audio Transcripts</h2>")
          content.audioTranscripts.forEachIndexed { i, t ->
            appendLine("<h3>Clip ${i + 1}</h3><p>${escapeHtml(t).replace("\n", "<br/>")}</p>")
          }
        }
        content.imagePaths.forEach { p ->
          val src = encodeImageDataUri(p)
          if (src != null) appendLine("<p><img src=\"$src\" /></p>")
        }
      }

      is ShareableContent.InkCanvasContent -> {
        appendLine("<h1>${escapeHtml(content.displayTitle)}</h1>")
        appendLine("<div class=\"meta\">Canvas • Page ${content.pageIndex + 1} of ${content.totalPageCount}</div>")
        content.textBoxes.forEach { tb ->
          if (tb.text.isNotBlank()) appendLine("<p>${escapeHtml(tb.text).replace("\n", "<br/>")}</p>")
        }
        content.shapes.forEach { shape ->
          if (shape.labelText.isNotBlank()) {
            val accent = if (shape.resolvedFillStyle() == com.example.data.model.ShapeFillStyle.GRADIENT) {
              shape.gradientPreset.startHex
            } else {
              shape.strokeColorHex
            }
            val borderCss = if (shape.resolvedBorderStyle() == com.example.data.model.ShapeBorderStyle.DASHED) {
              "2px dashed $accent"
            } else {
              "4px solid $accent"
            }
            appendLine(
              "<div class=\"callout\" style=\"border-left:$borderCss;margin:8pt 0;padding:8pt 12pt;border-radius:6pt;\">" +
                "<strong>${escapeHtml(shape.kind.displayName)}</strong><br/>" +
                "${escapeHtml(shape.labelText).replace("\n", "<br/>")}</div>"
            )
          }
        }
        content.tables.forEach { tbl ->
          appendLine("<table>")
          tbl.normalizedCells().forEachIndexed { r, row ->
            append("<tr>")
            row.forEach { cell ->
              val tag = if (r == 0 && tbl.hasHeaderRow) "th" else "td"
              append("<$tag>${escapeHtml(cell)}</$tag>")
            }
            appendLine("</tr>")
          }
          appendLine("</table>")
        }
        if (content.bodyText.isNotBlank()) appendLine("<p>${escapeHtml(content.bodyText).replace("\n", "<br/>")}</p>")
        appendChecklistHtml(content.checklist)
      }

      is ShareableContent.StickyNoteContent -> {
        appendLine("<h1>${escapeHtml(content.displayTitle)}</h1>")
        if (content.item.content.isNotBlank()) {
          appendLine("<div class=\"callout\">${escapeHtml(content.item.content).replace("\n", "<br/>")}</div>")
        }
        appendChecklistHtml(content.checklist)
      }

      is ShareableContent.StudyKitQuizContent -> {
        appendLine("<h1>${escapeHtml(content.displayTitle)}</h1>")
        if (content.subtitle.isNotBlank()) appendLine("<div class=\"meta\">${escapeHtml(content.subtitle)}</div>")
        if (content.mcqs.isNotEmpty()) {
          if (!includeAnswers) appendLine("<p><em>Question Paper Only (Answers Hidden)</em></p>")
          content.mcqs.forEachIndexed { idx, mcq ->
            appendMcqHtml(mcq, includeAnswers, idx + 1)
          }
        } else if (content.markdownContent.isNotBlank()) {
          appendLine("<p>${escapeHtml(content.markdownContent).replace("\n", "<br/>")}</p>")
        }
      }
    }

    appendLine("</body></html>")
  }

  private fun StringBuilder.appendChecklistHtml(checklist: List<ChecklistItem>) {
    if (checklist.isEmpty()) return
    appendLine("<h2>Checklist</h2><ul style=\"list-style:none;padding-left:4pt;\">")
    checklist.forEach { item ->
      appendLine("<li>${if (item.isChecked) "☑" else "☐"} ${escapeHtml(item.text)}</li>")
    }
    appendLine("</ul>")
  }

  private fun StringBuilder.appendMcqHtml(
    mcq: RichMcqData,
    includeAnswers: Boolean,
    num: Int? = null,
  ) {
    val prefix = if (num != null) "Q$num. " else "Q: "
    appendLine("<div class=\"mcq\">")
    appendLine("<p><strong>$prefix${escapeHtml(mcq.question)}</strong></p>")
    appendLine("<ol type=\"A\">")
    mcq.normalizedOptions().forEachIndexed { i, opt ->
      val isCorrect = includeAnswers && i == mcq.correctIndex
      val cls = if (isCorrect) " class=\"mcq-correct\"" else ""
      val badge = if (isCorrect) " ✓ (Correct)" else ""
      appendLine("<li$cls>${escapeHtml(opt)}$badge</li>")
    }
    appendLine("</ol>")
    if (includeAnswers && mcq.explanation.isNotBlank()) {
      appendLine("<p><em>Explanation:</em> ${escapeHtml(mcq.explanation)}</p>")
    }
    appendLine("</div>")
  }

  // ---- Bonus: .noteai.json Full Editable Backup ----
  fun buildBackupJson(content: ShareableContent): String {
    val now = System.currentTimeMillis()
    val envelope = when (content) {
      is ShareableContent.RichPageContent -> NoteAiBackupEnvelope(
        contentType = "RICH_PAGE",
        title = content.displayTitle,
        exportedAt = now,
        tags = content.tags,
        richPage = content.document,
      )
      is ShareableContent.SimpleNoteContent -> NoteAiBackupEnvelope(
        contentType = "SIMPLE_NOTE",
        title = content.displayTitle,
        exportedAt = now,
        tags = content.tags,
        bodyText = content.bodyText,
        bodySpans = content.bodySpans,
        bodyTextAlign = content.bodyTextAlign,
        checklist = content.checklist,
        ocrText = content.ocrText,
        audioTranscripts = content.audioTranscripts,
      )
      is ShareableContent.InkCanvasContent -> NoteAiBackupEnvelope(
        contentType = "INK_CANVAS",
        title = content.displayTitle,
        exportedAt = now,
        tags = content.tags,
        bodyText = content.bodyText,
        checklist = content.checklist,
        canvasTextBoxes = content.textBoxes,
        canvasShapes = content.shapes,
        canvasTables = content.tables,
      )
      is ShareableContent.StickyNoteContent -> NoteAiBackupEnvelope(
        contentType = "STICKY_NOTE",
        title = content.displayTitle,
        exportedAt = now,
        bodyText = content.item.content,
        checklist = content.checklist,
        stickyColor = content.item.color.name,
      )
      is ShareableContent.StudyKitQuizContent -> NoteAiBackupEnvelope(
        contentType = "STUDY_KIT_QUIZ",
        title = content.displayTitle,
        exportedAt = now,
        bodyText = content.markdownContent.takeIf { it.isNotBlank() },
        mcqs = content.mcqs,
      )
    }
    return backupJson.encodeToString(envelope)
  }

  // ---- Inline Span Serializers (Internal links stripped to plain text; external URLs preserved) ----
  fun formatInlinePlain(text: String, spans: List<RichSpanStyle>): String {
    if (text.isEmpty() || spans.isEmpty()) return text
    val len = text.length
    val sorted = spans.mapNotNull { it.normalized(len) }.sortedBy { it.start }
    val out = StringBuilder()
    var cursor = 0
    for (sp in sorted) {
      if (sp.start < cursor) continue
      out.append(text.substring(cursor, sp.start))
      val chunk = text.substring(sp.start, sp.end)
      out.append(chunk)
      val extUrl = sp.linkUrl?.let { RichLinkHelper.normalizeUrl(it) }
      if (extUrl != null && !chunk.contains(extUrl, ignoreCase = true)) {
        out.append(" ($extUrl)")
      }
      cursor = sp.end
    }
    if (cursor < len) out.append(text.substring(cursor))
    return out.toString()
  }

  fun formatInlineMarkdown(text: String, spans: List<RichSpanStyle>): String {
    if (text.isEmpty() || spans.isEmpty()) return text
    val len = text.length
    val sorted = spans.mapNotNull { it.normalized(len) }.sortedBy { it.start }
    val out = StringBuilder()
    var cursor = 0
    for (sp in sorted) {
      if (sp.start < cursor) continue
      out.append(text.substring(cursor, sp.start))
      var chunk = text.substring(sp.start, sp.end)
      if (sp.strikethrough) chunk = "~~$chunk~~"
      if (sp.italic) chunk = "*$chunk*"
      if (sp.bold) chunk = "**$chunk**"
      val extUrl = sp.linkUrl?.let { RichLinkHelper.normalizeUrl(it) }
      // Internal app links (linkNoteId) intentionally rendered as plain text — never leak internal IDs!
      if (extUrl != null) {
        chunk = "[$chunk]($extUrl)"
      }
      out.append(chunk)
      cursor = sp.end
    }
    if (cursor < len) out.append(text.substring(cursor))
    return out.toString()
  }

  fun formatInlineHtml(text: String, spans: List<RichSpanStyle>): String {
    if (text.isEmpty() || spans.isEmpty()) return escapeHtml(text)
    val len = text.length
    val sorted = spans.mapNotNull { it.normalized(len) }.sortedBy { it.start }
    val out = StringBuilder()
    var cursor = 0
    for (sp in sorted) {
      if (sp.start < cursor) continue
      out.append(escapeHtml(text.substring(cursor, sp.start)))
      var chunk = escapeHtml(text.substring(sp.start, sp.end))
      val styles = mutableListOf<String>()
      if (!sp.textColorHex.isNullOrBlank()) styles.add("color:${sp.textColorHex}")
      if (!sp.highlightColorHex.isNullOrBlank()) styles.add("background-color:${sp.highlightColorHex}")
      if (sp.fontSizeSp != null) styles.add("font-size:${sp.fontSizeSp}pt")
      if (sp.underline) styles.add("text-decoration:underline")
      if (styles.isNotEmpty()) chunk = "<span style=\"${styles.joinToString(";")}\">$chunk</span>"
      if (sp.strikethrough) chunk = "<s>$chunk</s>"
      if (sp.italic) chunk = "<em>$chunk</em>"
      if (sp.bold) chunk = "<strong>$chunk</strong>"
      val extUrl = sp.linkUrl?.let { RichLinkHelper.normalizeUrl(it) }
      if (extUrl != null) {
        chunk = "<a href=\"${escapeHtml(extUrl)}\">$chunk</a>"
      }
      out.append(chunk)
      cursor = sp.end
    }
    if (cursor < len) out.append(escapeHtml(text.substring(cursor)))
    return out.toString()
  }

  private fun escapeHtml(raw: String): String =
    raw
      .replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
      .replace("\"", "&quot;")

  private fun encodeImageDataUri(path: String?): String? {
    if (path.isNullOrBlank()) return null
    val file = File(path)
    if (!file.exists() || !file.isFile) return null
    return try {
      val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(path, opts)
      var sample = 1
      val maxDim = 960
      while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) sample *= 2
      val bmp = BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { inSampleSize = sample })
        ?: return null
      val out = ByteArrayOutputStream()
      bmp.compress(Bitmap.CompressFormat.JPEG, 76, out)
      bmp.recycle()
      "data:image/jpeg;base64,${Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)}"
    } catch (_: Exception) {
      null
    }
  }
}

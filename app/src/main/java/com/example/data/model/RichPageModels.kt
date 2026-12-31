package com.example.data.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
enum class NoteType {
  STANDARD,
  RICH_PAGE,
}

@Serializable
enum class CreationMode(val label: String, val subtitle: String) {
  SIMPLE_NOTE("Simple Note", "Text & checklist"),
  INK_CANVAS("Ink Canvas", "Draw & annotate PDFs"),
  RICH_PAGE("Rich Page", "Notion-style study page"),
}

@Serializable
enum class RichPageTheme(val displayName: String) {
  DARK_GLASS("Dark Glass"),
  LIGHT_WHITE("Light White"),
  WARM_CREAM("Warm Cream"),
  SOFT_PASTEL("Soft Pastel"),
  CUSTOM_IMAGE("Custom Image"),
}

@Serializable
enum class RichPageFontStyle(val displayName: String) {
  SANS("Sans"),
  SERIF("Serif"),
  MONO("Mono"),
}

fun RichPageFontStyle.toFontFamily(): FontFamily =
  when (this) {
    RichPageFontStyle.SANS -> FontFamily.SansSerif
    RichPageFontStyle.SERIF -> FontFamily.Serif
    RichPageFontStyle.MONO -> FontFamily.Monospace
  }

@Serializable
enum class RichBlockType(val label: String) {
  TEXT("Text"),
  H1("Heading 1"),
  H2("Heading 2"),
  H3("Heading 3"),
  H4("Heading 4"),
  BULLET("Bullet List"),
  NUMBERED("Numbered List"),
  TODO("To-do / Checklist"),
  TOGGLE("Toggle List"),
  TOGGLE_H1("Toggle Heading 1"),
  TOGGLE_H2("Toggle Heading 2"),
  TOGGLE_H3("Toggle Heading 3"),
  CALLOUT("Callout"),
  QUOTE("Quote"),
  DIVIDER("Divider"),
  CODE("Code Block"),
  TOC("Table of Contents"),
  TABLE("Table"),
  MCQ("MCQ Question"),
  IMAGE("Image"),
  VIDEO("Video"),
  AUDIO("Audio Note"),
  PDF("PDF File"),
}

@Serializable
data class RichSpanStyle(
  val start: Int,
  val end: Int,
  val bold: Boolean = false,
  val italic: Boolean = false,
  val underline: Boolean = false,
  val strikethrough: Boolean = false,
  val fontSizeSp: Float? = null,
  val fontStyle: RichPageFontStyle? = null,
  val textColorHex: String? = null,
  val highlightColorHex: String? = null,
  val linkNoteId: String? = null,
  val linkUrl: String? = null,
) {
  val hasLink: Boolean get() = !linkNoteId.isNullOrBlank() || !linkUrl.isNullOrBlank()
}

@Serializable
data class RichTableData(
  val rows: Int = 3,
  val cols: Int = 3,
  val cells: List<List<String>> = List(3) { List(3) { "" } },
  val hasHeaderRow: Boolean = true,
  val borderColorHex: String = "#64748B",
  val headerColorHex: String = "#0EA5E9",
) {
  fun normalizedCells(): List<List<String>> {
    val safeR = rows.coerceIn(1, 12)
    val safeC = cols.coerceIn(1, 8)
    return List(safeR) { r ->
      val row = cells.getOrNull(r).orEmpty()
      List(safeC) { c -> row.getOrNull(c).orEmpty() }
    }
  }
}

@Serializable
data class RichMcqData(
  val question: String = "",
  val options: List<String> = listOf("", "", "", ""),
  val correctIndex: Int = 0,
  val explanation: String = "",
  val selectedPracticeIndex: Int? = null,
) {
  fun normalizedOptions(): List<String> = List(4) { i -> options.getOrNull(i).orEmpty() }
}

@Serializable
data class RichBlock(
  val id: String = UUID.randomUUID().toString(),
  val type: RichBlockType = RichBlockType.TEXT,
  val text: String = "",
  val spans: List<RichSpanStyle> = emptyList(),
  val isChecked: Boolean = false,
  val isExpanded: Boolean = true,
  val accentColorHex: String? = null,
  val blockBgHex: String? = null,
  val table: RichTableData? = null,
  val mcq: RichMcqData? = null,
  val mediaPath: String? = null,
  val isContentUri: Boolean = false,
  val mediaTitle: String = "",
  val mediaDurationMs: Long = 0L,
)

@Serializable
data class RichPageDocument(
  val iconEmoji: String = "📄",
  val coverType: String = "GRADIENT", // "NONE" | "GRADIENT" | "IMAGE"
  val coverValue: String = "aurora_cyan",
  val theme: RichPageTheme = RichPageTheme.DARK_GLASS,
  val customBgImagePath: String? = null,
  val defaultFontStyle: RichPageFontStyle = RichPageFontStyle.SANS,
  val blocks: List<RichBlock> = listOf(RichBlock(type = RichBlockType.TEXT, text = "")),
)

data class RichCoverBannerPreset(
  val key: String,
  val label: String,
  val startHex: String,
  val endHex: String,
)

val RichCoverBannerPresets = listOf(
  RichCoverBannerPreset("aurora_cyan", "Aurora Cyan", "#0891B2", "#6D28D9"),
  RichCoverBannerPreset("violet_dusk", "Violet Dusk", "#4C1D95", "#DB2777"),
  RichCoverBannerPreset("ocean_mist", "Ocean Mist", "#0F172A", "#0284C7"),
  RichCoverBannerPreset("emerald_glow", "Emerald Glow", "#065F46", "#0EA5E9"),
  RichCoverBannerPreset("sunset_amber", "Sunset Amber", "#B45309", "#BE123C"),
  RichCoverBannerPreset("paper_linen", "Paper Linen", "#CBD5E1", "#E0F2FE"),
)

val RichPageIconPresets = listOf(
  "📄", "📚", "🧠", "✨", "🎯", "📝", "🔬", "💻", "📐", "🌟", "📌", "🗓️", "💡", "🏆", "🎨", "🧭",
)

val RichTextColorPresets = listOf(
  "#F1F5F9", "#0F172A", "#22D3EE", "#0284C7", "#A78BFA", "#10B981", "#F59E0B", "#F43F5E",
)

val RichHighlightPresets = listOf(
  "#FEF08A", "#BAE6FD", "#DDD6FE", "#BBF7D0", "#FECDD3", "#FED7AA",
)

val RichBlockAccentPresets = listOf(
  "#0EA5E9", "#8B5CF6", "#10B981", "#F59E0B", "#EF4444", "#64748B",
)

object RichPageJsonHelper {
  const val LINK_TAG_NOTE = "noteai_note_link"
  const val LINK_TAG_URL = "noteai_url_link"

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  fun parse(raw: String?): RichPageDocument {
    if (raw.isNullOrBlank()) return RichPageDocument()
    return try {
      val doc = json.decodeFromString<RichPageDocument>(raw)
      if (doc.blocks.isEmpty()) doc.copy(blocks = listOf(RichBlock(type = RichBlockType.TEXT)))
      else doc
    } catch (_: Exception) {
      RichPageDocument()
    }
  }

  fun encode(doc: RichPageDocument): String =
    try {
      json.encodeToString(doc)
    } catch (_: Exception) {
      ""
    }

  fun starterDocument(title: String = ""): RichPageDocument =
    RichPageDocument(
      iconEmoji = "📄",
      coverType = "GRADIENT",
      coverValue = "aurora_cyan",
      theme = RichPageTheme.DARK_GLASS,
      blocks = listOf(
        RichBlock(type = RichBlockType.TEXT, text = ""),
      ),
    )

  fun wordCount(doc: RichPageDocument): Int {
    val combined = buildPlainText(doc).trim()
    if (combined.isEmpty()) return 0
    return combined.split(Regex("\\s+")).count { it.isNotBlank() }
  }

  fun charCount(doc: RichPageDocument): Int =
    buildPlainText(doc).length

  fun buildPlainText(doc: RichPageDocument): String =
    doc.blocks.joinToString("\n") { block ->
      when (block.type) {
        RichBlockType.TABLE -> block.table?.normalizedCells()?.flatten()?.joinToString(" ").orEmpty()
        RichBlockType.MCQ -> {
          val m = block.mcq ?: return@joinToString ""
          listOf(m.question, m.options.joinToString(" "), m.explanation).filter { it.isNotBlank() }.joinToString(" ")
        }
        RichBlockType.DIVIDER, RichBlockType.TOC -> ""
        else -> block.text
      }
    }

  fun buildMarkdownExport(title: String, doc: RichPageDocument): String =
    buildString {
      append("# ${doc.iconEmoji} $title\n\n")
      var numIdx = 1
      doc.blocks.forEach { block ->
        if (block.type != RichBlockType.NUMBERED) numIdx = 1
        when (block.type) {
          RichBlockType.H1, RichBlockType.TOGGLE_H1 -> append("# ${block.text}\n\n")
          RichBlockType.H2, RichBlockType.TOGGLE_H2 -> append("## ${block.text}\n\n")
          RichBlockType.H3, RichBlockType.TOGGLE_H3 -> append("### ${block.text}\n\n")
          RichBlockType.H4 -> append("#### ${block.text}\n\n")
          RichBlockType.BULLET -> append("- ${block.text}\n")
          RichBlockType.NUMBERED -> append("${numIdx++}. ${block.text}\n")
          RichBlockType.TODO -> append("- [${if (block.isChecked) "x" else " "}] ${block.text}\n")
          RichBlockType.TOGGLE -> append("> **${block.text}**\n\n")
          RichBlockType.CALLOUT -> append("> ${block.text}\n\n")
          RichBlockType.QUOTE -> append("> _${block.text}_\n\n")
          RichBlockType.CODE -> append("```\n${block.text}\n```\n\n")
          RichBlockType.DIVIDER -> append("---\n\n")
          RichBlockType.TABLE -> {
            val tbl = block.table ?: return@forEach
            val rows = tbl.normalizedCells()
            rows.forEachIndexed { idx, row ->
              append("| ${row.joinToString(" | ")} |\n")
              if (idx == 0 && tbl.hasHeaderRow) {
                append("| ${row.joinToString(" | ") { "---" }} |\n")
              }
            }
            append("\n")
          }
          RichBlockType.MCQ -> {
            val mcq = block.mcq ?: return@forEach
            append("**Q: ${mcq.question}**\n")
            mcq.normalizedOptions().forEachIndexed { i, opt ->
              val marker = if (i == mcq.correctIndex) " (Correct)" else ""
              append("- ${'A' + i}. $opt$marker\n")
            }
            if (mcq.explanation.isNotBlank()) append("_Explanation: ${mcq.explanation}_\n")
            append("\n")
          }
          RichBlockType.IMAGE -> append("![${block.mediaTitle}](${block.mediaPath.orEmpty()})\n\n")
          RichBlockType.VIDEO -> append("[Video: ${block.mediaTitle}]\n\n")
          RichBlockType.AUDIO -> append("[Audio: ${block.mediaTitle}]\n\n")
          RichBlockType.PDF -> append("[PDF: ${block.mediaTitle}]\n\n")
          RichBlockType.TOC -> {
            append("**Table of Contents**\n")
            headingsForToc(doc).forEach { h ->
              append("- ${h.text.ifBlank { h.type.label }}\n")
            }
            append("\n")
          }
          RichBlockType.TEXT -> {
            if (block.text.isNotBlank()) append("${block.text}\n\n")
          }
        }
      }
    }.trim()

  fun headingsForToc(doc: RichPageDocument): List<RichBlock> =
    doc.blocks.filter {
      it.type in setOf(
        RichBlockType.H1,
        RichBlockType.H2,
        RichBlockType.H3,
        RichBlockType.H4,
        RichBlockType.TOGGLE_H1,
        RichBlockType.TOGGLE_H2,
        RichBlockType.TOGGLE_H3,
      ) && it.text.isNotBlank()
    }

  fun headingDepth(type: RichBlockType): Int =
    when (type) {
      RichBlockType.H1, RichBlockType.TOGGLE_H1 -> 0
      RichBlockType.H2, RichBlockType.TOGGLE_H2 -> 1
      RichBlockType.H3, RichBlockType.TOGGLE_H3 -> 2
      RichBlockType.H4 -> 3
      else -> 0
    }

  fun buildAnnotatedText(
    text: String,
    spans: List<RichSpanStyle>,
    linkColor: Color,
  ): AnnotatedString =
    buildAnnotatedString {
      append(text)
      val len = text.length
      if (len == 0) return@buildAnnotatedString
      spans.forEach { span ->
        val s = span.start.coerceIn(0, len)
        val e = span.end.coerceIn(0, len)
        if (e <= s) return@forEach

        val decos = mutableListOf<TextDecoration>()
        if (span.underline || span.hasLink) decos.add(TextDecoration.Underline)
        if (span.strikethrough) decos.add(TextDecoration.LineThrough)
        val decoration = if (decos.isEmpty()) null else TextDecoration.combine(decos)

        val fgColor =
          when {
            span.hasLink -> linkColor
            !span.textColorHex.isNullOrBlank() -> parseHexColorSafe(span.textColorHex)
            else -> Color.Unspecified
          }
        val bgColor =
          if (!span.highlightColorHex.isNullOrBlank()) {
            parseHexColorSafe(span.highlightColorHex).copy(alpha = 0.55f)
          } else {
            Color.Unspecified
          }

        addStyle(
          style = SpanStyle(
            fontWeight = if (span.bold) FontWeight.Bold else null,
            fontStyle = if (span.italic) FontStyle.Italic else null,
            textDecoration = decoration,
            fontSize = span.fontSizeSp?.sp ?: androidx.compose.ui.unit.TextUnit.Unspecified,
            fontFamily = span.fontStyle?.toFontFamily(),
            color = fgColor,
            background = bgColor,
          ),
          start = s,
          end = e,
        )
        if (!span.linkNoteId.isNullOrBlank()) {
          addStringAnnotation(LINK_TAG_NOTE, span.linkNoteId, s, e)
        } else if (!span.linkUrl.isNullOrBlank()) {
          addStringAnnotation(LINK_TAG_URL, span.linkUrl, s, e)
        }
      }
    }

  fun parseHexColorSafe(hex: String?): Color {
    if (hex.isNullOrBlank()) return Color.Unspecified
    return try {
      Color(android.graphics.Color.parseColor(hex))
    } catch (_: Exception) {
      Color.Unspecified
    }
  }
}

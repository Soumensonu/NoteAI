package com.example.data.model

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
enum class RichTextAlign(val displayName: String) {
  LEFT("Left"),
  CENTER("Center"),
  RIGHT("Right"),
  JUSTIFY("Justify"),
}

fun RichTextAlign.toComposeTextAlign(): TextAlign =
  when (this) {
    RichTextAlign.LEFT -> TextAlign.Left
    RichTextAlign.CENTER -> TextAlign.Center
    RichTextAlign.RIGHT -> TextAlign.Right
    RichTextAlign.JUSTIFY -> TextAlign.Justify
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
  CARD_GRID("Card Grid / Bento"),
  STYLED_BOX("Styled Box / Callout"),
  MATRIX_2X2("2×2 Matrix"),
  STEP_FLOW("Step Flow"),
  MIND_MAP("Mind Map / Flowchart"),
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

  val isEmpty: Boolean
    get() = !bold && !italic && !underline && !strikethrough &&
      fontSizeSp == null && fontStyle == null &&
      textColorHex.isNullOrBlank() && highlightColorHex.isNullOrBlank() &&
      !hasLink

  fun sameStyleAs(other: RichSpanStyle): Boolean =
    bold == other.bold &&
      italic == other.italic &&
      underline == other.underline &&
      strikethrough == other.strikethrough &&
      fontSizeSp == other.fontSizeSp &&
      fontStyle == other.fontStyle &&
      textColorHex == other.textColorHex &&
      highlightColorHex == other.highlightColorHex &&
      linkNoteId == other.linkNoteId &&
      linkUrl == other.linkUrl

  fun normalized(maxLen: Int): RichSpanStyle? {
    if (maxLen <= 0 || isEmpty) return null
    val s = minOf(start, end).coerceIn(0, maxLen)
    val e = maxOf(start, end).coerceIn(0, maxLen)
    return if (e > s) copy(start = s, end = e) else null
  }
}

@Serializable
data class SimpleNoteRichData(
  val spans: List<RichSpanStyle> = emptyList(),
  val textAlign: RichTextAlign = RichTextAlign.LEFT,
)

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
enum class VisualBoxBorderStyle(val label: String) {
  SOLID("Solid"),
  DASHED("Dashed"),
  GRADIENT("Gradient"),
  ELEVATED_3D("3D Elevated"),
}

@Serializable
enum class VisualGradientPreset(
  val label: String,
  val startHex: String,
  val endHex: String,
  val accentHex: String,
  val darkBgHex: String,
  val lightBgHex: String,
  val isDarkFill: Boolean = false,
) {
  CYAN_VIOLET("Cyan–Violet", "#06B6D4", "#8B5CF6", "#22D3EE", "#0C223A", "#ECFEFF"),
  AMBER_ORANGE("Amber–Orange", "#F59E0B", "#EA580C", "#F59E0B", "#2B1B0B", "#FFFBEB"),
  EMERALD_TEAL("Emerald–Teal", "#10B981", "#0D9488", "#10B981", "#0A2622", "#ECFDF5"),
  ROSE_PURPLE("Rose–Purple", "#F43F5E", "#9333EA", "#FB7185", "#2A1228", "#FFF1F2"),
  DARK_SLATE("Dark Slate", "#334155", "#0F172A", "#64748B", "#1E293B", "#E2E8F0", isDarkFill = true),
}

@Serializable
data class RichBentoCard(
  val id: String = UUID.randomUUID().toString(),
  val emoji: String = "💡",
  val badge: String = "STEP 1",
  val title: String = "",
  val body: String = "",
  val accentHex: String = "#0EA5E9",
)

@Serializable
data class RichCardGridData(
  val columns: Int = 2,
  val cards: List<RichBentoCard> = defaultCards(),
) {
  fun normalizedColumns(): Int = columns.coerceIn(1, 3)

  companion object {
    fun defaultCards(): List<RichBentoCard> = listOf(
      RichBentoCard(
        emoji = "🚀",
        badge = "STEP 1",
        title = "Key Concept",
        body = "Add a short summary or bullet points.",
        accentHex = "#0EA5E9",
      ),
      RichBentoCard(
        emoji = "🗓️",
        badge = "MONTH 1",
        title = "Core Milestone",
        body = "Track goals, deadlines, or study targets.",
        accentHex = "#8B5CF6",
      ),
      RichBentoCard(
        emoji = "📌",
        badge = "KEY RULE",
        title = "Remember This",
        body = "Highlight the most important takeaway.",
        accentHex = "#10B981",
      ),
    )
  }
}

@Serializable
data class RichStyledBoxData(
  val emoji: String = "✨",
  val title: String = "Key Highlight",
  val body: String = "Use this box for formulas, key rules, or summaries.",
  val borderStyle: VisualBoxBorderStyle = VisualBoxBorderStyle.GRADIENT,
  val gradientPreset: VisualGradientPreset = VisualGradientPreset.CYAN_VIOLET,
  val cornerRadiusDp: Float = 18f,
  val depth3dEnabled: Boolean = false,
)

@Serializable
data class RichMatrixQuadrant(
  val id: String = UUID.randomUUID().toString(),
  val label: String = "DO",
  val body: String = "",
  val accentHex: String = "#10B981",
)

@Serializable
data class RichMatrixData(
  val title: String = "Eisenhower Matrix",
  val quadrants: List<RichMatrixQuadrant> = defaultQuadrants(),
) {
  fun normalizedQuadrants(): List<RichMatrixQuadrant> {
    val defaults = defaultQuadrants()
    return List(4) { idx -> quadrants.getOrNull(idx) ?: defaults[idx] }
  }

  companion object {
    fun defaultQuadrants(): List<RichMatrixQuadrant> = listOf(
      RichMatrixQuadrant(label = "DO", body = "• Urgent & important\n• Handle today", accentHex = "#10B981"),
      RichMatrixQuadrant(label = "DECIDE", body = "• Important, not urgent\n• Schedule focus time", accentHex = "#0EA5E9"),
      RichMatrixQuadrant(label = "DELEGATE", body = "• Urgent, less critical\n• Share or hand off", accentHex = "#F59E0B"),
      RichMatrixQuadrant(label = "DELETE", body = "• Low value distractions\n• Remove or postpone", accentHex = "#F43F5E"),
    )
  }
}

@Serializable
enum class StepFlowStyle(val label: String) {
  CONNECTED_PILLS("Connected Pills"),
  CYLINDER_3D("3D Stack"),
}

@Serializable
data class RichStepFlowItem(
  val id: String = UUID.randomUUID().toString(),
  val label: String = "01",
  val title: String = "",
  val body: String = "",
  val accentHex: String = "#0EA5E9",
)

@Serializable
data class RichStepFlowData(
  val title: String = "Learning Path",
  val style: StepFlowStyle = StepFlowStyle.CONNECTED_PILLS,
  val steps: List<RichStepFlowItem> = defaultSteps(),
) {
  companion object {
    fun defaultSteps(): List<RichStepFlowItem> = listOf(
      RichStepFlowItem(label = "01", title = "Understand Basics", body = "Read core definitions & concepts.", accentHex = "#0EA5E9"),
      RichStepFlowItem(label = "02", title = "Practice Active Recall", body = "Solve examples & quiz yourself.", accentHex = "#8B5CF6"),
      RichStepFlowItem(label = "03", title = "Master & Apply", body = "Teach back or build a summary.", accentHex = "#10B981"),
    )
  }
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
  val textAlign: RichTextAlign = RichTextAlign.LEFT,
  val cardGrid: RichCardGridData? = null,
  val styledBox: RichStyledBoxData? = null,
  val matrix: RichMatrixData? = null,
  val stepFlow: RichStepFlowData? = null,
  val mindMap: MindMapData? = null,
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

  private const val TAG = "RichPageModels"

  private val json = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  fun parse(raw: String?): RichPageDocument {
    if (raw.isNullOrBlank()) return RichPageDocument()
    return try {
      val doc = json.decodeFromString<RichPageDocument>(raw)
      val sanitizedBlocks = doc.blocks.map { block ->
        block.copy(spans = RichSpanEngine.normalizeSpans(block.spans, block.text.length))
      }
      if (sanitizedBlocks.isEmpty()) doc.copy(blocks = listOf(RichBlock(type = RichBlockType.TEXT)))
      else doc.copy(blocks = sanitizedBlocks)
    } catch (ex: Exception) {
      Log.e(TAG, "Failed to parse RichPageDocument", ex)
      RichPageDocument()
    }
  }

  fun encode(doc: RichPageDocument): String =
    try {
      val sanitized = doc.copy(
        blocks = doc.blocks.map { block ->
          block.copy(spans = RichSpanEngine.normalizeSpans(block.spans, block.text.length))
        }
      )
      json.encodeToString(sanitized)
    } catch (ex: Exception) {
      Log.e(TAG, "Failed to encode RichPageDocument", ex)
      ""
    }

  fun parseSimpleRichData(raw: String?, textLength: Int): SimpleNoteRichData {
    if (raw.isNullOrBlank()) return SimpleNoteRichData()
    return try {
      val parsed = json.decodeFromString<SimpleNoteRichData>(raw)
      parsed.copy(spans = RichSpanEngine.normalizeSpans(parsed.spans, textLength))
    } catch (ex: Exception) {
      Log.e(TAG, "Failed to parse SimpleNoteRichData", ex)
      SimpleNoteRichData()
    }
  }

  fun encodeSimpleRichData(data: SimpleNoteRichData, textLength: Int): String =
    try {
      val sanitized = data.copy(spans = RichSpanEngine.normalizeSpans(data.spans, textLength))
      json.encodeToString(sanitized)
    } catch (ex: Exception) {
      Log.e(TAG, "Failed to encode SimpleNoteRichData", ex)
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
        RichBlockType.CARD_GRID -> {
          val g = block.cardGrid ?: return@joinToString ""
          g.cards.joinToString(" ") { "${it.badge} ${it.title} ${it.body}".trim() }
        }
        RichBlockType.STYLED_BOX -> {
          val b = block.styledBox ?: return@joinToString ""
          "${b.title} ${b.body}".trim()
        }
        RichBlockType.MATRIX_2X2 -> {
          val mx = block.matrix ?: return@joinToString ""
          (listOf(mx.title) + mx.normalizedQuadrants().map { "${it.label} ${it.body}" }).joinToString(" ")
        }
        RichBlockType.STEP_FLOW -> {
          val sf = block.stepFlow ?: return@joinToString ""
          (listOf(sf.title) + sf.steps.map { "${it.label} ${it.title} ${it.body}" }).joinToString(" ")
        }
        RichBlockType.MIND_MAP -> {
          val mm = block.mindMap ?: return@joinToString ""
          MindMapEngine.toPlainText(mm)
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
          RichBlockType.CARD_GRID -> {
            val grid = block.cardGrid ?: return@forEach
            grid.cards.forEach { card ->
              append("### ${card.emoji} [${card.badge}] ${card.title}\n")
              if (card.body.isNotBlank()) append("${card.body}\n")
              append("\n")
            }
          }
          RichBlockType.STYLED_BOX -> {
            val box = block.styledBox ?: return@forEach
            append("> **${box.emoji} ${box.title}**\n")
            if (box.body.isNotBlank()) append("> ${box.body.replace("\n", "\n> ")}\n")
            append("\n")
          }
          RichBlockType.MATRIX_2X2 -> {
            val mx = block.matrix ?: return@forEach
            if (mx.title.isNotBlank()) append("### ${mx.title}\n\n")
            val qs = mx.normalizedQuadrants()
            append("| ${qs[0].label} | ${qs[1].label} |\n| --- | --- |\n")
            append("| ${qs[0].body.replace("\n", " • ")} | ${qs[1].body.replace("\n", " • ")} |\n")
            append("| **${qs[2].label}** | **${qs[3].label}** |\n")
            append("| ${qs[2].body.replace("\n", " • ")} | ${qs[3].body.replace("\n", " • ")} |\n\n")
          }
          RichBlockType.STEP_FLOW -> {
            val sf = block.stepFlow ?: return@forEach
            if (sf.title.isNotBlank()) append("### ${sf.title}\n\n")
            sf.steps.forEachIndexed { idx, step ->
              append("- **${step.label}. ${step.title}** — ${step.body}\n")
              if (idx < sf.steps.lastIndex) append("  ↓\n")
            }
            append("\n")
          }
          RichBlockType.MIND_MAP -> {
            val mm = block.mindMap ?: return@forEach
            append(MindMapEngine.toMarkdown(mm))
            append("\n\n")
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
      spans.forEach { rawSpan ->
        val span = rawSpan.normalized(len) ?: return@forEach
        val s = span.start
        val e = span.end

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

/**
 * Interval-splitting inline span engine shared by Rich Page blocks and Simple Note text editors.
 * Guarantees 0 <= start <= end <= text.length and exact per-substring toggling.
 */
object RichSpanEngine {
  fun safeRange(rawStart: Int, rawEnd: Int, textLength: Int): Pair<Int, Int> {
    val max = textLength.coerceAtLeast(0)
    val a = rawStart.coerceIn(0, max)
    val b = rawEnd.coerceIn(0, max)
    return minOf(a, b) to maxOf(a, b)
  }

  fun safeSubstring(text: String, rawStart: Int, rawEnd: Int): String {
    if (text.isEmpty()) return ""
    val (s, e) = safeRange(rawStart, rawEnd, text.length)
    return if (e > s) text.substring(s, e) else ""
  }

  fun normalizeSpans(spans: List<RichSpanStyle>, textLength: Int): List<RichSpanStyle> {
    if (spans.isEmpty() || textLength <= 0) return emptyList()
    val valid = spans.mapNotNull { it.normalized(textLength) }
    if (valid.isEmpty()) return emptyList()

    // Collect boundary points to build a clean non-overlapping sorted partition
    val points = sortedSetOf<Int>()
    valid.forEach {
      points.add(it.start)
      points.add(it.end)
    }
    val coords = points.toList()
    val merged = mutableListOf<RichSpanStyle>()
    for (i in 0 until coords.lastIndex) {
      val s = coords[i]
      val e = coords[i + 1]
      if (e <= s) continue
      val covering = valid.filter { it.start <= s && it.end >= e }
      if (covering.isEmpty()) continue
      var combined = RichSpanStyle(start = s, end = e)
      covering.forEach { sp ->
        combined = combined.copy(
          bold = combined.bold || sp.bold,
          italic = combined.italic || sp.italic,
          underline = combined.underline || sp.underline,
          strikethrough = combined.strikethrough || sp.strikethrough,
          fontSizeSp = sp.fontSizeSp ?: combined.fontSizeSp,
          fontStyle = sp.fontStyle ?: combined.fontStyle,
          textColorHex = sp.textColorHex ?: combined.textColorHex,
          highlightColorHex = sp.highlightColorHex ?: combined.highlightColorHex,
          linkNoteId = sp.linkNoteId ?: combined.linkNoteId,
          linkUrl = sp.linkUrl ?: combined.linkUrl,
        )
      }
      if (!combined.isEmpty) {
        val last = merged.lastOrNull()
        if (last != null && last.end == s && last.sameStyleAs(combined)) {
          merged[merged.lastIndex] = last.copy(end = e)
        } else {
          merged.add(combined)
        }
      }
    }
    return merged
  }

  fun applyToRange(
    spans: List<RichSpanStyle>,
    textLength: Int,
    rawStart: Int,
    rawEnd: Int,
    transform: (RichSpanStyle) -> RichSpanStyle,
  ): List<RichSpanStyle> {
    val (s, e) = safeRange(rawStart, rawEnd, textLength)
    if (e <= s) return normalizeSpans(spans, textLength)
    val base = normalizeSpans(spans, textLength)
    val result = mutableListOf<RichSpanStyle>()
    var cursor = s

    // Keep untouched pieces outside [s, e] and transform every sub-interval inside [s, e]
    base.forEach { sp ->
      if (sp.end <= s || sp.start >= e) {
        result.add(sp)
      } else {
        if (sp.start < s) {
          result.add(sp.copy(end = s))
        }
        val overlapStart = maxOf(sp.start, s)
        val overlapEnd = minOf(sp.end, e)
        if (overlapStart > cursor) {
          val unstyled = transform(RichSpanStyle(start = cursor, end = overlapStart))
          if (!unstyled.isEmpty) result.add(unstyled.copy(start = cursor, end = overlapStart))
        }
        val updated = transform(sp.copy(start = overlapStart, end = overlapEnd))
        if (!updated.isEmpty) result.add(updated.copy(start = overlapStart, end = overlapEnd))
        cursor = overlapEnd
        if (sp.end > e) {
          result.add(sp.copy(start = e))
        }
      }
    }
    if (cursor < e) {
      val tail = transform(RichSpanStyle(start = cursor, end = e))
      if (!tail.isEmpty) result.add(tail.copy(start = cursor, end = e))
    }
    return normalizeSpans(result, textLength)
  }

  fun isFlagFullyActive(
    spans: List<RichSpanStyle>,
    textLength: Int,
    rawStart: Int,
    rawEnd: Int,
    predicate: (RichSpanStyle) -> Boolean,
  ): Boolean {
    val (s, e) = safeRange(rawStart, rawEnd, textLength)
    if (e <= s) return false
    val base = normalizeSpans(spans, textLength)
    var coveredUpTo = s
    base.sortedBy { it.start }.forEach { sp ->
      if (!predicate(sp) || sp.end <= coveredUpTo) return@forEach
      if (sp.start > coveredUpTo) return false
      coveredUpTo = maxOf(coveredUpTo, sp.end)
      if (coveredUpTo >= e) return true
    }
    return coveredUpTo >= e
  }

  fun toggleFlag(
    spans: List<RichSpanStyle>,
    textLength: Int,
    rawStart: Int,
    rawEnd: Int,
    flag: String,
  ): List<RichSpanStyle> {
    val (s, e) = safeRange(rawStart, rawEnd, textLength)
    if (e <= s) return normalizeSpans(spans, textLength)
    val predicate: (RichSpanStyle) -> Boolean = when (flag) {
      "bold" -> { sp -> sp.bold }
      "italic" -> { sp -> sp.italic }
      "underline" -> { sp -> sp.underline }
      "strike" -> { sp -> sp.strikethrough }
      else -> return normalizeSpans(spans, textLength)
    }
    val turnOn = !isFlagFullyActive(spans, textLength, s, e, predicate)
    return applyToRange(spans, textLength, s, e) { sp ->
      when (flag) {
        "bold" -> sp.copy(bold = turnOn)
        "italic" -> sp.copy(italic = turnOn)
        "underline" -> sp.copy(underline = turnOn)
        "strike" -> sp.copy(strikethrough = turnOn)
        else -> sp
      }
    }
  }

  fun resolveActiveStyle(
    spans: List<RichSpanStyle>,
    textLength: Int,
    rawStart: Int,
    rawEnd: Int,
    pendingStyle: RichSpanStyle? = null,
  ): RichSpanStyle {
    val (s, e) = safeRange(rawStart, rawEnd, textLength)
    if (e == s) {
      if (pendingStyle != null && !pendingStyle.isEmpty) return pendingStyle.copy(start = s, end = e)
      val atCursor = normalizeSpans(spans, textLength).firstOrNull { s > it.start && s <= it.end }
        ?: normalizeSpans(spans, textLength).firstOrNull { s in it.start..it.end }
      return atCursor ?: RichSpanStyle(start = s, end = e)
    }
    val base = normalizeSpans(spans, textLength)
    val overlapping = base.filter { it.end > s && it.start < e }
    val first = overlapping.firstOrNull()
    return RichSpanStyle(
      start = s,
      end = e,
      bold = isFlagFullyActive(base, textLength, s, e) { it.bold },
      italic = isFlagFullyActive(base, textLength, s, e) { it.italic },
      underline = isFlagFullyActive(base, textLength, s, e) { it.underline },
      strikethrough = isFlagFullyActive(base, textLength, s, e) { it.strikethrough },
      fontSizeSp = first?.fontSizeSp,
      fontStyle = first?.fontStyle,
      textColorHex = first?.textColorHex,
      highlightColorHex = first?.highlightColorHex,
      linkNoteId = overlapping.firstOrNull { !it.linkNoteId.isNullOrBlank() }?.linkNoteId,
      linkUrl = overlapping.firstOrNull { !it.linkUrl.isNullOrBlank() }?.linkUrl,
    )
  }

  fun findLinkSpanAt(
    spans: List<RichSpanStyle>,
    textLength: Int,
    rawOffset: Int,
  ): RichSpanStyle? {
    if (textLength <= 0 || spans.isEmpty()) return null
    val offset = rawOffset.coerceIn(0, textLength)
    val normalized = normalizeSpans(spans, textLength).filter { it.hasLink }
    return normalized.firstOrNull { offset >= it.start && offset < it.end }
      ?: normalized.firstOrNull { offset in it.start..it.end }
  }

  fun removeHyperlink(spans: List<RichSpanStyle>, target: RichSpanStyle, textLength: Int): List<RichSpanStyle> {
    val (ts, te) = safeRange(target.start, target.end, textLength)
    return normalizeSpans(spans, textLength).mapNotNull { sp ->
      val sameLink = sp.linkNoteId == target.linkNoteId && sp.linkUrl == target.linkUrl &&
        sp.start == ts && sp.end == te
      if (sameLink) {
        val cleaned = sp.copy(linkNoteId = null, linkUrl = null)
        if (cleaned.isEmpty) null else cleaned
      } else {
        sp
      }
    }
  }

  /**
   * Prefix + suffix diff adjustment so editing/replacing text anywhere in a block
   * safely preserves surrounding spans and applies pendingStyle to newly inserted chars.
   */
  fun adjustSpansForTextChange(
    oldText: String,
    newText: String,
    spans: List<RichSpanStyle>,
    pendingStyle: RichSpanStyle? = null,
  ): List<RichSpanStyle> {
    if (oldText == newText) return normalizeSpans(spans, newText.length)
    val newLen = newText.length
    if (newLen == 0) return emptyList()

    val oldLen = oldText.length
    val minLen = minOf(oldLen, newLen)
    var prefix = 0
    while (prefix < minLen && oldText[prefix] == newText[prefix]) prefix++

    var suffix = 0
    val maxSuffix = minLen - prefix
    while (suffix < maxSuffix && oldText[oldLen - 1 - suffix] == newText[newLen - 1 - suffix]) {
      suffix++
    }

    val oldEditStart = prefix
    val oldEditEnd = oldLen - suffix
    val newEditEnd = newLen - suffix
    val delta = newLen - oldLen

    val adjusted = mutableListOf<RichSpanStyle>()
    spans.forEach { raw ->
      val sp = raw.normalized(oldLen) ?: return@forEach
      val s = sp.start
      val e = sp.end
      when {
        // Entirely before the edit
        e <= oldEditStart -> adjusted.add(sp)
        // Entirely after the edit
        s >= oldEditEnd -> {
          val ns = (s + delta).coerceIn(0, newLen)
          val ne = (e + delta).coerceIn(0, newLen)
          if (ne > ns) adjusted.add(sp.copy(start = ns, end = ne))
        }
        // Edit is inside or overlaps the span
        else -> {
          val ns = if (s <= oldEditStart) s else newEditEnd
          val ne = if (e >= oldEditEnd) (e + delta) else oldEditStart
          val cs = ns.coerceIn(0, newLen)
          val ce = ne.coerceIn(0, newLen)
          if (ce > cs) {
            adjusted.add(sp.copy(start = cs, end = ce))
          } else if (s < oldEditStart) {
            val leftEnd = oldEditStart.coerceIn(0, newLen)
            if (leftEnd > s) adjusted.add(sp.copy(start = s, end = leftEnd))
          }
        }
      }
    }

    val insertedLen = newEditEnd - oldEditStart
    if (insertedLen > 0 && pendingStyle != null && !pendingStyle.isEmpty) {
      val s = oldEditStart.coerceIn(0, newLen)
      val e = newEditEnd.coerceIn(0, newLen)
      if (e > s) {
        adjusted.add(pendingStyle.copy(start = s, end = e))
      }
    }

    return normalizeSpans(adjusted, newLen)
  }
}

/**
 * Safe hyperlink URL normalizer and launcher preventing crashes or abrupt app exits.
 */
object RichLinkHelper {
  private const val TAG = "RichLinkHelper"

  fun normalizeUrl(raw: String): String? {
    val cleaned = raw.trim().replace(Regex("[\\r\\n\\t]"), "")
    if (cleaned.isBlank()) return null
    val withScheme =
      when {
        cleaned.startsWith("http://", true) ||
          cleaned.startsWith("https://", true) ||
          cleaned.startsWith("mailto:", true) ||
          cleaned.startsWith("tel:", true) -> cleaned
        cleaned.contains("://") -> cleaned
        else -> "https://$cleaned"
      }
    return try {
      val uri = Uri.parse(withScheme)
      val scheme = uri.scheme?.lowercase()
      if (scheme in setOf("mailto", "tel")) {
        withScheme
      } else if (scheme in setOf("http", "https") && !uri.host.isNullOrBlank()) {
        withScheme
      } else {
        null
      }
    } catch (ex: Exception) {
      Log.e(TAG, "Invalid URL: $raw", ex)
      null
    }
  }

  /**
   * Returns null on success, or a user-friendly error message on failure.
   * Never throws or finishes the host Activity.
   */
  fun openExternalUrlSafely(context: Context, rawUrl: String): String? {
    val normalized = normalizeUrl(rawUrl)
      ?: return "This link URL looks invalid."
    return try {
      val uri = Uri.parse(normalized)
      val intent = Intent(Intent.ACTION_VIEW, uri).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
        if (context !is Activity) {
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      }
      context.startActivity(intent)
      null
    } catch (ex: ActivityNotFoundException) {
      Log.e(TAG, "No app available to open URL: $normalized", ex)
      "No app found to open this link."
    } catch (ex: SecurityException) {
      Log.e(TAG, "Security error opening URL: $normalized", ex)
      "Unable to open this link safely."
    } catch (ex: Exception) {
      Log.e(TAG, "Unexpected error opening URL: $normalized", ex)
      "Could not open link."
    }
  }
}

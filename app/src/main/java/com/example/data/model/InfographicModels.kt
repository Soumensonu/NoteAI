package com.example.data.model

import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
enum class InfographicTemplate(val label: String, val subtitle: String) {
  DARK_NEON_CARDS("Neon Cards", "Central hexagon & gradient pills"),
  BENTO_CHEAT_SHEET("Bento Grid", "Badges, titles & concise bullets"),
  HIERARCHY_3D("3D Stack", "Bloom's style cylinder steps"),
  MATRIX_2X2("2×2 Matrix", "4-quadrant comparison card"),
}

@Serializable
enum class InfographicColorTheme(
  val label: String,
  val bgHex: String,
  val surfaceHex: String,
  val primaryHex: String,
  val secondaryHex: String,
  val accent3Hex: String,
  val accent4Hex: String,
  val textHex: String,
  val subTextHex: String,
  val isDark: Boolean,
) {
  DARK_CYAN_VIOLET(
    label = "Cyan–Violet",
    bgHex = "#070F1F",
    surfaceHex = "#101D36",
    primaryHex = "#06B6D4",
    secondaryHex = "#8B5CF6",
    accent3Hex = "#10B981",
    accent4Hex = "#F43F5E",
    textHex = "#F8FAFC",
    subTextHex = "#94A3B8",
    isDark = true,
  ),
  EMERALD_TEAL(
    label = "Emerald–Teal",
    bgHex = "#051916",
    surfaceHex = "#0D2A25",
    primaryHex = "#10B981",
    secondaryHex = "#0D9488",
    accent3Hex = "#06B6D4",
    accent4Hex = "#F59E0B",
    textHex = "#F0FDF4",
    subTextHex = "#99F6E4",
    isDark = true,
  ),
  AMBER_ORANGE(
    label = "Amber–Orange",
    bgHex = "#1A1107",
    surfaceHex = "#2C1D0D",
    primaryHex = "#F59E0B",
    secondaryHex = "#EA580C",
    accent3Hex = "#EC4899",
    accent4Hex = "#14B8A6",
    textHex = "#FFFBEB",
    subTextHex = "#FDE68A",
    isDark = true,
  ),
  LIGHT_MINIMAL(
    label = "Light Minimal",
    bgHex = "#F4F7FB",
    surfaceHex = "#FFFFFF",
    primaryHex = "#0284C7",
    secondaryHex = "#7C3AED",
    accent3Hex = "#059669",
    accent4Hex = "#E11D48",
    textHex = "#0F172A",
    subTextHex = "#475569",
    isDark = false,
  ),
}

@Serializable
data class InfographicCardItem(
  val id: String = UUID.randomUUID().toString(),
  val emoji: String = "💡",
  val badge: String = "STEP 1",
  val title: String = "",
  val bullets: List<String> = emptyList(),
  val verbTag: String = "",
)

@Serializable
data class InfographicData(
  val title: String = "Study Summary",
  val subtitle: String = "Visual cheat sheet",
  val template: InfographicTemplate = InfographicTemplate.BENTO_CHEAT_SHEET,
  val colorTheme: InfographicColorTheme = InfographicColorTheme.DARK_CYAN_VIOLET,
  val showWatermark: Boolean = true,
  val watermarkText: String = "Made with NoteAI",
  val cards: List<InfographicCardItem> = emptyList(),
  val matrixLabels: List<String> = listOf("DO", "DECIDE", "DELEGATE", "DELETE"),
) {
  fun normalizedCards(): List<InfographicCardItem> =
    if (cards.isNotEmpty()) cards
    else InfographicEngine.defaultCards()

  fun normalizedMatrixLabels(): List<String> {
    val defaults = listOf("DO", "DECIDE", "DELEGATE", "DELETE")
    return List(4) { i -> matrixLabels.getOrNull(i)?.takeIf { it.isNotBlank() } ?: defaults[i] }
  }
}

object InfographicEngine {

  private val defaultEmojis = listOf("🚀", "🧠", "⚡", "📌", "🎯", "🏆")
  private val defaultVerbs = listOf("REMEMBER", "UNDERSTAND", "APPLY", "ANALYZE", "EVALUATE", "CREATE")

  private val relaxedJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
  }

  fun defaultCards(): List<InfographicCardItem> = listOf(
    InfographicCardItem(emoji = "🚀", badge = "STEP 1", title = "Core Concept", bullets = listOf("Capture main idea in 1 line", "Define key terms clearly"), verbTag = "UNDERSTAND"),
    InfographicCardItem(emoji = "🧠", badge = "STEP 2", title = "Key Rules", bullets = listOf("Group related patterns", "Note important exceptions"), verbTag = "ANALYZE"),
    InfographicCardItem(emoji = "⚡", badge = "STEP 3", title = "Practice Flow", bullets = listOf("Test with active recall", "Review weak areas daily"), verbTag = "APPLY"),
    InfographicCardItem(emoji = "🏆", badge = "STEP 4", title = "Mastery Check", bullets = listOf("Summarize without notes", "Teach the concept back"), verbTag = "CREATE"),
  )

  fun buildFallbackFromNoteText(
    title: String,
    noteText: String,
    template: InfographicTemplate = InfographicTemplate.BENTO_CHEAT_SHEET,
    colorTheme: InfographicColorTheme = InfographicColorTheme.DARK_CYAN_VIOLET,
  ): InfographicData {
    val lines = noteText.lineSequence()
      .map { it.trim().removePrefix("- ").removePrefix("* ").removePrefix("• ").trim() }
      .filter { it.length >= 3 }
      .take(18)
      .toList()

    val cards = if (lines.isEmpty()) {
      defaultCards()
    } else {
      val chunks = lines.chunked(3).take(6)
      chunks.mapIndexed { idx, chunk ->
        val cardTitle = chunk.firstOrNull().orEmpty().take(36)
        val bullets = chunk.drop(1).map { it.take(56) }.ifEmpty { listOf("Key takeaway from your note") }
        InfographicCardItem(
          emoji = defaultEmojis[idx % defaultEmojis.size],
          badge = if (template == InfographicTemplate.HIERARCHY_3D) "LEVEL ${idx + 1}" else "RULE ${idx + 1}",
          title = cardTitle,
          bullets = bullets,
          verbTag = defaultVerbs[idx % defaultVerbs.size],
        )
      }
    }

    return InfographicData(
      title = title.ifBlank { "Visual Summary" }.take(48),
      subtitle = "Auto-structured from your note",
      template = template,
      colorTheme = colorTheme,
      cards = cards,
    )
  }

  fun buildGeminiPrompt(
    title: String,
    noteText: String,
    template: InfographicTemplate,
    preferredLanguageName: String,
  ): String {
    val cardCount = if (template == InfographicTemplate.MATRIX_2X2) "exactly 4" else "4 to 6"
    return """
    Turn the note below into a crisp, high-impact visual infographic cheat sheet in $preferredLanguageName.
    Return ONLY valid JSON (no markdown fences, no commentary) using this exact schema:
    {
      "title": "Short Punchy Title (max 6 words)",
      "subtitle": "1-line subtitle (max 10 words)",
      "matrixLabels": ["DO", "DECIDE", "DELEGATE", "DELETE"],
      "cards": [
        {
          "emoji": "🚀",
          "badge": "STEP 1",
          "title": "Short Card Title (max 5 words)",
          "bullets": ["Concise point 1 (max 9 words)", "Concise point 2 (max 9 words)"],
          "verbTag": "APPLY"
        }
      ]
    }
    Include $cardCount cards. Keep every label super concise and scannable like a study poster.
    Template style: ${template.label} (${template.subtitle}).
    Note Title: $title
    Note Content:
    ${noteText.take(5000)}
    """.trimIndent()
  }

  fun parseGeminiResponse(
    fallbackTitle: String,
    fallbackText: String,
    raw: String,
    template: InfographicTemplate,
    colorTheme: InfographicColorTheme,
  ): InfographicData {
    val cleaned = raw.trim()
      .removePrefix("```json").removePrefix("```JSON").removePrefix("```")
      .removeSuffix("```").trim()

    val start = cleaned.indexOf('{')
    val end = cleaned.lastIndexOf('}')
    if (start >= 0 && end > start) {
      val candidate = cleaned.substring(start, end + 1)
      val parsed = runCatching {
        val obj = relaxedJson.parseToJsonElement(candidate).jsonObject
        val title = obj["title"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: fallbackTitle
        val subtitle = obj["subtitle"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: "AI Visual Summary"
        val labels = obj["matrixLabels"]?.jsonArray?.mapNotNull { it.jsonPrimitive.content.takeIf { s -> s.isNotBlank() } }
          ?.take(4)
          ?.takeIf { it.size == 4 }
          ?: listOf("DO", "DECIDE", "DELEGATE", "DELETE")
        val rawCards = obj["cards"]?.jsonArray ?: return@runCatching null
        val cards = rawCards.mapIndexedNotNull { idx, elem ->
          val c = elem.jsonObject
          val cTitle = c["title"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
          val bullets = c["bullets"]?.jsonArray?.mapNotNull { it.jsonPrimitive.content.takeIf { b -> b.isNotBlank() } }
            ?.take(4)
            .orEmpty()
          InfographicCardItem(
            emoji = c["emoji"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: defaultEmojis[idx % defaultEmojis.size],
            badge = c["badge"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: "POINT ${idx + 1}",
            title = cTitle.take(44),
            bullets = bullets,
            verbTag = c["verbTag"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: defaultVerbs[idx % defaultVerbs.size],
          )
        }.take(6)
        if (cards.isEmpty()) null
        else InfographicData(
          title = title.take(56),
          subtitle = subtitle.take(80),
          template = template,
          colorTheme = colorTheme,
          cards = cards,
          matrixLabels = labels,
        )
      }.getOrNull()
      if (parsed != null) return parsed
    }

    return buildFallbackFromNoteText(fallbackTitle, fallbackText, template, colorTheme)
  }

  /**
   * Converts the generated infographic into an editable Rich Page document using
   * Step 1 Visual Infographic & Card Blocks so users can keep editing effortlessly.
   */
  fun toRichPageDocument(data: InfographicData): RichPageDocument {
    val preset = when (data.colorTheme) {
      InfographicColorTheme.EMERALD_TEAL -> VisualGradientPreset.EMERALD_TEAL
      InfographicColorTheme.AMBER_ORANGE -> VisualGradientPreset.AMBER_ORANGE
      InfographicColorTheme.LIGHT_MINIMAL -> VisualGradientPreset.CYAN_VIOLET
      InfographicColorTheme.DARK_CYAN_VIOLET -> VisualGradientPreset.CYAN_VIOLET
    }
    val cards = data.normalizedCards()
    val accents = listOf("#06B6D4", "#8B5CF6", "#10B981", "#F59E0B", "#F43F5E", "#0EA5E9")

    val headerBox = RichBlock(
      type = RichBlockType.STYLED_BOX,
      styledBox = RichStyledBoxData(
        emoji = "✨",
        title = data.title,
        body = data.subtitle,
        borderStyle = VisualBoxBorderStyle.GRADIENT,
        gradientPreset = preset,
        cornerRadiusDp = 18f,
        depth3dEnabled = true,
      ),
    )

    val mainVisualBlock = when (data.template) {
      InfographicTemplate.HIERARCHY_3D -> RichBlock(
        type = RichBlockType.STEP_FLOW,
        stepFlow = RichStepFlowData(
          title = data.title,
          style = StepFlowStyle.CYLINDER_3D,
          steps = cards.mapIndexed { idx, c ->
            RichStepFlowItem(
              label = c.verbTag.ifBlank { "0${idx + 1}" },
              title = "${c.emoji} ${c.title}",
              body = c.bullets.joinToString("\n") { "• $it" },
              accentHex = accents[idx % accents.size],
            )
          },
        ),
      )

      InfographicTemplate.MATRIX_2X2 -> {
        val labels = data.normalizedMatrixLabels()
        RichBlock(
          type = RichBlockType.MATRIX_2X2,
          matrix = RichMatrixData(
            title = data.title,
            quadrants = List(4) { idx ->
              val c = cards.getOrNull(idx)
              RichMatrixQuadrant(
                label = labels[idx],
                body = if (c != null) "${c.emoji} ${c.title}\n" + c.bullets.joinToString("\n") { "• $it" } else "",
                accentHex = accents[idx % accents.size],
              )
            },
          ),
        )
      }

      InfographicTemplate.DARK_NEON_CARDS,
      InfographicTemplate.BENTO_CHEAT_SHEET -> RichBlock(
        type = RichBlockType.CARD_GRID,
        cardGrid = RichCardGridData(
          columns = if (data.template == InfographicTemplate.DARK_NEON_CARDS) 2 else 2,
          cards = cards.mapIndexed { idx, c ->
            RichBentoCard(
              emoji = c.emoji,
              badge = c.badge,
              title = c.title,
              body = c.bullets.joinToString("\n") { "• $it" },
              accentHex = accents[idx % accents.size],
            )
          },
        ),
      )
    }

    val blocks = buildList {
      add(headerBox)
      add(mainVisualBlock)
      if (data.showWatermark && data.watermarkText.isNotBlank()) {
        add(RichBlock(type = RichBlockType.DIVIDER))
        add(RichBlock(type = RichBlockType.TEXT, text = data.watermarkText, textAlign = RichTextAlign.CENTER))
      }
    }

    return RichPageDocument(
      iconEmoji = "🎨",
      coverType = "GRADIENT",
      coverValue = if (data.colorTheme == InfographicColorTheme.EMERALD_TEAL) "emerald_glow"
      else if (data.colorTheme == InfographicColorTheme.AMBER_ORANGE) "sunset_amber"
      else "aurora_cyan",
      theme = if (data.colorTheme.isDark) RichPageTheme.DARK_GLASS else RichPageTheme.LIGHT_WHITE,
      blocks = blocks,
    )
  }
}

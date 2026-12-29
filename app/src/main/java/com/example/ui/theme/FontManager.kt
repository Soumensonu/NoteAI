package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

val InterFontFamily = FontFamily(
  Font(R.font.inter, FontWeight.Normal),
  Font(R.font.inter, FontWeight.Medium),
  Font(R.font.inter, FontWeight.SemiBold),
  Font(R.font.inter, FontWeight.Bold),
)

val PlayfairDisplayFontFamily = FontFamily(
  Font(R.font.playfair_display, FontWeight.Normal),
  Font(R.font.playfair_display, FontWeight.Medium),
  Font(R.font.playfair_display, FontWeight.SemiBold),
  Font(R.font.playfair_display, FontWeight.Bold),
)

val CaveatFontFamily = FontFamily(
  Font(R.font.caveat, FontWeight.Normal),
  Font(R.font.caveat, FontWeight.Medium),
  Font(R.font.caveat, FontWeight.SemiBold),
  Font(R.font.caveat, FontWeight.Bold),
)

val NotoDevanagariFontFamily = FontFamily(
  Font(R.font.noto_sans_devanagari, FontWeight.Normal),
  Font(R.font.noto_sans_devanagari, FontWeight.Medium),
  Font(R.font.noto_sans_devanagari, FontWeight.SemiBold),
  Font(R.font.noto_sans_devanagari, FontWeight.Bold),
)

val NotoBengaliFontFamily = FontFamily(
  Font(R.font.noto_sans_bengali, FontWeight.Normal),
  Font(R.font.noto_sans_bengali, FontWeight.Medium),
  Font(R.font.noto_sans_bengali, FontWeight.SemiBold),
  Font(R.font.noto_sans_bengali, FontWeight.Bold),
)

/**
 * Selectable global typography packs bundled locally inside `res/font/`.
 * Every pack overrides ALL 15 Material 3 Typography roles so fonts apply uniformly
 * across Home, Notebooks, Sticky Notes, AI Chat, Settings, Dialogs, Bottom Bar, Chips, and Buttons.
 */
enum class FontPack(
  val displayName: String,
  val subtitle: String,
  val sampleText: String,
) {
  SYSTEM_DEFAULT(
    displayName = "Default System",
    subtitle = "Clean OS font • English, বাংলা & हिन्दी",
    sampleText = "NoteAI • নোট • नोट्स",
  ),
  PLUS_JAKARTA(
    displayName = "Rounded / Plus Jakarta",
    subtitle = "Plus Jakarta Sans • warm modern feel",
    sampleText = "Clarity for every idea & note.",
  ),
  MODERN_SANS(
    displayName = "Modern Sans (Inter)",
    subtitle = "Inter • crisp & balanced",
    sampleText = "Write cleanly, think freely.",
  ),
  EDITORIAL_SERIF(
    displayName = "Serif / Editorial",
    subtitle = "Playfair Display • timeless editorial",
    sampleText = "Refined notes for deep thinking.",
  ),
  HANDWRITING(
    displayName = "Handwriting / Journal",
    subtitle = "Caveat headings • warm ink feel",
    sampleText = "Sketch freely, remember clearly.",
  ),
  CLEAN_MONO(
    displayName = "Clean Monospace",
    subtitle = "JetBrains Mono • technical precision",
    sampleText = "const focus = \"deep_work\";",
  ),
  INDIC_FRIENDLY(
    displayName = "Indic Script (Noto)",
    subtitle = "Noto Sans • crisp বাংলা & हिन्दी",
    sampleText = "নোটবুক • नोट्स • NoteAI",
  );

  companion object {
    fun fromNameOrDefault(name: String?): FontPack =
      entries.firstOrNull { it.name == name } ?: PLUS_JAKARTA
  }
}

object FontManager {
  fun previewHeadingFamily(pack: FontPack): FontFamily =
    when (pack) {
      FontPack.SYSTEM_DEFAULT -> FontFamily.Default
      FontPack.PLUS_JAKARTA -> PlusJakartaSansFontFamily
      FontPack.MODERN_SANS -> InterFontFamily
      FontPack.EDITORIAL_SERIF -> PlayfairDisplayFontFamily
      FontPack.HANDWRITING -> CaveatFontFamily
      FontPack.CLEAN_MONO -> JetBrainsMonoFontFamily
      FontPack.INDIC_FRIENDLY -> NotoDevanagariFontFamily
    }

  fun typographyFor(pack: FontPack, languageCode: String = "en"): Typography {
    // Respect bundled Bengali/Devanagari glyph clarity when Indic pack is chosen
    val indicFamily =
      if (languageCode.startsWith("bn", ignoreCase = true)) NotoBengaliFontFamily
      else NotoDevanagariFontFamily

    val displayFamily =
      when (pack) {
        FontPack.SYSTEM_DEFAULT -> FontFamily.Default
        FontPack.PLUS_JAKARTA -> PlusJakartaSansFontFamily
        FontPack.MODERN_SANS -> InterFontFamily
        FontPack.EDITORIAL_SERIF -> PlayfairDisplayFontFamily
        FontPack.HANDWRITING -> CaveatFontFamily
        FontPack.CLEAN_MONO -> JetBrainsMonoFontFamily
        FontPack.INDIC_FRIENDLY -> indicFamily
      }
    val bodyFamily =
      when (pack) {
        FontPack.SYSTEM_DEFAULT -> FontFamily.Default
        FontPack.PLUS_JAKARTA -> PlusJakartaSansFontFamily
        FontPack.MODERN_SANS -> InterFontFamily
        FontPack.EDITORIAL_SERIF -> PlusJakartaSansFontFamily
        FontPack.HANDWRITING -> PlusJakartaSansFontFamily
        FontPack.CLEAN_MONO -> JetBrainsMonoFontFamily
        FontPack.INDIC_FRIENDLY -> indicFamily
      }

    // Keep mono strictly for CLEAN_MONO so all chips/badges/bottom bar reflect chosen global font!
    val labelFamily = if (pack == FontPack.CLEAN_MONO) JetBrainsMonoFontFamily else bodyFamily
    val headingBoost = if (pack == FontPack.HANDWRITING) 4f else 0f

    return Typography(
      displayLarge =
        TextStyle(
          fontFamily = displayFamily,
          fontWeight = FontWeight.Bold,
          fontSize = (46f + headingBoost).sp,
          lineHeight = (52f + headingBoost).sp,
          letterSpacing = (-0.5).sp,
        ),
      displayMedium =
        TextStyle(
          fontFamily = displayFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = (38f + headingBoost).sp,
          lineHeight = (44f + headingBoost).sp,
          letterSpacing = (-0.4).sp,
        ),
      displaySmall =
        TextStyle(
          fontFamily = displayFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = (31f + headingBoost).sp,
          lineHeight = (37f + headingBoost).sp,
          letterSpacing = (-0.4).sp,
        ),
      headlineLarge =
        TextStyle(
          fontFamily = displayFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = (28f + headingBoost).sp,
          lineHeight = (34f + headingBoost).sp,
          letterSpacing = (-0.3).sp,
        ),
      headlineMedium =
        TextStyle(
          fontFamily = displayFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = (25f + headingBoost).sp,
          lineHeight = (31f + headingBoost).sp,
          letterSpacing = (-0.2).sp,
        ),
      headlineSmall =
        TextStyle(
          fontFamily = displayFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = (21f + headingBoost).sp,
          lineHeight = (27f + headingBoost).sp,
        ),
      titleLarge =
        TextStyle(
          fontFamily = if (pack == FontPack.EDITORIAL_SERIF || pack == FontPack.HANDWRITING) displayFamily else bodyFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = (19f + if (pack == FontPack.HANDWRITING) 2f else 0f).sp,
          lineHeight = (25f + if (pack == FontPack.HANDWRITING) 2f else 0f).sp,
        ),
      titleMedium =
        TextStyle(
          fontFamily = bodyFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 16.sp,
          lineHeight = 22.sp,
        ),
      titleSmall =
        TextStyle(
          fontFamily = bodyFamily,
          fontWeight = FontWeight.Medium,
          fontSize = 14.sp,
          lineHeight = 20.sp,
        ),
      bodyLarge =
        TextStyle(
          fontFamily = bodyFamily,
          fontWeight = FontWeight.Normal,
          fontSize = 15.sp,
          lineHeight = 22.sp,
        ),
      bodyMedium =
        TextStyle(
          fontFamily = bodyFamily,
          fontWeight = FontWeight.Normal,
          fontSize = 13.5.sp,
          lineHeight = 19.5.sp,
        ),
      bodySmall =
        TextStyle(
          fontFamily = bodyFamily,
          fontWeight = FontWeight.Normal,
          fontSize = 12.sp,
          lineHeight = 16.5.sp,
        ),
      labelLarge =
        TextStyle(
          fontFamily = labelFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 14.sp,
          lineHeight = 20.sp,
        ),
      labelMedium =
        TextStyle(
          fontFamily = labelFamily,
          fontWeight = FontWeight.Medium,
          fontSize = 12.sp,
          lineHeight = 16.sp,
          letterSpacing = 0.2.sp,
        ),
      labelSmall =
        TextStyle(
          fontFamily = labelFamily,
          fontWeight = FontWeight.Medium,
          fontSize = 10.5.sp,
          lineHeight = 14.sp,
          letterSpacing = 0.2.sp,
        ),
    )
  }
}

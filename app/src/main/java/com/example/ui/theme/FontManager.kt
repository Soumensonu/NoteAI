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
 * Selectable typography packs bundled locally inside `res/font/` for fast offline rendering.
 */
enum class FontPack(
  val displayName: String,
  val subtitle: String,
  val sampleText: String,
) {
  MODERN_SANS(
    displayName = "Modern Sans",
    subtitle = "Inter • crisp & balanced",
    sampleText = "Clarity for every idea & note.",
  ),
  EDITORIAL_SERIF(
    displayName = "Classic Editorial Serif",
    subtitle = "Playfair Display • timeless",
    sampleText = "Refined notes for deep thinking.",
  ),
  HANDWRITING(
    displayName = "Handwriting / Journal",
    subtitle = "Caveat headings • warm ink feel",
    sampleText = "Sketch freely, remember clearly.",
  ),
  CLEAN_MONO(
    displayName = "Clean Monospace",
    subtitle = "JetBrains Mono • technical",
    sampleText = "const focus = \"deep_work\";",
  ),
  INDIC_FRIENDLY(
    displayName = "Indic Script Friendly",
    subtitle = "Noto Sans • Devanagari & Bengali",
    sampleText = "नोट्स • নোটবুক • NoteAI",
  );

  companion object {
    fun fromNameOrDefault(name: String?): FontPack =
      entries.firstOrNull { it.name == name } ?: MODERN_SANS
  }
}

object FontManager {
  fun previewHeadingFamily(pack: FontPack): FontFamily =
    when (pack) {
      FontPack.MODERN_SANS -> InterFontFamily
      FontPack.EDITORIAL_SERIF -> PlayfairDisplayFontFamily
      FontPack.HANDWRITING -> CaveatFontFamily
      FontPack.CLEAN_MONO -> JetBrainsMonoFontFamily
      FontPack.INDIC_FRIENDLY -> NotoDevanagariFontFamily
    }

  fun typographyFor(pack: FontPack): Typography {
    val displayFamily =
      when (pack) {
        FontPack.MODERN_SANS -> InterFontFamily
        FontPack.EDITORIAL_SERIF -> PlayfairDisplayFontFamily
        FontPack.HANDWRITING -> CaveatFontFamily
        FontPack.CLEAN_MONO -> JetBrainsMonoFontFamily
        FontPack.INDIC_FRIENDLY -> NotoDevanagariFontFamily
      }
    val bodyFamily =
      when (pack) {
        FontPack.MODERN_SANS -> InterFontFamily
        FontPack.EDITORIAL_SERIF -> PlusJakartaSansFontFamily
        FontPack.HANDWRITING -> InterFontFamily
        FontPack.CLEAN_MONO -> JetBrainsMonoFontFamily
        FontPack.INDIC_FRIENDLY -> NotoDevanagariFontFamily
      }
    val labelMonoFamily =
      if (pack == FontPack.INDIC_FRIENDLY) NotoDevanagariFontFamily else JetBrainsMonoFontFamily

    // Slightly boost display scale for Caveat so handwritten headings feel well-proportioned
    val headingBoost = if (pack == FontPack.HANDWRITING) 4f else 0f

    return Typography(
      displaySmall =
        TextStyle(
          fontFamily = displayFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = (31f + headingBoost).sp,
          lineHeight = (37f + headingBoost).sp,
          letterSpacing = (-0.4).sp,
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
          fontFamily = if (pack == FontPack.EDITORIAL_SERIF) PlayfairDisplayFontFamily else bodyFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 19.sp,
          lineHeight = 25.sp,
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
          fontFamily = bodyFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 14.sp,
          lineHeight = 20.sp,
        ),
      labelMedium =
        TextStyle(
          fontFamily = bodyFamily,
          fontWeight = FontWeight.Medium,
          fontSize = 12.sp,
          lineHeight = 16.sp,
          letterSpacing = 0.2.sp,
        ),
      labelSmall =
        TextStyle(
          fontFamily = labelMonoFamily,
          fontWeight = FontWeight.Medium,
          fontSize = 10.5.sp,
          lineHeight = 14.sp,
          letterSpacing = 0.25.sp,
        ),
    )
  }
}

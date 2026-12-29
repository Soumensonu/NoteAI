package com.example.data.model

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/**
 * Supported display languages in NoteAI with English (en) as the default fallback.
 * Uses AppCompatDelegate.setApplicationLocales for seamless runtime switching and RTL support.
 */
enum class AppLanguage(
  val code: String,
  val nativeName: String,
  val englishName: String,
  val isRtl: Boolean = false,
) {
  ENGLISH("en", "English", "Default", isRtl = false),
  HINDI("hi", "हिन्दी", "Hindi"),
  BENGALI("bn", "বাংলা", "Bengali"),
  TAMIL("ta", "தமிழ்", "Tamil"),
  TELUGU("te", "తెలుగు", "Telugu"),
  KANNADA("kn", "ಕನ್ನಡ", "Kannada"),
  MALAYALAM("ml", "മലയാളം", "Malayalam"),
  MARATHI("mr", "मराठी", "Marathi"),
  GUJARATI("gu", "ગુજરાતી", "Gujarati"),
  PUNJABI("pa", "ਪੰਜਾਬੀ", "Punjabi"),
  ODIA("or", "ଓଡ଼ିଆ", "Odia"),
  ASSAMESE("as", "অসমীয়া", "Assamese"),
  URDU("ur", "اردو", "Urdu", isRtl = true);

  companion object {
    fun fromCode(code: String?): AppLanguage =
      entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ENGLISH

    fun applyLocale(code: String) {
      val safeCode = fromCode(code).code
      val locales = LocaleListCompat.forLanguageTags(safeCode)
      AppCompatDelegate.setApplicationLocales(locales)
    }

    fun currentAppliedCode(): String {
      val tag = AppCompatDelegate.getApplicationLocales().toLanguageTags()
      if (tag.isBlank()) return ENGLISH.code
      val primary = tag.substringBefore(",").substringBefore("-")
      return fromCode(primary).code
    }
  }
}

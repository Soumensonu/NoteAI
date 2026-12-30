package com.example.data.model

import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

/**
 * Supported display languages in NoteAI: English (default) plus all 22 official languages
 * listed in the Eighth Schedule of the Constitution of India.
 * Uses AppCompatDelegate.setApplicationLocales for smooth runtime switching and RTL support.
 */
enum class AppLanguage(
  val code: String,
  val nativeName: String,
  val englishName: String,
  val speechLocale: String,
  val shortLabel: String,
  val isRtl: Boolean = false,
) {
  ENGLISH("en", "English", "English (Default)", "en-IN", "EN", isRtl = false),
  ASSAMESE("as", "অসমীয়া", "Assamese", "as-IN", "অস"),
  BENGALI("bn", "বাংলা", "Bengali", "bn-IN", "বাং"),
  BODO("brx", "बड़ो", "Bodo", "brx-IN", "बड़ो"),
  DOGRI("doi", "डोगरी", "Dogri", "doi-IN", "डो"),
  GUJARATI("gu", "ગુજરાતી", "Gujarati", "gu-IN", "ગુ"),
  HINDI("hi", "हिन्दी", "Hindi", "hi-IN", "हिं"),
  KANNADA("kn", "ಕನ್ನಡ", "Kannada", "kn-IN", "ಕ"),
  KASHMIRI("ks", "کٲشُر", "Kashmiri", "ks-IN", "کأ", isRtl = true),
  KONKANI("kok", "कोंकणी", "Konkani", "kok-IN", "कों"),
  MAITHILI("mai", "मैथिली", "Maithili", "mai-IN", "मै"),
  MALAYALAM("ml", "മലയാളം", "Malayalam", "ml-IN", "മ"),
  MANIPURI("mni", "মৈতৈলোন্", "Manipuri (Meitei)", "mni-IN", "মৈ"),
  MARATHI("mr", "मराठी", "Marathi", "mr-IN", "म"),
  NEPALI("ne", "नेपाली", "Nepali", "ne-IN", "ने"),
  ODIA("or", "ଓଡ଼ିଆ", "Odia", "or-IN", "ଓଡ଼ି"),
  PUNJABI("pa", "ਪੰਜਾਬੀ", "Punjabi", "pa-IN", "ਪੰ"),
  SANSKRIT("sa", "संस्कृतम्", "Sanskrit", "sa-IN", "सं"),
  SANTALI("sat", "ᱥᱟᱱᱛᱟᱲᱤ", "Santali", "sat-IN", "ᱥᱟ"),
  SINDHI("sd", "سنڌي", "Sindhi", "sd-IN", "سن", isRtl = true),
  TAMIL("ta", "தமிழ்", "Tamil", "ta-IN", "த"),
  TELUGU("te", "తెలుగు", "Telugu", "te-IN", "తె"),
  URDU("ur", "اردو", "Urdu", "ur-IN", "ار", isRtl = true);

  val aiLanguageLabel: String
    get() = if (this == ENGLISH) "English" else "$englishName ($nativeName)"

  val displayPair: String
    get() = if (this == ENGLISH) "English" else "$nativeName — $englishName"

  companion object {
    fun fromCode(code: String?): AppLanguage {
      if (code.isNullOrBlank()) return ENGLISH
      val normalized = code.trim().lowercase().substringBefore("-").substringBefore("_")
      return entries.firstOrNull {
        it.code.equals(normalized, ignoreCase = true) ||
          it.speechLocale.equals(code.trim(), ignoreCase = true)
      } ?: ENGLISH
    }

    fun resolveSpeechLocale(savedLocaleOrCode: String?, appLanguageCode: String): AppLanguage {
      val candidate = savedLocaleOrCode?.takeIf { it.isNotBlank() } ?: appLanguageCode
      return fromCode(candidate)
    }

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

package com.example.data.local

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppTextScale
import com.example.data.model.AppThemeMode
import com.example.data.model.PaperTemplate
import com.example.ui.theme.FontPack
import com.example.ui.theme.NotebookThemePreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.noteAiDataStore by preferencesDataStore(name = "noteai_preferences")

/**
 * Lightweight client-side preferences backed by Jetpack DataStore.
 * Stores custom favorite ink colors, theme mode, Theme Studio preset,
 * font pack, default paper template, and selected app language tag.
 */
class PreferencesRepository(private val context: Context) {

  private val customColorsKey = stringPreferencesKey("custom_favorite_colors_argb")
  private val themeModeKey = stringPreferencesKey("app_theme_mode")
  private val themePresetKey = stringPreferencesKey("notebook_theme_preset")
  private val fontPackKey = stringPreferencesKey("notebook_font_pack")
  private val textScaleKey = stringPreferencesKey("app_ui_text_scale")
  private val defaultTemplateKey = stringPreferencesKey("default_paper_template")
  private val appLanguageKey = stringPreferencesKey("app_language_code")
  private val autoCheckUpdatesKey = booleanPreferencesKey("auto_check_updates_on_startup")

  val customFavoriteColors: Flow<List<Color>> =
    context.noteAiDataStore.data.map { prefs ->
      val raw = prefs[customColorsKey].orEmpty()
      if (raw.isBlank()) {
        emptyList()
      } else {
        raw.split(",")
          .mapNotNull { token -> token.trim().toIntOrNull() }
          .distinct()
          .map { argb -> Color(argb) }
      }
    }

  val themeMode: Flow<AppThemeMode> =
    context.noteAiDataStore.data.map { prefs ->
      AppThemeMode.fromNameOrDefault(prefs[themeModeKey])
    }

  val themePreset: Flow<NotebookThemePreset> =
    context.noteAiDataStore.data.map { prefs ->
      NotebookThemePreset.fromNameOrDefault(prefs[themePresetKey])
    }

  val fontPack: Flow<FontPack> =
    context.noteAiDataStore.data.map { prefs ->
      FontPack.fromNameOrDefault(prefs[fontPackKey])
    }

  val uiTextScale: Flow<AppTextScale> =
    context.noteAiDataStore.data.map { prefs ->
      AppTextScale.fromNameOrDefault(prefs[textScaleKey])
    }

  val defaultPaperTemplate: Flow<PaperTemplate> =
    context.noteAiDataStore.data.map { prefs ->
      PaperTemplate.fromNameOrDefault(prefs[defaultTemplateKey])
    }

  val appLanguageCode: Flow<String> =
    context.noteAiDataStore.data.map { prefs ->
      prefs[appLanguageKey]?.takeIf { it.isNotBlank() } ?: "en"
    }

  val autoCheckUpdates: Flow<Boolean> =
    context.noteAiDataStore.data.map { prefs ->
      prefs[autoCheckUpdatesKey] ?: true
    }

  suspend fun saveFavoriteColor(color: Color) {
    val argb = color.copy(alpha = 1f).toArgb()
    context.noteAiDataStore.edit { prefs ->
      val existing =
        prefs[customColorsKey]
          .orEmpty()
          .split(",")
          .mapNotNull { it.trim().toIntOrNull() }
          .toMutableList()
      existing.remove(argb)
      existing.add(0, argb)
      val capped = existing.take(MAX_CUSTOM_COLORS)
      prefs[customColorsKey] = capped.joinToString(",")
    }
  }

  suspend fun removeFavoriteColor(color: Color) {
    val argb = color.copy(alpha = 1f).toArgb()
    context.noteAiDataStore.edit { prefs ->
      val remaining =
        prefs[customColorsKey]
          .orEmpty()
          .split(",")
          .mapNotNull { it.trim().toIntOrNull() }
          .filterNot { it == argb }
      prefs[customColorsKey] = remaining.joinToString(",")
    }
  }

  suspend fun setThemeMode(mode: AppThemeMode) {
    context.noteAiDataStore.edit { prefs -> prefs[themeModeKey] = mode.name }
  }

  suspend fun setThemePreset(preset: NotebookThemePreset) {
    context.noteAiDataStore.edit { prefs -> prefs[themePresetKey] = preset.name }
  }

  suspend fun setFontPack(pack: FontPack) {
    context.noteAiDataStore.edit { prefs -> prefs[fontPackKey] = pack.name }
  }

  suspend fun setUiTextScale(scale: AppTextScale) {
    context.noteAiDataStore.edit { prefs -> prefs[textScaleKey] = scale.name }
  }

  suspend fun setDefaultPaperTemplate(template: PaperTemplate) {
    context.noteAiDataStore.edit { prefs -> prefs[defaultTemplateKey] = template.name }
  }

  suspend fun setAppLanguageCode(code: String) {
    context.noteAiDataStore.edit { prefs -> prefs[appLanguageKey] = code.ifBlank { "en" } }
  }

  suspend fun setAutoCheckUpdates(enabled: Boolean) {
    context.noteAiDataStore.edit { prefs -> prefs[autoCheckUpdatesKey] = enabled }
  }

  companion object {
    private const val MAX_CUSTOM_COLORS = 8
  }
}

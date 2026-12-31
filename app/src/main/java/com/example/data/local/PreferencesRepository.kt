package com.example.data.local

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppTextScale
import com.example.data.model.AppThemeMode
import com.example.data.model.FavoritePenPreset
import com.example.data.model.InkTool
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
  private val audioPlaybackSpeedKey = floatPreferencesKey("audio_playback_speed")
  private val dictationLanguageKey = stringPreferencesKey("dictation_language_code")
  private val audioClipLabelsKey = stringPreferencesKey("audio_clip_labels_json")
  private val customTagsKey = stringPreferencesKey("custom_user_tags_json")
  private val strokeStabilizationKey = floatPreferencesKey("ink_stroke_stabilization")
  private val favoritePensKey = stringPreferencesKey("favorite_pen_presets_json")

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

  val audioPlaybackSpeed: Flow<Float> =
    context.noteAiDataStore.data.map { prefs ->
      (prefs[audioPlaybackSpeedKey] ?: 1.0f).coerceIn(0.5f, 2.0f)
    }

  val dictationLanguageCode: Flow<String?> =
    context.noteAiDataStore.data.map { prefs ->
      prefs[dictationLanguageKey]?.takeIf { it.isNotBlank() }
    }

  val audioClipLabels: Flow<Map<String, String>> =
    context.noteAiDataStore.data.map { prefs ->
      decodeStringMap(prefs[audioClipLabelsKey].orEmpty())
    }

  val customTags: Flow<List<String>> =
    context.noteAiDataStore.data.map { prefs ->
      decodeStringList(prefs[customTagsKey].orEmpty())
    }

  val strokeStabilization: Flow<Float> =
    context.noteAiDataStore.data.map { prefs ->
      (prefs[strokeStabilizationKey] ?: 0.25f).coerceIn(0f, 1f)
    }

  val favoritePenPresets: Flow<List<FavoritePenPreset>> =
    context.noteAiDataStore.data.map { prefs ->
      val raw = prefs[favoritePensKey].orEmpty()
      if (raw.isBlank()) FavoritePenPreset.defaults()
      else decodeFavoritePens(raw).ifEmpty { FavoritePenPreset.defaults() }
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

  suspend fun setAudioPlaybackSpeed(speed: Float) {
    val clamped = speed.coerceIn(0.5f, 2.0f)
    context.noteAiDataStore.edit { prefs -> prefs[audioPlaybackSpeedKey] = clamped }
  }

  suspend fun setDictationLanguageCode(code: String) {
    context.noteAiDataStore.edit { prefs -> prefs[dictationLanguageKey] = code.trim() }
  }

  suspend fun setAudioClipLabel(clipId: String, label: String) {
    val clean = label.trim()
    context.noteAiDataStore.edit { prefs ->
      val current = decodeStringMap(prefs[audioClipLabelsKey].orEmpty()).toMutableMap()
      if (clean.isEmpty()) current.remove(clipId) else current[clipId] = clean
      prefs[audioClipLabelsKey] = encodeStringMap(current)
    }
  }

  suspend fun removeAudioClipLabel(clipId: String) {
    context.noteAiDataStore.edit { prefs ->
      val current = decodeStringMap(prefs[audioClipLabelsKey].orEmpty()).toMutableMap()
      if (current.remove(clipId) != null) {
        prefs[audioClipLabelsKey] = encodeStringMap(current)
      }
    }
  }

  suspend fun addCustomTag(rawName: String): String? {
    val clean = normalizeTagName(rawName)
    if (clean.isEmpty()) return null
    var saved = clean
    context.noteAiDataStore.edit { prefs ->
      val current = decodeStringList(prefs[customTagsKey].orEmpty()).toMutableList()
      val existing = current.firstOrNull { it.equals(clean, ignoreCase = true) }
      if (existing != null) {
        saved = existing
      } else {
        current.add(clean)
        prefs[customTagsKey] = encodeStringList(current)
      }
    }
    return saved
  }

  suspend fun removeCustomTag(rawName: String) {
    val clean = normalizeTagName(rawName)
    if (clean.isEmpty()) return
    context.noteAiDataStore.edit { prefs ->
      val current = decodeStringList(prefs[customTagsKey].orEmpty())
      val filtered = current.filterNot { it.equals(clean, ignoreCase = true) }
      if (filtered.size != current.size) {
        prefs[customTagsKey] = encodeStringList(filtered)
      }
    }
  }

  suspend fun setStrokeStabilization(level: Float) {
    val clamped = level.coerceIn(0f, 1f)
    context.noteAiDataStore.edit { prefs -> prefs[strokeStabilizationKey] = clamped }
  }

  suspend fun addFavoritePenPreset(preset: FavoritePenPreset) {
    context.noteAiDataStore.edit { prefs ->
      val raw = prefs[favoritePensKey].orEmpty()
      val current =
        if (raw.isBlank()) FavoritePenPreset.defaults().toMutableList()
        else decodeFavoritePens(raw).toMutableList()
      // Avoid exact duplicate tool+color+size
      current.removeAll {
        it.tool == preset.tool &&
          it.colorArgb == preset.colorArgb &&
          kotlin.math.abs(it.size - preset.size) < 0.6f
      }
      current.add(0, preset)
      prefs[favoritePensKey] = encodeFavoritePens(current.take(8))
    }
  }

  suspend fun removeFavoritePenPreset(presetId: String) {
    context.noteAiDataStore.edit { prefs ->
      val raw = prefs[favoritePensKey].orEmpty()
      val current =
        if (raw.isBlank()) FavoritePenPreset.defaults()
        else decodeFavoritePens(raw)
      val filtered = current.filterNot { it.id == presetId }
      prefs[favoritePensKey] = encodeFavoritePens(filtered)
    }
  }

  private fun decodeFavoritePens(raw: String): List<FavoritePenPreset> {
    return try {
      val arr = org.json.JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.optJSONObject(i) ?: continue
          add(
            FavoritePenPreset(
              id = obj.optString("id", java.util.UUID.randomUUID().toString()),
              tool = InkTool.fromNameOrDefault(obj.optString("tool", InkTool.PRESSURE_PEN.name)),
              colorArgb = obj.optInt("colorArgb", 0xFF0EA5E9.toInt()),
              size = obj.optDouble("size", 5.5).toFloat().coerceIn(0.8f, 56f),
              stabilization = obj.optDouble("stabilization", 0.25).toFloat().coerceIn(0f, 1f),
              label = obj.optString("label", ""),
            )
          )
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  private fun encodeFavoritePens(list: List<FavoritePenPreset>): String {
    val arr = org.json.JSONArray()
    list.forEach { p ->
      val obj = org.json.JSONObject()
      obj.put("id", p.id)
      obj.put("tool", p.tool.name)
      obj.put("colorArgb", p.colorArgb)
      obj.put("size", p.size.toDouble())
      obj.put("stabilization", p.stabilization.toDouble())
      obj.put("label", p.label)
      arr.put(obj)
    }
    return arr.toString()
  }

  private fun decodeStringMap(raw: String): Map<String, String> {
    if (raw.isBlank()) return emptyMap()
    return try {
      val obj = org.json.JSONObject(raw)
      buildMap {
        val keys = obj.keys()
        while (keys.hasNext()) {
          val k = keys.next()
          val v = obj.optString(k, "").trim()
          if (v.isNotEmpty()) put(k, v)
        }
      }
    } catch (_: Exception) {
      emptyMap()
    }
  }

  private fun encodeStringMap(map: Map<String, String>): String {
    if (map.isEmpty()) return ""
    val obj = org.json.JSONObject()
    map.forEach { (k, v) -> obj.put(k, v) }
    return obj.toString()
  }

  private fun decodeStringList(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    return try {
      val arr = org.json.JSONArray(raw)
      buildList {
        val seen = mutableSetOf<String>()
        for (i in 0 until arr.length()) {
          val clean = normalizeTagName(arr.optString(i, ""))
          if (clean.isNotEmpty() && seen.add(clean.lowercase())) {
            add(clean)
          }
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  private fun encodeStringList(list: List<String>): String {
    if (list.isEmpty()) return ""
    val arr = org.json.JSONArray()
    list.forEach { arr.put(it) }
    return arr.toString()
  }

  companion object {
    private const val MAX_CUSTOM_COLORS = 8

    fun normalizeTagName(raw: String): String =
      raw.trim().trimStart('#').trim()
  }
}

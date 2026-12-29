package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.model.AppTextScale

val NoteAiShapes =
  Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
  )

@Composable
fun NoteAiTheme(
  darkTheme: Boolean = isSystemInDarkTheme(),
  themePreset: NotebookThemePreset = NotebookThemePreset.MIDNIGHT_GLASS,
  fontPack: FontPack = FontPack.PLUS_JAKARTA,
  textScale: AppTextScale = AppTextScale.NORMAL,
  languageCode: String = "en",
  content: @Composable () -> Unit,
) {
  val colorScheme = remember(themePreset, darkTheme) {
    ThemeManager.colorSchemeFor(themePreset, darkTheme)
  }
  val visuals = remember(themePreset, darkTheme) {
    ThemeManager.visualsFor(themePreset, darkTheme)
  }
  val typography = remember(fontPack, languageCode) {
    FontManager.typographyFor(fontPack, languageCode)
  }
  val baseDensity = LocalDensity.current
  val scaledDensity = remember(baseDensity, textScale) {
    Density(
      density = baseDensity.density,
      fontScale = (baseDensity.fontScale * textScale.multiplier).coerceIn(0.8f, 1.55f),
    )
  }

  CompositionLocalProvider(
    LocalNoteAiVisuals provides visuals,
    LocalDensity provides scaledDensity,
  ) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = typography,
      shapes = NoteAiShapes,
    ) {
      // Ensure bare Text(...) composables inherit the chosen global font immediately.
      ProvideTextStyle(value = typography.bodyLarge, content = content)
    }
  }
}

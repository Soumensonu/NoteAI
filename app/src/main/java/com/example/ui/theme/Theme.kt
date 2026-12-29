package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp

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
  fontPack: FontPack = FontPack.MODERN_SANS,
  content: @Composable () -> Unit,
) {
  val colorScheme = remember(themePreset, darkTheme) {
    ThemeManager.colorSchemeFor(themePreset, darkTheme)
  }
  val visuals = remember(themePreset, darkTheme) {
    ThemeManager.visualsFor(themePreset, darkTheme)
  }
  val typography = remember(fontPack) {
    FontManager.typographyFor(fontPack)
  }

  CompositionLocalProvider(LocalNoteAiVisuals provides visuals) {
    MaterialTheme(
      colorScheme = colorScheme,
      typography = typography,
      shapes = NoteAiShapes,
      content = content,
    )
  }
}

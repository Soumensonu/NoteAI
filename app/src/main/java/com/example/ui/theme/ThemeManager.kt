package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Curated Theme Studio presets. Each preset defines both a refined Light
 * and a rich, high-depth Dark color system (never flat #000000).
 */
enum class NotebookThemePreset(
  val displayName: String,
  val subtitle: String,
  val previewDarkStart: Color,
  val previewDarkEnd: Color,
  val previewLightStart: Color,
  val previewLightEnd: Color,
  val previewAccent: Color,
) {
  MIDNIGHT_GLASS(
    displayName = "Midnight Glass",
    subtitle = "Obsidian & indigo with warm gold glow",
    previewDarkStart = Color(0xFF0B1020),
    previewDarkEnd = Color(0xFF1A2540),
    previewLightStart = Color(0xFFF3F6FC),
    previewLightEnd = Color(0xFFE5ECFA),
    previewAccent = Color(0xFFE8B056),
  ),
  WARM_IVORY(
    displayName = "Warm Ivory Paper",
    subtitle = "Archival parchment with navy & brass",
    previewDarkStart = Color(0xFF171411),
    previewDarkEnd = Color(0xFF28211A),
    previewLightStart = Color(0xFFFAF5EC),
    previewLightEnd = Color(0xFFEDE2D0),
    previewAccent = Color(0xFFC88E34),
  ),
  SAGE_MIST(
    displayName = "Sage Mist",
    subtitle = "Botanical forest slate with emerald",
    previewDarkStart = Color(0xFF0E1715),
    previewDarkEnd = Color(0xFF182924),
    previewLightStart = Color(0xFFF1F7F4),
    previewLightEnd = Color(0xFFDFEDE6),
    previewAccent = Color(0xFF2B8A67),
  ),
  ROYAL_ESPRESSO(
    displayName = "Royal Espresso",
    subtitle = "Velvet coffee & latte with copper gold",
    previewDarkStart = Color(0xFF18110E),
    previewDarkEnd = Color(0xFF2C1E18),
    previewLightStart = Color(0xFFF8F1EB),
    previewLightEnd = Color(0xFFEBDDD1),
    previewAccent = Color(0xFFC87D4B),
  );

  companion object {
    fun fromNameOrDefault(name: String?): NotebookThemePreset =
      entries.firstOrNull { it.name == name } ?: MIDNIGHT_GLASS
  }
}

/**
 * Extended depth, glassmorphism, and atmospheric gradient tokens aligned to the
 * active Theme Studio preset and Light/Dark mode.
 */
@Immutable
data class NoteAiVisualTokens(
  val isDark: Boolean,
  val bgGradientTop: Color,
  val bgGradientMid: Color,
  val bgGradientBottom: Color,
  val ambientOrbPrimary: Color,
  val ambientOrbSecondary: Color,
  val aiGlowStart: Color,
  val aiGlowEnd: Color,
  val glassSurface: Color,
  val glassSurfaceElevated: Color,
  val glassBorderTop: Color,
  val glassBorderBottom: Color,
  val activeChipGlow: Color,
  val accentGold: Color,
  val bottomBarGlass: Color,
  val syncedBg: Color,
  val syncedFg: Color,
)

val LocalNoteAiVisuals =
  staticCompositionLocalOf {
    buildVisualTokens(NotebookThemePreset.MIDNIGHT_GLASS, isDark = false)
  }

object ThemeManager {
  fun colorSchemeFor(preset: NotebookThemePreset, isDark: Boolean): ColorScheme =
    when (preset) {
      NotebookThemePreset.MIDNIGHT_GLASS -> if (isDark) MidnightGlassDark else MidnightGlassLight
      NotebookThemePreset.WARM_IVORY -> if (isDark) WarmIvoryDark else WarmIvoryLight
      NotebookThemePreset.SAGE_MIST -> if (isDark) SageMistDark else SageMistLight
      NotebookThemePreset.ROYAL_ESPRESSO -> if (isDark) RoyalEspressoDark else RoyalEspressoLight
    }

  fun visualsFor(preset: NotebookThemePreset, isDark: Boolean): NoteAiVisualTokens =
    buildVisualTokens(preset, isDark)
}

private fun buildVisualTokens(preset: NotebookThemePreset, isDark: Boolean): NoteAiVisualTokens =
  when (preset) {
    NotebookThemePreset.MIDNIGHT_GLASS ->
      if (isDark) {
        NoteAiVisualTokens(
          isDark = true,
          bgGradientTop = Color(0xFF070B14),
          bgGradientMid = Color(0xFF0C1222),
          bgGradientBottom = Color(0xFF11182E),
          ambientOrbPrimary = Color(0xFF06B6D4).copy(alpha = 0.20f),
          ambientOrbSecondary = Color(0xFF7C3AED).copy(alpha = 0.18f),
          aiGlowStart = Color(0xFF7C3AED).copy(alpha = 0.30f),
          aiGlowEnd = Color(0xFF22D3EE).copy(alpha = 0.22f),
          glassSurface = Color(0xFF121A2E).copy(alpha = 0.84f),
          glassSurfaceElevated = Color(0xFF172038).copy(alpha = 0.92f),
          glassBorderTop = Color(0xFF93C5FD).copy(alpha = 0.24f),
          glassBorderBottom = Color(0xFF8B5CF6).copy(alpha = 0.10f),
          activeChipGlow = Color(0xFF38BDF8).copy(alpha = 0.42f),
          accentGold = Color(0xFFF4C96B),
          bottomBarGlass = Color(0xFF0B101E).copy(alpha = 0.94f),
          syncedBg = Color(0xFF123632),
          syncedFg = Color(0xFF5EEAD4),
        )
      } else {
        NoteAiVisualTokens(
          isDark = false,
          bgGradientTop = Color(0xFFF4F7FD),
          bgGradientMid = Color(0xFFEDF1FA),
          bgGradientBottom = Color(0xFFE4EAF6),
          ambientOrbPrimary = Color(0xFF5D7ED1).copy(alpha = 0.13f),
          ambientOrbSecondary = Color(0xFFE4AA4F).copy(alpha = 0.13f),
          aiGlowStart = Color(0xFF7B5CE0).copy(alpha = 0.16f),
          aiGlowEnd = Color(0xFFE4AA4F).copy(alpha = 0.18f),
          glassSurface = Color.White.copy(alpha = 0.86f),
          glassSurfaceElevated = Color(0xFFFBFCFF).copy(alpha = 0.96f),
          glassBorderTop = Color.White.copy(alpha = 0.95f),
          glassBorderBottom = Color(0xFF1D3557).copy(alpha = 0.12f),
          activeChipGlow = Color(0xFF315398).copy(alpha = 0.22f),
          accentGold = Color(0xFFC2872C),
          bottomBarGlass = Color(0xFFF8FAFE).copy(alpha = 0.95f),
          syncedBg = Color(0xFFD8EFE3),
          syncedFg = Color(0xFF1F6A4A),
        )
      }

    NotebookThemePreset.WARM_IVORY ->
      if (isDark) {
        NoteAiVisualTokens(
          isDark = true,
          bgGradientTop = Color(0xFF14110E),
          bgGradientMid = Color(0xFF1D1813),
          bgGradientBottom = Color(0xFF261F18),
          ambientOrbPrimary = Color(0xFFC88E34).copy(alpha = 0.17f),
          ambientOrbSecondary = Color(0xFF47699B).copy(alpha = 0.14f),
          aiGlowStart = Color(0xFFD69A42).copy(alpha = 0.26f),
          aiGlowEnd = Color(0xFF8362D6).copy(alpha = 0.20f),
          glassSurface = Color(0xFF251F19).copy(alpha = 0.88f),
          glassSurfaceElevated = Color(0xFF2E271F).copy(alpha = 0.94f),
          glassBorderTop = Color(0xFFF7E7CE).copy(alpha = 0.18f),
          glassBorderBottom = Color(0xFFF7E7CE).copy(alpha = 0.04f),
          activeChipGlow = Color(0xFFE7B662).copy(alpha = 0.30f),
          accentGold = Color(0xFFEBC071),
          bottomBarGlass = Color(0xFF1B1612).copy(alpha = 0.95f),
          syncedBg = Color(0xFF1D3428),
          syncedFg = Color(0xFF84D4AA),
        )
      } else {
        NoteAiVisualTokens(
          isDark = false,
          bgGradientTop = Color(0xFFFCF8F1),
          bgGradientMid = Color(0xFFF6EFE2),
          bgGradientBottom = Color(0xFFEDE2CF),
          ambientOrbPrimary = Color(0xFFC88E34).copy(alpha = 0.14f),
          ambientOrbSecondary = Color(0xFF1D3557).copy(alpha = 0.08f),
          aiGlowStart = Color(0xFFC88E34).copy(alpha = 0.18f),
          aiGlowEnd = Color(0xFF6B4C9A).copy(alpha = 0.12f),
          glassSurface = Color(0xFFFFFDF9).copy(alpha = 0.88f),
          glassSurfaceElevated = Color(0xFFFFFFFF).copy(alpha = 0.96f),
          glassBorderTop = Color.White.copy(alpha = 0.95f),
          glassBorderBottom = Color(0xFF6D5D46).copy(alpha = 0.14f),
          activeChipGlow = Color(0xFF1D3557).copy(alpha = 0.22f),
          accentGold = Color(0xFFB57C22),
          bottomBarGlass = Color(0xFFFBF6EE).copy(alpha = 0.96f),
          syncedBg = Color(0xFFD8EFE3),
          syncedFg = Color(0xFF226347),
        )
      }

    NotebookThemePreset.SAGE_MIST ->
      if (isDark) {
        NoteAiVisualTokens(
          isDark = true,
          bgGradientTop = Color(0xFF0C1513),
          bgGradientMid = Color(0xFF111F1C),
          bgGradientBottom = Color(0xFF162924),
          ambientOrbPrimary = Color(0xFF2E9A74).copy(alpha = 0.20f),
          ambientOrbSecondary = Color(0xFFCFA04C).copy(alpha = 0.11f),
          aiGlowStart = Color(0xFF34A882).copy(alpha = 0.24f),
          aiGlowEnd = Color(0xFFDCA94E).copy(alpha = 0.20f),
          glassSurface = Color(0xFF162622).copy(alpha = 0.86f),
          glassSurfaceElevated = Color(0xFF1D312C).copy(alpha = 0.93f),
          glassBorderTop = Color(0xFFD3F2E5).copy(alpha = 0.18f),
          glassBorderBottom = Color(0xFFD3F2E5).copy(alpha = 0.04f),
          activeChipGlow = Color(0xFF53C49B).copy(alpha = 0.30f),
          accentGold = Color(0xFFE7BA6B),
          bottomBarGlass = Color(0xFF0F1C19).copy(alpha = 0.95f),
          syncedBg = Color(0xFF153B2E),
          syncedFg = Color(0xFF7BE0B8),
        )
      } else {
        NoteAiVisualTokens(
          isDark = false,
          bgGradientTop = Color(0xFFF4FAF7),
          bgGradientMid = Color(0xFFEAF3EE),
          bgGradientBottom = Color(0xFFDEEBE3),
          ambientOrbPrimary = Color(0xFF2B8A67).copy(alpha = 0.13f),
          ambientOrbSecondary = Color(0xFFC89B3C).copy(alpha = 0.11f),
          aiGlowStart = Color(0xFF2B8A67).copy(alpha = 0.16f),
          aiGlowEnd = Color(0xFF8C6BB1).copy(alpha = 0.12f),
          glassSurface = Color(0xFFFCFEFD).copy(alpha = 0.88f),
          glassSurfaceElevated = Color.White.copy(alpha = 0.96f),
          glassBorderTop = Color.White.copy(alpha = 0.95f),
          glassBorderBottom = Color(0xFF1F5D46).copy(alpha = 0.13f),
          activeChipGlow = Color(0xFF1F6E50).copy(alpha = 0.22f),
          accentGold = Color(0xFFAA812A),
          bottomBarGlass = Color(0xFFF3F9F5).copy(alpha = 0.95f),
          syncedBg = Color(0xFFD0ECDF),
          syncedFg = Color(0xFF1B6446),
        )
      }

    NotebookThemePreset.ROYAL_ESPRESSO ->
      if (isDark) {
        NoteAiVisualTokens(
          isDark = true,
          bgGradientTop = Color(0xFF140E0B),
          bgGradientMid = Color(0xFF1E1511),
          bgGradientBottom = Color(0xFF291C16),
          ambientOrbPrimary = Color(0xFFC87D4B).copy(alpha = 0.20f),
          ambientOrbSecondary = Color(0xFF8F5F3D).copy(alpha = 0.16f),
          aiGlowStart = Color(0xFFD88851).copy(alpha = 0.28f),
          aiGlowEnd = Color(0xFF8A5BB5).copy(alpha = 0.22f),
          glassSurface = Color(0xFF251A15).copy(alpha = 0.88f),
          glassSurfaceElevated = Color(0xFF30221B).copy(alpha = 0.94f),
          glassBorderTop = Color(0xFFF8DFCB).copy(alpha = 0.18f),
          glassBorderBottom = Color(0xFFF8DFCB).copy(alpha = 0.04f),
          activeChipGlow = Color(0xFFE4A273).copy(alpha = 0.30f),
          accentGold = Color(0xFFECB57A),
          bottomBarGlass = Color(0xFF1A120E).copy(alpha = 0.95f),
          syncedBg = Color(0xFF1D3528),
          syncedFg = Color(0xFF8AD8AE),
        )
      } else {
        NoteAiVisualTokens(
          isDark = false,
          bgGradientTop = Color(0xFFFBF6F1),
          bgGradientMid = Color(0xFFF4EAE1),
          bgGradientBottom = Color(0xFFECDDD0),
          ambientOrbPrimary = Color(0xFFC87D4B).copy(alpha = 0.14f),
          ambientOrbSecondary = Color(0xFF8A4A2B).copy(alpha = 0.08f),
          aiGlowStart = Color(0xFFC87D4B).copy(alpha = 0.18f),
          aiGlowEnd = Color(0xFF7B4CA3).copy(alpha = 0.12f),
          glassSurface = Color(0xFFFFFCF9).copy(alpha = 0.88f),
          glassSurfaceElevated = Color.White.copy(alpha = 0.96f),
          glassBorderTop = Color.White.copy(alpha = 0.95f),
          glassBorderBottom = Color(0xFF6B412C).copy(alpha = 0.14f),
          activeChipGlow = Color(0xFF7B4125).copy(alpha = 0.22f),
          accentGold = Color(0xFFAD6935),
          bottomBarGlass = Color(0xFFFAF3EC).copy(alpha = 0.96f),
          syncedBg = Color(0xFFD8EFE3),
          syncedFg = Color(0xFF206447),
        )
      }
  }

// 1. Midnight Glass
private val MidnightGlassLight =
  lightColorScheme(
    primary = Color(0xFF2A4882),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE6FA),
    onPrimaryContainer = Color(0xFF142547),
    secondary = Color(0xFFC08427),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFAECCF),
    onSecondaryContainer = Color(0xFF472F07),
    tertiary = Color(0xFF674CA3),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDE5FF),
    onTertiaryContainer = Color(0xFF2A1854),
    background = Color(0xFFF0F4FC),
    onBackground = Color(0xFF161D2D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF161D2D),
    surfaceVariant = Color(0xFFE7ECF6),
    onSurfaceVariant = Color(0xFF566076),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF7F9FE),
    surfaceContainer = Color(0xFFEEF2FA),
    surfaceContainerHigh = Color(0xFFE4EAF5),
    surfaceContainerHighest = Color(0xFFD9E1F0),
    outline = Color(0xFF9AA5BD),
    outlineVariant = Color(0xFFD2DAEA),
    error = Color(0xFFC4453C),
    onError = Color.White,
    errorContainer = Color(0xFFFCE0DC),
    onErrorContainer = Color(0xFF4E1410),
  )

private val MidnightGlassDark =
  darkColorScheme(
    primary = Color(0xFF9AB8F6),
    onPrimary = Color(0xFF0E2147),
    primaryContainer = Color(0xFF263B69),
    onPrimaryContainer = Color(0xFFDCE6FA),
    secondary = Color(0xFFF0BC63),
    onSecondary = Color(0xFF3E2904),
    secondaryContainer = Color(0xFF4A3410),
    onSecondaryContainer = Color(0xFFFAECCF),
    tertiary = Color(0xFFC4B0F7),
    onTertiary = Color(0xFF2E1B5E),
    tertiaryContainer = Color(0xFF433075),
    onTertiaryContainer = Color(0xFFEDE5FF),
    background = Color(0xFF0B101D),
    onBackground = Color(0xFFEDF1FA),
    surface = Color(0xFF161F34),
    onSurface = Color(0xFFEDF1FA),
    surfaceVariant = Color(0xFF1F2B46),
    onSurfaceVariant = Color(0xFFA2AFC9),
    surfaceContainerLowest = Color(0xFF0A0F1B),
    surfaceContainerLow = Color(0xFF121A2C),
    surfaceContainer = Color(0xFF182239),
    surfaceContainerHigh = Color(0xFF212D4A),
    surfaceContainerHighest = Color(0xFF2A3859),
    outline = Color(0xFF4C5B7C),
    outlineVariant = Color(0xFF2A3652),
    error = Color(0xFFF09188),
    onError = Color(0xFF53140F),
    errorContainer = Color(0xFF6B241E),
    onErrorContainer = Color(0xFFFCE0DC),
  )

// 2. Warm Ivory Paper
private val WarmIvoryLight =
  lightColorScheme(
    primary = FountainIndigo,
    onPrimary = Color.White,
    primaryContainer = FountainIndigoSoft,
    onPrimaryContainer = FountainIndigoDeep,
    secondary = AntiqueBrass,
    onSecondary = Color.White,
    secondaryContainer = AntiqueBrassSoft,
    onSecondaryContainer = AntiqueBrassDark,
    tertiary = Terracotta,
    onTertiary = Color.White,
    tertiaryContainer = TerracottaSoft,
    onTertiaryContainer = Color(0xFF4A180F),
    background = Color(0xFFF7F2E8),
    onBackground = InkCharcoal,
    surface = Color(0xFFFFFDF8),
    onSurface = InkCharcoal,
    surfaceVariant = Color(0xFFECE4D6),
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAF6EE),
    surfaceContainer = Color(0xFFF2ECE0),
    surfaceContainerHigh = Color(0xFFEAE2D3),
    surfaceContainerHighest = Color(0xFFE1D7C6),
    outline = WarmOutlineStrong,
    outlineVariant = WarmOutline,
    error = Terracotta,
    onError = Color.White,
    errorContainer = TerracottaSoft,
    onErrorContainer = Color(0xFF4A180F),
  )

private val WarmIvoryDark =
  darkColorScheme(
    primary = Color(0xFFE7B968),
    onPrimary = Color(0xFF3E2904),
    primaryContainer = Color(0xFF4F3814),
    onPrimaryContainer = Color(0xFFFAE9CB),
    secondary = Color(0xFFABC4E8),
    onSecondary = Color(0xFF14253D),
    secondaryContainer = Color(0xFF233A5A),
    onSecondaryContainer = Color(0xFFD6E2F2),
    tertiary = Color(0xFFE8907E),
    onTertiary = Color(0xFF4E170C),
    tertiaryContainer = Color(0xFF69271A),
    onTertiaryContainer = TerracottaSoft,
    background = Color(0xFF171310),
    onBackground = Color(0xFFF4EFE6),
    surface = Color(0xFF231D18),
    onSurface = Color(0xFFF4EFE6),
    surfaceVariant = Color(0xFF2E261F),
    onSurfaceVariant = Color(0xFFB5A998),
    surfaceContainerLowest = Color(0xFF120F0C),
    surfaceContainerLow = Color(0xFF1D1813),
    surfaceContainer = Color(0xFF251F19),
    surfaceContainerHigh = Color(0xFF302820),
    surfaceContainerHighest = Color(0xFF3C3329),
    outline = Color(0xFF665949),
    outlineVariant = Color(0xFF3B3228),
    error = Color(0xFFE8907E),
    onError = Color(0xFF4E170C),
    errorContainer = Color(0xFF69271A),
    onErrorContainer = TerracottaSoft,
  )

// 3. Sage Mist
private val SageMistLight =
  lightColorScheme(
    primary = Color(0xFF1F6E50),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD2EFE2),
    onPrimaryContainer = Color(0xFF0D3827),
    secondary = Color(0xFFB08432),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF5E7C9),
    onSecondaryContainer = Color(0xFF3F2D0A),
    tertiary = Color(0xFF3E6C8F),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD9EBF8),
    onTertiaryContainer = Color(0xFF132D41),
    background = Color(0xFFEEF5F1),
    onBackground = Color(0xFF15241E),
    surface = Color(0xFFFCFEFD),
    onSurface = Color(0xFF15241E),
    surfaceVariant = Color(0xFFE0ECE5),
    onSurfaceVariant = Color(0xFF4F665B),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF4FAF6),
    surfaceContainer = Color(0xFFE8F2EC),
    surfaceContainerHigh = Color(0xFFDCeae2),
    surfaceContainerHighest = Color(0xFFCFDCD5),
    outline = Color(0xFF8AA397),
    outlineVariant = Color(0xFFC6D8CE),
    error = Color(0xFFB8473F),
    onError = Color.White,
    errorContainer = Color(0xFFFADFD9),
    onErrorContainer = Color(0xFF491713),
  )

private val SageMistDark =
  darkColorScheme(
    primary = Color(0xFF7CD4AE),
    onPrimary = Color(0xFF0B3827),
    primaryContainer = Color(0xFF1B523D),
    onPrimaryContainer = Color(0xFFD2EFE2),
    secondary = Color(0xFFE7BA6B),
    onSecondary = Color(0xFF3D2A07),
    secondaryContainer = Color(0xFF4D3810),
    onSecondaryContainer = Color(0xFFF5E7C9),
    tertiary = Color(0xFF9AC5E6),
    onTertiary = Color(0xFF122D41),
    tertiaryContainer = Color(0xFF214661),
    onTertiaryContainer = Color(0xFFD9EBF8),
    background = Color(0xFF0D1714),
    onBackground = Color(0xFFEAF4EF),
    surface = Color(0xFF152420),
    onSurface = Color(0xFFEAF4EF),
    surfaceVariant = Color(0xFF1E322C),
    onSurfaceVariant = Color(0xFF9AB5AA),
    surfaceContainerLowest = Color(0xFF0A1210),
    surfaceContainerLow = Color(0xFF111E1A),
    surfaceContainer = Color(0xFF172722),
    surfaceContainerHigh = Color(0xFF20342E),
    surfaceContainerHighest = Color(0xFF29423A),
    outline = Color(0xFF4A695D),
    outlineVariant = Color(0xFF273D35),
    error = Color(0xFFED968B),
    onError = Color(0xFF521812),
    errorContainer = Color(0xFF6B2820),
    onErrorContainer = Color(0xFFFADFD9),
  )

// 4. Royal Espresso
private val RoyalEspressoLight =
  lightColorScheme(
    primary = Color(0xFF7D4428),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF5DFD0),
    onPrimaryContainer = Color(0xFF391C0E),
    secondary = Color(0xFFBA803A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF8E8D0),
    onSecondaryContainer = Color(0xFF402A0C),
    tertiary = Color(0xFF526658),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCEBE0),
    onTertiaryContainer = Color(0xFF1A291F),
    background = Color(0xFFF6EFE8),
    onBackground = Color(0xFF241914),
    surface = Color(0xFFFFFCFA),
    onSurface = Color(0xFF241914),
    surfaceVariant = Color(0xFFEBE0D5),
    onSurfaceVariant = Color(0xFF6A574B),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFAF4EE),
    surfaceContainer = Color(0xFFF1E8DF),
    surfaceContainerHigh = Color(0xFFE8DCD0),
    surfaceContainerHighest = Color(0xFFDFCFC1),
    outline = Color(0xFFA99384),
    outlineVariant = Color(0xFFD9C9BC),
    error = Color(0xFFB54137),
    onError = Color.White,
    errorContainer = Color(0xFFFADFD9),
    onErrorContainer = Color(0xFF48140F),
  )

private val RoyalEspressoDark =
  darkColorScheme(
    primary = Color(0xFFE7A977),
    onPrimary = Color(0xFF40200D),
    primaryContainer = Color(0xFF5D331B),
    onPrimaryContainer = Color(0xFFF5DFD0),
    secondary = Color(0xFFEEC180),
    onSecondary = Color(0xFF3D2708),
    secondaryContainer = Color(0xFF543812),
    onSecondaryContainer = Color(0xFFF8E8D0),
    tertiary = Color(0xFFA3C9AE),
    onTertiary = Color(0xFF182C1E),
    tertiaryContainer = Color(0xFF2D4535),
    onTertiaryContainer = Color(0xFFDCEBE0),
    background = Color(0xFF150F0C),
    onBackground = Color(0xFFF5ECE4),
    surface = Color(0xFF231914),
    onSurface = Color(0xFFF5ECE4),
    surfaceVariant = Color(0xFF31221B),
    onSurfaceVariant = Color(0xFFBFA99B),
    surfaceContainerLowest = Color(0xFF110C09),
    surfaceContainerLow = Color(0xFF1C1410),
    surfaceContainer = Color(0xFF261B16),
    surfaceContainerHigh = Color(0xFF33241D),
    surfaceContainerHighest = Color(0xFF402E25),
    outline = Color(0xFF6B5346),
    outlineVariant = Color(0xFF3D2D25),
    error = Color(0xFFEE968C),
    onError = Color(0xFF511711),
    errorContainer = Color(0xFF6A2720),
    onErrorContainer = Color(0xFFFADFD9),
  )

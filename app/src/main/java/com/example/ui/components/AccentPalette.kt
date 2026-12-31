package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderSpecial
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalNoteAiVisuals
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AccentColorChoice(val name: String, val hex: String)

/**
 * Cohesive navy/indigo, teal, rose, and editorial stationery accent palette
 * shared by folders, pinned cards, and note covers.
 */
val AccentColorPalette: List<AccentColorChoice> =
  listOf(
    AccentColorChoice("Navy", "#1D3557"),
    AccentColorChoice("Indigo", "#3F51B5"),
    AccentColorChoice("Teal", "#0F766E"),
    AccentColorChoice("Rose", "#BE4B62"),
    AccentColorChoice("Brass", "#C88E34"),
    AccentColorChoice("Sage", "#2D6A4F"),
    AccentColorChoice("Plum", "#6B4C9A"),
    AccentColorChoice("Coral", "#C4553F"),
  )

data class CategoryIconChoice(val key: String, val label: String, val icon: ImageVector)

val CategoryIconChoices: List<CategoryIconChoice> =
  listOf(
    CategoryIconChoice("folder", "Section", Icons.Rounded.Folder),
    CategoryIconChoice("lock", "Lock", Icons.Rounded.Lock),
    CategoryIconChoice("key", "Key", Icons.Rounded.VpnKey),
    CategoryIconChoice("shield", "Shield", Icons.Rounded.Shield),
    CategoryIconChoice("security", "Security", Icons.Rounded.AdminPanelSettings),
    CategoryIconChoice("vault", "Vault", Icons.Rounded.VisibilityOff),
    CategoryIconChoice("folder_special", "Special", Icons.Rounded.FolderSpecial),
    CategoryIconChoice("star", "Starred", Icons.Rounded.Star),
    CategoryIconChoice("finance", "Finance", Icons.Rounded.AccountBalanceWallet),
    CategoryIconChoice("heart", "Heart", Icons.Rounded.Favorite),
    CategoryIconChoice("code", "Code", Icons.Rounded.Code),
    CategoryIconChoice("school", "Study", Icons.Rounded.School),
    CategoryIconChoice("work", "Work", Icons.Rounded.Work),
    CategoryIconChoice("lightbulb", "Ideas", Icons.Rounded.Lightbulb),
    CategoryIconChoice("science", "Lab", Icons.Rounded.Science),
    CategoryIconChoice("palette", "Design", Icons.Rounded.Palette),
    CategoryIconChoice("book", "Reading", Icons.Rounded.AutoStories),
    CategoryIconChoice("insights", "Data", Icons.Rounded.Insights),
  )

fun parseHexColor(hex: String?, fallback: Color = Color(0xFF1D3557)): Color {
  if (hex.isNullOrBlank()) return fallback
  return try {
    Color(android.graphics.Color.parseColor(hex.trim()))
  } catch (_: IllegalArgumentException) {
    fallback
  }
}

/**
 * Ensures dark folder accents (e.g., Navy #1D3557 or deep Plum) are brightened automatically
 * in Dark Mode so icons, note-count pills, and active selection borders stay vivid and legible.
 */
fun resolveAccentForTheme(color: Color, isDark: Boolean): Color {
  if (!isDark) return color
  val lum = color.luminance()
  return when {
    lum < 0.08f -> lerp(color, Color.White, 0.56f)
    lum < 0.22f -> lerp(color, Color.White, 0.38f)
    else -> color
  }
}

fun categoryVectorForKey(iconKey: String): ImageVector? =
  CategoryIconChoices.firstOrNull { it.key == iconKey }?.icon

@Composable
fun CategoryBadgeIcon(
  iconKey: String,
  accentColor: Color,
  modifier: Modifier = Modifier,
  boxSize: Dp = 36.dp,
  cornerRadius: Dp = 10.dp,
) {
  val visuals = LocalNoteAiVisuals.current
  val displayTint = resolveAccentForTheme(accentColor, visuals.isDark)
  val containerAlpha = if (visuals.isDark) 0.24f else 0.14f
  val shape = RoundedCornerShape(cornerRadius)
  val vector = categoryVectorForKey(iconKey)

  Box(
    modifier =
      modifier
        .size(boxSize)
        .clip(shape)
        .background(displayTint.copy(alpha = containerAlpha))
        .then(
          if (visuals.isDark) {
            Modifier.border(0.8.dp, displayTint.copy(alpha = 0.34f), shape)
          } else {
            Modifier
          }
        ),
    contentAlignment = Alignment.Center,
  ) {
    if (vector != null) {
      Icon(
        imageVector = vector,
        contentDescription = null,
        tint = displayTint,
        modifier = Modifier.size(boxSize * 0.56f),
      )
    } else {
      Text(
        text = iconKey.take(2),
        fontSize = (boxSize.value * 0.44f).sp,
        fontWeight = FontWeight.Medium,
        color = displayTint,
      )
    }
  }
}

fun formatNoteDate(epochMs: Long): String {
  val now = System.currentTimeMillis()
  val diff = (now - epochMs).coerceAtLeast(0L)
  return when {
    diff < 60_000L -> "Just now"
    diff < 3_600_000L -> "${diff / 60_000L}m ago"
    diff < 86_400_000L -> "${diff / 3_600_000L}h ago"
    else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(epochMs))
  }
}

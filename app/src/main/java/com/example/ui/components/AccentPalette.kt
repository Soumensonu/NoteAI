package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class AccentColorChoice(val name: String, val hex: String)

/**
 * Cohesive navy/indigo, teal, rose, and editorial stationery accent palette
 * shared by categories, pinned cards, and note covers.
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
    CategoryIconChoice("folder", "Folder", Icons.Rounded.Folder),
    CategoryIconChoice("code", "Code", Icons.Rounded.Code),
    CategoryIconChoice("school", "Study", Icons.Rounded.School),
    CategoryIconChoice("work", "Work", Icons.Rounded.Work),
    CategoryIconChoice("lightbulb", "Ideas", Icons.Rounded.Lightbulb),
    CategoryIconChoice("science", "Lab", Icons.Rounded.Science),
    CategoryIconChoice("palette", "Design", Icons.Rounded.Palette),
    CategoryIconChoice("book", "Reading", Icons.Rounded.AutoStories),
    CategoryIconChoice("insights", "Data", Icons.Rounded.Insights),
    CategoryIconChoice("star", "Focus", Icons.Rounded.Star),
  )

fun parseHexColor(hex: String?, fallback: Color = Color(0xFF1D3557)): Color {
  if (hex.isNullOrBlank()) return fallback
  return try {
    Color(android.graphics.Color.parseColor(hex.trim()))
  } catch (_: IllegalArgumentException) {
    fallback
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
  val vector = categoryVectorForKey(iconKey)
  Box(
    modifier =
      modifier
        .size(boxSize)
        .clip(RoundedCornerShape(cornerRadius))
        .background(accentColor.copy(alpha = 0.14f)),
    contentAlignment = Alignment.Center,
  ) {
    if (vector != null) {
      Icon(
        imageVector = vector,
        contentDescription = null,
        tint = accentColor,
        modifier = Modifier.size(boxSize * 0.56f),
      )
    } else {
      Text(
        text = iconKey.take(2),
        fontSize = (boxSize.value * 0.44f).sp,
        fontWeight = FontWeight.Medium,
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

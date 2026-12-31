package com.example.ui.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AppDatabase
import com.example.data.local.StickyNoteEntity
import com.example.data.model.StickyNoteColor
import com.example.ui.theme.NoteAiTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Widget configuration picker for modern Sticky Note Widget.
 * Strictly excludes Secret Vault locked sticky notes.
 */
class StickyNoteWidgetConfigActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setResult(Activity.RESULT_CANCELED)

    val widgetId =
      intent?.extras?.getInt(
        AppWidgetManager.EXTRA_APPWIDGET_ID,
        AppWidgetManager.INVALID_APPWIDGET_ID,
      ) ?: AppWidgetManager.INVALID_APPWIDGET_ID
    if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
      finish()
      return
    }

    setContent {
      val dark = isSystemInDarkTheme()
      var stickies by remember { mutableStateOf<List<StickyNoteEntity>>(emptyList()) }
      var loaded by remember { mutableStateOf(false) }

      LaunchedEffect(Unit) {
        stickies =
          withContext(Dispatchers.IO) {
            val db = AppDatabase.getInstance(this@StickyNoteWidgetConfigActivity)
            WidgetPrivacyFilter.filterVisibleStickyNotes(db.stickyNoteDao().getAllStickyNotes())
              .sortedByDescending { it.updatedAt }
          }
        loaded = true
      }

      NoteAiTheme(darkTheme = dark) {
        val bg = if (dark) Color(0xFF070C1A) else MaterialTheme.colorScheme.background
        val cardBg = if (dark) Color(0xFF10192F) else MaterialTheme.colorScheme.surface
        Surface(color = bg, modifier = Modifier.fillMaxSize()) {
          Column(
            modifier =
              Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Choose Sticky Note",
                  style = MaterialTheme.typography.titleLarge,
                  fontWeight = FontWeight.Bold,
                  color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                  text = "Locked Secret Vault sticky notes are hidden.",
                  style = MaterialTheme.typography.bodySmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              TextButton(onClick = { finish() }) { Text("Cancel") }
            }

            if (loaded && stickies.isEmpty()) {
              Surface(
                shape = RoundedCornerShape(18.dp),
                color = cardBg,
                border = BorderStroke(1.dp, Color(0xFF8B5CF6).copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text(
                  text = "No unlocked sticky notes yet. Create one in NoteAI first.",
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.padding(18.dp),
                )
              }
            } else {
              LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(stickies, key = { it.id }) { sticky ->
                  val accent = Color(StickyNoteColor.fromKeyOrDefault(sticky.colorKey).accentHex)
                  Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = cardBg,
                    border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                    modifier =
                      Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable {
                          WidgetPrefsStore.setPinnedStickyId(
                            this@StickyNoteWidgetConfigActivity,
                            widgetId,
                            sticky.id,
                          )
                          NoteAiWidgetManager.refreshModernSticky(this@StickyNoteWidgetConfigActivity)
                          val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                          setResult(Activity.RESULT_OK, result)
                          finish()
                        },
                  ) {
                    Row(
                      modifier = Modifier.padding(14.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                      Box(
                        modifier =
                          Modifier
                            .size(14.dp)
                            .clip(CircleShape)
                            .background(accent),
                      )
                      Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                          text = sticky.title.ifBlank { "Untitled Sticky" },
                          style = MaterialTheme.typography.titleSmall,
                          fontWeight = FontWeight.SemiBold,
                          color = MaterialTheme.colorScheme.onSurface,
                          maxLines = 1,
                          overflow = TextOverflow.Ellipsis,
                        )
                        if (sticky.content.isNotBlank()) {
                          Text(
                            text = sticky.content.trim(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                          )
                        }
                      }
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

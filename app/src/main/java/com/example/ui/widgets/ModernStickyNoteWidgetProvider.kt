package com.example.ui.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.model.NoteContentJsonHelper
import com.example.data.model.StickyNoteColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 2x2 resizable Sticky Note Widget displaying a user-chosen non-locked Sticky Note.
 * Tapping opens that Sticky Note directly in the editor.
 */
class ModernStickyNoteWidgetProvider : AppWidgetProvider() {

  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    val pending = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        updateWidgetsInternal(context, appWidgetManager, appWidgetIds)
      } finally {
        pending.finish()
      }
    }
  }

  override fun onDeleted(context: Context, appWidgetIds: IntArray) {
    appWidgetIds.forEach { WidgetPrefsStore.clearPinnedStickyId(context, it) }
  }

  companion object {
    suspend fun updateWidgetsInternal(
      context: Context,
      manager: AppWidgetManager,
      ids: IntArray,
    ) {
      val db = AppDatabase.getInstance(context)
      val allStickies = runCatching { db.stickyNoteDao().getAllStickyNotes() }.getOrDefault(emptyList())
      val visible = WidgetPrivacyFilter.filterVisibleStickyNotes(allStickies)
      val visibleById = visible.associateBy { it.id }

      for (widgetId in ids) {
        val views = RemoteViews(context.packageName, R.layout.widget_modern_sticky)
        val stickyId = WidgetPrefsStore.getPinnedStickyId(context, widgetId)
        val sticky = stickyId?.let { visibleById[it] } ?: visible.firstOrNull { stickyId == null }

        if (sticky != null) {
          val palette = StickyNoteColor.fromKeyOrDefault(sticky.colorKey)
          val accent = palette.accentHex.toInt()
          views.setTextColor(R.id.widget_ms_dot, accent)
          views.setTextColor(R.id.widget_ms_badge, accent)
          views.setTextViewText(R.id.widget_ms_badge, context.getString(R.string.widget_sticky_label))
          views.setTextViewText(
            R.id.widget_ms_title,
            sticky.title.ifBlank { context.getString(R.string.sticky_untitled) },
          )
          val checklist = NoteContentJsonHelper.parseChecklist(sticky.checklistJson)
          val body = buildString {
            if (sticky.content.isNotBlank()) append(sticky.content.trim())
            if (checklist.isNotEmpty()) {
              if (isNotEmpty()) append("\n")
              checklist.take(5).forEach { item ->
                append(if (item.isChecked) "☑ " else "☐ ")
                append(item.text)
                append("\n")
              }
            }
          }.trim().ifBlank { context.getString(R.string.widget_empty_body) }
          views.setTextViewText(R.id.widget_ms_body, body)

          val openIntent = WidgetContracts.createLaunchIntent(
            context = context,
            action = WidgetContracts.ACTION_OPEN_STICKY,
            stickyId = sticky.id,
          )
          val pi = PendingIntent.getActivity(
            context,
            widgetId * 10 + 7,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )
          views.setOnClickPendingIntent(R.id.widget_ms_root, pi)
        } else {
          views.setTextViewText(
            R.id.widget_ms_title,
            context.getString(R.string.widget_sticky_unavailable),
          )
          views.setTextViewText(
            R.id.widget_ms_body,
            context.getString(R.string.widget_pinned_pick_hint),
          )
          val configIntent = Intent(context, StickyNoteWidgetConfigActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
          }
          val pi = PendingIntent.getActivity(
            context,
            widgetId * 10 + 8,
            configIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )
          views.setOnClickPendingIntent(R.id.widget_ms_root, pi)
        }
        manager.updateAppWidget(widgetId, views)
      }
    }
  }
}

package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.model.NoteContentJsonHelper
import com.example.data.model.StickyNoteColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Android Home Screen Sticky Note Widget.
 * Displays the user's pinned widget sticky note (or top active sticky note)
 * and opens it directly for quick editing when tapped.
 */
class StickyNoteWidgetProvider : AppWidgetProvider() {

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

  companion object {
    const val EXTRA_OPEN_STICKY_ID = "extra_open_sticky_id"
    const val EXTRA_OPEN_STICKY_BOARD = "extra_open_sticky_board"

    fun refreshAll(context: Context) {
      val appContext = context.applicationContext
      val mgr = AppWidgetManager.getInstance(appContext)
      val ids = mgr.getAppWidgetIds(ComponentName(appContext, StickyNoteWidgetProvider::class.java))
      if (ids.isEmpty()) return
      CoroutineScope(Dispatchers.IO).launch {
        runCatching { updateWidgetsInternal(appContext, mgr, ids) }
      }
    }

    private suspend fun updateWidgetsInternal(
      context: Context,
      manager: AppWidgetManager,
      ids: IntArray,
    ) {
      val topSticky =
        runCatching { AppDatabase.getInstance(context).stickyNoteDao().getTopForWidget().firstOrNull() }
          .getOrNull()

      for (widgetId in ids) {
        val views = RemoteViews(context.packageName, R.layout.widget_sticky_note)

        if (topSticky != null) {
          val palette = StickyNoteColor.fromKeyOrDefault(topSticky.colorKey)
          views.setTextColor(R.id.widget_badge, palette.accentHex.toInt())
          views.setTextViewText(
            R.id.widget_badge,
            if (topSticky.isWidgetPinned) "★ ${context.getString(R.string.widget_sticky_label)}"
            else context.getString(R.string.widget_sticky_label),
          )
          val title = topSticky.title.ifBlank { context.getString(R.string.sticky_untitled) }
          views.setTextViewText(R.id.widget_sticky_title, title)

          val checklist = NoteContentJsonHelper.parseChecklist(topSticky.checklistJson)
          val bodyPreview = buildString {
            if (topSticky.content.isNotBlank()) {
              append(topSticky.content.trim())
            }
            if (checklist.isNotEmpty()) {
              if (isNotEmpty()) append("\n")
              checklist.take(5).forEach { item ->
                append(if (item.isChecked) "☑ " else "☐ ")
                append(item.text)
                append("\n")
              }
            }
          }.trim().ifBlank { context.getString(R.string.widget_empty_body) }
          views.setTextViewText(R.id.widget_sticky_body, bodyPreview)
        } else {
          views.setTextColor(R.id.widget_badge, Color.parseColor("#22D3EE"))
          views.setTextViewText(R.id.widget_badge, context.getString(R.string.widget_sticky_label))
          views.setTextViewText(R.id.widget_sticky_title, context.getString(R.string.widget_empty_title))
          views.setTextViewText(R.id.widget_sticky_body, context.getString(R.string.widget_empty_body))
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
          putExtra(EXTRA_OPEN_STICKY_BOARD, true)
          if (topSticky != null) {
            putExtra(EXTRA_OPEN_STICKY_ID, topSticky.id)
          }
        }
        val pi = PendingIntent.getActivity(
          context,
          widgetId,
          launchIntent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_root, pi)
        manager.updateAppWidget(widgetId, views)
      }
    }
  }
}

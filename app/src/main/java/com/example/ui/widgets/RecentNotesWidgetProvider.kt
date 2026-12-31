package com.example.ui.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.view.View
import android.widget.RemoteViews
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.model.NoteType
import com.example.data.model.RichPageJsonHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 4x2 resizable Recent Notes & Quick Search widget.
 * Shows Search & NoteAI Assistant buttons plus the 4 most recently edited non-locked notes/pages.
 */
class RecentNotesWidgetProvider : AppWidgetProvider() {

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
    private val rowIds = intArrayOf(
      R.id.widget_rn_row_0,
      R.id.widget_rn_row_1,
      R.id.widget_rn_row_2,
      R.id.widget_rn_row_3,
    )
    private val iconIds = intArrayOf(
      R.id.widget_rn_icon_0,
      R.id.widget_rn_icon_1,
      R.id.widget_rn_icon_2,
      R.id.widget_rn_icon_3,
    )
    private val titleIds = intArrayOf(
      R.id.widget_rn_title_0,
      R.id.widget_rn_title_1,
      R.id.widget_rn_title_2,
      R.id.widget_rn_title_3,
    )
    private val metaIds = intArrayOf(
      R.id.widget_rn_meta_0,
      R.id.widget_rn_meta_1,
      R.id.widget_rn_meta_2,
      R.id.widget_rn_meta_3,
    )

    suspend fun updateWidgetsInternal(
      context: Context,
      manager: AppWidgetManager,
      ids: IntArray,
    ) {
      val db = AppDatabase.getInstance(context)
      val categories = runCatching { db.categoryDao().getAllCategories() }.getOrDefault(emptyList())
      val categoryNames = categories.associateBy({ it.id }, { it.name })
      val allNotes = runCatching { db.noteDao().getAllNotes() }.getOrDefault(emptyList())
      val recentNotes =
        WidgetPrivacyFilter.filterVisibleNotes(allNotes, categories)
          .sortedByDescending { it.updatedAt }
          .take(4)

      for (widgetId in ids) {
        val views = RemoteViews(context.packageName, R.layout.widget_recent_notes)

        val searchPi = PendingIntent.getActivity(
          context,
          widgetId * 20 + 1,
          WidgetContracts.createLaunchIntent(context, WidgetContracts.ACTION_OPEN_SEARCH),
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_rn_search, searchPi)

        val assistantPi = PendingIntent.getActivity(
          context,
          widgetId * 20 + 2,
          WidgetContracts.createLaunchIntent(context, WidgetContracts.ACTION_OPEN_ASSISTANT),
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_rn_assistant, assistantPi)

        if (recentNotes.isEmpty()) {
          views.setViewVisibility(R.id.widget_rn_empty, View.VISIBLE)
          views.setViewVisibility(R.id.widget_rn_list, View.GONE)
        } else {
          views.setViewVisibility(R.id.widget_rn_empty, View.GONE)
          views.setViewVisibility(R.id.widget_rn_list, View.VISIBLE)
          for (i in rowIds.indices) {
            val note = recentNotes.getOrNull(i)
            if (note != null) {
              views.setViewVisibility(rowIds[i], View.VISIBLE)
              val isRich = note.noteType == NoteType.RICH_PAGE.name
              val isInk = !isRich && note.bodyText.isBlank() && note.checklistJson == "[]"
              val icon =
                if (isRich) {
                  runCatching { RichPageJsonHelper.parse(note.richPageJson).iconEmoji }
                    .getOrDefault("📄")
                } else if (isInk) {
                  "✏️"
                } else {
                  "📝"
                }
              val badge = if (isRich) "Page" else if (isInk) "Ink" else "Note"
              val section = note.categoryId?.let { categoryNames[it] }.orEmpty()
              val meta = if (section.isNotBlank()) "$section • $badge" else badge
              views.setTextViewText(iconIds[i], icon)
              views.setTextViewText(titleIds[i], note.title.ifBlank { "Untitled Note" })
              views.setTextViewText(metaIds[i], meta)

              val openPi = PendingIntent.getActivity(
                context,
                widgetId * 20 + 10 + i,
                WidgetContracts.createLaunchIntent(
                  context = context,
                  action = WidgetContracts.ACTION_OPEN_NOTE,
                  noteId = note.id,
                ),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
              )
              views.setOnClickPendingIntent(rowIds[i], openPi)
            } else {
              views.setViewVisibility(rowIds[i], View.GONE)
            }
          }
        }
        manager.updateAppWidget(widgetId, views)
      }
    }
  }
}

package com.example.ui.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.model.NoteContentJsonHelper
import com.example.data.model.NoteType
import com.example.data.model.SyncStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 2x2 & 4x2 resizable Pinned Note / Checklist Widget.
 * Allows tapping checklist checkboxes directly on the Home Screen to toggle completion
 * and persist immediately into Room, while strictly hiding Secret Vault / locked notes.
 */
class PinnedNoteWidgetProvider : AppWidgetProvider() {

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

  override fun onReceive(context: Context, intent: Intent) {
    super.onReceive(context, intent)
    if (intent.action == WidgetContracts.BROADCAST_TOGGLE_CHECKLIST) {
      val noteId = intent.getStringExtra(WidgetContracts.EXTRA_CHECK_NOTE_ID) ?: return
      val itemIndex = intent.getIntExtra(WidgetContracts.EXTRA_CHECK_ITEM_INDEX, -1)
      if (itemIndex < 0) return
      val pending = goAsync()
      CoroutineScope(Dispatchers.IO).launch {
        try {
          val db = AppDatabase.getInstance(context)
          val categories = db.categoryDao().getAllCategories()
          val note = db.noteDao().getNoteById(noteId)
          if (WidgetPrivacyFilter.isNoteVisible(note, categories) && note != null) {
            val list = NoteContentJsonHelper.parseChecklist(note.checklistJson).toMutableList()
            if (itemIndex in list.indices) {
              val current = list[itemIndex]
              list[itemIndex] = current.copy(isChecked = !current.isChecked)
              val updatedJson = NoteContentJsonHelper.encodeChecklist(list)
              db.noteDao().updateNoteChecklist(
                noteId = noteId,
                checklistJson = updatedJson,
                updatedAt = System.currentTimeMillis(),
                syncStatus = SyncStatus.LOCAL.name,
              )
            }
          }
          NoteAiWidgetManager.refreshPinnedNote(context)
        } finally {
          pending.finish()
        }
      }
    }
  }

  override fun onDeleted(context: Context, appWidgetIds: IntArray) {
    appWidgetIds.forEach { WidgetPrefsStore.clearPinnedNoteId(context, it) }
  }

  companion object {
    private val checkViewIds = intArrayOf(
      R.id.widget_pn_check_0,
      R.id.widget_pn_check_1,
      R.id.widget_pn_check_2,
      R.id.widget_pn_check_3,
      R.id.widget_pn_check_4,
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
      val visibleNotes = WidgetPrivacyFilter.filterVisibleNotes(allNotes, categories)
      val visibleById = visibleNotes.associateBy { it.id }

      for (widgetId in ids) {
        val views = RemoteViews(context.packageName, R.layout.widget_pinned_note)
        val pinnedId = WidgetPrefsStore.getPinnedNoteId(context, widgetId)
        val note = pinnedId?.let { visibleById[it] }

        if (note != null) {
          val isRich = note.noteType == NoteType.RICH_PAGE.name
          val isInk = !isRich && note.bodyText.isBlank() && note.checklistJson == "[]"
          val badge = if (isRich) "PAGE" else if (isInk) "INK" else "NOTE"
          views.setTextViewText(R.id.widget_pn_badge, badge)
          views.setTextViewText(
            R.id.widget_pn_section,
            note.categoryId?.let { categoryNames[it] }.orEmpty(),
          )
          views.setTextViewText(R.id.widget_pn_title, note.title.ifBlank { "Untitled Note" })

          val checklist = NoteContentJsonHelper.parseChecklist(note.checklistJson)
          if (checklist.isNotEmpty()) {
            views.setViewVisibility(R.id.widget_pn_body, View.GONE)
            views.setViewVisibility(R.id.widget_pn_checklist_container, View.VISIBLE)
            for (i in checkViewIds.indices) {
              val viewId = checkViewIds[i]
              val item = checklist.getOrNull(i)
              if (item != null) {
                views.setViewVisibility(viewId, View.VISIBLE)
                val prefix = if (item.isChecked) "☑ " else "☐ "
                views.setTextViewText(viewId, "$prefix${item.text}")
                val toggleIntent = Intent(context, PinnedNoteWidgetProvider::class.java).apply {
                  action = WidgetContracts.BROADCAST_TOGGLE_CHECKLIST
                  putExtra(WidgetContracts.EXTRA_CHECK_NOTE_ID, note.id)
                  putExtra(WidgetContracts.EXTRA_CHECK_ITEM_INDEX, i)
                }
                val togglePi = PendingIntent.getBroadcast(
                  context,
                  widgetId * 100 + i + 10,
                  toggleIntent,
                  PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                views.setOnClickPendingIntent(viewId, togglePi)
              } else {
                views.setViewVisibility(viewId, View.GONE)
              }
            }
          } else {
            views.setViewVisibility(R.id.widget_pn_checklist_container, View.GONE)
            views.setViewVisibility(R.id.widget_pn_body, View.VISIBLE)
            val preview = note.bodyText.ifBlank { note.ocrText }.trim().ifBlank { "Tap to open note" }
            views.setTextViewText(R.id.widget_pn_body, preview)
          }

          val openIntent = WidgetContracts.createLaunchIntent(
            context = context,
            action = WidgetContracts.ACTION_OPEN_NOTE,
            noteId = note.id,
          )
          val openPi = PendingIntent.getActivity(
            context,
            widgetId * 100 + 1,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )
          views.setOnClickPendingIntent(R.id.widget_pn_header, openPi)
          views.setOnClickPendingIntent(R.id.widget_pn_title, openPi)
          views.setOnClickPendingIntent(R.id.widget_pn_body, openPi)
          views.setOnClickPendingIntent(R.id.widget_pn_root, openPi)
        } else {
          views.setTextViewText(R.id.widget_pn_badge, "NOTEAI")
          views.setTextViewText(R.id.widget_pn_section, "")
          views.setTextViewText(
            R.id.widget_pn_title,
            context.getString(R.string.widget_pinned_unavailable),
          )
          views.setViewVisibility(R.id.widget_pn_checklist_container, View.GONE)
          views.setViewVisibility(R.id.widget_pn_body, View.VISIBLE)
          views.setTextViewText(
            R.id.widget_pn_body,
            context.getString(R.string.widget_pinned_pick_hint),
          )
          val configIntent = Intent(context, PinnedNoteWidgetConfigActivity::class.java).apply {
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
          }
          val configPi = PendingIntent.getActivity(
            context,
            widgetId * 100 + 2,
            configIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )
          views.setOnClickPendingIntent(R.id.widget_pn_root, configPi)
        }

        manager.updateAppWidget(widgetId, views)
      }
    }
  }
}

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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 2x2 & 4x2 resizable Daily Study / Flashcard Recall widget.
 * Displays flashcards generated inside Study Kit (strictly excluding Secret Vault notes).
 * Tapping the card flips between Question and Answer; Next cycles to the next flashcard.
 */
class DailyFlashcardWidgetProvider : AppWidgetProvider() {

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
    if (intent.action != WidgetContracts.BROADCAST_FLIP_FLASHCARD &&
      intent.action != WidgetContracts.BROADCAST_NEXT_FLASHCARD
    ) {
      return
    }
    val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
    if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return
    val pending = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val db = AppDatabase.getInstance(context)
        val notes = runCatching { db.noteDao().getAllNotes() }.getOrDefault(emptyList())
        val categories = runCatching { db.categoryDao().getAllCategories() }.getOrDefault(emptyList())
        val cards = WidgetPrivacyFilter.filterVisibleFlashcards(
          WidgetPrefsStore.getFlashcards(context),
          notes,
          categories,
        )
        if (cards.isNotEmpty()) {
          when (intent.action) {
            WidgetContracts.BROADCAST_FLIP_FLASHCARD -> {
              val currentIdx = WidgetPrefsStore.getFlashcardIndex(context, widgetId) % cards.size
              val nextFlip = !WidgetPrefsStore.isFlashcardFlipped(context, widgetId)
              WidgetPrefsStore.setFlashcardState(context, widgetId, currentIdx, nextFlip)
            }
            WidgetContracts.BROADCAST_NEXT_FLASHCARD -> {
              val currentIdx = WidgetPrefsStore.getFlashcardIndex(context, widgetId)
              val nextIdx = (currentIdx + 1) % cards.size
              WidgetPrefsStore.setFlashcardState(context, widgetId, nextIdx, false)
            }
          }
        }
        updateWidgetsInternal(context, AppWidgetManager.getInstance(context), intArrayOf(widgetId))
      } finally {
        pending.finish()
      }
    }
  }

  override fun onDeleted(context: Context, appWidgetIds: IntArray) {
    appWidgetIds.forEach { WidgetPrefsStore.clearFlashcardState(context, it) }
  }

  companion object {
    suspend fun updateWidgetsInternal(context: Context, manager: AppWidgetManager, ids: IntArray) {
      val db = AppDatabase.getInstance(context)
      val notes = runCatching { db.noteDao().getAllNotes() }.getOrDefault(emptyList())
      val categories = runCatching { db.categoryDao().getAllCategories() }.getOrDefault(emptyList())
      val cards = WidgetPrivacyFilter.filterVisibleFlashcards(
        WidgetPrefsStore.getFlashcards(context),
        notes,
        categories,
      )
      for (widgetId in ids) {
        val views = RemoteViews(context.packageName, R.layout.widget_daily_flashcard)
        if (cards.isEmpty()) {
          views.setTextViewText(R.id.widget_fc_side, "STUDY KIT")
          views.setTextViewText(R.id.widget_fc_counter, "")
          views.setViewVisibility(R.id.widget_fc_next, View.GONE)
          views.setTextViewText(
            R.id.widget_fc_text,
            context.getString(R.string.widget_flashcard_empty_title),
          )
          views.setTextViewText(
            R.id.widget_fc_hint,
            context.getString(R.string.widget_flashcard_empty_body),
          )
          val openPi = PendingIntent.getActivity(
            context,
            widgetId * 30 + 1,
            WidgetContracts.createLaunchIntent(context, WidgetContracts.ACTION_OPEN_FLASHCARDS),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )
          views.setOnClickPendingIntent(R.id.widget_fc_root, openPi)
        } else {
          val index = WidgetPrefsStore.getFlashcardIndex(context, widgetId) % cards.size
          val flipped = WidgetPrefsStore.isFlashcardFlipped(context, widgetId)
          val card = cards[index]
          views.setTextViewText(
            R.id.widget_fc_side,
            if (flipped) context.getString(R.string.widget_answer_label)
            else context.getString(R.string.widget_question_label),
          )
          views.setTextViewText(R.id.widget_fc_counter, "${index + 1}/${cards.size}")
          views.setViewVisibility(R.id.widget_fc_next, View.VISIBLE)
          views.setTextViewText(R.id.widget_fc_text, if (flipped) card.back else card.front)
          views.setTextViewText(
            R.id.widget_fc_hint,
            if (card.sourceTitle.isNotBlank()) "${card.sourceTitle} • Tap to flip"
            else context.getString(R.string.widget_action_tap_flip),
          )

          val flipIntent = Intent(context, DailyFlashcardWidgetProvider::class.java).apply {
            action = WidgetContracts.BROADCAST_FLIP_FLASHCARD
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
          }
          val flipPi = PendingIntent.getBroadcast(
            context,
            widgetId * 30 + 2,
            flipIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )
          views.setOnClickPendingIntent(R.id.widget_fc_root, flipPi)
          views.setOnClickPendingIntent(R.id.widget_fc_text, flipPi)

          val nextIntent = Intent(context, DailyFlashcardWidgetProvider::class.java).apply {
            action = WidgetContracts.BROADCAST_NEXT_FLASHCARD
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
          }
          val nextPi = PendingIntent.getBroadcast(
            context,
            widgetId * 30 + 3,
            nextIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
          )
          views.setOnClickPendingIntent(R.id.widget_fc_next, nextPi)
        }
        manager.updateAppWidget(widgetId, views)
      }
    }
  }
}

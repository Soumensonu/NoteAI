package com.example.ui.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.widget.RemoteViews
import com.example.R

/**
 * 4x1 Quick Capture Bar widget with 5 direct 1-tap shortcuts:
 * + Note, + Page (Rich Page), + Ink, Mic (Voice Note), and Scan (Handwritten Scan / Photo Solver).
 */
class QuickCaptureWidgetProvider : AppWidgetProvider() {
  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray,
  ) {
    updateWidgets(context, appWidgetManager, appWidgetIds)
  }

  companion object {
    fun updateWidgets(context: Context, manager: AppWidgetManager, ids: IntArray) {
      for (widgetId in ids) {
        val views = RemoteViews(context.packageName, R.layout.widget_quick_capture)
        views.setOnClickPendingIntent(
          R.id.widget_qc_note,
          pendingAction(context, widgetId * 10 + 1, WidgetContracts.ACTION_NEW_SIMPLE_NOTE),
        )
        views.setOnClickPendingIntent(
          R.id.widget_qc_page,
          pendingAction(context, widgetId * 10 + 2, WidgetContracts.ACTION_NEW_RICH_PAGE),
        )
        views.setOnClickPendingIntent(
          R.id.widget_qc_ink,
          pendingAction(context, widgetId * 10 + 3, WidgetContracts.ACTION_NEW_INK_CANVAS),
        )
        views.setOnClickPendingIntent(
          R.id.widget_qc_mic,
          pendingAction(context, widgetId * 10 + 4, WidgetContracts.ACTION_VOICE_NOTE),
        )
        views.setOnClickPendingIntent(
          R.id.widget_qc_scan,
          pendingAction(context, widgetId * 10 + 5, WidgetContracts.ACTION_SCAN_NOTE),
        )
        manager.updateAppWidget(widgetId, views)
      }
    }

    private fun pendingAction(context: Context, requestCode: Int, action: String): PendingIntent {
      val intent = WidgetContracts.createLaunchIntent(context, action)
      return PendingIntent.getActivity(
        context,
        requestCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
    }
  }
}

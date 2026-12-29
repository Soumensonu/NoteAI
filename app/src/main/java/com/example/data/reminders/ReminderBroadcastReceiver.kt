package com.example.data.reminders

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.AppDatabase
import com.example.widget.StickyNoteWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles firing, snoozing (15 min), and marking done for NoteAI local reminders.
 */
class ReminderBroadcastReceiver : BroadcastReceiver() {

  override fun onReceive(context: Context, intent: Intent) {
    val targetId = intent.getStringExtra(ReminderScheduler.EXTRA_TARGET_ID) ?: return
    val targetType = intent.getStringExtra(ReminderScheduler.EXTRA_TARGET_TYPE) ?: "note"
    val title = intent.getStringExtra(ReminderScheduler.EXTRA_TITLE).orEmpty()
      .ifBlank { context.getString(R.string.app_name) }
    val body = intent.getStringExtra(ReminderScheduler.EXTRA_BODY).orEmpty()
      .ifBlank { context.getString(R.string.reminder_default_body) }
    val notifId = ReminderScheduler.notificationIdFor(targetType, targetId)
    val notifMgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    when (intent.action) {
      ReminderScheduler.ACTION_SNOOZE -> {
        val nextMs = System.currentTimeMillis() + 15L * 60L * 1000L
        ReminderScheduler.scheduleReminder(context, targetId, targetType, title, body, nextMs)
        notifMgr.cancel(notifId)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
          try {
            val db = AppDatabase.getInstance(context)
            val now = System.currentTimeMillis()
            if (targetType == "sticky") {
              db.stickyNoteDao().updateReminder(targetId, nextMs, now)
            } else {
              db.noteDao().updateNoteReminder(targetId, nextMs, now, "LOCAL")
            }
          } finally {
            pending.finish()
          }
        }
      }

      ReminderScheduler.ACTION_DONE -> {
        notifMgr.cancel(notifId)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
          try {
            val db = AppDatabase.getInstance(context)
            val now = System.currentTimeMillis()
            if (targetType == "sticky") {
              db.stickyNoteDao().updateReminder(targetId, null, now)
            } else {
              db.noteDao().updateNoteReminder(targetId, null, now, "LOCAL")
            }
          } finally {
            pending.finish()
          }
        }
      }

      ReminderScheduler.ACTION_FIRE -> {
        ReminderScheduler.ensureChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
          flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
          if (targetType == "sticky") {
            putExtra(StickyNoteWidgetProvider.EXTRA_OPEN_STICKY_BOARD, true)
            putExtra(StickyNoteWidgetProvider.EXTRA_OPEN_STICKY_ID, targetId)
          } else {
            putExtra(EXTRA_OPEN_NOTE_ID, targetId)
          }
        }
        val openPi = PendingIntent.getActivity(
          context,
          notifId,
          openIntent,
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val snoozePi = PendingIntent.getBroadcast(
          context,
          notifId + 1,
          Intent(context, ReminderBroadcastReceiver::class.java).apply {
            action = ReminderScheduler.ACTION_SNOOZE
            putExtra(ReminderScheduler.EXTRA_TARGET_ID, targetId)
            putExtra(ReminderScheduler.EXTRA_TARGET_TYPE, targetType)
            putExtra(ReminderScheduler.EXTRA_TITLE, title)
            putExtra(ReminderScheduler.EXTRA_BODY, body)
          },
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val donePi = PendingIntent.getBroadcast(
          context,
          notifId + 2,
          Intent(context, ReminderBroadcastReceiver::class.java).apply {
            action = ReminderScheduler.ACTION_DONE
            putExtra(ReminderScheduler.EXTRA_TARGET_ID, targetId)
            putExtra(ReminderScheduler.EXTRA_TARGET_TYPE, targetType)
          },
          PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, ReminderScheduler.CHANNEL_ID)
          .setSmallIcon(R.mipmap.ic_launcher)
          .setContentTitle(title)
          .setContentText(body)
          .setAutoCancel(true)
          .setPriority(NotificationCompat.PRIORITY_HIGH)
          .setContentIntent(openPi)
          .addAction(0, context.getString(R.string.reminder_snooze_15m), snoozePi)
          .addAction(0, context.getString(R.string.reminder_mark_done), donePi)
          .build()

        runCatching { notifMgr.notify(notifId, notification) }
      }
    }
  }

  companion object {
    const val EXTRA_OPEN_NOTE_ID = "extra_open_note_id"
  }
}

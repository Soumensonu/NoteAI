package com.example.data.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

/**
 * Schedules local note and sticky-note reminders using AlarmManager
 * (non-exact setAndAllowWhileIdle so it complies with Google Play policies
 * without demanding restricted exact-alarm permissions).
 */
object ReminderScheduler {
  const val CHANNEL_ID = "noteai_reminders"
  const val EXTRA_TARGET_ID = "extra_reminder_target_id"
  const val EXTRA_TARGET_TYPE = "extra_reminder_target_type" // "note" or "sticky"
  const val EXTRA_TITLE = "extra_reminder_title"
  const val EXTRA_BODY = "extra_reminder_body"

  const val ACTION_FIRE = "com.aistudio.noteai.action.REMINDER_FIRE"
  const val ACTION_SNOOZE = "com.aistudio.noteai.action.REMINDER_SNOOZE"
  const val ACTION_DONE = "com.aistudio.noteai.action.REMINDER_DONE"

  fun ensureChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      if (mgr.getNotificationChannel(CHANNEL_ID) == null) {
        val channel = NotificationChannel(
          CHANNEL_ID,
          "Note Reminders",
          NotificationManager.IMPORTANCE_HIGH,
        ).apply {
          description = "Scheduled reminders for your NoteAI notes and sticky notes."
        }
        mgr.createNotificationChannel(channel)
      }
    }
  }

  fun scheduleReminder(
    context: Context,
    targetId: String,
    targetType: String,
    title: String,
    body: String,
    triggerAtMs: Long,
  ) {
    ensureChannel(context)
    val alarmMgr = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = buildFirePendingIntent(context, targetId, targetType, title, body)
    runCatching {
      alarmMgr.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pi)
    }
  }

  fun cancelReminder(context: Context, targetId: String, targetType: String) {
    val alarmMgr = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pi = buildFirePendingIntent(context, targetId, targetType, "", "")
    alarmMgr.cancel(pi)
    val notifMgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    notifMgr.cancel(notificationIdFor(targetType, targetId))
  }

  fun notificationIdFor(targetType: String, targetId: String): Int =
    ("${targetType}_$targetId").hashCode() and 0x7FFFFFFF

  private fun buildFirePendingIntent(
    context: Context,
    targetId: String,
    targetType: String,
    title: String,
    body: String,
  ): PendingIntent {
    val intent = Intent(context, ReminderBroadcastReceiver::class.java).apply {
      action = ACTION_FIRE
      putExtra(EXTRA_TARGET_ID, targetId)
      putExtra(EXTRA_TARGET_TYPE, targetType)
      putExtra(EXTRA_TITLE, title)
      putExtra(EXTRA_BODY, body)
    }
    return PendingIntent.getBroadcast(
      context,
      notificationIdFor(targetType, targetId),
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }
}

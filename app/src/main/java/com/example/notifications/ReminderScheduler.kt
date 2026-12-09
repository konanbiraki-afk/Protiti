package com.example.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.model.NotificationMode
import java.util.Calendar

object ReminderScheduler {

  const val EXTRA_NOTIFICATION_MODE = "extra_notification_mode"
  const val CHANNEL_SOUND = "lexiquest_reminder_sound"
  const val CHANNEL_VIBRATION = "lexiquest_reminder_vibration"
  const val CHANNEL_SILENT = "lexiquest_reminder_silent"
  private const val REQUEST_CODE_ALARM = 1001
  private const val NOTIFICATION_ID = 4201

  fun ensureChannels(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    val soundChannel =
      NotificationChannel(
        CHANNEL_SOUND,
        context.getString(R.string.reminder_channel_sound),
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        enableVibration(true)
        vibrationPattern = longArrayOf(0, 220, 120, 220)
      }

    val vibrationChannel =
      NotificationChannel(
        CHANNEL_VIBRATION,
        context.getString(R.string.reminder_channel_vibration),
        NotificationManager.IMPORTANCE_DEFAULT,
      ).apply {
        setSound(null, null)
        enableVibration(true)
        vibrationPattern = longArrayOf(0, 300, 150, 300)
      }

    val silentChannel =
      NotificationChannel(
        CHANNEL_SILENT,
        context.getString(R.string.reminder_channel_silent),
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        setSound(null, null)
        enableVibration(false)
      }

    manager.createNotificationChannels(listOf(soundChannel, vibrationChannel, silentChannel))
  }

  fun scheduleDailyReminder(
    context: Context,
    enabled: Boolean,
    hour: Int,
    minute: Int,
    mode: NotificationMode,
  ) {
    ensureChannels(context)
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pendingIntent = buildAlarmPendingIntent(context, mode)

    if (!enabled) {
      alarmManager.cancel(pendingIntent)
      return
    }

    val now = Calendar.getInstance()
    val target =
      Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
        set(Calendar.MINUTE, minute.coerceIn(0, 59))
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        if (before(now)) {
          add(Calendar.DAY_OF_MONTH, 1)
        }
      }

    alarmManager.setInexactRepeating(
      AlarmManager.RTC_WAKEUP,
      target.timeInMillis,
      AlarmManager.INTERVAL_DAY,
      pendingIntent,
    )
  }

  fun showStudyNotification(context: Context, mode: NotificationMode) {
    ensureChannels(context)
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val channelId =
      when (mode) {
        NotificationMode.SOUND -> CHANNEL_SOUND
        NotificationMode.VIBRATION -> CHANNEL_VIBRATION
        NotificationMode.SILENT -> CHANNEL_SILENT
      }

    val openAppIntent =
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    val contentPendingIntent =
      PendingIntent.getActivity(
        context,
        2001,
        openAppIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )

    val builder =
      NotificationCompat.Builder(context, channelId)
        .setSmallIcon(R.drawable.ic_notification)
        .setContentTitle(context.getString(R.string.reminder_notification_title))
        .setContentText(context.getString(R.string.reminder_notification_body))
        .setContentIntent(contentPendingIntent)
        .setAutoCancel(true)

    when (mode) {
      NotificationMode.SOUND -> {
        builder.setDefaults(NotificationCompat.DEFAULT_ALL)
        builder.setPriority(NotificationCompat.PRIORITY_HIGH)
      }
      NotificationMode.VIBRATION -> {
        builder.setSound(null)
        builder.setVibrate(longArrayOf(0, 300, 150, 300))
        builder.setPriority(NotificationCompat.PRIORITY_DEFAULT)
      }
      NotificationMode.SILENT -> {
        builder.setSilent(true)
        builder.setPriority(NotificationCompat.PRIORITY_LOW)
      }
    }

    manager.notify(NOTIFICATION_ID, builder.build())
  }

  private fun buildAlarmPendingIntent(context: Context, mode: NotificationMode): PendingIntent {
    val intent =
      Intent(context, StudyReminderReceiver::class.java).apply {
        putExtra(EXTRA_NOTIFICATION_MODE, mode.id)
      }
    return PendingIntent.getBroadcast(
      context,
      REQUEST_CODE_ALARM,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }
}

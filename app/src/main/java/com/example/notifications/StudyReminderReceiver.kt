package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.model.NotificationMode

class StudyReminderReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val mode = NotificationMode.fromId(intent.getStringExtra(ReminderScheduler.EXTRA_NOTIFICATION_MODE))
    ReminderScheduler.showStudyNotification(context, mode)
  }
}

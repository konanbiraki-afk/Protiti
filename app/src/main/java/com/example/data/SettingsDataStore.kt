package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppThemeId
import com.example.model.FontSizeScale
import com.example.model.NotificationMode
import com.example.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore by preferencesDataStore(name = "lexiquest_preferences")

class SettingsDataStore(private val context: Context) {

  private object Keys {
    val THEME_ID = stringPreferencesKey("theme_id")
    val FONT_SCALE = stringPreferencesKey("font_scale")
    val DAILY_TARGET = intPreferencesKey("daily_target")
    val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
    val REMINDER_HOUR = intPreferencesKey("reminder_hour")
    val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
    val NOTIFICATION_MODE = stringPreferencesKey("notification_mode")
    val PREFER_TYPING = booleanPreferencesKey("prefer_typing_recall")
    val HAPTICS = booleanPreferencesKey("auto_play_haptics")
  }

  val localSettings: Flow<UserSettings> =
    context.settingsDataStore.data.map { prefs ->
      UserSettings(
        themeId = prefs[Keys.THEME_ID] ?: AppThemeId.MIDNIGHT_CYAN.id,
        fontSizeScale = prefs[Keys.FONT_SCALE] ?: FontSizeScale.MEDIUM.id,
        dailyTarget = (prefs[Keys.DAILY_TARGET] ?: 20).toLong(),
        reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: false,
        reminderHour = (prefs[Keys.REMINDER_HOUR] ?: 20).toLong(),
        reminderMinute = (prefs[Keys.REMINDER_MINUTE] ?: 0).toLong(),
        notificationMode = prefs[Keys.NOTIFICATION_MODE] ?: NotificationMode.SOUND.id,
        preferTypingRecall = prefs[Keys.PREFER_TYPING] ?: true,
        autoPlayHaptics = prefs[Keys.HAPTICS] ?: true,
      )
    }

  suspend fun saveLocal(settings: UserSettings) {
    context.settingsDataStore.edit { prefs ->
      prefs[Keys.THEME_ID] = settings.themeId
      prefs[Keys.FONT_SCALE] = settings.fontSizeScale
      prefs[Keys.DAILY_TARGET] = settings.dailyTarget.toInt().coerceIn(5, 200)
      prefs[Keys.REMINDER_ENABLED] = settings.reminderEnabled
      prefs[Keys.REMINDER_HOUR] = settings.reminderHour.toInt().coerceIn(0, 23)
      prefs[Keys.REMINDER_MINUTE] = settings.reminderMinute.toInt().coerceIn(0, 59)
      prefs[Keys.NOTIFICATION_MODE] = settings.notificationMode
      prefs[Keys.PREFER_TYPING] = settings.preferTypingRecall
      prefs[Keys.HAPTICS] = settings.autoPlayHaptics
    }
  }
}

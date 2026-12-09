package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties

enum class AppThemeId(val id: String, val label: String) {
  MIDNIGHT_CYAN("MIDNIGHT_CYAN", "Midnight Cyan"),
  SLATE_EMERALD("SLATE_EMERALD", "Slate Emerald"),
  ABYSSAL_AMBER("ABYSSAL_AMBER", "Abyssal Amber"),
  OBSIDIAN_ROSE("OBSIDIAN_ROSE", "Obsidian Rose");

  companion object {
    fun fromId(raw: String?): AppThemeId =
      entries.firstOrNull { it.id == raw } ?: MIDNIGHT_CYAN
  }
}

enum class FontSizeScale(val id: String, val label: String, val multiplier: Float) {
  SMALL("SMALL", "Small", 0.88f),
  MEDIUM("MEDIUM", "Medium", 1.00f),
  LARGE("LARGE", "Large", 1.14f),
  EXTRA_LARGE("EXTRA_LARGE", "Extra Large", 1.28f);

  companion object {
    fun fromId(raw: String?): FontSizeScale =
      entries.firstOrNull { it.id == raw } ?: MEDIUM
  }
}

enum class NotificationMode(val id: String, val label: String) {
  SOUND("SOUND", "Sound"),
  VIBRATION("VIBRATION", "Vibration"),
  SILENT("SILENT", "Silent");

  companion object {
    fun fromId(raw: String?): NotificationMode =
      entries.firstOrNull { it.id == raw } ?: SOUND
  }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
  val userId: String = "",
  val displayName: String = "Learner",
  val email: String? = null,
  val totalXp: Long = 0L,
  val currentStreak: Long = 0L,
  val longestStreak: Long = 0L,
  val lastStudyEpochDay: Long = -1L,
  val todayEpochDay: Long = 0L,
  val todayStudiedCount: Long = 0L,
  val todayXp: Long = 0L,
  val totalStudySeconds: Long = 0L,
  val totalQuestionsAnswered: Long = 0L,
  val totalCorrectAnswers: Long = 0L,
  val revisionAttempts: Long = 0L,
  val revisionSuccesses: Long = 0L,
  val unlockedAchievements: List<String> = emptyList(),
  val dailyChallengeDate: String = "",
  val dailyChallengeCompleted: Boolean = false,
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserSettings(
  val themeId: String = AppThemeId.MIDNIGHT_CYAN.id,
  val fontSizeScale: String = FontSizeScale.MEDIUM.id,
  val dailyTarget: Long = 20L,
  val reminderEnabled: Boolean = false,
  val reminderHour: Long = 20L,
  val reminderMinute: Long = 0L,
  val notificationMode: String = NotificationMode.SOUND.id,
  val preferTypingRecall: Boolean = true,
  val autoPlayHaptics: Boolean = true,
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
) {
  fun resolvedTheme(): AppThemeId = AppThemeId.fromId(themeId)
  fun resolvedFontScale(): FontSizeScale = FontSizeScale.fromId(fontSizeScale)
  fun resolvedNotificationMode(): NotificationMode = NotificationMode.fromId(notificationMode)
}

@Keep
@IgnoreExtraProperties
data class ItemProgress(
  @DocumentId val id: String = "",
  val categoryId: String = LessonCategory.ENGLISH_VOCAB.id,
  val serial: Long = 0L,
  val easeFactor: Double = 2.5,
  val intervalDays: Long = 0L,
  val repetitions: Long = 0L,
  val lapses: Long = 0L,
  val dueEpochDay: Long = 0L,
  val lastReviewedEpochDay: Long = 0L,
  val correctCount: Long = 0L,
  val wrongCount: Long = 0L,
  val activeMistake: Boolean = false,
  val lastAttemptToken: String = "",
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DailyStat(
  @DocumentId val id: String = "",
  val dateKey: String = "",
  val epochDay: Long = 0L,
  val studiedCount: Long = 0L,
  val correctCount: Long = 0L,
  val xpEarned: Long = 0L,
  val studySeconds: Long = 0L,
  val createdAt: Timestamp? = null,
  val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudySessionRecord(
  @DocumentId val id: String = "",
  val mode: String = StudyMode.FLASHCARD.id,
  val categoryId: String = LessonCategory.ENGLISH_VOCAB.id,
  val localDate: String = "",
  val itemsPracticed: Long = 0L,
  val correctCount: Long = 0L,
  val xpAwarded: Long = 0L,
  val durationSeconds: Long = 0L,
  val createdAt: Timestamp? = null,
)

data class AchievementDef(
  val id: String,
  val title: String,
  val description: String,
  val xpBonus: Int,
)

package com.example.data

import android.content.Context
import com.example.R
import com.example.model.DailyStat
import com.example.model.ItemProgress
import com.example.model.StudyItem
import com.example.model.StudyMode
import com.example.model.StudySessionRecord
import com.example.model.UserProfile
import com.example.model.UserSettings
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.time.LocalDate

class UserProgressRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUserId(): String {
    return auth.currentUser?.uid
      ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
  }

  fun observeProfile(userId: String): Flow<UserProfile?> =
    db.collection("users").document(userId)
      .snapshots()
      .map { snap ->
        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  fun observeSettings(userId: String): Flow<UserSettings?> =
    db.collection("users").document(userId).collection("settings").document("preferences")
      .snapshots()
      .map { snap ->
        snap.toObject(UserSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  fun observeProgress(userId: String): Flow<Map<String, ItemProgress>> =
    db.collection("users").document(userId).collection("progress")
      .snapshots()
      .map { querySnap ->
        querySnap
          .toObjects(ItemProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .associateBy { it.id }
      }

  fun observeDailyStats(userId: String): Flow<List<DailyStat>> =
    db.collection("users").document(userId).collection("daily_stats")
      .orderBy("epochDay", Query.Direction.DESCENDING)
      .limit(30)
      .snapshots()
      .map { querySnap ->
        querySnap.toObjects(DailyStat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }

  fun observeHistory(userId: String): Flow<List<StudySessionRecord>> =
    db.collection("users").document(userId).collection("history")
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .limit(40)
      .snapshots()
      .map { querySnap ->
        querySnap.toObjects(
          StudySessionRecord::class.java,
          DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
        )
      }

  suspend fun ensureUserInitialized(
    userId: String,
    displayName: String,
    email: String?,
    defaultSettings: UserSettings,
  ): Result<Unit> {
    val profilePath = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user init." }
      val today = LocalDate.now()
      val todayEpoch = today.toEpochDay()
      val todayStr = today.toString()
      val cleanName = displayName.trim().ifBlank { "Protiti Learner" }.take(100)
      val cleanEmail = email?.trim()?.takeIf { it.isNotBlank() }?.take(200)

      val profileRef = db.collection("users").document(uid)
      val settingsRef = profileRef.collection("settings").document("preferences")

      db.runTransaction { tx ->
        val profileSnap = tx.get(profileRef)
        val settingsSnap = tx.get(settingsRef)
        if (!profileSnap.exists()) {
          val payload = buildMap<String, Any> {
            put("userId", uid)
            put("displayName", cleanName)
            if (cleanEmail != null) put("email", cleanEmail)
            put("totalXp", 0L)
            put("currentStreak", 0L)
            put("longestStreak", 0L)
            put("lastStudyEpochDay", -1L)
            put("todayEpochDay", todayEpoch)
            put("todayStudiedCount", 0L)
            put("todayXp", 0L)
            put("totalStudySeconds", 0L)
            put("totalQuestionsAnswered", 0L)
            put("totalCorrectAnswers", 0L)
            put("revisionAttempts", 0L)
            put("revisionSuccesses", 0L)
            put("unlockedAchievements", emptyList<String>())
            put("dailyChallengeDate", todayStr)
            put("dailyChallengeCompleted", false)
            put("createdAt", FieldValue.serverTimestamp())
            put("updatedAt", FieldValue.serverTimestamp())
          }
          tx.set(profileRef, payload)
        }
        if (!settingsSnap.exists()) {
          val settingsPayload = buildSettingsCreateMap(defaultSettings)
          tx.set(settingsRef, settingsPayload)
        }
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, profilePath)
      Result.failure(e)
    }
  }

  suspend fun saveSettings(userId: String, settings: UserSettings): Result<Unit> {
    val path = "users/$userId/settings/preferences"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user settings write." }
      val ref = db.collection("users").document(uid).collection("settings").document("preferences")
      db.runTransaction { tx ->
        val snap = tx.get(ref)
        if (!snap.exists()) {
          tx.set(ref, buildSettingsCreateMap(settings))
        } else {
          tx.update(
            ref,
            mapOf(
              "themeId" to settings.themeId,
              "fontSizeScale" to settings.fontSizeScale,
              "dailyTarget" to settings.dailyTarget.coerceIn(5L, 200L),
              "reminderEnabled" to settings.reminderEnabled,
              "reminderHour" to settings.reminderHour.coerceIn(0L, 23L),
              "reminderMinute" to settings.reminderMinute.coerceIn(0L, 59L),
              "notificationMode" to settings.notificationMode,
              "preferTypingRecall" to settings.preferTypingRecall,
              "autoPlayHaptics" to settings.autoPlayHaptics,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun recordItemReview(
    userId: String,
    item: StudyItem,
    wasCorrect: Boolean,
    elapsedSecondsDelta: Long,
    isRevisionMode: Boolean,
    attemptToken: String,
    dailyTarget: Long,
    learnedCountBefore: Int,
    clearedMistakesCount: Int,
  ): Result<Long> {
    val path = "users/$userId/progress/${item.id}"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
      val today = LocalDate.now()
      val todayEpoch = today.toEpochDay()
      val todayKey = today.toString()

      val userRef = db.collection("users").document(uid)
      val progressRef = userRef.collection("progress").document(item.id)
      val dailyRef = userRef.collection("daily_stats").document(todayKey)

      val awardedXp =
        db.runTransaction { tx ->
          val progSnap = tx.get(progressRef)
          val profileSnap = tx.get(userRef)
          val dailySnap = tx.get(dailyRef)

          val existingProg =
            progSnap.toObject(ItemProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          if (existingProg?.lastAttemptToken == attemptToken) {
            return@runTransaction 0L
          }

          val nextProg =
            SpacedRepetitionEngine.computeAutomaticSchedule(
              existing = existingProg,
              item = item,
              wasCorrect = wasCorrect,
              todayEpochDay = todayEpoch,
              attemptToken = attemptToken,
            )

          val baseXp =
            SpacedRepetitionEngine.computeXpAward(
              existing = existingProg,
              todayEpochDay = todayEpoch,
              wasCorrect = wasCorrect,
              isRevisionMode = isRevisionMode,
            )

          val currentProfile =
            profileSnap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
              ?: UserProfile(userId = uid, displayName = auth.currentUser?.displayName ?: "Learner")

          val isSameDay = currentProfile.todayEpochDay == todayEpoch
          val prevTodayStudied = if (isSameDay) currentProfile.todayStudiedCount else 0L
          val prevTodayXp = if (isSameDay) currentProfile.todayXp else 0L
          val newTodayStudied = prevTodayStudied + 1L

          val challengeAlreadyDone =
            currentProfile.dailyChallengeDate == todayKey && currentProfile.dailyChallengeCompleted
          val challengeNowDone = challengeAlreadyDone || newTodayStudied >= dailyTarget
          val challengeBonus = if (!challengeAlreadyDone && challengeNowDone) 30L else 0L

          val (nextStreak, nextLongest) =
            SpacedRepetitionEngine.computeUpdatedStreak(
              currentStreak = currentProfile.currentStreak,
              longestStreak = currentProfile.longestStreak,
              lastStudyEpochDay = currentProfile.lastStudyEpochDay,
              todayEpochDay = todayEpoch,
            )

          val learnedDelta = if (existingProg == null && wasCorrect) 1 else 0
          val clearedDelta = if (existingProg?.activeMistake == true && !nextProg.activeMistake) 1 else 0

          val interimProfile =
            currentProfile.copy(
              totalXp = currentProfile.totalXp + baseXp + challengeBonus,
              currentStreak = nextStreak,
              longestStreak = nextLongest,
              lastStudyEpochDay = todayEpoch,
              todayEpochDay = todayEpoch,
              todayStudiedCount = newTodayStudied,
              todayXp = prevTodayXp + baseXp + challengeBonus,
              totalStudySeconds = currentProfile.totalStudySeconds + elapsedSecondsDelta.coerceIn(0L, 600L),
              totalQuestionsAnswered = currentProfile.totalQuestionsAnswered + 1L,
              totalCorrectAnswers = currentProfile.totalCorrectAnswers + if (wasCorrect) 1L else 0L,
              revisionAttempts = currentProfile.revisionAttempts + if (isRevisionMode) 1L else 0L,
              revisionSuccesses =
                currentProfile.revisionSuccesses + if (isRevisionMode && wasCorrect) 1L else 0L,
              dailyChallengeDate = todayKey,
              dailyChallengeCompleted = challengeNowDone,
            )

          val nextAchievements =
            SpacedRepetitionEngine.evaluateUnlockedAchievements(
              profile = interimProfile,
              learnedCount = learnedCountBefore + learnedDelta,
              clearedMistakesCount = clearedMistakesCount + clearedDelta,
              dailyTarget = dailyTarget,
            )
          val newlyUnlockedCount =
            (nextAchievements.size - currentProfile.unlockedAchievements.size).coerceAtLeast(0)
          val achievementXpBonus = newlyUnlockedCount * 25L
          val totalEarnedXp = baseXp + challengeBonus + achievementXpBonus
          val finalTotalXp = interimProfile.totalXp + achievementXpBonus
          val finalTodayXp = interimProfile.todayXp + achievementXpBonus

          // Write ItemProgress
          if (!progSnap.exists()) {
            tx.set(
              progressRef,
              mapOf(
                "categoryId" to nextProg.categoryId,
                "serial" to nextProg.serial,
                "easeFactor" to nextProg.easeFactor,
                "intervalDays" to nextProg.intervalDays,
                "repetitions" to nextProg.repetitions,
                "lapses" to nextProg.lapses,
                "dueEpochDay" to nextProg.dueEpochDay,
                "lastReviewedEpochDay" to nextProg.lastReviewedEpochDay,
                "correctCount" to nextProg.correctCount,
                "wrongCount" to nextProg.wrongCount,
                "activeMistake" to nextProg.activeMistake,
                "lastAttemptToken" to nextProg.lastAttemptToken,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          } else {
            tx.update(
              progressRef,
              mapOf(
                "easeFactor" to nextProg.easeFactor,
                "intervalDays" to nextProg.intervalDays,
                "repetitions" to nextProg.repetitions,
                "lapses" to nextProg.lapses,
                "dueEpochDay" to nextProg.dueEpochDay,
                "lastReviewedEpochDay" to nextProg.lastReviewedEpochDay,
                "correctCount" to nextProg.correctCount,
                "wrongCount" to nextProg.wrongCount,
                "activeMistake" to nextProg.activeMistake,
                "lastAttemptToken" to nextProg.lastAttemptToken,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }

          // Write DailyStat
          val existingDaily =
            dailySnap.toObject(DailyStat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          if (!dailySnap.exists()) {
            tx.set(
              dailyRef,
              mapOf(
                "dateKey" to todayKey,
                "epochDay" to todayEpoch,
                "studiedCount" to 1L,
                "correctCount" to if (wasCorrect) 1L else 0L,
                "xpEarned" to totalEarnedXp,
                "studySeconds" to elapsedSecondsDelta.coerceIn(0L, 600L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          } else {
            tx.update(
              dailyRef,
              mapOf(
                "studiedCount" to ((existingDaily?.studiedCount ?: 0L) + 1L),
                "correctCount" to ((existingDaily?.correctCount ?: 0L) + if (wasCorrect) 1L else 0L),
                "xpEarned" to ((existingDaily?.xpEarned ?: 0L) + totalEarnedXp),
                "studySeconds" to
                  ((existingDaily?.studySeconds ?: 0L) + elapsedSecondsDelta.coerceIn(0L, 600L))
                    .coerceAtMost(86400L),
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }

          // Write UserProfile
          if (!profileSnap.exists()) {
            val cleanName = (auth.currentUser?.displayName ?: "Learner").trim().ifBlank { "Learner" }.take(100)
            val cleanEmail = auth.currentUser?.email?.trim()?.takeIf { it.isNotBlank() }?.take(200)
            tx.set(
              userRef,
              buildMap<String, Any> {
                put("userId", uid)
                put("displayName", cleanName)
                if (cleanEmail != null) put("email", cleanEmail)
                put("totalXp", finalTotalXp)
                put("currentStreak", interimProfile.currentStreak)
                put("longestStreak", interimProfile.longestStreak)
                put("lastStudyEpochDay", interimProfile.lastStudyEpochDay)
                put("todayEpochDay", interimProfile.todayEpochDay)
                put("todayStudiedCount", interimProfile.todayStudiedCount)
                put("todayXp", finalTodayXp)
                put("totalStudySeconds", interimProfile.totalStudySeconds)
                put("totalQuestionsAnswered", interimProfile.totalQuestionsAnswered)
                put("totalCorrectAnswers", interimProfile.totalCorrectAnswers)
                put("revisionAttempts", interimProfile.revisionAttempts)
                put("revisionSuccesses", interimProfile.revisionSuccesses)
                put("unlockedAchievements", nextAchievements)
                put("dailyChallengeDate", todayKey)
                put("dailyChallengeCompleted", challengeNowDone)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
              },
            )
          } else {
            tx.update(
              userRef,
              mapOf(
                "totalXp" to finalTotalXp,
                "currentStreak" to interimProfile.currentStreak,
                "longestStreak" to interimProfile.longestStreak,
                "lastStudyEpochDay" to interimProfile.lastStudyEpochDay,
                "todayEpochDay" to interimProfile.todayEpochDay,
                "todayStudiedCount" to interimProfile.todayStudiedCount,
                "todayXp" to finalTodayXp,
                "totalStudySeconds" to interimProfile.totalStudySeconds,
                "totalQuestionsAnswered" to interimProfile.totalQuestionsAnswered,
                "totalCorrectAnswers" to interimProfile.totalCorrectAnswers,
                "revisionAttempts" to interimProfile.revisionAttempts,
                "revisionSuccesses" to interimProfile.revisionSuccesses,
                "unlockedAchievements" to nextAchievements,
                "dailyChallengeDate" to todayKey,
                "dailyChallengeCompleted" to challengeNowDone,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }

          totalEarnedXp
        }.await()

      Result.success(awardedXp)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun recordCompletedSession(
    userId: String,
    sessionId: String,
    mode: StudyMode,
    categoryId: String,
    itemsPracticed: Int,
    correctCount: Int,
    xpAwarded: Long,
    durationSeconds: Long,
  ): Result<Unit> {
    val path = "users/$userId/history/$sessionId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "Signed-in user changed; refusing cross-user session write." }
      val todayStr = LocalDate.now().toString()
      val ref = db.collection("users").document(uid).collection("history").document(sessionId)
      ref.set(
        mapOf(
          "mode" to mode.id,
          "categoryId" to categoryId,
          "localDate" to todayStr,
          "itemsPracticed" to itemsPracticed.coerceIn(1, 500).toLong(),
          "correctCount" to correctCount.coerceIn(0, 500).toLong(),
          "xpAwarded" to xpAwarded.coerceIn(0L, 5000L),
          "durationSeconds" to durationSeconds.coerceIn(0L, 86400L),
          "createdAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  private fun buildSettingsCreateMap(settings: UserSettings): Map<String, Any> =
    mapOf(
      "themeId" to settings.themeId,
      "fontSizeScale" to settings.fontSizeScale,
      "dailyTarget" to settings.dailyTarget.coerceIn(5L, 200L),
      "reminderEnabled" to settings.reminderEnabled,
      "reminderHour" to settings.reminderHour.coerceIn(0L, 23L),
      "reminderMinute" to settings.reminderMinute.coerceIn(0L, 59L),
      "notificationMode" to settings.notificationMode,
      "preferTypingRecall" to settings.preferTypingRecall,
      "autoPlayHaptics" to settings.autoPlayHaptics,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
}

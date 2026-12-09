package com.example.data

import com.example.model.AchievementDef
import com.example.model.DifficultyLevel
import com.example.model.ItemProgress
import com.example.model.StudyItem
import com.example.model.StudySection
import com.example.model.StudySectionIds
import com.example.model.UserProfile
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

object SpacedRepetitionEngine {

  val achievements =
    listOf(
      AchievementDef("first_step", "First Recall", "Complete your very first active recall review.", 25),
      AchievementDef("vocab_25", "Word Collector", "Learn 25 unique vocabulary or idiom items.", 60),
      AchievementDef("vocab_100", "Lexicon Scholar", "Reach 100 learned items across categories.", 150),
      AchievementDef("streak_3", "3-Day Momentum", "Study on 3 consecutive local days.", 75),
      AchievementDef("streak_7", "Week Warrior", "Maintain a 7-day local study streak.", 200),
      AchievementDef("accuracy_ace", "Sharp Mind", "Achieve 85%+ accuracy over at least 30 questions.", 100),
      AchievementDef("daily_hero", "Daily Finisher", "Hit your daily study goal in a single day.", 80),
      AchievementDef("mistake_slayer", "Mistake Slayer", "Successfully clear 10 previously missed items.", 120),
    )

  fun levelForXp(totalXp: Long): Int {
    if (totalXp <= 0L) return 1
    var level = 1
    var threshold = 100L
    var remaining = totalXp
    while (remaining >= threshold) {
      remaining -= threshold
      level++
      threshold = 100L + (level - 1) * 50L
    }
    return level
  }

  fun xpProgressInCurrentLevel(totalXp: Long): Pair<Long, Long> {
    var level = 1
    var threshold = 100L
    var remaining = totalXp.coerceAtLeast(0L)
    while (remaining >= threshold) {
      remaining -= threshold
      level++
      threshold = 100L + (level - 1) * 50L
    }
    return remaining to threshold
  }

  /**
   * Automatic difficulty priority score: higher means the item has been missed repeatedly
   * and needs higher revision frequency. Correct answers gradually lower this score.
   */
  fun difficultyPriorityScore(progress: ItemProgress?): Double {
    if (progress == null) return 0.0
    val mistakePressure = progress.wrongCount * 2.5 + progress.lapses * 2.0
    val masteryRelief = progress.correctCount * 0.65
    val easePenalty = (2.5 - progress.easeFactor) * 3.0
    return (mistakePressure - masteryRelief + easePenalty).coerceIn(0.0, 25.0)
  }

  fun classifyDifficulty(progress: ItemProgress?): DifficultyLevel {
    if (progress == null) return DifficultyLevel.NEW
    val score = difficultyPriorityScore(progress)
    return when {
      score >= 4.0 || (progress.activeMistake && progress.lapses >= 2L) -> DifficultyLevel.HIGH
      score >= 1.5 || progress.activeMistake -> DifficultyLevel.MEDIUM
      progress.repetitions >= 2L && !progress.activeMistake -> DifficultyLevel.LOW
      else -> DifficultyLevel.NORMAL
    }
  }

  /**
   * Automatic SM-2 scheduling & difficulty adjustment without manual user difficulty ratings.
   */
  fun computeAutomaticSchedule(
    existing: ItemProgress?,
    item: StudyItem,
    wasCorrect: Boolean,
    todayEpochDay: Long,
    attemptToken: String,
  ): ItemProgress {
    val prevEf = (existing?.easeFactor ?: 2.5).coerceIn(1.3, 3.5)
    val prevInterval = (existing?.intervalDays ?: 0L).coerceAtLeast(0L)
    val prevReps = (existing?.repetitions ?: 0L).coerceAtLeast(0L)
    val prevLapses = (existing?.lapses ?: 0L).coerceAtLeast(0L)
    val prevCorrect = (existing?.correctCount ?: 0L).coerceAtLeast(0L)
    val prevWrong = (existing?.wrongCount ?: 0L).coerceAtLeast(0L)

    if (existing?.lastAttemptToken == attemptToken) {
      return existing
    }

    val safeCatId = sanitizeCategoryId(item.categoryIdRaw)

    return if (!wasCorrect) {
      // Wrong answer automatically raises difficulty priority and schedules immediate review
      val nextEf = max(1.3, prevEf - 0.25)
      ItemProgress(
        id = item.id,
        categoryId = safeCatId,
        serial = item.serial.toLong().coerceIn(0L, 100000L),
        easeFactor = nextEf,
        intervalDays = 0L,
        repetitions = 0L,
        lapses = prevLapses + 1L,
        dueEpochDay = todayEpochDay,
        lastReviewedEpochDay = todayEpochDay,
        correctCount = prevCorrect,
        wrongCount = prevWrong + 1L,
        activeMistake = true,
        lastAttemptToken = attemptToken,
        createdAt = existing?.createdAt,
        updatedAt = existing?.updatedAt,
      )
    } else {
      // Correct answer gradually lowers difficulty priority and expands interval
      val nextEf = min(3.5, prevEf + 0.12)
      val nextReps = prevReps + 1L
      val nextInterval =
        when (nextReps) {
          1L -> 1L
          2L -> 3L
          3L -> 7L
          else -> max(1L, (prevInterval.coerceAtLeast(1L) * nextEf).roundToLong())
        }
      // If item had more wrong answers than right answers, require 2 consecutive correct answers to clear activeMistake
      val stillMistake = (prevWrong > prevCorrect + 1L) && nextReps < 2L
      ItemProgress(
        id = item.id,
        categoryId = safeCatId,
        serial = item.serial.toLong().coerceIn(0L, 100000L),
        easeFactor = nextEf,
        intervalDays = nextInterval,
        repetitions = nextReps,
        lapses = prevLapses,
        dueEpochDay = todayEpochDay + nextInterval,
        lastReviewedEpochDay = todayEpochDay,
        correctCount = prevCorrect + 1L,
        wrongCount = prevWrong,
        activeMistake = stillMistake,
        lastAttemptToken = attemptToken,
        createdAt = existing?.createdAt,
        updatedAt = existing?.updatedAt,
      )
    }
  }

  fun computeXpAward(
    existing: ItemProgress?,
    todayEpochDay: Long,
    wasCorrect: Boolean,
    isRevisionMode: Boolean,
  ): Long {
    if (!wasCorrect) return 2L
    val alreadyReviewedToday =
      existing?.lastReviewedEpochDay == todayEpochDay && (existing.repetitions >= 2L)
    if (alreadyReviewedToday) return 2L
    val bonus = if (isRevisionMode && existing?.activeMistake == true) 5L else 0L
    return 10L + bonus
  }

  fun computeUpdatedStreak(
    currentStreak: Long,
    longestStreak: Long,
    lastStudyEpochDay: Long,
    todayEpochDay: Long,
  ): Pair<Long, Long> {
    val nextCurrent =
      when {
        lastStudyEpochDay == todayEpochDay -> currentStreak.coerceAtLeast(1L)
        lastStudyEpochDay == todayEpochDay - 1L -> currentStreak + 1L
        else -> 1L
      }
    val nextLongest = max(longestStreak, nextCurrent)
    return nextCurrent to nextLongest
  }

  fun evaluateUnlockedAchievements(
    profile: UserProfile,
    learnedCount: Int,
    clearedMistakesCount: Int,
    dailyTarget: Long,
  ): List<String> {
    val unlocked = profile.unlockedAchievements.toMutableSet()
    if (profile.totalQuestionsAnswered >= 1L) unlocked += "first_step"
    if (learnedCount >= 25) unlocked += "vocab_25"
    if (learnedCount >= 100) unlocked += "vocab_100"
    if (profile.longestStreak >= 3L) unlocked += "streak_3"
    if (profile.longestStreak >= 7L) unlocked += "streak_7"
    if (profile.totalQuestionsAnswered >= 30L) {
      val acc = profile.totalCorrectAnswers.toDouble() / profile.totalQuestionsAnswered.toDouble()
      if (acc >= 0.85) unlocked += "accuracy_ace"
    }
    if (profile.todayStudiedCount >= dailyTarget) unlocked += "daily_hero"
    if (clearedMistakesCount >= 10) unlocked += "mistake_slayer"
    return unlocked.toList().take(50)
  }

  fun buildDailyRevisionQueue(
    items: List<StudyItem>,
    progressMap: Map<String, ItemProgress>,
    todayEpochDay: Long,
  ): List<StudyItem> {
    return items
      .asSequence()
      .filter { !it.isDuplicate && it.isAnswerableMcq }
      .mapNotNull { item ->
        val prog = progressMap[item.id] ?: return@mapNotNull null
        if (prog.dueEpochDay <= todayEpochDay || prog.activeMistake) item to prog else null
      }
      .sortedWith(
        compareByDescending<Pair<StudyItem, ItemProgress>> { difficultyPriorityScore(it.second) }
          .thenByDescending { todayEpochDay - it.second.dueEpochDay }
          .thenByDescending { it.second.lapses },
      )
      .map { it.first }
      .toList()
  }

  fun buildMistakeQueue(
    items: List<StudyItem>,
    progressMap: Map<String, ItemProgress>,
  ): List<StudyItem> {
    return items
      .asSequence()
      .filter { !it.isDuplicate && it.isAnswerableMcq }
      .mapNotNull { item ->
        val prog = progressMap[item.id] ?: return@mapNotNull null
        if (prog.activeMistake || prog.wrongCount > prog.correctCount) item to prog else null
      }
      .sortedWith(
        compareByDescending<Pair<StudyItem, ItemProgress>> { difficultyPriorityScore(it.second) }
          .thenByDescending { it.second.wrongCount },
      )
      .map { it.first }
      .toList()
  }

  fun buildSectionStudyQueue(
    section: StudySection,
    progressMap: Map<String, ItemProgress>,
    todayEpochDay: Long,
    skipDuplicates: Boolean = true,
  ): List<StudyItem> {
    val base =
      section.studyItems.filter { item ->
        (!skipDuplicates || !item.isDuplicate)
      }
    return prioritizeQueue(base, progressMap, todayEpochDay)
  }

  fun buildSectionMcqQueue(
    section: StudySection,
    progressMap: Map<String, ItemProgress>,
    todayEpochDay: Long,
    includeGeneratedFromStudyItems: Boolean = true,
  ): List<StudyItem> {
    val explicitMcqs = section.mcqItems.filter { it.isAnswerableMcq && !it.isDuplicate }
    val generatedPool =
      section.studyItems.filter { !it.isDuplicate && it.meaningPrimary.isNotBlank() }
    val preferExplicitOnly =
      section.id in
        setOf(
          StudySectionIds.BAGDHARA,
          StudySectionIds.SEC_501,
          StudySectionIds.ANALOGY_27,
          StudySectionIds.PHRASE_IDIOMS,
          StudySectionIds.ONE_WORD_SUBSTITUTION,
          StudySectionIds.CORRECT_SPELLING,
        )
    val combined =
      when {
        explicitMcqs.size >= 15 && !includeGeneratedFromStudyItems -> explicitMcqs
        explicitMcqs.size >= 15 && preferExplicitOnly -> explicitMcqs
        explicitMcqs.isNotEmpty() && includeGeneratedFromStudyItems -> explicitMcqs + generatedPool
        explicitMcqs.isNotEmpty() -> explicitMcqs
        else -> generatedPool
      }
    return prioritizeQueue(combined, progressMap, todayEpochDay)
  }

  private fun prioritizeQueue(
    items: List<StudyItem>,
    progressMap: Map<String, ItemProgress>,
    todayEpochDay: Long,
  ): List<StudyItem> {
    return items.sortedWith(
      compareBy<StudyItem> { item ->
        val prog = progressMap[item.id]
        when {
          prog != null && (prog.activeMistake || prog.dueEpochDay <= todayEpochDay) -> 0
          prog == null -> 1
          else -> 2
        }
      }.thenByDescending { item ->
        difficultyPriorityScore(progressMap[item.id])
      }.thenBy { item ->
        progressMap[item.id]?.dueEpochDay ?: item.serial.toLong()
      },
    )
  }

  fun sanitizeCategoryId(raw: String): String {
    val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(64)
    return cleaned.ifBlank { "CUSTOM" }
  }
}

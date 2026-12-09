package com.example

import com.example.data.JsonTemplateManager
import com.example.data.SpacedRepetitionEngine
import com.example.model.DifficultyLevel
import com.example.model.ItemProgress
import com.example.model.LessonCategory
import com.example.model.StudyItem
import com.example.model.StudySectionIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

  private fun sampleItem(id: String = "termi_1") =
    StudyItem(
      id = id,
      category = LessonCategory.ENGLISH_VOCAB,
      serial = 1,
      hasSourceSerial = true,
      promptPrimary = "Aboriginal",
      meaningPrimary = "আদিবাসী",
      meaningAlternatives = listOf("আদিবাসী"),
      explanation = null,
      normalizedKey = "vocab::aboriginal",
    )

  @Test
  fun automatic_difficulty_increases_on_mistakes_and_drops_on_correct_answers() {
    val item = sampleItem()
    val day0 = 20429L
    val firstCorrect =
      SpacedRepetitionEngine.computeAutomaticSchedule(
        existing = null,
        item = item,
        wasCorrect = true,
        todayEpochDay = day0,
        attemptToken = "t1",
      )
    assertEquals(1L, firstCorrect.repetitions)
    assertEquals(1L, firstCorrect.intervalDays)
    assertEquals(day0 + 1L, firstCorrect.dueEpochDay)
    assertFalse(firstCorrect.activeMistake)
    val scoreAfterCorrect = SpacedRepetitionEngine.difficultyPriorityScore(firstCorrect)

    val missed =
      SpacedRepetitionEngine.computeAutomaticSchedule(
        existing = firstCorrect,
        item = item,
        wasCorrect = false,
        todayEpochDay = day0 + 1L,
        attemptToken = "t2",
      )
    assertEquals(0L, missed.repetitions)
    assertEquals(1L, missed.lapses)
    assertEquals(1L, missed.wrongCount)
    assertEquals(day0 + 1L, missed.dueEpochDay)
    assertTrue(missed.activeMistake)
    assertTrue(SpacedRepetitionEngine.difficultyPriorityScore(missed) > scoreAfterCorrect)

    val missedAgain =
      SpacedRepetitionEngine.computeAutomaticSchedule(
        existing = missed,
        item = item,
        wasCorrect = false,
        todayEpochDay = day0 + 1L,
        attemptToken = "t3",
      )
    assertEquals(DifficultyLevel.HIGH, SpacedRepetitionEngine.classifyDifficulty(missedAgain))

    val recovered =
      SpacedRepetitionEngine.computeAutomaticSchedule(
        existing = missedAgain,
        item = item,
        wasCorrect = true,
        todayEpochDay = day0 + 2L,
        attemptToken = "t4",
      )
    assertTrue(
      SpacedRepetitionEngine.difficultyPriorityScore(recovered) <
        SpacedRepetitionEngine.difficultyPriorityScore(missedAgain),
    )
  }

  @Test
  fun streak_uses_consecutive_local_days() {
    val sameDay = SpacedRepetitionEngine.computeUpdatedStreak(3L, 5L, 20429L, 20429L)
    assertEquals(3L to 5L, sameDay)

    val nextDay = SpacedRepetitionEngine.computeUpdatedStreak(3L, 5L, 20428L, 20429L)
    assertEquals(4L to 5L, nextDay)

    val broken = SpacedRepetitionEngine.computeUpdatedStreak(5L, 5L, 20420L, 20429L)
    assertEquals(1L to 5L, broken)
  }

  @Test
  fun queue_prioritizes_high_difficulty_and_overdue_items() {
    val itemA = sampleItem("a")
    val itemB = sampleItem("b")
    val today = 20430L
    val progress =
      mapOf(
        "a" to ItemProgress(id = "a", dueEpochDay = today - 1L, lapses = 1L, wrongCount = 1L, easeFactor = 2.5),
        "b" to ItemProgress(id = "b", dueEpochDay = today - 5L, lapses = 3L, wrongCount = 4L, easeFactor = 1.6),
      )
    val queue = SpacedRepetitionEngine.buildDailyRevisionQueue(listOf(itemA, itemB), progress, today)
    assertEquals(listOf("b", "a"), queue.map { it.id })
  }

  @Test
  fun xp_dampens_repeated_same_day_reviews() {
    val today = 20430L
    val freshXp = SpacedRepetitionEngine.computeXpAward(null, today, true, false)
    val repeatedProg = ItemProgress(id = "a", lastReviewedEpochDay = today, repetitions = 3L)
    val repeatXp = SpacedRepetitionEngine.computeXpAward(repeatedProg, today, true, false)
    assertEquals(10L, freshXp)
    assertEquals(2L, repeatXp)
  }

  @Test
  fun detectSection_maps_core_bangla_sections_and_custom_sections() {
    assertEquals(StudySectionIds.BAGDHARA, JsonTemplateManager.detectSection("bagdhara", "বাগধারা").first)
    assertEquals(StudySectionIds.TERMINOLOGY, JsonTemplateManager.detectSection("terminology", "পরিভাষা").first)
    assertEquals(StudySectionIds.PROVERBS, JsonTemplateManager.detectSection("proverb_pack", "প্রবাদ").first)
    assertEquals(StudySectionIds.ONE_WORD, JsonTemplateManager.detectSection("one_word", "এক কথায় প্রকাশ").first)
    assertEquals("bangla_grammar", JsonTemplateManager.detectSection("bangla_grammar", "বাংলা ব্যাকরণ").first)
  }

  @Test
  fun buildSectionMcqQueue_uses_explicit_mcqs_for_new_categories() {
    val newSectionIds =
      listOf(
        StudySectionIds.SEC_501,
        StudySectionIds.ANALOGY_27,
        StudySectionIds.PHRASE_IDIOMS,
        StudySectionIds.ONE_WORD_SUBSTITUTION,
        StudySectionIds.CORRECT_SPELLING,
      )
    newSectionIds.forEach { secId ->
      val studyItems =
        (1..20).map { i ->
          sampleItem("s_${secId}_$i").copy(sectionId = secId, serial = i)
        }
      val mcqItems =
        (1..20).map { i ->
          sampleItem("m_${secId}_$i").copy(
            sectionId = secId,
            serial = i,
            mcqOptions = mapOf("A" to "a", "B" to "b", "C" to "c", "D" to "d", "E" to "e"),
            mcqCorrectKey = "A",
            isAnswerableMcq = true,
          )
        }
      val section =
        com.example.model.StudySection(
          id = secId,
          title = secId,
          shortTitle = secId,
          subtitle = "",
          isBuiltIn = true,
          studyItems = studyItems,
          mcqItems = mcqItems,
        )
      val queue = SpacedRepetitionEngine.buildSectionMcqQueue(section, emptyMap(), 20430L, true)
      assertEquals(20, queue.size)
      assertTrue(queue.all { it.isMcqItem })
    }
  }
}

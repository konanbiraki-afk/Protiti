package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.VocabularyAssetLoader
import com.example.model.StudySectionIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string and load all 10 json vocabulary assets into 9 sections`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("Protiti", context.getString(R.string.app_name))

    val catalog = VocabularyAssetLoader.loadAllFromApp(context)
    assertEquals(
      listOf(
        StudySectionIds.TERMINOLOGY,
        StudySectionIds.PROVERBS,
        StudySectionIds.ONE_WORD,
        StudySectionIds.BAGDHARA,
        StudySectionIds.SEC_501,
        StudySectionIds.ANALOGY_27,
        StudySectionIds.PHRASE_IDIOMS,
        StudySectionIds.ONE_WORD_SUBSTITUTION,
        StudySectionIds.CORRECT_SPELLING,
      ),
      catalog.sections.map { it.id },
    )

    val bySection = catalog.sections.associateBy { it.id }

    assertEquals(1787, bySection[StudySectionIds.TERMINOLOGY]?.studyItems?.size)
    assertEquals(163, bySection[StudySectionIds.PROVERBS]?.studyItems?.size)
    assertEquals(1106, bySection[StudySectionIds.ONE_WORD]?.studyItems?.size)
    assertTrue((bySection[StudySectionIds.BAGDHARA]?.studyItems?.size ?: 0) > 400)
    assertTrue((bySection[StudySectionIds.BAGDHARA]?.mcqItems?.size ?: 0) > 400)

    // Verify 5 new categories
    assertEquals("501", bySection[StudySectionIds.SEC_501]?.title)
    assertEquals(501, bySection[StudySectionIds.SEC_501]?.studyItems?.size)
    assertEquals(501, bySection[StudySectionIds.SEC_501]?.mcqItems?.size)
    assertEquals(5, bySection[StudySectionIds.SEC_501]?.mcqItems?.first()?.mcqOptions?.size)

    assertEquals("27Analogy", bySection[StudySectionIds.ANALOGY_27]?.title)
    assertEquals(430, bySection[StudySectionIds.ANALOGY_27]?.studyItems?.size)
    assertEquals(430, bySection[StudySectionIds.ANALOGY_27]?.mcqItems?.size)
    assertEquals(5, bySection[StudySectionIds.ANALOGY_27]?.mcqItems?.first()?.mcqOptions?.size)

    assertEquals("Phrase_Idioms", bySection[StudySectionIds.PHRASE_IDIOMS]?.title)
    assertEquals(1382, bySection[StudySectionIds.PHRASE_IDIOMS]?.studyItems?.size)
    assertEquals(1382, bySection[StudySectionIds.PHRASE_IDIOMS]?.mcqItems?.size)

    assertEquals("One Word Substitution", bySection[StudySectionIds.ONE_WORD_SUBSTITUTION]?.title)
    assertEquals(404, bySection[StudySectionIds.ONE_WORD_SUBSTITUTION]?.studyItems?.size)
    assertEquals(951, bySection[StudySectionIds.ONE_WORD_SUBSTITUTION]?.mcqItems?.size)

    assertEquals("Correct Spelling", bySection[StudySectionIds.CORRECT_SPELLING]?.title)
    assertEquals(865, bySection[StudySectionIds.CORRECT_SPELLING]?.studyItems?.size)
    assertEquals(1384, bySection[StudySectionIds.CORRECT_SPELLING]?.mcqItems?.size)

    assertTrue(catalog.summary.totalDuplicates > 0)
    assertEquals(4, catalog.summary.totalUnanswerableMcqs)
  }
}

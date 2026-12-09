package com.example.model

enum class LessonCategory(
  val id: String,
  val title: String,
  val subtitle: String,
  val sourceLabel: String,
  val sectionId: String,
) {
  ENGLISH_VOCAB(
    id = "ENGLISH_VOCAB",
    title = "পরিভাষা (Terminology)",
    subtitle = "English words & Bengali meanings",
    sourceLabel = "termi.json",
    sectionId = StudySectionIds.TERMINOLOGY,
  ),
  PROVERBS(
    id = "PROVERBS",
    title = "প্রবাদ (Proverbs)",
    subtitle = "Expressions & Bengali meanings",
    sourceLabel = "proverbs.json",
    sectionId = StudySectionIds.PROVERBS,
  ),
  ONE_WORD(
    id = "ONE_WORD",
    title = "এক কথায় প্রকাশ (One-word Substitution)",
    subtitle = "এক কথায় প্রকাশ ও শব্দ",
    sourceLabel = "bows.json → one_word",
    sectionId = StudySectionIds.ONE_WORD,
  ),
  ENGLISH_MCQ(
    id = "ENGLISH_MCQ",
    title = "বাগধারা MCQs (Bows)",
    subtitle = "Idiom MCQs integrated into বাগধারা",
    sourceLabel = "bows.json → mcq",
    sectionId = StudySectionIds.BAGDHARA,
  ),
  BAGDHARA(
    id = "BAGDHARA",
    title = "বাগধারা (Idioms)",
    subtitle = "Bengali idioms, meanings & origins",
    sourceLabel = "bagdhara.json",
    sectionId = StudySectionIds.BAGDHARA,
  ),
  BENGALI_MCQ(
    id = "BENGALI_MCQ",
    title = "বাগধারা MCQs",
    subtitle = "Exam multiple-choice questions",
    sourceLabel = "bag_mcq.json",
    sectionId = StudySectionIds.BAGDHARA,
  ),
  PACK_501(
    id = "PACK_501",
    title = "501",
    subtitle = "501 vocabulary words & 5-option MCQs",
    sourceLabel = "501.json",
    sectionId = StudySectionIds.SEC_501,
  ),
  ANALOGY_27(
    id = "ANALOGY_27",
    title = "27Analogy",
    subtitle = "Word analogies & 5-option MCQs",
    sourceLabel = "27Analogy.json",
    sectionId = StudySectionIds.ANALOGY_27,
  ),
  PHRASE_IDIOMS(
    id = "PHRASE_IDIOMS",
    title = "Phrase_Idioms",
    subtitle = "English idioms, phrases & MCQs",
    sourceLabel = "Phrase_Idioms.json",
    sectionId = StudySectionIds.PHRASE_IDIOMS,
  ),
  ONE_WORD_SUBSTITUTION(
    id = "ONE_WORD_SUBSTITUTION",
    title = "One Word Substitution",
    subtitle = "Topical one-word substitutions & MCQ bank",
    sourceLabel = "One Word Substitution.json",
    sectionId = StudySectionIds.ONE_WORD_SUBSTITUTION,
  ),
  CORRECT_SPELLING(
    id = "CORRECT_SPELLING",
    title = "Correct Spelling",
    subtitle = "Spelling mastery words & MCQ bank",
    sourceLabel = "Correct Spelling.json",
    sectionId = StudySectionIds.CORRECT_SPELLING,
  );

  companion object {
    fun fromId(id: String?): LessonCategory =
      entries.firstOrNull { it.id == id } ?: ENGLISH_VOCAB
  }
}

object StudySectionIds {
  const val TERMINOLOGY = "terminology"
  const val PROVERBS = "proverbs"
  const val ONE_WORD = "one_word"
  const val BAGDHARA = "bagdhara"
  const val SEC_501 = "sec_501"
  const val ANALOGY_27 = "analogy_27"
  const val PHRASE_IDIOMS = "phrase_idioms"
  const val ONE_WORD_SUBSTITUTION = "one_word_substitution"
  const val CORRECT_SPELLING = "correct_spelling"
}

data class StudySection(
  val id: String,
  val title: String,
  val shortTitle: String,
  val subtitle: String,
  val isBuiltIn: Boolean,
  val studyItems: List<StudyItem>,
  val mcqItems: List<StudyItem>,
) {
  val totalActiveCount: Int get() = studyItems.size + mcqItems.size
}

enum class StudyMode(
  val id: String,
  val label: String,
  val shortDescription: String,
) {
  FLASHCARD("FLASHCARD", "Study Cards", "Active recall flashcard study"),
  MCQ("MCQ", "MCQ Practice", "Instant feedback & explanations"),
  MATCHING("MATCHING", "Matching", "Pair terms with Bengali meanings"),
  REVERSE_RECALL("REVERSE_RECALL", "Reverse Recall", "See Bengali meaning, recall term"),
  MISTAKE_REVISION("MISTAKE_REVISION", "Mistake Revision", "High-difficulty missed items"),
  DAILY_REVISION("DAILY_REVISION", "Daily Revision", "Auto-prioritized revision queue");

  companion object {
    fun fromId(id: String?): StudyMode =
      entries.firstOrNull { it.id == id } ?: FLASHCARD
  }
}

enum class DifficultyLevel(val label: String) {
  NEW("New"),
  LOW("Low"),
  NORMAL("Normal"),
  MEDIUM("Needs Practice"),
  HIGH("High Priority"),
}

data class StudyItem(
  val id: String,
  val category: LessonCategory,
  val categoryIdRaw: String = category.id,
  val sectionId: String = category.sectionId,
  val sectionTitle: String = category.title,
  val serial: Int,
  val hasSourceSerial: Boolean,
  val promptPrimary: String,
  val meaningPrimary: String,
  val meaningAlternatives: List<String>,
  val explanation: String?,
  val mcqOptions: Map<String, String> = emptyMap(),
  val mcqCorrectKey: String? = null,
  val isAnswerableMcq: Boolean = true,
  val normalizedKey: String,
  val duplicateOfId: String? = null,
  val isImported: Boolean = false,
  val sourcePackId: String? = null,
  val attachedMcqs: List<StudyItem> = emptyList(),
) {
  val isMcqItem: Boolean get() = mcqOptions.isNotEmpty()
  val isDuplicate: Boolean get() = duplicateOfId != null
}

data class ImportedPackMeta(
  val packId: String,
  val templateName: String,
  val version: Int,
  val importedAtMillis: Long,
  val categoryNames: List<String>,
  val itemCount: Int,
  val mcqCount: Int,
)

data class JsonTemplateSpec(
  val id: String,
  val name: String,
  val description: String,
  val jsonContent: String,
  val isBuiltIn: Boolean = true,
)

data class CategoryLoadSummary(
  val categoryId: String,
  val title: String,
  val sourceLabel: String,
  val rawCount: Int,
  val uniqueCount: Int,
  val duplicateCount: Int,
  val unanswerableCount: Int,
)

data class DatasetSummary(
  val totalRawItems: Int,
  val totalUniqueItems: Int,
  val totalDuplicates: Int,
  val totalUnanswerableMcqs: Int,
  val importedPackCount: Int,
  val categorySummaries: List<CategoryLoadSummary>,
  val anomalies: List<String>,
)

data class VocabularyCatalog(
  val allItems: List<StudyItem>,
  val itemsById: Map<String, StudyItem>,
  val sections: List<StudySection>,
  val importedPacks: List<ImportedPackMeta>,
  val summary: DatasetSummary,
)

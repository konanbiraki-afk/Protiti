package com.example.data

import android.content.Context
import com.example.model.CategoryLoadSummary
import com.example.model.DatasetSummary
import com.example.model.ImportedPackMeta
import com.example.model.LessonCategory
import com.example.model.StudyItem
import com.example.model.StudySection
import com.example.model.StudySectionIds
import com.example.model.VocabularyCatalog
import org.json.JSONArray
import org.json.JSONObject

object VocabularyAssetLoader {

  private const val FILE_TERMI = "termi_30a5a488.json"
  private const val FILE_PROVERBS = "proverbs_46a9b16c.json"
  private const val FILE_BOWS = "bows_bbfe6aa3.json"
  private const val FILE_BAGDHARA = "bagdhara_f0645ed0.json"
  private const val FILE_BAG_MCQ = "bag_mcq_7628c9b8.json"

  private const val FILE_501 = "501_89535723.json"
  private const val FILE_27_ANALOGY = "27Analogy_c4d655b6.json"
  private const val FILE_PHRASE_IDIOMS = "Phrase_Idioms_4d65a526.json"
  private const val FILE_ONE_WORD_SUB = "One_Word_Substitution__fc8feb57.json"
  private const val FILE_CORRECT_SPELLING = "Correct_Spelling_b60a0ab6.json"

  fun loadAllFromApp(context: Context): VocabularyCatalog {
    val assets = context.assets
    val importedResult = JsonTemplateManager.loadSavedPacks(context)
    return parseAll(
      termiJson = assets.open(FILE_TERMI).bufferedReader(Charsets.UTF_8).use { it.readText() },
      proverbsJson = assets.open(FILE_PROVERBS).bufferedReader(Charsets.UTF_8).use { it.readText() },
      bowsJson = assets.open(FILE_BOWS).bufferedReader(Charsets.UTF_8).use { it.readText() },
      bagdharaJson = assets.open(FILE_BAGDHARA).bufferedReader(Charsets.UTF_8).use { it.readText() },
      bagMcqJson = assets.open(FILE_BAG_MCQ).bufferedReader(Charsets.UTF_8).use { it.readText() },
      pack501Json = assets.open(FILE_501).bufferedReader(Charsets.UTF_8).use { it.readText() },
      analogy27Json = assets.open(FILE_27_ANALOGY).bufferedReader(Charsets.UTF_8).use { it.readText() },
      phraseIdiomsJson = assets.open(FILE_PHRASE_IDIOMS).bufferedReader(Charsets.UTF_8).use { it.readText() },
      oneWordSubJson = assets.open(FILE_ONE_WORD_SUB).bufferedReader(Charsets.UTF_8).use { it.readText() },
      correctSpellingJson = assets.open(FILE_CORRECT_SPELLING).bufferedReader(Charsets.UTF_8).use { it.readText() },
      importedItems = importedResult.first,
      importedPacks = importedResult.second,
    )
  }

  fun parseAll(
    termiJson: String,
    proverbsJson: String,
    bowsJson: String,
    bagdharaJson: String,
    bagMcqJson: String,
    pack501Json: String = "",
    analogy27Json: String = "",
    phraseIdiomsJson: String = "",
    oneWordSubJson: String = "",
    correctSpellingJson: String = "",
    importedItems: List<StudyItem> = emptyList(),
    importedPacks: List<ImportedPackMeta> = emptyList(),
  ): VocabularyCatalog {
    val rawItems = mutableListOf<StudyItem>()
    val anomalies = mutableListOf<String>()

    // 1. termi.json -> পরিভাষা (Terminology)
    val termiRoot = JSONObject(termiJson)
    val termiArray = termiRoot.getJSONArray("items")
    for (i in 0 until termiArray.length()) {
      val obj = termiArray.getJSONObject(i)
      val serial = obj.optInt("serial", i + 1)
      val english = obj.optString("english").trim()
      val bangla = obj.optString("bangla").trim()
      val meanings = readStringArray(obj.optJSONArray("meanings"), fallback = bangla)
      if (english.isNotEmpty() && bangla.isNotEmpty()) {
        rawItems +=
          StudyItem(
            id = "termi_${serial}_$i",
            category = LessonCategory.ENGLISH_VOCAB,
            categoryIdRaw = LessonCategory.ENGLISH_VOCAB.id,
            sectionId = StudySectionIds.TERMINOLOGY,
            sectionTitle = "পরিভাষা (Terminology)",
            serial = serial,
            hasSourceSerial = true,
            promptPrimary = english,
            meaningPrimary = bangla,
            meaningAlternatives = meanings,
            explanation = null,
            normalizedKey = "vocab::${normalize(english)}",
          )
      }
    }

    // 2. proverbs.json -> প্রবাদ (Proverbs)
    val proverbsRoot = JSONObject(proverbsJson)
    val proverbsArray = proverbsRoot.getJSONArray("items")
    for (i in 0 until proverbsArray.length()) {
      val obj = proverbsArray.getJSONObject(i)
      val serial = obj.optInt("serial", i + 1)
      val expression = obj.optString("expression").trim()
      val meaning = obj.optString("meaning").trim()
      val meanings = readStringArray(obj.optJSONArray("meanings"), fallback = meaning)
      if (expression.isNotEmpty() && meaning.isNotEmpty()) {
        rawItems +=
          StudyItem(
            id = "proverb_${serial}_$i",
            category = LessonCategory.PROVERBS,
            categoryIdRaw = LessonCategory.PROVERBS.id,
            sectionId = StudySectionIds.PROVERBS,
            sectionTitle = "প্রবাদ (Proverbs)",
            serial = serial,
            hasSourceSerial = true,
            promptPrimary = expression,
            meaningPrimary = meaning,
            meaningAlternatives = meanings,
            explanation = null,
            normalizedKey = "proverb::${normalize(expression)}",
          )
      }
    }

    // 3. bows.json -> এক কথায় প্রকাশ (one_word) + বাগধারা MCQs (mcq)
    val bowsRoot = JSONObject(bowsJson)
    val oneWordArray = bowsRoot.getJSONArray("one_word")
    for (i in 0 until oneWordArray.length()) {
      val obj = oneWordArray.getJSONObject(i)
      val serial = obj.optInt("serial", i + 1)
      val expression = obj.optString("expression").trim()
      val words = readStringArray(obj.optJSONArray("words"), fallback = "")
      val primaryWord = words.joinToString(" / ").ifBlank { expression }
      if (expression.isNotEmpty()) {
        rawItems +=
          StudyItem(
            id = "bows_ow_${serial}_$i",
            category = LessonCategory.ONE_WORD,
            categoryIdRaw = LessonCategory.ONE_WORD.id,
            sectionId = StudySectionIds.ONE_WORD,
            sectionTitle = "এক কথায় প্রকাশ (One-word Substitution)",
            serial = serial,
            hasSourceSerial = true,
            promptPrimary = expression,
            meaningPrimary = primaryWord,
            meaningAlternatives = words,
            explanation = null,
            normalizedKey = "oneword::${normalize(expression)}",
          )
      }
    }

    val bowsMcqArray = bowsRoot.getJSONArray("mcq")
    for (i in 0 until bowsMcqArray.length()) {
      val obj = bowsMcqArray.getJSONObject(i)
      rawItems += parseMcqObject(obj, i, LessonCategory.ENGLISH_MCQ, "bows_mcq", anomalies)
    }

    // 4. bagdhara.json -> বাগধারা (Idioms)
    val bagdharaArray = JSONArray(bagdharaJson)
    for (i in 0 until bagdharaArray.length()) {
      val obj = bagdharaArray.getJSONObject(i)
      val word = obj.optString("word").trim()
      val meaning = obj.optString("meaning").trim()
      val explanation = readNullableString(obj, "explanation")
      val alternatives = meaning.split(",", "/").map { it.trim() }.filter { it.isNotEmpty() }
      if (word.isNotEmpty() && meaning.isNotEmpty()) {
        rawItems +=
          StudyItem(
            id = "bag_${i + 1}",
            category = LessonCategory.BAGDHARA,
            categoryIdRaw = LessonCategory.BAGDHARA.id,
            sectionId = StudySectionIds.BAGDHARA,
            sectionTitle = "বাগধারা (Idioms)",
            serial = i + 1,
            hasSourceSerial = false,
            promptPrimary = word,
            meaningPrimary = meaning,
            meaningAlternatives = alternatives.ifEmpty { listOf(meaning) },
            explanation = explanation,
            normalizedKey = "bagdhara::${normalize(word)}",
          )
      }
    }

    // 5. bag_mcq.json -> বাগধারা MCQs (integrated into বাগধারা section)
    val bagMcqArray = JSONArray(bagMcqJson)
    for (i in 0 until bagMcqArray.length()) {
      val obj = bagMcqArray.getJSONObject(i)
      rawItems += parseMcqObject(obj, i, LessonCategory.BENGALI_MCQ, "bag_mcq", anomalies)
    }

    // 6. 5 new built-in study packs (placed directly below the existing 4 categories)
    parseStudyPackJson(
      rawJson = pack501Json,
      category = LessonCategory.PACK_501,
      sectionId = StudySectionIds.SEC_501,
      sectionTitle = "501",
      idPrefix = "p501",
      rawItems = rawItems,
      anomalies = anomalies,
    )
    parseStudyPackJson(
      rawJson = analogy27Json,
      category = LessonCategory.ANALOGY_27,
      sectionId = StudySectionIds.ANALOGY_27,
      sectionTitle = "27Analogy",
      idPrefix = "a27",
      rawItems = rawItems,
      anomalies = anomalies,
    )
    parseStudyPackJson(
      rawJson = phraseIdiomsJson,
      category = LessonCategory.PHRASE_IDIOMS,
      sectionId = StudySectionIds.PHRASE_IDIOMS,
      sectionTitle = "Phrase_Idioms",
      idPrefix = "pid",
      rawItems = rawItems,
      anomalies = anomalies,
    )
    parseStudyPackJson(
      rawJson = oneWordSubJson,
      category = LessonCategory.ONE_WORD_SUBSTITUTION,
      sectionId = StudySectionIds.ONE_WORD_SUBSTITUTION,
      sectionTitle = "One Word Substitution",
      idPrefix = "ows",
      mcqOnlyCategoryIds = setOf("ows_mcq_bank"),
      rawItems = rawItems,
      anomalies = anomalies,
    )
    parseStudyPackJson(
      rawJson = correctSpellingJson,
      category = LessonCategory.CORRECT_SPELLING,
      sectionId = StudySectionIds.CORRECT_SPELLING,
      sectionTitle = "Correct Spelling",
      idPrefix = "csp",
      mcqOnlyCategoryIds = setOf("spelling_mcq"),
      rawItems = rawItems,
      anomalies = anomalies,
    )

    // 7. Merge imported items cleanly without modifying built-in databases
    rawItems += importedItems

    // Duplicate detection preserving all original source content while tagging repeats
    val firstSeenByKey = LinkedHashMap<String, String>()
    val taggedItems =
      rawItems.map { item ->
        val existingId = firstSeenByKey[item.normalizedKey]
        if (existingId == null) {
          firstSeenByKey[item.normalizedKey] = item.id
          item
        } else {
          item.copy(duplicateOfId = existingId)
        }
      }

    // Build sections: 4 core sections first, followed by the 5 new built-in categories, then any custom imported sections
    val builtInMeta =
      buildList {
        add(Triple(StudySectionIds.TERMINOLOGY, "পরিভাষা (Terminology)", "পরিভাষা" to "English words, Bengali meanings & MCQs"))
        add(Triple(StudySectionIds.PROVERBS, "প্রবাদ (Proverbs)", "প্রবাদ" to "Proverbs, expressions & MCQs"))
        add(Triple(StudySectionIds.ONE_WORD, "এক কথায় প্রকাশ (One-word Substitution)", "এক কথায় প্রকাশ" to "এক কথায় প্রকাশ & MCQs"))
        add(Triple(StudySectionIds.BAGDHARA, "বাগধারা (Idioms)", "বাগধারা" to "Idioms, origins & integrated বাগধারা MCQs"))
        if (pack501Json.isNotBlank()) {
          add(Triple(StudySectionIds.SEC_501, "501", "501" to "501 vocabulary words, 20 chapters & 5-option MCQs"))
        }
        if (analogy27Json.isNotBlank()) {
          add(Triple(StudySectionIds.ANALOGY_27, "27Analogy", "27Analogy" to "Word analogies, pair relationships & 5-option MCQs"))
        }
        if (phraseIdiomsJson.isNotBlank()) {
          add(Triple(StudySectionIds.PHRASE_IDIOMS, "Phrase_Idioms", "Phrase_Idioms" to "English phrases, idioms, meanings & MCQs"))
        }
        if (oneWordSubJson.isNotBlank()) {
          add(Triple(StudySectionIds.ONE_WORD_SUBSTITUTION, "One Word Substitution", "One Word Substitution" to "Topical one-word substitutions & 547-item MCQ bank"))
        }
        if (correctSpellingJson.isNotBlank()) {
          add(Triple(StudySectionIds.CORRECT_SPELLING, "Correct Spelling", "Correct Spelling" to "Spelling mastery pairs & 519-question MCQ bank"))
        }
      }

    val bySection = taggedItems.groupBy { it.sectionId }
    val sections = mutableListOf<StudySection>()

    for ((secId, fullTitle, pair) in builtInMeta) {
      val (shortTitle, subtitle) = pair
      val items = bySection[secId].orEmpty()
      val studyOnly = items.filter { !it.isMcqItem }
      val mcqs = items.filter { it.isMcqItem && it.isAnswerableMcq && !it.isDuplicate }
      sections +=
        StudySection(
          id = secId,
          title = fullTitle,
          shortTitle = shortTitle,
          subtitle = subtitle,
          isBuiltIn = true,
          studyItems = studyOnly,
          mcqItems = mcqs,
        )
    }

    val builtInIds = builtInMeta.map { it.first }.toSet()
    bySection.entries
      .filter { it.key !in builtInIds }
      .forEach { (secId, items) ->
        val displayTitle = items.firstOrNull()?.sectionTitle ?: secId
        val studyOnly = items.filter { !it.isMcqItem }
        val mcqs = items.filter { it.isMcqItem && it.isAnswerableMcq && !it.isDuplicate }
        sections +=
          StudySection(
            id = secId,
            title = displayTitle,
            shortTitle = displayTitle,
            subtitle = "Imported custom study pack (${studyOnly.size} items, ${mcqs.size} MCQs)",
            isBuiltIn = false,
            studyItems = studyOnly,
            mcqItems = mcqs,
          )
      }

    val catSummaries =
      sections.map { sec ->
        val allSec = bySection[sec.id].orEmpty()
        val dups = allSec.count { it.isDuplicate }
        val unanswerable = allSec.count { !it.isAnswerableMcq }
        CategoryLoadSummary(
          categoryId = sec.id,
          title = sec.title,
          sourceLabel = if (sec.isBuiltIn) "Built-in + Imported" else "Imported Pack",
          rawCount = allSec.size,
          uniqueCount = allSec.size - dups,
          duplicateCount = dups,
          unanswerableCount = unanswerable,
        )
      }

    val crossMcqOverlaps =
      taggedItems.count { it.category == LessonCategory.BENGALI_MCQ && it.duplicateOfId?.startsWith("bows_mcq") == true }
    if (crossMcqOverlaps > 0) {
      anomalies.add(0, "$crossMcqOverlaps overlapping MCQs between bows.json and bag_mcq.json auto-deduplicated inside বাগধারা.")
    }

    val totalDups = taggedItems.count { it.isDuplicate }
    val totalUnanswerable = taggedItems.count { !it.isAnswerableMcq }

    return VocabularyCatalog(
      allItems = taggedItems,
      itemsById = taggedItems.associateBy { it.id },
      sections = sections,
      importedPacks = importedPacks,
      summary =
        DatasetSummary(
          totalRawItems = taggedItems.size,
          totalUniqueItems = taggedItems.size - totalDups,
          totalDuplicates = totalDups,
          totalUnanswerableMcqs = totalUnanswerable,
          importedPackCount = importedPacks.size,
          categorySummaries = catSummaries,
          anomalies = anomalies,
        ),
    )
  }

  private fun parseMcqObject(
    obj: JSONObject,
    index: Int,
    category: LessonCategory,
    idPrefix: String,
    anomalies: MutableList<String>,
  ): StudyItem {
    val serial = obj.optInt("serial", index + 1)
    val question = obj.optString("Q").trim()
    val answerKey = readNullableString(obj, "answer")?.trim()
    val explanation = readNullableString(obj, "explanation")
    val optionsObj = obj.optJSONObject("option") ?: JSONObject()
    val optionMap = LinkedHashMap<String, String>()
    val keys = optionsObj.keys().asSequence().toList().sorted()
    for (k in keys) {
      val value = readNullableString(optionsObj, k)
      if (!value.isNullOrBlank()) {
        optionMap[k] = value.trim()
      }
    }
    val correctText = if (answerKey != null) optionMap[answerKey].orEmpty() else ""
    val isAnswerable = !answerKey.isNullOrBlank() && optionMap.containsKey(answerKey) && correctText != "..."
    if (!isAnswerable) {
      anomalies += "${category.sourceLabel} #$serial has incomplete/null answer (${answerKey ?: "null"}) and is excluded from graded MCQs."
    }

    return StudyItem(
      id = "${idPrefix}_${serial}_$index",
      category = category,
      categoryIdRaw = category.id,
      sectionId = StudySectionIds.BAGDHARA,
      sectionTitle = "বাগধারা (Idioms)",
      serial = serial,
      hasSourceSerial = true,
      promptPrimary = question,
      meaningPrimary = correctText.ifBlank { "Answer unavailable in source" },
      meaningAlternatives = if (correctText.isNotBlank()) listOf(correctText) else emptyList(),
      explanation = explanation,
      mcqOptions = optionMap,
      mcqCorrectKey = answerKey,
      isAnswerableMcq = isAnswerable,
      normalizedKey = "mcq::${normalize(question)}",
    )
  }

  private fun parseStudyPackJson(
    rawJson: String,
    category: LessonCategory,
    sectionId: String,
    sectionTitle: String,
    idPrefix: String,
    mcqOnlyCategoryIds: Set<String> = emptySet(),
    rawItems: MutableList<StudyItem>,
    anomalies: MutableList<String>,
  ) {
    if (rawJson.isBlank()) return
    val root = JSONObject(rawJson)
    val categoriesArr = root.optJSONArray("categories") ?: return
    val optionLabels = listOf("A", "B", "C", "D", "E", "F")
    var globalIdx = 0

    for (cIdx in 0 until categoriesArr.length()) {
      val catObj = categoriesArr.optJSONObject(cIdx) ?: continue
      val catId = catObj.optString("id", "").trim()
      val isMcqBankOnly = catId in mcqOnlyCategoryIds
      val itemsArr = catObj.optJSONArray("items") ?: continue

      for (iIdx in 0 until itemsArr.length()) {
        val itemObj = itemsArr.optJSONObject(iIdx) ?: continue
        globalIdx++
        val serial = globalIdx
        val term = itemObj.optString("term", "").trim()
        val meaning = itemObj.optString("meaning", "").trim()
        val explanation = readNullableString(itemObj, "explanation")

        if (!isMcqBankOnly && term.isNotEmpty() && meaning.isNotEmpty()) {
          val alternatives = meaning.split(",", "/", ";").map { it.trim() }.filter { it.isNotEmpty() }
          rawItems +=
            StudyItem(
              id = "${idPrefix}_$globalIdx",
              category = category,
              categoryIdRaw = category.id,
              sectionId = sectionId,
              sectionTitle = sectionTitle,
              serial = serial,
              hasSourceSerial = true,
              promptPrimary = term,
              meaningPrimary = meaning,
              meaningAlternatives = alternatives.ifEmpty { listOf(meaning) },
              explanation = explanation,
              normalizedKey = "${sectionId}::${normalize(term)}",
            )
        }

        val mcqsArr = itemObj.optJSONArray("mcqs") ?: continue
        for (mIdx in 0 until mcqsArr.length()) {
          val mcqObj = mcqsArr.optJSONObject(mIdx) ?: continue
          val question =
            readNullableString(mcqObj, "question")
              ?: readNullableString(mcqObj, "Q")
              ?: continue
          val optionsArr = mcqObj.optJSONArray("options") ?: continue
          val optionMap = LinkedHashMap<String, String>()
          for (oIdx in 0 until optionsArr.length().coerceAtMost(optionLabels.size)) {
            val optText = optionsArr.optString(oIdx, "").trim()
            if (optText.isNotEmpty() && optText != "null") {
              optionMap[optionLabels[oIdx]] = optText
            }
          }

          val rawAnsIdx =
            if (mcqObj.has("answer") && !mcqObj.isNull("answer")) mcqObj.optInt("answer", -1)
            else -1
          val correctKey =
            if (rawAnsIdx in 0 until optionsArr.length() && rawAnsIdx < optionLabels.size) {
              optionLabels[rawAnsIdx]
            } else {
              null
            }
          val correctText = if (correctKey != null) optionMap[correctKey].orEmpty() else ""
          val isAnswerable =
            correctKey != null &&
              optionMap.containsKey(correctKey) &&
              correctText.isNotBlank() &&
              correctText != "..."
          if (!isAnswerable) {
            anomalies += "$sectionTitle #$serial has incomplete/null MCQ answer and is excluded from graded MCQs."
          }

          val mcqExpl = readNullableString(mcqObj, "explanation") ?: explanation
          rawItems +=
            StudyItem(
              id = "${idPrefix}_mcq_${globalIdx}_${mIdx + 1}",
              category = category,
              categoryIdRaw = category.id,
              sectionId = sectionId,
              sectionTitle = sectionTitle,
              serial = serial,
              hasSourceSerial = true,
              promptPrimary = question,
              meaningPrimary = correctText.ifBlank { "Answer unavailable in source" },
              meaningAlternatives = if (correctText.isNotBlank()) listOf(correctText) else emptyList(),
              explanation = mcqExpl,
              mcqOptions = optionMap,
              mcqCorrectKey = correctKey,
              isAnswerableMcq = isAnswerable,
              normalizedKey = "mcq_${sectionId}::${normalize(question)}",
            )
        }
      }
    }
  }

  private fun readStringArray(array: JSONArray?, fallback: String): List<String> {
    if (array == null) return if (fallback.isNotBlank()) listOf(fallback) else emptyList()
    val list = mutableListOf<String>()
    for (i in 0 until array.length()) {
      val s = array.optString(i).trim()
      if (s.isNotEmpty() && s != "null") list += s
    }
    if (list.isEmpty() && fallback.isNotBlank()) list += fallback
    return list
  }

  private fun readNullableString(obj: JSONObject, key: String): String? {
    if (!obj.has(key) || obj.isNull(key)) return null
    val raw = obj.optString(key, "").trim()
    return raw.takeIf { it.isNotEmpty() && it != "null" }
  }

  fun normalize(text: String): String =
    text
      .trim()
      .lowercase()
      .replace(Regex("['\"`’‘“”.,;:!?\\-–—()\\[\\]]"), "")
      .replace(Regex("\\s+"), " ")
}

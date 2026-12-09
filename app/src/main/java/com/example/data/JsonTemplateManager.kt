package com.example.data

import android.content.Context
import com.example.model.ImportedPackMeta
import com.example.model.JsonTemplateSpec
import com.example.model.LessonCategory
import com.example.model.StudyItem
import com.example.model.StudySectionIds
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.util.UUID

sealed interface JsonImportResult {
  data class Success(
    val meta: ImportedPackMeta,
    val importedCount: Int,
    val mcqCount: Int,
    val detectedSections: List<String>,
    val warnings: List<String>,
  ) : JsonImportResult

  data class Failure(
    val errors: List<String>,
  ) : JsonImportResult
}

object JsonTemplateManager {

  private const val IMPORTED_PACKS_FILE = "imported_study_packs.json"
  private const val CUSTOM_TEMPLATES_FILE = "custom_json_templates.json"

  val builtInTemplates: List<JsonTemplateSpec> =
    listOf(
      JsonTemplateSpec(
        id = "bangla_study_pack_v1",
        name = "Bangla Study Pack (Standard + MCQs)",
        description = "Official reusable template supporting term/meaning/explanation + optional mcqs array.",
        jsonContent =
          """
          {
            "templateName": "Bangla Study Pack",
            "version": 1,
            "categories": [
              {
                "id": "bagdhara",
                "name": "বাগধারা",
                "items": [
                  {
                    "id": "item_001",
                    "term": "অরণ্যে রোদন",
                    "meaning": "নিষ্ফল আবেদন",
                    "explanation": "যেখানে আবেদন করেও কোনো ফল পাওয়া যায় না।",
                    "mcqs": [
                      {
                        "question": "অরণ্যে রোদন অর্থ কী?",
                        "options": [
                          "নিষ্ফল আবেদন",
                          "অতিরিক্ত আনন্দ",
                          "বিপদের আশঙ্কা",
                          "অকারণ ভয়"
                        ],
                        "answer": 0,
                        "explanation": "অরণ্যে রোদন বলতে নিষ্ফল আবেদন বোঝায়।"
                      }
                    ]
                  }
                ]
              }
            ]
          }
          """.trimIndent(),
      ),
      JsonTemplateSpec(
        id = "terminology_proverbs_template",
        name = "Terminology & Proverbs Pack",
        description = "Multi-section template for পরিভাষা, প্রবাদ & এক কথায় প্রকাশ.",
        jsonContent =
          """
          {
            "templateName": "Exam Quick Pack",
            "version": 1,
            "categories": [
              {
                "id": "terminology",
                "name": "পরিভাষা",
                "items": [
                  {
                    "id": "term_101",
                    "term": "Jurisdiction",
                    "meaning": "এখতিয়ার, বিচার-অধিকার",
                    "explanation": "কোনো আদালত বা কর্তৃপক্ষের আইনগত ক্ষমতার সীমা।"
                  }
                ]
              },
              {
                "id": "proverbs",
                "name": "প্রবাদ",
                "items": [
                  {
                    "id": "prov_101",
                    "expression": "দশে মিলে করি কাজ",
                    "meaning": "সম্মিলিত প্রচেষ্টা",
                    "mcqs": [
                      {
                        "question": "'দশে মিলে করি কাজ' প্রবাদটির মূল ভাব কী?",
                        "options": ["সম্মিলিত প্রচেষ্টা", "একাকীত্ব", "অলসতা", "স্বার্থপরতা"],
                        "answer": 0
                      }
                    ]
                  }
                ]
              }
            ]
          }
          """.trimIndent(),
      ),
    )

  fun getAllTemplates(context: Context): List<JsonTemplateSpec> {
    val file = File(context.filesDir, CUSTOM_TEMPLATES_FILE)
    if (!file.exists()) return builtInTemplates
    return try {
      val arr = JSONArray(file.readText(Charsets.UTF_8))
      val custom =
        (0 until arr.length()).mapNotNull { i ->
          val o = arr.optJSONObject(i) ?: return@mapNotNull null
          JsonTemplateSpec(
            id = o.optString("id"),
            name = o.optString("name"),
            description = o.optString("description", "User custom template"),
            jsonContent = o.optString("jsonContent"),
            isBuiltIn = false,
          )
        }
      builtInTemplates + custom
    } catch (_: Exception) {
      builtInTemplates
    }
  }

  fun saveCustomTemplate(context: Context, name: String, jsonContent: String): Result<Unit> {
    return try {
      val root = JSONObject(jsonContent)
      if (!root.has("categories")) {
        return Result.failure(IllegalArgumentException("Template JSON must contain a 'categories' array."))
      }
      val file = File(context.filesDir, CUSTOM_TEMPLATES_FILE)
      val arr = if (file.exists()) JSONArray(file.readText(Charsets.UTF_8)) else JSONArray()
      arr.put(
        JSONObject().apply {
          put("id", "tpl_${UUID.randomUUID().toString().take(8)}")
          put("name", name.trim().ifBlank { root.optString("templateName", "Custom Template") })
          put("description", "Saved reusable JSON template")
          put("jsonContent", jsonContent.trim())
        },
      )
      file.writeText(arr.toString(2), Charsets.UTF_8)
      Result.success(Unit)
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  fun importAndPersistJson(context: Context, rawJson: String): JsonImportResult {
    val packId = "pack_${UUID.randomUUID().toString().replace("-", "").take(10)}"
    val parsed = validateAndParse(rawJson, packId = packId)
    if (parsed is ValidationOutcome.Invalid) {
      return JsonImportResult.Failure(parsed.errors)
    }
    val valid = parsed as ValidationOutcome.Valid

    val file = File(context.filesDir, IMPORTED_PACKS_FILE)
    val packsArray =
      try {
        if (file.exists()) JSONArray(file.readText(Charsets.UTF_8)) else JSONArray()
      } catch (_: Exception) {
        JSONArray()
      }

    val record =
      JSONObject().apply {
        put("packId", packId)
        put("importedAtMillis", System.currentTimeMillis())
        put("rawJson", rawJson.trim())
      }
    packsArray.put(record)
    file.writeText(packsArray.toString(), Charsets.UTF_8)

    return JsonImportResult.Success(
      meta = valid.meta,
      importedCount = valid.studyItems.count { !it.isMcqItem },
      mcqCount = valid.studyItems.count { it.isMcqItem },
      detectedSections = valid.meta.categoryNames,
      warnings = valid.warnings,
    )
  }

  fun removeImportedPack(context: Context, packId: String) {
    val file = File(context.filesDir, IMPORTED_PACKS_FILE)
    if (!file.exists()) return
    try {
      val arr = JSONArray(file.readText(Charsets.UTF_8))
      val next = JSONArray()
      for (i in 0 until arr.length()) {
        val obj = arr.optJSONObject(i) ?: continue
        if (obj.optString("packId") != packId) next.put(obj)
      }
      file.writeText(next.toString(), Charsets.UTF_8)
    } catch (_: Exception) {
    }
  }

  fun loadSavedPacks(context: Context): Pair<List<StudyItem>, List<ImportedPackMeta>> {
    val file = File(context.filesDir, IMPORTED_PACKS_FILE)
    if (!file.exists()) return emptyList<StudyItem>() to emptyList()
    return try {
      val arr = JSONArray(file.readText(Charsets.UTF_8))
      val allItems = mutableListOf<StudyItem>()
      val allMeta = mutableListOf<ImportedPackMeta>()
      for (i in 0 until arr.length()) {
        val rec = arr.optJSONObject(i) ?: continue
        val packId = rec.optString("packId", "pack_$i")
        val importedAt = rec.optLong("importedAtMillis", 0L)
        val rawJson = rec.optString("rawJson", "")
        if (rawJson.isBlank()) continue
        when (val outcome = validateAndParse(rawJson, packId = packId, importedAtMillis = importedAt)) {
          is ValidationOutcome.Valid -> {
            allItems += outcome.studyItems
            allMeta += outcome.meta
          }
          is ValidationOutcome.Invalid -> Unit
        }
      }
      allItems to allMeta
    } catch (_: Exception) {
      emptyList<StudyItem>() to emptyList()
    }
  }

  private sealed interface ValidationOutcome {
    data class Valid(
      val meta: ImportedPackMeta,
      val studyItems: List<StudyItem>,
      val warnings: List<String>,
    ) : ValidationOutcome

    data class Invalid(val errors: List<String>) : ValidationOutcome
  }

  private fun validateAndParse(
    rawJson: String,
    packId: String,
    importedAtMillis: Long = System.currentTimeMillis(),
  ): ValidationOutcome {
    val trimmed = rawJson.trim()
    if (trimmed.isEmpty()) {
      return ValidationOutcome.Invalid(listOf("JSON input is empty. Paste valid JSON or select a .json file."))
    }

    val root: JSONObject =
      try {
        JSONObject(trimmed)
      } catch (e: JSONException) {
        return ValidationOutcome.Invalid(listOf("Invalid JSON syntax: ${e.message ?: "Check braces, quotes, and commas."}"))
      }

    val errors = mutableListOf<String>()
    val warnings = mutableListOf<String>()

    val templateName = root.optString("templateName", "").trim()
    if (templateName.isEmpty()) {
      warnings += "Missing 'templateName'; using 'Imported Study Pack'."
    }
    val resolvedName = templateName.ifEmpty { "Imported Study Pack" }
    val version = root.optInt("version", 1)

    val categoriesArr = root.optJSONArray("categories")
    if (categoriesArr == null || categoriesArr.length() == 0) {
      errors += "Missing or empty 'categories' array at the top level."
      return ValidationOutcome.Invalid(errors)
    }

    val parsedItems = mutableListOf<StudyItem>()
    val detectedSections = LinkedHashSet<String>()

    for (cIdx in 0 until categoriesArr.length()) {
      val catObj = categoriesArr.optJSONObject(cIdx)
      if (catObj == null) {
        errors += "Category #${cIdx + 1} must be a JSON object."
        continue
      }

      val catId = catObj.optString("id", "").trim()
      val catName = catObj.optString("name", "").trim()
      if (catId.isEmpty() && catName.isEmpty()) {
        errors += "Category #${cIdx + 1} must define 'id' and 'name'."
        continue
      }

      val (sectionId, sectionTitle, lessonCategory) = detectSection(catId, catName)
      detectedSections += sectionTitle

      val itemsArr = catObj.optJSONArray("items")
      if (itemsArr == null || itemsArr.length() == 0) {
        errors += "Category '${catName.ifEmpty { catId }}' must contain a non-empty 'items' array."
        continue
      }

      for (iIdx in 0 until itemsArr.length()) {
        val itemObj = itemsArr.optJSONObject(iIdx)
        if (itemObj == null) {
          errors += "Item #${iIdx + 1} in '${catName.ifEmpty { catId }}' is not a valid JSON object."
          continue
        }

        val itemRawId = itemObj.optString("id", "item_${cIdx}_${iIdx + 1}").trim()
        val safeItemId = sanitizeId("${packId}_${catId.ifBlank { sectionId }}_$itemRawId")

        val prompt =
          firstNonBlank(
            itemObj,
            "term",
            "word",
            "expression",
            "proverb",
            "english",
            "question",
            "Q",
          )
        val meaning =
          extractMeaning(itemObj)

        val mcqsArr = itemObj.optJSONArray("mcqs")

        if (prompt.isNullOrBlank()) {
          errors += "Item '${itemRawId}' in '${catName.ifEmpty { catId }}' needs a prompt field ('term', 'expression', 'proverb', or 'word')."
          continue
        }
        if (meaning.isNullOrBlank() && (mcqsArr == null || mcqsArr.length() == 0)) {
          errors += "Item '${itemRawId}' must include either 'meaning' or at least one entry in 'mcqs'."
          continue
        }

        val explanation = readNullable(itemObj, "explanation")
        val alternatives =
          meaning?.split(",", "/", ";")?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()

        val parsedMcqsForItem = mutableListOf<StudyItem>()
        if (mcqsArr != null) {
          for (mIdx in 0 until mcqsArr.length()) {
            val mcqObj = mcqsArr.optJSONObject(mIdx)
            if (mcqObj == null) {
              errors += "MCQ #${mIdx + 1} on item '$itemRawId' is not a JSON object."
              continue
            }
            val qText = firstNonBlank(mcqObj, "question", "Q").orEmpty()
            if (qText.isBlank()) {
              errors += "MCQ #${mIdx + 1} on item '$itemRawId' is missing 'question'."
              continue
            }

            val optionMap = parseMcqOptions(mcqObj)
            if (optionMap.size < 2) {
              errors += "MCQ #${mIdx + 1} on item '$itemRawId' must provide at least 2 'options'."
              continue
            }

            val correctKey = resolveAnswerKey(mcqObj, optionMap)
            if (correctKey == null) {
              errors += "MCQ #${mIdx + 1} on item '$itemRawId' has an invalid or out-of-range 'answer'."
              continue
            }

            val mcqExpl = readNullable(mcqObj, "explanation") ?: explanation
            val mcqSafeId = sanitizeId("${safeItemId}_mcq_${mIdx + 1}")
            parsedMcqsForItem +=
              StudyItem(
                id = mcqSafeId,
                category = lessonCategory,
                categoryIdRaw = sanitizeId(catId.ifBlank { sectionId }),
                sectionId = sectionId,
                sectionTitle = sectionTitle,
                serial = iIdx + 1,
                hasSourceSerial = false,
                promptPrimary = qText,
                meaningPrimary = optionMap[correctKey].orEmpty(),
                meaningAlternatives = listOf(optionMap[correctKey].orEmpty()),
                explanation = mcqExpl,
                mcqOptions = optionMap,
                mcqCorrectKey = correctKey,
                isAnswerableMcq = true,
                normalizedKey = "mcq::${VocabularyAssetLoader.normalize(qText)}",
                isImported = true,
                sourcePackId = packId,
              )
          }
        }

        if (!meaning.isNullOrBlank()) {
          parsedItems +=
            StudyItem(
              id = safeItemId,
              category = lessonCategory,
              categoryIdRaw = sanitizeId(catId.ifBlank { sectionId }),
              sectionId = sectionId,
              sectionTitle = sectionTitle,
              serial = iIdx + 1,
              hasSourceSerial = false,
              promptPrimary = prompt,
              meaningPrimary = meaning,
              meaningAlternatives = alternatives.ifEmpty { listOf(meaning) },
              explanation = explanation,
              normalizedKey = "${sectionId}::${VocabularyAssetLoader.normalize(prompt)}",
              isImported = true,
              sourcePackId = packId,
              attachedMcqs = parsedMcqsForItem,
            )
        }

        parsedItems += parsedMcqsForItem
      }
    }

    if (errors.isNotEmpty()) {
      return ValidationOutcome.Invalid(errors)
    }

    if (parsedItems.isEmpty()) {
      return ValidationOutcome.Invalid(listOf("No valid study items or MCQs found in the JSON file."))
    }

    val meta =
      ImportedPackMeta(
        packId = packId,
        templateName = resolvedName,
        version = version,
        importedAtMillis = importedAtMillis,
        categoryNames = detectedSections.toList(),
        itemCount = parsedItems.count { !it.isMcqItem },
        mcqCount = parsedItems.count { it.isMcqItem },
      )
    return ValidationOutcome.Valid(meta = meta, studyItems = parsedItems, warnings = warnings)
  }

  /**
   * Automatically maps imported category IDs / Bengali names into the 4 core sidebar sections
   * or creates a new custom section if unrecognized.
   */
  fun detectSection(rawId: String, rawName: String): Triple<String, String, LessonCategory> {
    val combined = "${rawId.trim().lowercase()} ${rawName.trim().lowercase()}"
    return when {
      combined.contains("termi") ||
        combined.contains("vocab") ||
        combined.contains("পরিভাষা") ->
        Triple(StudySectionIds.TERMINOLOGY, "পরিভাষা (Terminology)", LessonCategory.ENGLISH_VOCAB)

      combined.contains("proverb") ||
        combined.contains("প্রবাদ") ->
        Triple(StudySectionIds.PROVERBS, "প্রবাদ (Proverbs)", LessonCategory.PROVERBS)

      combined.contains("one_word") ||
        combined.contains("oneword") ||
        combined.contains("one-word") ||
        combined.contains("এক কথা") ||
        combined.contains("এককথা") ->
        Triple(StudySectionIds.ONE_WORD, "এক কথায় প্রকাশ (One-word Substitution)", LessonCategory.ONE_WORD)

      combined.contains("bagdhara") ||
        combined.contains("bag_mcq") ||
        combined.contains("idiom") ||
        combined.contains("বাগধারা") ->
        Triple(StudySectionIds.BAGDHARA, "বাগধারা (Idioms)", LessonCategory.BAGDHARA)

      else -> {
        val secId = sanitizeId(rawId.ifBlank { rawName })
        val title = rawName.ifBlank { rawId }
        Triple(secId, title, LessonCategory.ENGLISH_VOCAB)
      }
    }
  }

  private fun parseMcqOptions(mcqObj: JSONObject): Map<String, String> {
    val result = LinkedHashMap<String, String>()
    val arr = mcqObj.optJSONArray("options")
    if (arr != null) {
      val labels = listOf("A", "B", "C", "D", "E", "F")
      for (i in 0 until arr.length().coerceAtMost(labels.size)) {
        val text = arr.optString(i, "").trim()
        if (text.isNotEmpty() && text != "null") {
          result[labels[i]] = text
        }
      }
      return result
    }

    val obj = mcqObj.optJSONObject("options") ?: mcqObj.optJSONObject("option")
    if (obj != null) {
      for (key in obj.keys().asSequence().toList().sorted()) {
        val text = readNullable(obj, key)
        if (!text.isNullOrBlank()) {
          result[key] = text
        }
      }
    }
    return result
  }

  private fun resolveAnswerKey(mcqObj: JSONObject, optionMap: Map<String, String>): String? {
    if (!mcqObj.has("answer") || mcqObj.isNull("answer")) return null
    val raw = mcqObj.get("answer")
    val keys = optionMap.keys.toList()
    return when (raw) {
      is Number -> keys.getOrNull(raw.toInt())
      is String -> {
        val trimmed = raw.trim()
        val idx = trimmed.toIntOrNull()
        when {
          idx != null -> keys.getOrNull(idx)
          optionMap.containsKey(trimmed.uppercase()) -> trimmed.uppercase()
          optionMap.containsKey(trimmed) -> trimmed
          else -> null
        }
      }
      else -> null
    }
  }

  private fun extractMeaning(obj: JSONObject): String? {
    val direct = firstNonBlank(obj, "meaning", "bangla", "answer_text", "word_answer")
    if (!direct.isNullOrBlank()) return direct
    val arr = obj.optJSONArray("meanings") ?: obj.optJSONArray("words")
    if (arr != null && arr.length() > 0) {
      val items = (0 until arr.length()).mapNotNull { arr.optString(it).trim().takeIf { s -> s.isNotEmpty() } }
      if (items.isNotEmpty()) return items.joinToString(", ")
    }
    return null
  }

  private fun firstNonBlank(obj: JSONObject, vararg keys: String): String? {
    for (k in keys) {
      val v = readNullable(obj, k)
      if (!v.isNullOrBlank()) return v
    }
    return null
  }

  private fun readNullable(obj: JSONObject, key: String): String? {
    if (!obj.has(key) || obj.isNull(key)) return null
    val raw = obj.optString(key, "").trim()
    return raw.takeIf { it.isNotEmpty() && it != "null" }
  }

  private fun sanitizeId(raw: String): String =
    raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120).ifBlank { "custom_id" }
}

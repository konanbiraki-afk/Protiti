package com.example.data

import android.content.Context
import com.example.model.ItemProgress
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Local JSON cache for per-user item progress so progress survives restarts and offline refreshes
 * immediately while staying synchronized with Cloud Firestore.
 */
object LocalProgressStore {

  private fun fileFor(context: Context, userId: String): File {
    val safeUid = userId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(80)
    return File(context.filesDir, "local_progress_$safeUid.json")
  }

  fun loadProgress(context: Context, userId: String): Map<String, ItemProgress> {
    val file = fileFor(context, userId)
    if (!file.exists()) return emptyMap()
    return try {
      val arr = JSONArray(file.readText(Charsets.UTF_8))
      val result = LinkedHashMap<String, ItemProgress>(arr.length())
      for (i in 0 until arr.length()) {
        val o = arr.optJSONObject(i) ?: continue
        val id = o.optString("id", "").trim()
        if (id.isEmpty()) continue
        result[id] =
          ItemProgress(
            id = id,
            categoryId = o.optString("categoryId", "ENGLISH_VOCAB"),
            serial = o.optLong("serial", 0L),
            easeFactor = o.optDouble("easeFactor", 2.5),
            intervalDays = o.optLong("intervalDays", 0L),
            repetitions = o.optLong("repetitions", 0L),
            lapses = o.optLong("lapses", 0L),
            dueEpochDay = o.optLong("dueEpochDay", 0L),
            lastReviewedEpochDay = o.optLong("lastReviewedEpochDay", 0L),
            correctCount = o.optLong("correctCount", 0L),
            wrongCount = o.optLong("wrongCount", 0L),
            activeMistake = o.optBoolean("activeMistake", false),
            lastAttemptToken = o.optString("lastAttemptToken", ""),
          )
      }
      result
    } catch (_: Exception) {
      emptyMap()
    }
  }

  fun saveProgress(context: Context, userId: String, map: Map<String, ItemProgress>) {
    try {
      val arr = JSONArray()
      map.values.forEach { p ->
        arr.put(
          JSONObject().apply {
            put("id", p.id)
            put("categoryId", p.categoryId)
            put("serial", p.serial)
            put("easeFactor", p.easeFactor)
            put("intervalDays", p.intervalDays)
            put("repetitions", p.repetitions)
            put("lapses", p.lapses)
            put("dueEpochDay", p.dueEpochDay)
            put("lastReviewedEpochDay", p.lastReviewedEpochDay)
            put("correctCount", p.correctCount)
            put("wrongCount", p.wrongCount)
            put("activeMistake", p.activeMistake)
            put("lastAttemptToken", p.lastAttemptToken)
          },
        )
      }
      fileFor(context, userId).writeText(arr.toString(), Charsets.UTF_8)
    } catch (_: Exception) {
    }
  }
}

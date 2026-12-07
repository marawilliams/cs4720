package edu.virginia.cs4720.dijo.data.repositories

import android.content.Context
import edu.virginia.cs4720.dijo.LogUiState
import org.json.JSONArray
import org.json.JSONObject

class JournalDraftRepository(
    context: Context,
    userId: String
) {

    private val prefs = context.getSharedPreferences(
        "dijo_journal_drafts_$userId",
        Context.MODE_PRIVATE
    )

    fun saveDraft(
        dateId: String,
        state: LogUiState,
        manualSteps: Boolean,
        manualOutsideTime: Boolean,
        expectedUpdatedAt: Long? = null
    ) {

        val json = JSONObject().apply {
            put("emotions", JSONArray(
                state.selectedEmotions.toList()
            ))
            put("stress", state.stress)
            put("sleepHours", state.sleepHours.toDouble())
            put("steps", state.steps)
            put("outsideMinutes", state.outsideMinutes)
            put("journalText", state.journalText)
            put("weather", state.weather)
            put("manualWeather", state.manualWeather)
            put("expectedUpdatedAt", expectedUpdatedAt ?: JSONObject.NULL)
            put("manualSteps", manualSteps)
            put("manualOutsideTime", manualOutsideTime)
        }

        prefs.edit()
            .putString(dateId, json.toString())
            .apply()
    }

    fun loadDraft(dateId: String): JSONObject? {

        val saved = prefs.getString(dateId, null)
            ?: return null

        return try {
            JSONObject(saved)
        } catch (_: Exception) {
            null
        }
    }

    fun clearDraft(dateId: String) {
        prefs.edit()
            .remove(dateId)
            .apply()
    }
}
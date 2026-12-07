package edu.virginia.cs4720.dijo.data.models

data class DailyEntry(
    val dateId: String = "", // Format YYYY-MM-DD
    val emotions: List<String> = emptyList(),
    val stress: Int = 5, // 1 to 10
    val sleepHours: Float = 8.0f,
    val steps: Int = 0,
    val outsideMinutes: Int = 0,
    val journalText: String = "",
    val weather: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val manualSteps: Boolean = false,
    val manualOutsideTime: Boolean = false,
    val manualWeather: Boolean = false
)

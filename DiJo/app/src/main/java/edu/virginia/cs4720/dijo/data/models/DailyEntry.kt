package edu.virginia.cs4720.dijo.data.models

data class DailyEntry(
    val dateId: String = "", // Format YYYY-MM-DD
    val emotions: List<String> = emptyList(),
    val stress: Int = 5, // 1 to 10
    val sleepHours: Float = 8.0f,
    val steps: Int = 5000,
    val outsideMinutes: Int = 0,
    val journalText: String = "",
    val weather: String = "Sunny, 58°F",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    // Firestore needs a public no-arg constructor or default values for deserialization
    constructor() : this("", emptyList(), 5, 8.0f, 5000, 120, "", "Sunny, 58°F", System.currentTimeMillis(), System.currentTimeMillis())
}

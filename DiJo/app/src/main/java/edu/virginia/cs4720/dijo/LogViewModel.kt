package edu.virginia.cs4720.dijo

import android.content.Context
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import edu.virginia.cs4720.dijo.data.models.DailyEntry
import edu.virginia.cs4720.dijo.data.repositories.DailyEntryRepository
import edu.virginia.cs4720.dijo.data.repositories.LiveSensorManager
import edu.virginia.cs4720.dijo.data.repositories.LocationTracker
import edu.virginia.cs4720.dijo.data.repositories.WeatherRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

data class EmotionCategory(
    val title: String,
    val energy: String,
    val pleasantness: String,
    val emotions: List<String>,
    val paleBackgroundColor: androidx.compose.ui.graphics.Color
)

val defaultEmotionCategories = listOf(
    EmotionCategory(
        "High Energy / Pleasant", "High", "Pleasant",
        listOf("Happy", "Excited", "Inspired", "Motivated", "Confident", "Curious", "Hopeful", "Enthusiastic"),
        androidx.compose.ui.graphics.Color(0xFFFFF9C4)
    ),
    EmotionCategory(
        "High Energy / Unpleasant", "High", "Unpleasant",
        listOf("Anxious", "Frustrated", "Angry", "Overwhelmed", "Nervous", "Irritated", "Restless"),
        androidx.compose.ui.graphics.Color(0xFFFFEBEE)
    ),
    EmotionCategory(
        "Low Energy / Pleasant", "Low", "Pleasant",
        listOf("Calm", "Relaxed", "Peaceful", "Content", "Grateful", "Supported", "Satisfied", "Comfortable"),
        androidx.compose.ui.graphics.Color(0xFFE8F5E9)
    ),
    EmotionCategory(
        "Low Energy / Unpleasant", "Low", "Unpleasant",
        listOf("Sad", "Tired", "Lonely", "Drained", "Bored", "Disappointed", "Discouraged", "Numb"),
        androidx.compose.ui.graphics.Color(0xFFE3F2FD)
    )
)

data class LogUiState(
    val selectedEmotions: Set<String> = emptySet(),
    val stress: Int = 5,
    val sleepHours: Float = 8.0f,
    val steps: Int = 5000,
    val outsideMinutes: Int = 0,
    val journalText: String = "",
    val weather: String = "Sunny, 58°F",
    val showManualOutsideSlider: Boolean = false,
    val showManualWeatherField: Boolean = false
)

class LogViewModel(
    application: Application,
    private val repository: DailyEntryRepository = DailyEntryRepository()
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(LogUiState())
    val uiState: StateFlow<LogUiState> = _uiState.asStateFlow()

    init {
        LiveSensorManager.init(application)
        val todayId = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        viewModelScope.launch {
            try {
                val weather = WeatherRepository.fetchWeather()
                val existing = repository.getEntry(todayId)
                
                // Check if location can be accessed (permission / availability)
                val loc = LocationTracker.getCurrentLocation(application)
                val showManual = (loc == null)

                _uiState.update {
                    it.copy(
                        weather = weather,
                        showManualWeatherField = false,
                        showManualOutsideSlider = showManual,
                        selectedEmotions = existing?.emotions?.toSet() ?: emptySet(),
                        stress = existing?.stress ?: 5,
                        sleepHours = existing?.sleepHours ?: 8.0f,
                        journalText = existing?.journalText ?: ""
                    )
                }
            } catch (_: Exception) {
                _uiState.update { it.copy(showManualWeatherField = true, showManualOutsideSlider = true) }
            }
        }

        viewModelScope.launch {
            LiveSensorManager.steps.collect { s ->
                _uiState.update { it.copy(steps = s) }
                autoSave()
            }
        }

        viewModelScope.launch {
            LiveSensorManager.outsideMinutes.collect { m ->
                _uiState.update { it.copy(outsideMinutes = m) }
                autoSave()
            }
        }
    }

    private fun autoSave() {
        val state = _uiState.value
        val todayId = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val entry = DailyEntry(
            dateId = todayId,
            emotions = state.selectedEmotions.toList(),
            stress = state.stress,
            sleepHours = state.sleepHours,
            steps = state.steps,
            outsideMinutes = state.outsideMinutes,
            journalText = state.journalText,
            weather = state.weather
        )
        viewModelScope.launch {
            try {
                repository.saveEntry(entry)
            } catch (_: Exception) {}
        }
    }

    fun startStepCounter(context: Context) {}

    fun toggleEmotion(emotion: String) {
        _uiState.update { state ->
            val updated = if (state.selectedEmotions.contains(emotion)) {
                state.selectedEmotions - emotion
            } else {
                state.selectedEmotions + emotion
            }
            state.copy(selectedEmotions = updated)
        }
        autoSave()
    }

    fun onStressChange(stress: Int) {
        _uiState.update { it.copy(stress = stress.coerceIn(1, 10)) }
        autoSave()
    }

    fun onSleepHoursChange(sleep: Float) {
        _uiState.update { it.copy(sleepHours = sleep.coerceIn(0f, 24f)) }
        autoSave()
    }

    fun onStepsChange(steps: Int) {
        LiveSensorManager.setSteps(steps)
        _uiState.update { it.copy(steps = steps.coerceAtLeast(0)) }
        autoSave()
    }

    fun onOutsideMinutesChange(minutes: Int) {
        LiveSensorManager.setOutsideMinutes(minutes)
        _uiState.update { it.copy(outsideMinutes = minutes.coerceAtLeast(0)) }
        autoSave()
    }

    fun onJournalTextChange(text: String) {
        _uiState.update { it.copy(journalText = text) }
        autoSave()
    }

    fun onWeatherChange(weather: String) {
        _uiState.update { it.copy(weather = weather) }
        autoSave()
    }
}

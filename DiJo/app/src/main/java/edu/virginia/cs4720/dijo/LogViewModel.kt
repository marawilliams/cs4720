package edu.virginia.cs4720.dijo

import android.content.Context
import edu.virginia.cs4720.dijo.data.repositories.LocationTracker
import edu.virginia.cs4720.dijo.data.repositories.WeatherRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.CancellationException
import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import edu.virginia.cs4720.dijo.data.models.DailyEntry
import edu.virginia.cs4720.dijo.data.repositories.DailyEntryRepository
import edu.virginia.cs4720.dijo.data.repositories.LiveSensorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*
import com.google.firebase.auth.FirebaseAuth
import edu.virginia.cs4720.dijo.data.repositories.JournalDraftRepository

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
    val steps: Int = 0,
    val outsideMinutes: Int = 0,
    val journalText: String = "",
    val weather: String = "",
    val showManualOutsideSlider: Boolean = false,
    val showManualWeatherField: Boolean = false,
    val isLoading: Boolean = true,
    val isSaving: Boolean = false,
    val saveError: String? = null,
    val hasUnsavedChanges: Boolean = false,
    val loadError: String? = null,
    val manualSteps: Boolean = false,
    val manualOutsideTime: Boolean = false,
    val manualWeather: Boolean = false,
    val weatherLoading: Boolean = false,
    val weatherError: String? = null,
    val dateId: String = "",
    val dayChanged: Boolean = false
)

class LogViewModel @JvmOverloads constructor(
    application: Application,
    private val repository: DailyEntryRepository = DailyEntryRepository()
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(LogUiState())
    val uiState: StateFlow<LogUiState> = _uiState.asStateFlow()

    private fun currentDay() = SimpleDateFormat(
        "yyyy-MM-dd",
        Locale.US
    ).format(Date())
    private var todayId = currentDay()

    private var entryCreatedAt = System.currentTimeMillis()

    private var draftRevision = 0L
    private var expectedUpdatedAt: Long? = null
    private var weatherJob: Job? = null


    private val draftRepository = JournalDraftRepository (
        context = application,
        userId = FirebaseAuth.getInstance().currentUser?.uid
            ?:error ("User not authenticated")
    )

    init {
        loadEntry()
        viewModelScope.launch {
            while (true) {
                _uiState.update { it.copy(dayChanged = todayId != currentDay()) }
                kotlinx.coroutines.delay(1000)
            }
        }
        viewModelScope.launch {
            combine(LiveSensorManager.steps, LiveSensorManager.stepTrackingAvailable) { _, _ -> Unit }
                .collect { refreshAutomaticMeasurements() }
        }
        viewModelScope.launch {
            combine(LiveSensorManager.outsideMinutes, LiveSensorManager.outsideTrackingAvailable) { _, _ -> Unit }
                .collect { refreshAutomaticMeasurements() }
        }
    }

    private fun refreshAutomaticMeasurements() {
        if (todayId != currentDay()) return
        updateDraft { state ->
            state.copy(
                steps = if (!state.manualSteps && LiveSensorManager.stepsDate == todayId && LiveSensorManager.stepTrackingAvailable.value)
                    LiveSensorManager.steps.value else state.steps,
                outsideMinutes = if (!state.manualOutsideTime && LiveSensorManager.outsideDate == todayId && LiveSensorManager.outsideTrackingAvailable.value)
                    LiveSensorManager.outsideMinutes.value else state.outsideMinutes
            )
        }
    }

    fun openToday() {
        if (_uiState.value.isSaving || _uiState.value.isLoading || todayId == currentDay()) return
        weatherJob?.cancel()
        todayId = currentDay()
        _uiState.value = LogUiState(dateId = todayId)
        loadEntry()
    }

    fun loadEntry() {
        viewModelScope.launch{

            _uiState.update {
                it.copy(
                    isLoading = true,
                    dateId = todayId,
                    loadError = null
                )
            }

            try {
                val existing = repository.getEntry(todayId)
                expectedUpdatedAt = existing?.updatedAt

                entryCreatedAt = existing?.createdAt
                    ?: System.currentTimeMillis()

                _uiState.update {
                    it.copy(
                        selectedEmotions =
                            existing?.emotions?.toSet() ?: emptySet(),

                        stress = existing?.stress ?: 5,
                        sleepHours = existing?.sleepHours ?: 8f,
                        journalText = existing?.journalText ?: "",
                        steps = existing?.steps ?: 0,
                        outsideMinutes = existing?.outsideMinutes ?: 0,
                        weather = existing?.weather ?: "",
                        manualSteps = existing?.manualSteps ?: false,
                        manualOutsideTime = existing?.manualOutsideTime ?: false,
                        manualWeather = existing?.manualWeather ?: false,
                        showManualOutsideSlider = true,
                        showManualWeatherField = true,
                        isLoading = false,
                        hasUnsavedChanges = false,
                        loadError = null
                    )
                }
                restoreLocalDraft()
                refreshAutomaticMeasurements()
                ensureWeather()
            } catch (e: kotlinx.coroutines.CancellationException){
                throw e
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        loadError = "Unable to load journal. Please try again later."
                    )
                }
            }
        }
    }

    private fun restoreLocalDraft() {

        val draft = draftRepository.loadDraft(todayId)
            ?: return

        if (draft.has("expectedUpdatedAt")) {
            expectedUpdatedAt = if (draft.isNull("expectedUpdatedAt")) null else draft.getLong("expectedUpdatedAt")
        }
        val emotionsArray = draft.optJSONArray("emotions")

        val emotions = mutableSetOf<String>()

        if (emotionsArray != null) {
            for(i in 0 until emotionsArray.length()) {
                emotions.add(emotionsArray.getString(i))
            }
        }


        draftRevision++

        _uiState.update { state ->
            state.copy (
                selectedEmotions = emotions,
                manualSteps = draft.optBoolean("manualSteps", false),
                manualOutsideTime = draft.optBoolean("manualOutsideTime", false),
                manualWeather = draft.optBoolean("manualWeather", false),

                stress = draft.optInt(
                    "stress",
                    state.stress
                ),

                sleepHours = draft.optDouble(
                    "sleepHours",
                    state.sleepHours.toDouble()
                ).toFloat(),

                steps = draft.optInt(
                    "steps",
                    state.steps
                ),

                outsideMinutes = draft.optInt(
                    "outsideMinutes",
                    state.outsideMinutes
                ),

                journalText = draft.optString(
                    "journalText",
                    state.journalText
                ),

                weather = draft.optString(
                    "weather",
                    state.weather
                ),

                hasUnsavedChanges = true
            )
        }
    }

    private fun updateDraft(
        transform: (LogUiState) -> LogUiState
    ) {
        if (_uiState.value.isLoading || _uiState.value.loadError != null) return

        val current = _uiState.value
        val updated = transform(current)

        if (updated == current ) return

        draftRevision++

        _uiState.value = updated.copy(
            hasUnsavedChanges = true
        )

        draftRepository.saveDraft(
            dateId = todayId,
            state = _uiState.value,
            manualSteps = _uiState.value.manualSteps,
            manualOutsideTime = _uiState.value.manualOutsideTime,
            expectedUpdatedAt = expectedUpdatedAt
        )
    }

    fun acceptLatestVersionForDraft() {
        if (_uiState.value.isSaving) return
        viewModelScope.launch {
            try {
                expectedUpdatedAt = repository.getEntry(todayId)?.updatedAt
                val state = _uiState.value
                draftRepository.saveDraft(todayId, state, state.manualSteps, state.manualOutsideTime, expectedUpdatedAt)
                _uiState.update { it.copy(saveError = null) }
            } catch (e: CancellationException) { throw e } catch (e: Exception) {
                _uiState.update { it.copy(saveError = "Unable to check latest entry. Draft retained.") }
            }
        }
    }

    fun saveEntry() {
        val state = _uiState.value

        if (state.isLoading || state.isSaving || state.loadError != null || !state.hasUnsavedChanges) return

        val revisionBeingSaved = draftRevision

        val entry = DailyEntry(
            dateId = todayId,
            emotions = state.selectedEmotions.toList(),
            stress = state.stress,
            sleepHours = state.sleepHours,
            steps = state.steps,
            outsideMinutes = state.outsideMinutes,
            journalText = state.journalText,
            weather = state.weather,
            createdAt = entryCreatedAt,
            updatedAt = System.currentTimeMillis(),
            manualSteps = state.manualSteps,
            manualOutsideTime = state.manualOutsideTime,
            manualWeather = state.manualWeather
        )

        _uiState.update {
            it.copy (
                isSaving = true,
                saveError = null
            )
        }

        viewModelScope.launch {

            val result = repository.saveEntry(entry, expectedUpdatedAt)

            result.fold(
                onSuccess = {
                    expectedUpdatedAt = entry.updatedAt
                    val hasNewerChanges = draftRevision != revisionBeingSaved

                    if (!hasNewerChanges) {
                        draftRepository.clearDraft(todayId)
                    } else {
                        val latest = _uiState.value
                        draftRepository.saveDraft(todayId, latest, latest.manualSteps, latest.manualOutsideTime, expectedUpdatedAt)
                    }

                    _uiState.update{
                        it.copy(
                            isSaving = false,
                            hasUnsavedChanges = hasNewerChanges,
                            saveError = null
                        )
                    }
                },
                onFailure = { error ->

                    if (error is kotlinx.coroutines.CancellationException){
                        throw error
                    }

                    _uiState.update {
                        it.copy(
                            isSaving = false,
                            hasUnsavedChanges = true,
                            saveError = error.localizedMessage
                                ?: "Your entry could not be saved"
                        )
                    }
                }
            )
        }
    }

    fun startStepCounter(context: Context) {
        LiveSensorManager.restartStepTracking()
    }

    fun useAutomaticSteps() {
        if (todayId != currentDay() || LiveSensorManager.stepsDate != todayId) return
        if (!LiveSensorManager.stepTrackingAvailable.value) return
        updateDraft { it.copy(manualSteps = false, steps = LiveSensorManager.steps.value) }
    }

    fun useAutomaticOutsideTime() {
        if (todayId != currentDay() || LiveSensorManager.outsideDate != todayId) return
        if (!LiveSensorManager.outsideTrackingAvailable.value) return
        updateDraft { it.copy(manualOutsideTime = false, outsideMinutes = LiveSensorManager.outsideMinutes.value) }
    }

    fun toggleEmotion(emotion: String) {
        updateDraft { state ->
            val updated = if (state.selectedEmotions.contains(emotion)) {
                state.selectedEmotions - emotion
            } else {
                state.selectedEmotions + emotion
            }
            state.copy(selectedEmotions = updated)
        }
    }

    fun onStressChange(stress: Int) {
        updateDraft { it.copy(stress = stress.coerceIn(1, 10)) }
    }

    fun onSleepHoursChange(sleep: Float) {
        updateDraft { it.copy(sleepHours = sleep.coerceIn(0f, 24f)) }
    }

    fun onStepsChange(steps: Int) {
        updateDraft { it.copy(steps = steps.coerceAtLeast(0), manualSteps = true) }
    }

    fun onOutsideMinutesChange(minutes: Int) {
        updateDraft { it.copy(outsideMinutes = minutes.coerceIn(0, 1440), manualOutsideTime = true) }
    }

    fun onJournalTextChange(text: String) {
        updateDraft { it.copy(journalText = text.take(20000)) }
    }

    fun ensureWeather() {
        val state = _uiState.value
        if (!state.manualWeather && state.weather.isBlank() && !state.weatherLoading) {
            refreshWeather()
        }
    }

    fun editWeather() {
        weatherJob?.cancel()
        _uiState.update { it.copy(weatherLoading = false, weatherError = null) }
        updateDraft { it.copy(manualWeather = true) }
    }

    fun refreshWeather() {
        val state = _uiState.value
        if (todayId != currentDay() || state.isLoading || state.loadError != null || state.weatherLoading) return
        val context = getApplication<Application>()
        if (!LocationTracker.hasLocationPermission(context)) {
            _uiState.update { it.copy(weatherError = "Location permission is needed for automatic weather.") }
            return
        }
        weatherJob?.cancel()
        _uiState.update { it.copy(weatherLoading = true, weatherError = null) }
        weatherJob = viewModelScope.launch {
            try {
                val location = LocationTracker.getCurrentLocation(context)
                    ?: error("Location unavailable. Try again or enter weather manually.")
                val weather = WeatherRepository.fetchWeather(location.latitude, location.longitude)
                updateDraft { it.copy(weather = weather, manualWeather = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(weatherError = "Unable to retrieve local weather. Try again or enter it manually.") }
            } finally {
                _uiState.update { it.copy(weatherLoading = false) }
            }
        }
    }

    fun onWeatherChange(weather: String) {
        weatherJob?.cancel()
        _uiState.update { it.copy(weatherLoading = false) }
        updateDraft { it.copy(weather = weather.take(200), manualWeather = true) }
    }
}

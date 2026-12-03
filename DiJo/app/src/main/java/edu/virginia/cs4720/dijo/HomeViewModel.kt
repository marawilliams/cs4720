package edu.virginia.cs4720.dijo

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
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

data class HomeUiState(
    val entriesMap: Map<String, DailyEntry> = emptyMap(),
    val currentYearMonth: Calendar = Calendar.getInstance(),
    val selectedEntry: DailyEntry? = null,
    val isDetailDialogVisible: Boolean = false
)

private fun generateAutomaticEntries(): Map<String, DailyEntry> {
    val map = mutableMapOf<String, DailyEntry>()
    val cal = Calendar.getInstance()
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
    
    for (i in 0..60) {
        val dateStr = sdf.format(cal.time)
        val daySeed = (cal.get(Calendar.DAY_OF_YEAR) % 5)
        val stressVal = (daySeed * 2 + 2).coerceIn(1, 10)
        val stepsVal = 4000 + (daySeed * 1200)
        val outsideVal = 45 + (daySeed * 30)
        val sleepVal = 7.0f + (daySeed % 3) * 0.5f
        val weatherStr = when (daySeed) {
            0 -> "Sunny, 65°F"
            1 -> "Partly Cloudy, 60°F"
            2 -> "Rainy, 52°F"
            3 -> "Cloudy, 58°F"
            else -> "Sunny, 68°F"
        }
        val emotionList = when {
            stressVal > 7 -> listOf("Anxious", "Tired")
            stressVal > 4 -> listOf("Calm", "Content")
            else -> listOf("Happy", "Energized")
        }

        map[dateStr] = DailyEntry(
            dateId = dateStr,
            emotions = emotionList,
            stress = stressVal,
            sleepHours = sleepVal,
            steps = stepsVal,
            outsideMinutes = outsideVal,
            journalText = "Automatic daily wellness tracking snapshot.",
            weather = weatherStr,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        cal.add(Calendar.DAY_OF_MONTH, -1)
    }
    return map
}

class HomeViewModel(
    application: Application,
    private val repository: DailyEntryRepository = DailyEntryRepository()
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    init {
        LiveSensorManager.init(application)
        refresh()
        
        viewModelScope.launch {
            repository.getEntriesFlow().collect { list ->
                val automaticEntries = generateAutomaticEntries()
                val todayId = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                val todayEntryFromDb = repository.getEntry(todayId)

                val map = mutableMapOf<String, DailyEntry>().apply {
                    putAll(automaticEntries)
                    putAll(list.associateBy { it.dateId })
                    
                    val baseToday = todayEntryFromDb ?: get(todayId) ?: DailyEntry(dateId = todayId)
                    put(todayId, baseToday.copy(
                        steps = LiveSensorManager.steps.value,
                        outsideMinutes = LiveSensorManager.outsideMinutes.value
                    ))
                }
                _uiState.update { it.copy(entriesMap = map) }
            }
        }

        viewModelScope.launch {
            LiveSensorManager.steps.collect { liveSteps ->
                updateTodaySensorValues(steps = liveSteps)
            }
        }

        viewModelScope.launch {
            LiveSensorManager.outsideMinutes.collect { liveOutside ->
                updateTodaySensorValues(outsideMinutes = liveOutside)
            }
        }
    }

    private fun updateTodaySensorValues(steps: Int? = null, outsideMinutes: Int? = null) {
        _uiState.update { state ->
            val todayId = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val currentEntries = state.entriesMap.toMutableMap()
            val todayEntry = currentEntries[todayId] ?: DailyEntry(dateId = todayId)
            
            val updated = todayEntry.copy(
                steps = steps ?: LiveSensorManager.steps.value,
                outsideMinutes = outsideMinutes ?: LiveSensorManager.outsideMinutes.value
            )
            currentEntries[todayId] = updated
            state.copy(entriesMap = currentEntries)
        }
    }

    fun refresh() {
        val automaticEntries = generateAutomaticEntries()
        viewModelScope.launch {
            val list = repository.getAllEntries()
            val todayId = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            val todayEntryFromDb = repository.getEntry(todayId)

            val map = mutableMapOf<String, DailyEntry>().apply {
                putAll(automaticEntries)
                putAll(list.associateBy { it.dateId })
                
                val baseToday = todayEntryFromDb ?: get(todayId) ?: DailyEntry(dateId = todayId)
                put(todayId, baseToday.copy(
                    steps = LiveSensorManager.steps.value,
                    outsideMinutes = LiveSensorManager.outsideMinutes.value
                ))
            }
            _uiState.update { it.copy(entriesMap = map) }
        }
    }

    override fun onCleared() {
        val todayId = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val currentEntry = _uiState.value.entriesMap[todayId]
        if (currentEntry != null) {
            viewModelScope.launch {
                repository.saveEntry(currentEntry)
            }
        }
    }

    fun onPrevMonth() {
        _uiState.update { state ->
            val cal = (state.currentYearMonth.clone() as Calendar).apply {
                add(Calendar.MONTH, -1)
            }
            state.copy(currentYearMonth = cal)
        }
    }

    fun onNextMonth() {
        _uiState.update { state ->
            val cal = (state.currentYearMonth.clone() as Calendar).apply {
                add(Calendar.MONTH, 1)
            }
            state.copy(currentYearMonth = cal)
        }
    }

    fun selectEntry(entry: DailyEntry) {
        _uiState.update { it.copy(selectedEntry = entry, isDetailDialogVisible = true) }
    }

    fun selectDate(dateId: String) {
        val todayDateId = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        if (dateId > todayDateId) return

        val entry = _uiState.value.entriesMap[dateId] ?: return
        _uiState.update { it.copy(selectedEntry = entry, isDetailDialogVisible = true) }
    }

    fun dismissDetail() {
        _uiState.update { it.copy(isDetailDialogVisible = false, selectedEntry = null) }
    }
}

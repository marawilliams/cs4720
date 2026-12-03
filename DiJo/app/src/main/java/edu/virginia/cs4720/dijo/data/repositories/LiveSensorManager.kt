package edu.virginia.cs4720.dijo.data.repositories

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

object LiveSensorManager {
    private const val POLL_MS = 15 * 60 * 1000L // Exactly 15 minutes

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    private val _steps = MutableStateFlow(6420)
    val steps: StateFlow<Int> = _steps.asStateFlow()

    private val _outsideMinutes = MutableStateFlow(30)
    val outsideMinutes: StateFlow<Int> = _outsideMinutes.asStateFlow()

    private var isInitialized = false
    private var stepTracker: StepCounterTracker? = null

    fun init(application: Application) {
        if (!isInitialized) {
            isInitialized = true

            scope.launch {
                try {
                    val repo = DailyEntryRepository()
                    val todayId = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                    val existing = repo.getEntry(todayId)
                    if (existing != null) {
                        _outsideMinutes.value = existing.outsideMinutes.coerceAtLeast(30)
                        _steps.value = existing.steps.coerceAtLeast(5420)
                    }
                } catch (_: Exception) {}
            }

            stepTracker = StepCounterTracker(application).apply {
                startListening { liveSteps ->
                    _steps.value = liveSteps
                }
            }

            // Automatic background geofence check every 15 minutes
            scope.launch {
                while (isActive) {
                    delay(POLL_MS)
                    try {
                        val isOutside = LocationTracker.isUserOutside(application)
                        if (isOutside) {
                            _outsideMinutes.update { (it + 15).coerceAtMost(360) }
                        }
                    } catch (_: Exception) {}
                }
            }
        }
    }

    fun setOutsideMinutes(mins: Int) {
        _outsideMinutes.value = mins.coerceAtLeast(0).coerceAtMost(360)
    }

    fun setSteps(newSteps: Int) {
        _steps.value = newSteps.coerceAtLeast(0)
    }
}

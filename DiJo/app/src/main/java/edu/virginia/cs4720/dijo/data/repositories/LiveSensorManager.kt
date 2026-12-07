
package edu.virginia.cs4720.dijo.data.repositories

import android.app.Application
import android.Manifest
import android.os.Build
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import android.content.Context
import android.os.SystemClock
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object LiveSensorManager {

    private const val POLL_MS = 60_000L

    private val scope = CoroutineScope(
        Dispatchers.Main.immediate + SupervisorJob()
    )

    private val _steps = MutableStateFlow(0)

    val steps: StateFlow<Int> =
        _steps.asStateFlow()

    private val _outsideMinutes =
        MutableStateFlow(0)

    val outsideMinutes: StateFlow<Int> =
        _outsideMinutes.asStateFlow()

    private val _stepTrackingAvailable =
        MutableStateFlow(false)

    val stepTrackingAvailable: StateFlow<Boolean> =
        _stepTrackingAvailable.asStateFlow()

    private val _outsideTrackingAvailable = MutableStateFlow(false)
    val outsideTrackingAvailable = _outsideTrackingAvailable.asStateFlow()
    private var appContext: Context? = null

    fun refreshLocationAvailability(context: Context) {
        _outsideTrackingAvailable.value = isRunning &&
                LocationTracker.hasFinePermission(context) &&
                HomeBaseManager.isHomeBaseSet(context)
    }

    private var stepTracker: StepCounterTracker? = null

    private var locationJob: Job? = null

    private var activeUid: String? = null

    private var isRunning = false
    var stepsDate: String = ""
        private set
    var outsideDate: String = ""
        private set

    private fun todayId(): String =
        SimpleDateFormat(
            "yyyy-MM-dd",
            Locale.US
        ).format(Date())

    fun init(application: Application) {

        val uid =
            FirebaseAuth.getInstance().currentUser?.uid
                ?: return

        if (activeUid != uid) {

            stop()

            activeUid = uid

            stepTracker =
                StepCounterTracker(application, uid)
        }

        if (isRunning) return

        appContext = application.applicationContext
        isRunning = true

        stepsDate = todayId()
        _steps.value =
            stepTracker?.getSavedSteps() ?: 0

        restartStepTracking()

        val prefs = application.getSharedPreferences(
            "dijo_away_time_$uid",
            Context.MODE_PRIVATE
        )

        locationJob = scope.launch {

            var currentDate = todayId()

            var accumulatedMs =
                prefs.getLong(
                    "away_$currentDate",
                    0L
                )

            outsideDate = currentDate
            _outsideMinutes.value =
                (accumulatedMs / 60_000L).toInt()

            refreshLocationAvailability(application)

            var previousOutside: Boolean? = null

            var previousTime: Long? = null

            var previousHome: Pair<Double, Double>? = null

            var previousRadius: Float? = null

            while (isActive) {

                if (
                    FirebaseAuth.getInstance()
                        .currentUser?.uid != uid
                ) break

                refreshLocationAvailability(application)
                val newDate = todayId()

                if (newDate != currentDate) {

                    currentDate = newDate
                    outsideDate = newDate

                    accumulatedMs =
                        prefs.getLong(
                            "away_$currentDate",
                            0L
                        )

                    previousOutside = null
                    previousTime = null

                    _outsideMinutes.value =
                        (accumulatedMs / 60_000L).toInt()
                }

                val home =
                    HomeBaseManager.getHomeBase(application)

                val radius =
                    HomeBaseManager.getRadius(application)

                val outside =
                    LocationTracker.isUserOutside(
                        application
                    )

                val now =
                    SystemClock.elapsedRealtime()

                val lastTime = previousTime

                if (
                    previousOutside == true &&
                    outside == true &&
                    lastTime != null &&
                    home == previousHome &&
                    radius == previousRadius &&
                    todayId() == currentDate
                ) {

                    val elapsed = now - lastTime

                    if (elapsed in 0..120_000L) {

                        accumulatedMs += elapsed

                        prefs.edit()
                            .putLong(
                                "away_$currentDate",
                                accumulatedMs
                            )
                            .apply()
                    }
                }

                _outsideMinutes.value =
                    (accumulatedMs / 60_000L).toInt()

                previousOutside = outside
                previousTime = now
                previousHome = home
                previousRadius = radius

                delay(POLL_MS)
            }
        }
    }

    fun restartStepTracking() {

        if (!isRunning) return

        val tracker = stepTracker ?: return

        tracker.stopListening()
        val context = appContext ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED) {
            _stepTrackingAvailable.value = false
            return
        }

        _stepTrackingAvailable.value =
            tracker.startListening { count ->
                stepsDate = todayId()
                _steps.value = count
            }
    }

    fun pause() {

        isRunning = false

        locationJob?.cancel()
        locationJob = null

        stepTracker?.stopListening()

        _stepTrackingAvailable.value = false
        _outsideTrackingAvailable.value = false
    }

    fun stop() {

        pause()

        stepTracker = null
        activeUid = null

        _steps.value = 0
        _outsideMinutes.value = 0
    }
}

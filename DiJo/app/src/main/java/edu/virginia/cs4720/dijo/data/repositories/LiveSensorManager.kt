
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
import android.annotation.SuppressLint
import android.location.Location
import android.os.Looper

import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.Priority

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

        val uid = activeUid ?: return

        val allowed =
            isRunning &&
                    LocationTracker.hasFinePermission(context) &&
                    HomeBaseManager.isHomeBaseSet(context)

        if (allowed) {

            startLocationUpdates(
                context.applicationContext as Application,
                uid
            )

        } else {

            stopLocationUpdates()
        }
    }

    private var stepTracker: StepCounterTracker? = null

    private var locationJob: Job? = null
    private var locationClient: FusedLocationProviderClient? = null
    private var locationCallback: LocationCallback? = null
    private var locationRegistrationPending = false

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

            while (isActive) {

                if (
                    FirebaseAuth.getInstance()
                        .currentUser?.uid != uid
                ) {
                    stop()
                    break
                }

                val date = todayId()

                if (outsideDate != date) {

                    outsideDate = date

                    _outsideMinutes.value =
                        (
                                prefs.getLong("away_$date", 0L) /
                                        60_000L
                                ).toInt()
                }

                if (stepsDate != date) {

                    stepsDate = date

                    _steps.value =
                        stepTracker?.getSavedSteps() ?: 0
                }

                val locationAllowed =
                    LocationTracker.hasFinePermission(application) &&
                            HomeBaseManager.isHomeBaseSet(application)

                if (locationAllowed) {

                    startLocationUpdates(application, uid)

                } else {

                    stopLocationUpdates()
                }

                delay(10_000L)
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

        stopLocationUpdates()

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

    private fun classifyLocation(
        context: Context,
        location: Location
    ): Boolean? {

        val home =
            HomeBaseManager.getHomeBase(context)
                ?: return null

        val radius =
            HomeBaseManager.getRadius(context)

        if (
            !location.hasAccuracy() ||
            location.accuracy > radius / 2
        ) {
            return null
        }

        val results = FloatArray(1)

        Location.distanceBetween(
            home.first,
            home.second,
            location.latitude,
            location.longitude,
            results
        )

        val distance = results[0]

        return when {

            distance - location.accuracy > radius ->
                true

            distance + location.accuracy < radius ->
                false

            else ->
                null
        }
    }

    private fun stopLocationUpdates() {

        val callback = locationCallback

        locationCallback = null
        locationRegistrationPending = false

        if (callback != null) {
            locationClient?.removeLocationUpdates(callback)
        }

        locationClient = null

        _outsideTrackingAvailable.value = false
    }


    @SuppressLint("MissingPermission")
    private fun startLocationUpdates(
        application: Application,
        uid: String
    ) {

        if (
            locationCallback != null ||
            locationRegistrationPending ||
            !isRunning
        ) return

        if (!LocationTracker.hasFinePermission(application)) {
            return
        }

        if (!HomeBaseManager.isHomeBaseSet(application)) {
            return
        }

        val prefs = application.getSharedPreferences(
            "dijo_away_time_$uid",
            Context.MODE_PRIVATE
        )

        var currentDate = todayId()

        var accumulatedMs = prefs.getLong(
            "away_$currentDate",
            0L
        )

        outsideDate = currentDate

        _outsideMinutes.value =
            (accumulatedMs / 60_000L).toInt()

        var previousOutside: Boolean? = null

        var previousTime: Long? = null

        var previousHome: Pair<Double, Double>? = null

        var previousRadius: Float? = null

        val request = LocationRequest.Builder(
            Priority.PRIORITY_HIGH_ACCURACY,
            60_000L
        )
            .setMinUpdateIntervalMillis(30_000L)
            .setMaxUpdateDelayMillis(60_000L)
            .build()

        val client =
            LocationServices.getFusedLocationProviderClient(
                application
            )

        val callback = object : LocationCallback() {

            override fun onLocationResult(
                result: LocationResult
            ) {

                if (
                    !isRunning ||
                    locationCallback !== this ||
                    activeUid != uid ||
                    FirebaseAuth.getInstance()
                        .currentUser?.uid != uid
                ) return

                for (location in result.locations) {

                    val newDate = todayId()

                    if (newDate != currentDate) {

                        currentDate = newDate

                        outsideDate = newDate

                        accumulatedMs = prefs.getLong(
                            "away_$currentDate",
                            0L
                        )

                        previousOutside = null
                        previousTime = null
                    }

                    val home =
                        HomeBaseManager.getHomeBase(application)

                    val radius =
                        HomeBaseManager.getRadius(application)

                    val outside =
                        classifyLocation(application, location)

                    val now =
                        location.elapsedRealtimeNanos / 1_000_000L

                    val age =
                        SystemClock.elapsedRealtime() - now

                    // Ignore stale or invalid observations.
                    if (age !in 0L..120_000L) {
                        previousOutside = null
                        previousTime = null
                        continue
                    }

                    val lastTime = previousTime

                    if (
                        previousOutside == true &&
                        outside == true &&
                        lastTime != null &&
                        home == previousHome &&
                        radius == previousRadius
                    ) {

                        val elapsed = now - lastTime

                        if (elapsed in 1L..120_000L) {

                            accumulatedMs += elapsed

                            accumulatedMs =
                                accumulatedMs.coerceAtMost(
                                    86_400_000L
                                )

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
                }
            }
        }

        locationClient = client
        locationCallback = callback
        locationRegistrationPending = true

        try {

            client.requestLocationUpdates(
                request,
                callback,
                Looper.getMainLooper()
            )
                .addOnSuccessListener {

                    if (
                        !isRunning ||
                        locationCallback !== callback
                    ) {
                        client.removeLocationUpdates(callback)
                    } else {
                        locationRegistrationPending = false
                        _outsideTrackingAvailable.value = true
                    }
                }
                .addOnFailureListener {

                    if (locationCallback === callback) {

                        locationRegistrationPending = false
                        locationCallback = null
                        locationClient = null

                        _outsideTrackingAvailable.value = false
                    }
                }

        } catch (_: SecurityException) {

            stopLocationUpdates()
        }
    }

}

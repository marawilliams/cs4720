
package edu.virginia.cs4720.dijo.data.repositories

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.core.content.ContextCompat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sqrt

class StepCounterTracker(
    context: Context,
    userId: String
) : SensorEventListener {

    private val appContext = context.applicationContext

    private val prefs = appContext.getSharedPreferences(
        "dijo_steps_$userId",
        Context.MODE_PRIVATE
    )

    private val sensorManager =
        appContext.getSystemService(
            Context.SENSOR_SERVICE
        ) as SensorManager

    private val stepCounterSensor =
        sensorManager.getDefaultSensor(
            Sensor.TYPE_STEP_COUNTER
        )

    private val accelerometerSensor =
        sensorManager.getDefaultSensor(
            Sensor.TYPE_ACCELEROMETER
        )

    private fun todayId(): String =
        SimpleDateFormat(
            "yyyy-MM-dd",
            Locale.US
        ).format(Date())

    private var currentDate = todayId()

    private var currentSteps =
        prefs.getInt("steps_$currentDate", 0)

    private var lastHardwareCount: Int? = null

    private var onStepsCallback: ((Int) -> Unit)? = null

    private var isListening = false
    private var usingAccelerometer = false

    private val recentMagnitudes = ArrayDeque<Float>()

    private var lastSmoothed = 0f
    private var secondLastSmoothed = 0f
    private var lastStepsMs = 0L

    private fun hasActivityPermission(): Boolean {

        return Build.VERSION.SDK_INT <
                Build.VERSION_CODES.Q ||
                ContextCompat.checkSelfPermission(
                    appContext,
                    Manifest.permission.ACTIVITY_RECOGNITION
                ) == PackageManager.PERMISSION_GRANTED
    }

    fun getSavedSteps(): Int {
        checkDate()
        return currentSteps
    }

    fun startListening(
        onStepsUpdated: (Int) -> Unit
    ): Boolean {

        if (isListening) return true

        checkDate()

        onStepsCallback = onStepsUpdated

        lastHardwareCount = null
        usingAccelerometer = false

        recentMagnitudes.clear()
        lastSmoothed = 0f
        secondLastSmoothed = 0f
        lastStepsMs = 0L

        onStepsUpdated(currentSteps)

        if (
            stepCounterSensor != null &&
            hasActivityPermission()
        ) {

            val registered = try {

                sensorManager.registerListener(
                    this,
                    stepCounterSensor,
                    SensorManager.SENSOR_DELAY_UI
                )

            } catch (_: SecurityException) {
                false
            }

            if (registered) {
                isListening = true
                return true
            }
        }

        if (accelerometerSensor != null) {

            usingAccelerometer = true

            isListening = sensorManager.registerListener(
                this,
                accelerometerSensor,
                SensorManager.SENSOR_DELAY_GAME
            )

            return isListening
        }

        return false
    }

    fun stopListening() {

        sensorManager.unregisterListener(this)

        isListening = false
        onStepsCallback = null
        lastHardwareCount = null
    }

    private fun checkDate() {

        val newDate = todayId()

        if (newDate != currentDate) {

            currentDate = newDate

            currentSteps =
                prefs.getInt("steps_$currentDate", 0)

            lastHardwareCount = null

            onStepsCallback?.invoke(currentSteps)
        }
    }

    private fun publishSteps() {

        prefs.edit()
            .putInt("steps_$currentDate", currentSteps)
            .apply()

        onStepsCallback?.invoke(currentSteps)
    }

    override fun onSensorChanged(event: SensorEvent?) {

        if (event == null || !isListening) return

        checkDate()

        when (event.sensor.type) {

            Sensor.TYPE_STEP_COUNTER -> {

                val hardwareCount =
                    event.values[0].toInt()

                val previous = lastHardwareCount

                if (
                    previous != null &&
                    hardwareCount >= previous
                ) {

                    currentSteps +=
                        hardwareCount - previous
                }

                lastHardwareCount = hardwareCount

                publishSteps()
            }

            Sensor.TYPE_ACCELEROMETER -> {

                if (usingAccelerometer) {
                    detectStep(event)
                }
            }
        }
    }

    private fun detectStep(event: SensorEvent) {

        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]

        val magnitude =
            sqrt(x * x + y * y + z * z)

        recentMagnitudes.addLast(magnitude)

        if (recentMagnitudes.size > WINDOW_SIZE) {
            recentMagnitudes.removeFirst()
        }

        val smoothed =
            recentMagnitudes.average().toFloat()

        val nowMs =
            event.timestamp / 1_000_000

        val isPeak =
            lastSmoothed > secondLastSmoothed &&
                    lastSmoothed >= smoothed &&
                    lastSmoothed > THRESHOLD

        if (
            isPeak &&
            nowMs - lastStepsMs >= MIN_GAP_MS
        ) {

            currentSteps++

            lastStepsMs = nowMs

            publishSteps()
        }

        secondLastSmoothed = lastSmoothed
        lastSmoothed = smoothed
    }

    override fun onAccuracyChanged(
        sensor: Sensor?,
        accuracy: Int
    ) {}

    companion object {

        private const val WINDOW_SIZE = 5

        private const val THRESHOLD = 11f

        private const val MIN_GAP_MS = 300L
    }
}

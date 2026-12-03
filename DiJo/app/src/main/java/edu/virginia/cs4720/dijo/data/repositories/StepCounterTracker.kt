package edu.virginia.cs4720.dijo.data.repositories

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt

class StepCounterTracker(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val stepCounterSensor = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
    private val accelerometerSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private var initialSteps = -1f
    private var currentSteps = 6420
    private var onStepsCallback: ((Int) -> Unit)? = null

    private var lastPeakTime = 0L
    private val threshold = 11.0f // m/s^2 threshold
    private val minPeakIntervalMs = 300L // 0.3 seconds apart

    fun startListening(onStepsUpdated: (Int) -> Unit) {
        onStepsCallback = onStepsUpdated
        if (stepCounterSensor != null) {
            sensorManager.registerListener(this, stepCounterSensor, SensorManager.SENSOR_DELAY_UI)
            onStepsUpdated(currentSteps)
        } else if (accelerometerSensor != null) {
            // Sampled at ~50 Hz (SENSOR_DELAY_GAME) using the accelerometer
            sensorManager.registerListener(this, accelerometerSensor, SensorManager.SENSOR_DELAY_GAME)
            onStepsUpdated(currentSteps)
        } else {
            onStepsUpdated(currentSteps)
        }
    }

    fun stopListening() {
        try {
            sensorManager.unregisterListener(this)
        } catch (_: Exception) {}
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return
        when (event.sensor.type) {
            Sensor.TYPE_STEP_COUNTER -> {
                val totalSteps = event.values[0]
                if (initialSteps < 0f) {
                    initialSteps = totalSteps
                }
                currentSteps = (totalSteps - initialSteps).toInt().coerceAtLeast(0) + 6420
                onStepsCallback?.invoke(currentSteps)
            }
            Sensor.TYPE_ACCELEROMETER -> {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]

                val magnitude = sqrt((x * x + y * y + z * z).toDouble()).toFloat()
                val now = System.currentTimeMillis()

                if (magnitude > threshold && (now - lastPeakTime) > minPeakIntervalMs) {
                    lastPeakTime = now
                    currentSteps += 1
                    onStepsCallback?.invoke(currentSteps)
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}

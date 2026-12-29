package com.programminghut.ann.utils

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import kotlin.math.sqrt

class PhoneDropDetector(
    private val context: Context,
    private val listener: DropListener
) : SensorEventListener {

    interface DropListener {
        fun onPhoneDropped()
    }

    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null
    private var gyroscope: Sensor? = null

    private var isFreeFallDetected = false
    private var freeFallTimestamp: Long = 0
    private var isMonitoringActive = false

    private val mainHandler = Handler(Looper.getMainLooper())

    companion object {
        private const val TAG = "PhoneDropDetector"
        private const val FREE_FALL_THRESHOLD = 3.0f // m/s^2 (weightlessness)
        private const val IMPACT_THRESHOLD = 20.0f // m/s^2 (sudden landing impact)
        private const val FREE_FALL_MAX_DURATION_MS = 800L
        private const val MIN_COOLDOWN_MS = 10000L
        private var lastTriggerTime = 0L
    }

    fun startMonitoring() {
        if (isMonitoringActive) return
        try {
            sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
            accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            gyroscope = sensorManager?.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

            accelerometer?.let {
                sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
            }
            gyroscope?.let {
                sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
            }
            isMonitoringActive = true
            Log.d(TAG, "Phone drop detection monitoring started.")
        } catch (e: Exception) {
            Log.e(TAG, "Error starting drop sensor monitoring", e)
        }
    }

    fun stopMonitoring() {
        if (!isMonitoringActive) return
        try {
            sensorManager?.unregisterListener(this)
            isMonitoringActive = false
            Log.d(TAG, "Phone drop detection monitoring stopped.")
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping drop sensor monitoring", e)
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null || !isMonitoringActive) return

        val now = System.currentTimeMillis()
        if (now - lastTriggerTime < MIN_COOLDOWN_MS) return

        if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]
            val accelMag = sqrt(x * x + y * y + z * z)

            if (accelMag < FREE_FALL_THRESHOLD && !isFreeFallDetected) {
                isFreeFallDetected = true
                freeFallTimestamp = now
                Log.d(TAG, "Potential free fall detected: $accelMag m/s^2")
            } else if (isFreeFallDetected && accelMag > IMPACT_THRESHOLD) {
                val duration = now - freeFallTimestamp
                if (duration <= FREE_FALL_MAX_DURATION_MS) {
                    isFreeFallDetected = false
                    lastTriggerTime = now
                    Log.d(TAG, "Phone drop confirmed! Free fall duration: ${duration}ms, impact: $accelMag m/s^2")
                    mainHandler.post {
                        listener.onPhoneDropped()
                    }
                } else {
                    isFreeFallDetected = false
                }
            } else if (now - freeFallTimestamp > FREE_FALL_MAX_DURATION_MS) {
                isFreeFallDetected = false
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}

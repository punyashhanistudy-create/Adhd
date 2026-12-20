package com.focusdrive.app.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import android.view.WindowManager
import kotlin.math.abs

/**
 * Real-time phone tilt steering controller backed by Android's Rotation Vector Sensor
 * (TYPE_ROTATION_VECTOR), with automatic coordinate remapping for both portrait and landscape
 * orientations and a seamless Accelerometer+Magnetometer fallback if unavailable.
 */
class RotationVectorTiltController(context: Context) : SensorEventListener {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val appContext = context.applicationContext

    private val rotationVectorSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
    private val accelSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val magnetSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

    private val rotationMatrix = FloatArray(9)
    private val remappedMatrix = FloatArray(9)
    private val orientationAngles = FloatArray(3)
    private val lastAccel = FloatArray(3)
    private val lastMagnet = FloatArray(3)
    private var hasAccel = false
    private var hasMagnet = false

    @Volatile var isRunning: Boolean = false
        private set

    @Volatile var currentRollDeg: Float = 0f
        private set

    @Volatile private var baselineRollDeg: Float = 0f
    @Volatile private var rawRollDeg: Float = 0f

    val sensorAvailable: Boolean
        get() = rotationVectorSensor != null || (accelSensor != null && magnetSensor != null)

    val activeSensorLabel: String
        get() = when {
            rotationVectorSensor != null -> "Rotation vector sensor active"
            accelSensor != null && magnetSensor != null -> "Accelerometer tilt fallback active"
            else -> "No motion sensor detected — touch active"
        }

    fun start(): Boolean {
        if (isRunning) return true
        if (!sensorAvailable) return false

        if (rotationVectorSensor != null) {
            sensorManager.registerListener(
                this,
                rotationVectorSensor,
                SensorManager.SENSOR_DELAY_GAME
            )
        } else {
            accelSensor?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
            magnetSensor?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
        }
        isRunning = true
        return true
    }

    fun stop() {
        if (!isRunning) return
        sensorManager.unregisterListener(this)
        isRunning = false
    }

    /** Saves the current phone tilt angle as neutral center. */
    fun recenter() {
        baselineRollDeg = rawRollDeg
        currentRollDeg = 0f
    }

    /**
     * Converts current relative roll angle into normalized steering [-1f, +1f].
     * Applies deadzone and smooth sensitivity scaling for effortless real-time control.
     */
    fun getNormalizedSteer(sensitivity: Int): Float {
        if (!isRunning) return 0f
        val relDeg = currentRollDeg
        val deadzone = 1.6f
        val maxAngle = (30f - sensitivity.coerceIn(1, 10) * 1.8f).coerceAtLeast(9f)
        if (abs(relDeg) < deadzone) return 0f
        val sign = if (relDeg >= 0f) 1f else -1f
        return ((abs(relDeg) - deadzone) / (maxAngle - deadzone)).coerceIn(0f, 1f) * sign
    }

    private fun getDisplayRotation(): Int {
        return try {
            val wm = appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            @Suppress("DEPRECATION")
            wm.defaultDisplay.rotation
        } catch (_: Throwable) {
            Surface.ROTATION_0
        }
    }

    private fun updateFromRotationMatrix() {
        val (axisX, axisY) = when (getDisplayRotation()) {
            Surface.ROTATION_90 -> SensorManager.AXIS_Y to SensorManager.AXIS_MINUS_X
            Surface.ROTATION_180 -> SensorManager.AXIS_MINUS_X to SensorManager.AXIS_MINUS_Y
            Surface.ROTATION_270 -> SensorManager.AXIS_MINUS_Y to SensorManager.AXIS_X
            else -> SensorManager.AXIS_X to SensorManager.AXIS_Y
        }
        SensorManager.remapCoordinateSystem(rotationMatrix, axisX, axisY, remappedMatrix)
        SensorManager.getOrientation(remappedMatrix, orientationAngles)
        // orientationAngles[2] is roll in radians; convert to degrees
        val deg = Math.toDegrees(orientationAngles[2].toDouble()).toFloat()
        rawRollDeg = deg
        val targetRel = (deg - baselineRollDeg).coerceIn(-45f, 45f)
        // Low-pass smoothing prevents jitter while keeping steering ultra responsive
        currentRollDeg += (targetRel - currentRollDeg) * 0.28f
    }

    override fun onSensorChanged(event: SensorEvent) {
        when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                updateFromRotationMatrix()
            }
            Sensor.TYPE_ACCELEROMETER -> {
                System.arraycopy(event.values, 0, lastAccel, 0, 3)
                hasAccel = true
                if (hasMagnet) {
                    if (SensorManager.getRotationMatrix(rotationMatrix, null, lastAccel, lastMagnet)) {
                        updateFromRotationMatrix()
                    }
                }
            }
            Sensor.TYPE_MAGNETIC_FIELD -> {
                System.arraycopy(event.values, 0, lastMagnet, 0, 3)
                hasMagnet = true
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // No-op
    }
}

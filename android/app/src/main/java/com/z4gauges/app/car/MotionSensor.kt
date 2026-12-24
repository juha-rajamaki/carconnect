package com.z4gauges.app.car

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Surface
import kotlin.math.sqrt

/** G-forces from the tablet's own sensors. Assumes the screen faces the back of the car; any tilt is fine. */
class MotionSensor(context: Context) : SensorEventListener {
    private val manager = context.getSystemService(SensorManager::class.java)
    private val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
    private var up = floatArrayOf(0f, 0f, 1f)
    private var settled = false
    private var lastTime = 0L
    /** Sideways and forward force in g. As in the simulated drive, the dot moves the way the driver is pushed. */
    @Volatile var force = 0f to 0f
        private set

    fun start() {
        settled = false
        val exact = listOf(Sensor.TYPE_GRAVITY, Sensor.TYPE_LINEAR_ACCELERATION).mapNotNull { manager.getDefaultSensor(it) }
        // Without a gyroscope, as in the Galaxy Tab A11, gravity is separated from the plain sensor here.
        val used = if (exact.size == 2 && manager.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null) exact else listOfNotNull(manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER))
        for (sensor in used) manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
    }
    fun stop() = manager.unregisterListener(this)

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    override fun onSensorChanged(e: SensorEvent) {
        if (e.sensor.type == Sensor.TYPE_GRAVITY) { up = e.values.copyOf(3); return }
        val moved = if (e.sensor.type == Sensor.TYPE_ACCELEROMETER) withoutGravity(e) else e.values
        val (right, forward) = carAxes(up, display?.rotation ?: Surface.ROTATION_0) ?: return
        val x = -dot(moved, right) / G
        val y = dot(moved, forward) / G
        val (oldX, oldY) = force
        force = (oldX + (x - oldX) * SMOOTH) to (oldY + (y - oldY) * SMOOTH)
    }

    private fun withoutGravity(e: SensorEvent): FloatArray {
        val step = if (settled) ((e.timestamp - lastTime) / 1e9f / GRAVITY_SECONDS).coerceIn(0f, 1f) else 1f
        settled = true
        lastTime = e.timestamp
        up = FloatArray(3) { up[it] + (e.values[it] - up[it]) * step }
        return FloatArray(3) { e.values[it] - up[it] }
    }

    companion object {
        /** Long enough that a normal acceleration or bend is not mistaken for tilt. */
        private const val GRAVITY_SECONDS = 15f
        private const val G = 9.81f
        private const val SMOOTH = 0.12f
        private fun dot(a: FloatArray, b: FloatArray) = a[0] * b[0] + a[1] * b[1] + a[2] * b[2]

        /** The car's right and forward directions in device coordinates; null when the screen lies on its side. */
        fun carAxes(gravity: FloatArray, rotation: Int): Pair<FloatArray, FloatArray>? {
            val length = sqrt(dot(gravity, gravity)).takeIf { it > 0.1f } ?: return null
            val up = FloatArray(3) { gravity[it] / length }
            val edge = when (rotation) {
                Surface.ROTATION_90 -> floatArrayOf(0f, -1f, 0f)
                Surface.ROTATION_180 -> floatArrayOf(-1f, 0f, 0f)
                Surface.ROTATION_270 -> floatArrayOf(0f, 1f, 0f)
                else -> floatArrayOf(1f, 0f, 0f)
            }
            val lean = dot(edge, up)
            val flat = FloatArray(3) { edge[it] - lean * up[it] }
            val size = sqrt(dot(flat, flat)).takeIf { it > 0.3f } ?: return null
            val r = FloatArray(3) { flat[it] / size }
            return r to floatArrayOf(up[1] * r[2] - up[2] * r[1], up[2] * r[0] - up[0] * r[2], up[0] * r[1] - up[1] * r[0])
        }
    }
}

package com.z4gauges.app.data

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * A repeating drive for trying the app without a car: 9 s full throttle, 5 s braking and
 * 1.5 s standing still, while the engine warms up from cold.
 */
class SimulatedDrive {
    private var clockMs = 0L
    private var extraOil = 0f
    private var holdHot = false

    /** Overheats the oil until [coolDown] is called, to try the alert. */
    fun overheat() { holdHot = true }
    fun coolDown() { holdHot = false }
    fun restart() { clockMs = 0; extraOil = 0f; holdHot = false }

    fun readings(): Flow<Readings> = flow {
        var last = System.nanoTime()
        while (true) {
            val base = at(clockMs)
            val oil = base.channels.getValue(Channel.OIL)
            val target = if (holdHot) 138f - oil else 0f
            // Real elapsed time, capped so a pause does not make the drive jump.
            val now = System.nanoTime()
            val elapsedMs = ((now - last) / 1_000_000).coerceIn(0, 100)
            last = now
            extraOil = if (holdHot) target else extraOil * exp(-elapsedMs / 3300f)
            emit(base.copy(channels = base.channels + (Channel.OIL to oil + extraOil)))
            delay(STEP_MS)
            clockMs += elapsedMs
        }
    }

    companion object {
        const val STEP_MS = 33L
        private val MODES = listOf(DriveMode.HYBRID, DriveMode.HYBRID_SPORT, DriveMode.ELECTRIC, DriveMode.HYBRID_ECO, DriveMode.BATTERY_CONTROL)
        private val GEAR_TOPS = floatArrayOf(58f, 98f, 145f)

        fun at(timeMs: Long): Readings {
            val total = timeMs / 1000f
            val t = total % 15.5f
            val pulling = t < 9f
            val stopped = t >= 14f
            val speed = when {
                pulling -> 140f * (1f - (1f - t / 9f).pow(1.6f))
                stopped -> 0f
                else -> 140f * (1f - (t - 9f) / 5f)
            }
            val gear = GEAR_TOPS.indexOfFirst { speed < it }.let { if (it < 0) GEAR_TOPS.lastIndex else it }
            val gearTop = GEAR_TOPS[gear]
            val rpm = if (stopped) 780f else max(900f, (if (pulling) 6900f else 5200f) * speed / gearTop)
            val boost = when {
                pulling -> min(0.92f, 0.1f + t * 0.7f) - 0.05f * sin(t * 3f)
                stopped -> -0.65f
                else -> -0.72f
            }
            val load = if (pulling) 96f else if (stopped) 18f else 12f
            return Readings(
                timeMs = timeMs,
                speed = speed,
                rpm = rpm,
                gLateral = if (stopped) 0f else 0.42f * sin(t * 0.9f),
                gForward = if (pulling) 0.62f - 0.045f * t else if (stopped) 0f else -0.82f,
                outside = 7f,
                fuelLevel = max(0f, 64f - total / 120f),
                fuelRate = if (pulling) 38f else if (stopped) 1.2f else 0f,
                // Every other round the driver changes gear, and each round has its own driving mode.
                gear = Gear(gear + 1, manual = (total / 15.5f).toInt() % 2 == 1),
                mode = MODES[(total / 15.5f).toInt() % MODES.size],
                channels = mapOf(
                    Channel.OIL to 104f - 59f * exp(-total / 22f),
                    Channel.COOLANT to 92f - 50f * exp(-total / 14f),
                    Channel.INTAKE to 27f + 5f * sin(total * 0.2f),
                    Channel.BOOST to boost,
                    Channel.BATTERY to 14.2f + 0.1f * sin(total * 0.7f),
                    Channel.LOAD to load,
                    Channel.THROTTLE to if (pulling) 100f else 0f,
                    Channel.TIMING to if (pulling) 9f + 3f * sin(t * 2f) else 24f,
                    Channel.TIMING_SPREAD to 0.5f + 0.4f * abs(sin(t)),
                    Channel.FUEL_LOW to 5.1f + 0.1f * sin(t * 1.3f),
                    Channel.FUEL_HIGH to if (pulling) 60f + 10f * t else 50f,
                    Channel.HYBRID to max(0f, 72f - total / 30f),
                    Channel.GEARBOX to 84f - 50f * exp(-total / 40f),
                ),
            )
        }
    }
}

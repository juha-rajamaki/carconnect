package com.z4gauges.app.data

/** Placeholder limits in °C. Confirm them for each engine before relying on them. */
object OilLimits {
    const val COLD = 60f
    const val WARM = 80f
    const val HOT = 130f
    const val COOLED = 120f
}

enum class OilState(val message: String) {
    COLD("Cold engine, keep revs low"), WARMING("Warming up"), READY("Warm and ready"), HOT("Oil too hot, ease off");

    companion object {
        fun of(oil: Float) = when {
            oil >= OilLimits.HOT -> HOT
            oil < OilLimits.COLD -> COLD
            oil < OilLimits.WARM -> WARMING
            else -> READY
        }
    }
}

/** Raises once when the oil gets too hot, and not again until it has cooled down. */
class OilAlarm {
    private var armed = true
    fun update(oil: Float): Boolean {
        if (oil < OilLimits.COOLED) armed = true
        if (!armed || oil < OilLimits.HOT) return false
        armed = false
        return true
    }
}

/** Raises once when the fuel has been at [limit] percent or below for a while, and not again until the car has been filled up. */
class FuelAlarm(private val limit: Float) {
    private var armed = true
    private var since: Long? = null
    fun update(level: Float?, timeMs: Long): Boolean {
        if (level == null || level > limit) { since = null; if (level != null && level > limit + 10f) armed = true; return false }
        // The first readings after the ignition, and fuel moving in a bend, can be too low for a moment.
        val start = since ?: timeMs.also { since = it }
        if (!armed || timeMs - start < 10_000) return false
        armed = false
        return true
    }
}

/**
 * Times from standstill to [target], in km/h, and keeps the last result until the next start.
 * A run is dropped when the car slows down or takes too long.
 */
class LaunchTimer(private val target: Float = 100f) {
    var seconds: Float? = null
        private set
    var finished = false
        private set
    private var startMs: Long? = null
    private var top = 0f

    fun update(speed: Float, timeMs: Long) {
        if (speed <= 0.5f) { startMs = timeMs; top = 0f; return }
        val start = startMs ?: return
        top = maxOf(top, speed)
        if (speed < top - 5f || timeMs - start > 30_000) { startMs = null; seconds = null; return }
        seconds = (timeMs - start) / 1000f
        finished = speed >= target
        if (finished) startMs = null
    }
}

data class Range(val low: Float, val high: Float) {
    fun with(v: Float) = if (v in low..high) this else Range(minOf(low, v), maxOf(high, v))
}

data class Peaks(val boost: Float?, val rpm: Float?, val g: Float) {
    fun with(o: Peaks) = Peaks(highest(boost, o.boost), highest(rpm, o.rpm), maxOf(g, o.g))
    private fun highest(a: Float?, b: Float?) = if (a == null || b == null) a ?: b else maxOf(a, b)
}

/** [fuelUse] is litres per 100 km, known only after half a kilometre with fuel readings. */
data class Trip(val minutes: Float? = null, val km: Float? = null, val averageSpeed: Float? = null, val fuelUse: Float? = null)

/** Adds up time, distance and fuel while the car gives its speed. Gaps in the readings are left out. */
class TripMeter {
    private var last: Readings? = null
    private var hours = 0.0
    private var km = 0.0
    private var litres = 0.0
    private var fuelKm = 0.0

    fun update(r: Readings): Trip {
        val from = last?.speed
        val to = r.speed
        val ms = r.timeMs - (last?.timeMs ?: r.timeMs)
        if (from != null && to != null && ms in 1..LONGEST_GAP_MS) {
            val h = ms / 3_600_000.0
            val way = (from + to) / 2.0 * h
            hours += h; km += way
            val rate = r.fuelRate
            if (rate != null) { litres += rate * h; fuelKm += way }
        }
        last = r
        if (hours == 0.0) return Trip()
        return Trip((hours * 60).toFloat(), km.toFloat(), (km / hours).toFloat(), if (fuelKm < 0.5) null else (litres / fuelKm * 100).toFloat())
    }

    private companion object { const val LONGEST_GAP_MS = 2_000L }
}

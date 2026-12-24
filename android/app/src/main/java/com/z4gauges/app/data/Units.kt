package com.z4gauges.app.data

import kotlin.math.ceil
import kotlin.math.floor

/** [factor] divided by l/100 km gives miles per gallon. The gallon is larger in Britain. */
enum class FuelUnit(val factor: Float) { LITRES(0f), MPG_US(235.2146f), MPG_UK(282.4809f) }

/**
 * How values are shown. The app itself always counts in km/h, km, m/s, °C, bar and l/100 km,
 * so limits and warnings do not depend on this.
 */
data class Units(val miles: Boolean = false, val fahrenheit: Boolean = false, val psi: Boolean = false, val fuel: FuelUnit = FuelUnit.LITRES) {
    /** What [unit] is shown as. */
    fun name(unit: String) = when (unit) {
        "km/h" -> if (miles) "mph" else unit
        "km" -> if (miles) "mi" else unit
        "m/s" -> if (miles) "mph" else unit
        "°C" -> if (fahrenheit) "°F" else unit
        "bar" -> if (psi) "psi" else unit
        "l/100" -> if (fuel != FuelUnit.LITRES) "mpg" else unit
        else -> unit
    }

    /** A value measured in [unit], as it is shown. */
    fun convert(value: Float, unit: String) = when {
        name(unit) == unit -> value
        unit == "°C" -> value * 1.8f + 32f
        unit == "m/s" -> value * 2.236936f
        unit == "bar" -> value * 14.50377f
        unit == "l/100" -> if (value <= 0f) MOST_MPG else minOf(MOST_MPG, fuel.factor / value)
        else -> value / 1.609344f
    }

    /** One psi is much less than one bar, so it needs one decimal less. */
    fun text(value: Float?, unit: String, decimals: Int): String {
        if (value == null || name(unit) == "mpg" && value <= 0f) return NONE
        return number(convert(value, unit), if (unit == "bar" && psi) maxOf(0, decimals - 1) else decimals)
    }

    /** The speed that ends the acceleration time, in km/h: 100 km/h or 60 mph. */
    val launchSpeed get() = if (miles) 60 * 1.609344f else 100f

    private companion object {
        /** Rolling without using fuel would be endless. */
        const val MOST_MPG = 999f
    }
}

/** The scale of a gauge in the chosen units. In other than the car's own units the ends are moved to even numbers. */
class Dial(private val metric: Metric, private val units: Units) {
    val unit = units.name(metric.unit)
    private val same = unit == metric.unit
    val step = when {
        same -> metric.step
        unit == "°F" -> 40f
        unit == "psi" -> if (metric.max > 100f) 500f else if (metric.max > 5f) 20f else 5f
        unit == "mpg" -> 10f
        else -> 20f
    }
    val min = if (same) metric.min else if (unit == "mpg") 0f else floor(units.convert(metric.min, metric.unit) / step) * step
    val max = if (same) metric.max else if (unit == "mpg") 60f else ceil(units.convert(metric.max, metric.unit) / step) * step
    /** Where a value in the car's own units is on the scale. From 0 to 1, unless the value is off the scale. */
    fun fraction(v: Float) = (units.convert(v, metric.unit) - min) / (max - min)
}

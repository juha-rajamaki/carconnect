package com.z4gauges.app.data

import java.util.Locale

/** Where a reading comes from. CHECK means it is not yet confirmed that the car answers it. */
enum class Origin(val label: String) {
    OBD("Standard OBD"), CALCULATED("Calculated"), DONGLE("Dongle"), CHECK("Check on car")
}

/** Every reading in the Data table, in table order. */
enum class Channel(val label: String, val unit: String, val decimals: Int, val origin: Origin) {
    OIL("Engine oil", " °C", 0, Origin.CHECK),
    COOLANT("Coolant", " °C", 0, Origin.OBD),
    INTAKE("Intake air", " °C", 0, Origin.OBD),
    BOOST("Boost", " bar", 2, Origin.CALCULATED),
    BATTERY("Battery", " V", 1, Origin.DONGLE),
    LOAD("Engine load", " %", 0, Origin.OBD),
    THROTTLE("Throttle", " %", 0, Origin.OBD),
    TIMING("Ignition timing", "°", 1, Origin.OBD),
    TIMING_SPREAD("Cylinder timing spread", "°", 1, Origin.CHECK),
    FUEL_LOW("Low fuel pressure", " bar", 1, Origin.CHECK),
    FUEL_HIGH("High fuel pressure", " bar", 0, Origin.CHECK),
    GEARBOX("Gearbox oil", " °C", 0, Origin.CHECK);

    fun format(value: Float?, units: Units = Units()) =
        if (value == null) NONE else units.text(value, unit.trim(), decimals) + unit.replace(unit.trim(), units.name(unit.trim()))
}

/** Shown when the car has not given a value. */
const val NONE = "–"

fun number(value: Float?, decimals: Int): String {
    if (value == null) return NONE
    val text = String.format(Locale.ROOT, "%.${decimals}f", value)
    val isZero = text.none { it in '1'..'9' }
    return if (isZero) text.removePrefix("-") else text.replace('-', '−')
}

/** One moment of readings. A value the car does not give is missing, never an old or made-up one. */
data class Readings(
    val timeMs: Long,
    val speed: Float?,
    val rpm: Float?,
    val gLateral: Float,
    val gForward: Float,
    val outside: Float?,
    val channels: Map<Channel, Float>,
    /** Percent of a full tank. */
    val fuelLevel: Float? = null,
    /** Litres per hour, read only while a fuel gauge needs it. */
    val fuelRate: Float? = null,
) {
    operator fun get(channel: Channel): Float? = channels[channel]
}

/** [car] is what the connection screen calls the car. */
enum class Engine(val code: String, val models: String, val kind: String, val sportGauge: String, val enabled: Boolean, val car: String = "Z4") {
    N54("N54", "sDrive35i, 35is", "3.0 six, twin turbo", "Boost", true),
    B48("B48", "3 Series G20", "2.0 four, turbo", "Boost", true, "G20"),
    N52("N52", "sDrive23i, 30i", "2.5 and 3.0 six", "G-force", false),
    N20("N20", "sDrive18i, 20i, 28i", "2.0 four, turbo", "Boost", false);

    /** BMW's own requests in this app are those of the N54's engine computer, so no other engine is sent them. */
    val bmwRequests get() = this == N54

    companion object {
        /** The engine saved under [name], or the N54 when nothing usable is saved. */
        fun named(name: String?) = entries.firstOrNull { it.name == name && it.enabled } ?: N54
    }
}

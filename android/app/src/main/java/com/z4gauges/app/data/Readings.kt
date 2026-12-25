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
    GEARBOX("Gearbox oil", " °C", 0, Origin.CHECK),
    HYBRID("Hybrid battery", " %", 0, Origin.CHECK);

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

/** [manual] is true when the driver changes gear, false in D and S, and null in the other places of the lever or when not known. */
data class Gear(val number: Int, val manual: Boolean?) {
    companion object {
        const val PARK = -2
        const val REVERSE = -1
        const val NEUTRAL = 0
        /** In the order they are shown. */
        val ALL = PARK..8
        fun name(number: Int) = when (number) { PARK -> "P"; REVERSE -> "R"; NEUTRAL -> "N"; else -> "$number" }
    }
}

/** The kinds of driving mode, in the order they are shown. */
enum class ModeKind(val label: String) { SPORT("Sport"), HYBRID("Hybrid"), ELECTRIC("Electric"), COMFORT("Comfort"), ECO("Eco Pro"), ADAPTIVE("Adaptive") }

/** The driving modes of the G series with BMW's numbers. [detail] tells apart the modes of one kind; a mode without a kind has only that. */
enum class DriveMode(val code: Int, val kind: ModeKind?, val detail: String? = null) {
    SPORT(0x01, ModeKind.SPORT), SPORT_PLUS(0x02, ModeKind.SPORT, "Plus"), SPORT_INDIVIDUAL(0x03, ModeKind.SPORT, "Individual"),
    COMFORT(0x04, ModeKind.COMFORT), COMFORT_PLUS(0x05, ModeKind.COMFORT, "Plus"), COMFORT_INDIVIDUAL(0x06, ModeKind.COMFORT, "Individual"),
    ECO(0x07, ModeKind.ECO), ECO_PLUS(0x08, ModeKind.ECO, "Plus"), ECO_INDIVIDUAL(0x09, ModeKind.ECO, "Individual"),
    ADAPTIVE(0x0A, ModeKind.ADAPTIVE),
    HYBRID_SPORT(0x0F, ModeKind.SPORT), HYBRID_SPORT_INDIVIDUAL(0x10, ModeKind.SPORT, "Individual"),
    HYBRID(0x11, ModeKind.HYBRID), HYBRID_ECO(0x12, ModeKind.HYBRID, "Eco Pro"), HYBRID_COMFORT(0x13, ModeKind.HYBRID, "Comfort"),
    ELECTRIC(0x14, ModeKind.ELECTRIC), ELECTRIC_INDIVIDUAL(0x15, ModeKind.ELECTRIC, "Individual"),
    BATTERY_CONTROL(0x16, null, "Battery Control");

    val label get() = kind?.label ?: detail.orEmpty()

    companion object {
        /** Null for a number that is not known here. */
        fun of(code: Int) = entries.firstOrNull { it.code == code }
    }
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
    val gear: Gear? = null,
    val mode: DriveMode? = null,
) {
    operator fun get(channel: Channel): Float? = channels[channel]
}

/**
 * [car] is what the connection screen calls the car. The app warns about fuel at [lowFuel] percent: 8 of the Z4's 55 litres,
 * and for the G20 the level it gave when the car itself warned.
 */
enum class Engine(val code: String, val models: String, val kind: String, val enabled: Boolean, val car: String = "Z4", val lowFuel: Float = 15f) {
    N54("N54", "sDrive35i, 35is", "3.0 six, twin turbo", true),
    B48("B48", "3 Series G20", "2.0 four, turbo", true, "G20", 25f),
    N52("N52", "sDrive23i, 30i", "2.5 and 3.0 six", false),
    N20("N20", "sDrive18i, 20i, 28i", "2.0 four, turbo", false);

    /** BMW's own requests in this app are those of the N54's engine computer, so no other engine is sent them. */
    val bmwRequests get() = this == N54
    /** The gearbox, the hybrid battery and the driving mode of the newer car answer BMW's read requests. */
    val moduleRequests get() = this == B48

    companion object {
        /** The engine saved under [name], or the N54 when nothing usable is saved. */
        fun named(name: String?) = entries.firstOrNull { it.name == name && it.enabled } ?: N54
    }
}

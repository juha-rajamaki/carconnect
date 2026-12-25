package com.z4gauges.app.data

import com.z4gauges.app.Live
import kotlin.math.hypot
import kotlin.math.roundToInt

/** INFO is a value without good or bad limits. */
enum class Tone { COLD, INFO, NORMAL, BAD }

/**
 * Everything a gauge on the Daily screen can show. The names are saved on the device, so do not rename them.
 * [step] is the distance between numbers on the big gauge, which are divided by [per].
 */
enum class Metric(
    val label: String, val unit: String, val decimals: Int, val min: Float, val max: Float, val step: Float,
    val redFrom: Float? = null, val bigDecimals: Int = decimals, val per: Float = 1f,
    /** False for gauges that need more room than one line of text. */
    val small: Boolean = true,
    private val tone: (Float) -> Tone = { Tone.NORMAL }, val value: (Live) -> Float?,
) {
    OIL("Engine oil", "°C", 0, 20f, 160f, 20f, OilLimits.HOT, tone = {
        when (OilState.of(it)) { OilState.HOT -> Tone.BAD; OilState.COLD -> Tone.COLD; else -> Tone.NORMAL }
    }, value = { it.now[Channel.OIL] }),
    COOLANT("Coolant", "°C", 0, 40f, 140f, 20f, 120f, tone = { if (it >= 120f) Tone.BAD else if (it < 60f) Tone.COLD else Tone.NORMAL }, value = { it.now[Channel.COOLANT] }),
    INTAKE("Intake air", "°C", 0, -20f, 80f, 20f, tone = { Tone.INFO }, value = { it.now[Channel.INTAKE] }),
    BATTERY("Battery", "V", 1, 10f, 16f, 1f, tone = { if (it < 11.8f || it > 15.2f) Tone.BAD else Tone.NORMAL }, value = { it.now[Channel.BATTERY] }),
    BOOST("Boost", "bar", 1, -1f, 1.5f, 0.5f, bigDecimals = 2, tone = { Tone.INFO }, value = { it.now[Channel.BOOST] }),
    WEATHER("Weather", "°C", 0, -40f, 40f, 20f, tone = { Tone.INFO }, value = { it.weather?.temperature }),
    MUSIC("Music", "", 0, 0f, 4f, 1f, small = false, value = { null }),
    PEAK_BOOST("Peak boost", "bar", 1, -1f, 1.5f, 0.5f, bigDecimals = 2, value = { it.peaks.boost }),
    SPEED("Speed", "km/h", 0, 0f, 280f, 40f, value = { it.now.speed }),
    RPM("Engine speed", "rpm", 0, 0f, 8000f, 1000f, 7000f, per = 1000f, tone = { if (it >= 7000f) Tone.BAD else Tone.NORMAL }, value = { it.now.rpm }),
    PEAK_RPM("Peak revs", "rpm", 0, 0f, 8000f, 1000f, 7000f, per = 1000f, value = { it.peaks.rpm }),
    LAUNCH("0–100 km/h", "s", 1, 0f, 20f, 4f, value = { it.timer }),
    G_FORCE("G-force", "g", 2, 0f, 1.5f, 0.5f, small = false, value = { hypot(it.now.gLateral, it.now.gForward) }),
    PEAK_G("Peak force", "g", 2, 0f, 1.5f, 0.5f, value = { it.peaks.g }),
    LOAD("Engine load", "%", 0, 0f, 100f, 20f, tone = { Tone.INFO }, value = { it.now[Channel.LOAD] }),
    THROTTLE("Throttle", "%", 0, 0f, 100f, 20f, tone = { Tone.INFO }, value = { it.now[Channel.THROTTLE] }),
    TIMING("Ignition timing", "°", 0, -20f, 40f, 10f, bigDecimals = 1, tone = { Tone.INFO }, value = { it.now[Channel.TIMING] }),
    OUTSIDE("Outside", "°C", 0, -40f, 40f, 20f, tone = { if (it <= ICE) Tone.BAD else Tone.INFO }, value = { it.now.outside }),
    TRIP_TIME("Drive time", "h:mm", 0, 0f, 240f, 60f, per = 60f, value = { it.trip.minutes }),
    TRIP_DISTANCE("Trip", "km", 1, 0f, 200f, 40f, value = { it.trip.km }),
    AVERAGE_SPEED("Average speed", "km/h", 0, 0f, 160f, 40f, value = { it.trip.averageSpeed }),
    FUEL_LEVEL("Fuel level", "%", 0, 0f, 100f, 20f, tone = { if (it <= 10f) Tone.BAD else Tone.NORMAL }, value = { it.now.fuelLevel }),
    FUEL_USE("Average fuel", "l/100", 1, 0f, 30f, 5f, value = { it.trip.fuelUse }),
    FUEL_LOW("Low-side fuel", "bar", 1, 0f, 8f, 2f, value = { it.now[Channel.FUEL_LOW] }),
    FUEL_HIGH("High-side fuel", "bar", 0, 0f, 200f, 40f, value = { it.now[Channel.FUEL_HIGH] }),
    GEARBOX("Gearbox oil", "°C", 0, 20f, 140f, 20f, value = { it.now[Channel.GEARBOX] }),
    TIMING_SPREAD("Timing spread", "°", 1, 0f, 10f, 2f, tone = { Tone.INFO }, value = { it.now[Channel.TIMING_SPREAD] }),
    HYBRID("Hybrid battery", "%", 0, 0f, 100f, 20f, tone = { if (it <= 10f) Tone.NORMAL else Tone.COLD }, value = { it.now[Channel.HYBRID] }),
    /** Park, reverse and neutral are the numbers of [Gear], below the first gear. */
    GEAR("Gear", "", 0, 0f, 8f, 1f, value = { it.now.gear?.number?.toFloat() }),
    /** 1 when the driver changes gear. */
    GEAR_MODE("Gear mode", "", 0, 0f, 4f, 1f, value = { live -> live.now.gear?.manual?.let { if (it) 1f else 0f } }),
    /** BMW's number of the [DriveMode]. */
    DRIVE_MODE("Drive mode", "", 0, 0f, 4f, 1f, value = { it.now.mode?.code?.toFloat() }),
    /** The value is the fuel alone, for the list of gauges. */
    ENERGY("Fuel and battery", "%", 0, 0f, 100f, 20f, small = false, tone = { if (it <= 10f) Tone.BAD else Tone.NORMAL }, value = { it.now.fuelLevel }),
    /** A picture of the car chosen in Settings. */
    CAR("Car", "", 0, 0f, 4f, 1f, value = { null });

    /** How full something is. Drawn as a tank or a battery. */
    val isLevel get() = this == FUEL_LEVEL || this == HYBRID

    /** Shows a word, so a scale and a bar would mean nothing. */
    val wordOnly get() = this == GEAR_MODE || this == DRIVE_MODE

    fun tone(v: Float) = tone.invoke(v)
    /** The fuel level is low at a different point in each car. */
    fun tone(v: Float, live: Live) = if ((this == FUEL_LEVEL || this == ENERGY) && v <= live.lowFuel) Tone.BAD else tone(v)

    /** The name, with a warning when the road may be icy. */
    fun title(v: Float?, units: Units = Units()) = if (this == OUTSIDE && v != null && v <= ICE) "Ice risk outside" else name(units)

    /** The name alone. The acceleration time is to 60 mph when miles are in use. */
    fun name(units: Units) = if (this == LAUNCH && units.miles) "0–60 mph" else label

    /** [value] is in the units of this class, and the text in [units]. */
    fun text(value: Float?, big: Boolean = false, units: Units = Units()): String {
        if (this == GEAR && value != null) return Gear.name(value.roundToInt())
        if (this == GEAR_MODE && value != null) return if (value > 0f) "Manual" else "Auto"
        if (this == DRIVE_MODE && value != null) return DriveMode.of(value.roundToInt())?.label ?: NONE
        val v = units.convert(value ?: return NONE, unit)
        return when {
            this == RPM || this == PEAK_RPM -> ((v / 10).roundToInt() * 10).toString()
            this == TRIP_TIME -> "%d:%02d".format(java.util.Locale.ROOT, v.toInt() / 60, v.toInt() % 60)
            this == TRIP_DISTANCE && v >= 99.95f -> number(v, 0)
            else -> units.text(value, unit, if (big) bigDecimals else decimals)
        }
    }

    /** Numbers around the big gauge. */
    fun scale(units: Units = Units()): List<String> = Dial(this, units).run { (0..((max - min) / step).roundToInt()).map { if (wordOnly) "" else scaleText((min + it * step) / per) } }
    /** Blocks on the big gauge: about 26, and always a whole number between two scale numbers. */
    fun segments(units: Units = Units()): Int { val gaps = scale(units).size - 1; return gaps * (26f / gaps).roundToInt() }

    companion object {
        /** Ice is possible at this outside temperature or colder, in °C. */
        const val ICE = 3f
        fun scaleText(v: Float) = number(v, if (v == v.roundToInt().toFloat()) 0 else 1)
    }
}

package com.z4gauges.app.car

import com.z4gauges.app.data.Channel
import com.z4gauges.app.data.Readings
import kotlinx.coroutines.delay

/**
 * Live values of the N54's engine computer (MSD80 and MSD81), most important first. [scale] and [add] turn
 * the raw number into [unit]. The codes are those of BMW's own diagnostic programs.
 */
enum class BmwValue(val code: Int, val bytes: Int, val scale: Float, val add: Float = 0f, val signed: Boolean = false, val unit: String = "") {
    RPM(0x4807, 2, 1f, unit = "rpm"),
    MANIFOLD(0x4202, 2, 0.08291753f, unit = "hPa"),
    AIR_PRESSURE(0x4201, 2, 0.08291753f, unit = "hPa"),
    SPEED(0x580D, 1, 1f, unit = "km/h"),
    OIL(0x4402, 2, 0.1f, signed = true, unit = "°C"),
    COOLANT(0x4300, 1, 0.75f, -48f, unit = "°C"),
    INTAKE(0x4200, 1, 0.75f, -48f, unit = "°C"),
    BATTERY(0x460A, 2, 0.015f, unit = "V"),
    PEDAL(0x480B, 1, 0.390625f, unit = "%"),
    LOAD(0x5A4B, 1, 0.390625f, unit = "%"),
    TIMING(0x5A49, 1, 0.375f, -35.625f, unit = "°"),
    OUTSIDE(0x4204, 1, 0.75f, -48f, unit = "°C"),
    FUEL_LOW(0x5A2E, 2, 2.6533608f, unit = "hPa"),
    FUEL_HIGH(0x5A2F, 2, 5.3067217f, unit = "hPa"),
    TANK(0x583B, 1, 1f, unit = "l"),
    AIR_FLOW(0x5ABC, 2, 0.03125f, unit = "kg/h");

    fun decode(data: ByteArray, at: Int): Float {
        var raw = 0
        for (i in 0 until bytes) raw = raw shl 8 or (data[at + i].toInt() and 0xFF)
        if (signed) raw = raw.toShort().toInt()
        return raw * scale + add
    }
}

/**
 * Reads the engine computer with BMW's own requests. It lists the wanted values once in a temporary record in the
 * computer's working memory, and then asks for all of them with one short request. The record disappears when the
 * ignition is turned off; nothing in the car is changed. A computer that has no such records is read with standard OBD requests.
 */
class BmwReader(
    private val bus: BmwBus,
    private val clock: () -> Long,
    private val motion: () -> Pair<Float, Float> = { 0f to 0f },
    private val wantFuel: () -> Boolean = { false },
) : EngineReader {
    private var record = emptyList<BmwValue>()
    private var defined = false
    private var values = emptyMap<BmwValue, Float>()
    private var raw = ""
    private var silent = 0
    private var standard: CarReader? = null

    override val answering get() = standard?.answering ?: (silent < SILENT_LIMIT)
    override val sensorCount get() = standard?.sensorCount ?: record.count { it != BmwValue.AIR_PRESSURE }

    override suspend fun setUpDongle() = Unit

    override suspend fun findEngine(): Boolean {
        standard = null
        silent = 0
        when (define(BmwValue.entries)) {
            null -> return false
            true -> return true
            false -> Unit
        }
        // One unknown value spoils the whole list, so find out which ones this car has.
        val known = mutableListOf<BmwValue>()
        for (v in BmwValue.entries) if (define(listOf(v)) ?: return false) known += v
        if (known.isNotEmpty()) {
            if (define(known) ?: return false) return true
            // The most that fits in a message of the short kind.
            if (define(known.take(SHORT)) ?: return false) return true
        }
        val obd = CarReader(ObdOverBmw(bus), clock, motion, wantFuel)
        if (!obd.findEngine()) return false
        standard = obd
        return true
    }

    /** Makes the record. False when the computer refuses it, null when it does not answer. */
    private suspend fun define(wanted: List<BmwValue>): Boolean? {
        defined = false
        // Clears an earlier record first. An empty one may be refused, which does not matter.
        bus.ask(byteArrayOf(DEFINE, RECORD, 0x04)) ?: return null
        var place = 1
        var request = byteArrayOf(DEFINE, RECORD)
        for (v in wanted) {
            request += byteArrayOf(0x02, place.toByte(), v.bytes.toByte(), (v.code shr 8).toByte(), v.code.toByte(), 0x01)
            place += v.bytes
        }
        val answer = bus.ask(request) ?: return null
        if (answer[0] == Telegram.REFUSED) return false
        record = wanted
        defined = true
        return true
    }

    override suspend fun read(): Readings {
        standard?.let { return it.read() }
        // The record is gone after the ignition has been off.
        if (!defined && record.isNotEmpty()) define(record)
        val answer = if (defined) bus.ask(byteArrayOf(READ, RECORD)) else null
        val size = record.sumOf { it.bytes }
        if (answer != null && answer[0] != Telegram.REFUSED && answer.size == size + 2) {
            silent = 0
            raw = answer.drop(2).joinToString("") { "%02X".format(it) }
            var at = 2
            values = record.associateWith { v -> v.decode(answer, at).also { at += v.bytes } }
        } else {
            silent++
            defined = false
            values = emptyMap()
            if (!answering) delay(CarReader.pause(silent))
        }
        return snapshot()
    }

    private fun snapshot(): Readings {
        val (lateral, forward) = motion()
        fun bar(v: BmwValue) = values[v]?.let { it / 1000f }
        val boost = bar(BmwValue.MANIFOLD)?.let { it - (bar(BmwValue.AIR_PRESSURE) ?: SEA_LEVEL) }
        return Readings(
            timeMs = clock(), speed = values[BmwValue.SPEED], rpm = values[BmwValue.RPM], gLateral = lateral, gForward = forward,
            outside = values[BmwValue.OUTSIDE], fuelLevel = values[BmwValue.TANK]?.let { (it / TANK_LITRES * 100f).coerceAtMost(100f) },
            fuelRate = if (wantFuel()) values[BmwValue.AIR_FLOW]?.let { it / 3.6f * CarReader.LITRES_PER_HOUR } else null,
            channels = listOf(
                Channel.OIL to values[BmwValue.OIL], Channel.COOLANT to values[BmwValue.COOLANT], Channel.INTAKE to values[BmwValue.INTAKE],
                Channel.BOOST to boost, Channel.BATTERY to values[BmwValue.BATTERY], Channel.LOAD to values[BmwValue.LOAD],
                Channel.THROTTLE to values[BmwValue.PEDAL], Channel.TIMING to values[BmwValue.TIMING],
                Channel.FUEL_LOW to bar(BmwValue.FUEL_LOW), Channel.FUEL_HIGH to bar(BmwValue.FUEL_HIGH),
            ).mapNotNull { (c, v) -> v?.let { c to it } }.toMap(),
        )
    }

    override suspend fun check(): String {
        standard?.let { return it.check() }
        if (values[BmwValue.SPEED] != 0f) return "Stop the car with the ignition on, then run the check again."
        val out = StringBuilder("Z4 gauges car check, MHD adapter\n")
        out.append("Raw  $raw\n")
        for (v in BmwValue.entries) out.append("${v.name}  %04X  ->  ".format(v.code)).append(values[v]?.let { "$it ${v.unit}" } ?: "refused").append('\n')
        for (request in listOf("0100", "0120", "0140")) out.append("Standard  $request  ->  ${ObdOverBmw(bus).command(request)}\n")
        return out.toString()
    }

    private companion object {
        const val DEFINE: Byte = 0x2C
        const val READ: Byte = 0x21
        const val RECORD: Byte = 0xF0.toByte()
        const val SHORT = 10
        const val SILENT_LIMIT = 3
        const val SEA_LEVEL = 1.013f
        const val TANK_LITRES = 55f
    }
}

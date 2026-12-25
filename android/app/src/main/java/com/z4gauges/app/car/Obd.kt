package com.z4gauges.app.car

import com.z4gauges.app.data.DriveMode
import com.z4gauges.app.data.Gear
import java.io.IOException

/** Why there are no readings from the car, in words that can be shown on screen. */
class CarProblem(message: String, val needsUser: Boolean = false) : IOException(message)

/** One request to the dongle and its answer. Throws [CarProblem] when the connection is gone. */
interface Link {
    suspend fun command(text: String, timeoutMs: Long = 4_000): String
}

/** Standard OBD readings used by the app, all from service 01 (read current data). */
enum class Pid(val code: Int, val bytes: Int, val decode: (IntArray) -> Float) {
    LOAD(0x04, 1, { it[0] * 100f / 255f }),
    COOLANT(0x05, 1, { it[0] - 40f }),
    FUEL_LOW(0x0A, 1, { it[0] * 3 / 100f }),
    MANIFOLD(0x0B, 1, { it[0].toFloat() }),
    RPM(0x0C, 2, { (it[0] * 256 + it[1]) / 4f }),
    SPEED(0x0D, 1, { it[0].toFloat() }),
    TIMING(0x0E, 1, { it[0] / 2f - 64f }),
    INTAKE(0x0F, 1, { it[0] - 40f }),
    AIR_FLOW(0x10, 2, { (it[0] * 256 + it[1]) / 100f }),
    THROTTLE(0x11, 1, { it[0] * 100f / 255f }),
    FUEL_HIGH(0x23, 2, { (it[0] * 256 + it[1]) / 10f }),
    FUEL_LEVEL(0x2F, 1, { it[0] * 100f / 255f }),
    AIR_PRESSURE(0x33, 1, { it[0].toFloat() }),
    OUTSIDE(0x46, 1, { it[0] - 40f }),
    OIL(0x5C, 1, { it[0] - 40f }),
    FUEL_RATE(0x5E, 2, { (it[0] * 256 + it[1]) / 20f });

    companion object { fun of(code: Int) = entries.firstOrNull { it.code == code } }
}

/** Reads the dongle's text answers. */
object Obd {
    /** The messages in an answer as bytes, with long messages put together from their numbered lines. */
    fun messages(reply: String): List<IntArray> {
        val lines = reply.uppercase().split('\r', '\n').map { it.replace(" ", "").trim() }.filter { it.isNotEmpty() }
        val out = mutableListOf<IntArray>()
        var length = 0
        var long: StringBuilder? = null
        fun close() {
            long?.let { text -> if (text.length >= length * 2) bytes(text.substring(0, length * 2))?.let(out::add) }
            long = null
        }
        for (line in lines) {
            val part = line.substringAfter(':', "")
            when {
                line.length == 3 && line.all { it in '0'..'9' || it in 'A'..'F' } -> { close(); length = line.toInt(16); long = StringBuilder() }
                line.length > 2 && line[1] == ':' -> long?.append(part)
                else -> { close(); bytes(line)?.let(out::add) }
            }
        }
        close()
        return out
    }

    private fun bytes(hex: String): IntArray? {
        if (hex.isEmpty() || hex.length % 2 != 0 || hex.any { it !in '0'..'9' && it !in 'A'..'F' }) return null
        return IntArray(hex.length / 2) { hex.substring(it * 2, it * 2 + 2).toInt(16) }
    }

    /** Readings from a service 01 answer. Anything not understood is left out, never guessed. */
    fun readings(reply: String): Map<Pid, Float> {
        val out = mutableMapOf<Pid, Float>()
        for (m in messages(reply)) {
            if (m.firstOrNull() != 0x41) continue
            var i = 1
            while (i < m.size) {
                val pid = Pid.of(m[i]) ?: break
                val end = i + 1 + pid.bytes
                if (end > m.size) break
                out[pid] = pid.decode(m.copyOfRange(i + 1, end))
                i = end
            }
        }
        return out
    }

    /** The PIDs the car says it supports, from the answer to 0100, 0120 and so on; null if it did not answer. */
    fun supported(reply: String, base: Int): Set<Int>? {
        val m = messages(reply).firstOrNull { it.size >= 6 && it[0] == 0x41 && it[1] == base } ?: return null
        return (0 until 32).filter { m[2 + it / 8] and (0x80 shr (it % 8)) != 0 }.map { base + 1 + it }.toSet()
    }

    /**
     * The data one of BMW's modules gives for [code], from an answer with headers such as "618F10562DA2E0303": the module, F1 for
     * the tester, the length and the message. Of a long message only the first part, which holds all that is used here. Null for anything else.
     */
    fun module(reply: String, module: Int, code: Int): IntArray? {
        val start = "6%02XF1".format(module)
        for (line in reply.uppercase().split('\r', '\n').map { it.replace(" ", "").trim() }) {
            if (!line.startsWith(start)) continue
            val m = bytes(line.drop(start.length)) ?: continue
            val from = when (m.firstOrNull()?.shr(4)) { 0 -> 1; 1 -> 2; else -> continue }
            val to = if (from == 1) minOf(m.size, 1 + m[0]) else m.size
            if (to - from > 3 && m[from] == 0x62 && m[from + 1] == code shr 8 && m[from + 2] == code and 0xFF) return m.copyOfRange(from + 3, to)
        }
        return null
    }

    /** Percent of charge in tenths, from the hybrid battery. */
    fun hybridCharge(data: IntArray): Float? = if (data.size < 2) null else ((data[0] * 256 + data[1]) / 10f).takeIf { it <= 100f }

    /**
     * The first byte is 0 for P, 1 for R and 2 for N, and from 3 on the gears, where 10 is written 0x10. The second one follows the
     * lever: 3 in D and 4 in M. Cars are also said to give 5 in S, where the gearbox still changes by itself.
     */
    fun gear(data: IntArray): Gear? {
        if (data.size < 2) return null
        return when (val n = data[0]) {
            0 -> Gear(Gear.PARK, null)
            1 -> Gear(Gear.REVERSE, null)
            2 -> Gear(Gear.NEUTRAL, null)
            in 3..9, 0x10 -> Gear((if (n == 0x10) 10 else n) - 2, when (data[1]) { 3, 5 -> false; 4 -> true; else -> null })
            else -> null
        }
    }

    fun driveMode(data: IntArray): DriveMode? = data.firstOrNull()?.let(DriveMode::of)

    /** Battery voltage from ATRV, such as "14.2V". */
    fun volts(reply: String): Float? =
        Regex("""(\d{1,2}\.\d)\s*V""", RegexOption.IGNORE_CASE).find(reply)?.groupValues?.get(1)?.toFloatOrNull()
}

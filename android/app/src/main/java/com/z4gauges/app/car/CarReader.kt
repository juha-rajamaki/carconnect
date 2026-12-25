package com.z4gauges.app.car

import com.z4gauges.app.data.Channel
import com.z4gauges.app.data.Engine
import com.z4gauges.app.data.Readings
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Reads the engine computer, whichever adapter is used. */
interface EngineReader {
    /** False while the engine computer does not answer, for example when the ignition is off. */
    val answering: Boolean
    val sensorCount: Int
    suspend fun setUpDongle()
    suspend fun findEngine(): Boolean
    suspend fun read(): Readings
    suspend fun check(): String
}

/**
 * Talks to the engine computer through the dongle. It only ever sends the fixed read requests in
 * this file: nothing is written to the car and no fault codes are cleared.
 */
class CarReader(
    private val link: Link,
    private val clock: () -> Long,
    private val motion: () -> Pair<Float, Float> = { 0f to 0f },
    /** Fuel use needs an extra request, so it is asked only when it is shown. */
    private val wantFuel: () -> Boolean = { false },
    private val engine: Engine = Engine.N54,
) : EngineReader {
    private var supported = emptySet<Int>()
    private var header = "7E0"
    private var grouped = true
    private val values = mutableMapOf<Pid, Float>()
    private var volts: Float? = null
    private var silent = 0
    private var slowAt = -60_000L
    private var voltsAt = -60_000L
    private var fuelAt = -60_000L

    override val answering get() = silent < SILENT_LIMIT
    override val sensorCount get() = Pid.entries.count { it.code in supported && it != Pid.AIR_PRESSURE }

    /** Resets the dongle and sets it up for short answers. */
    override suspend fun setUpDongle() {
        link.command("ATWS")
        for (c in listOf("ATE0", "ATL0", "ATS0", "ATH0", "ATAT1")) link.command(c)
        volts = Obd.volts(link.command("ATRV"))
    }

    /** Finds the engine computer and asks which readings it has. */
    override suspend fun findEngine(): Boolean {
        // These cars use 11-bit CAN at 500 kbit/s. Some cars answer only the shared address 7DF.
        for (h in listOf("7E0", "7DF")) {
            for (c in listOf("ATSP6", "ATSH$h", "ATCRA7E8")) link.command(c)
            val first = Obd.supported(link.command("0100", 10_000), 0) ?: continue
            header = h
            supported = first
            for (base in listOf(0x20, 0x40)) {
                if (base !in supported) break
                supported = supported + (Obd.supported(link.command("01%02X".format(base)), base) ?: break)
            }
            silent = 0
            return true
        }
        return false
    }

    /** One round of requests. Values the car stops answering disappear instead of standing still. */
    override suspend fun read(): Readings {
        val fast = ask(FAST)
        silent = if (fast.isEmpty()) silent + 1 else 0
        if (!answering) values.clear()
        val now = clock()
        if (answering && now - slowAt >= 2_000) { slowAt = now; ask(SLOW) }
        if (!wantFuel()) FUEL.forEach(values::remove)
        else if (answering && now - fuelAt >= 500) { fuelAt = now; ask(FUEL.filter { it.code in supported }.take(1)) }
        if (now - voltsAt >= 5_000) { voltsAt = now; volts = Obd.volts(link.command("ATRV")) }
        if (!answering) delay(pause(silent))
        return snapshot()
    }

    private suspend fun ask(wanted: List<Pid>): Map<Pid, Float> {
        val pids = wanted.filter { it.code in supported }
        if (pids.isEmpty()) return emptyMap()
        var got = if (grouped) pids.chunked(6).fold(emptyMap<Pid, Float>()) { all, g -> all + request(g) } else emptyMap()
        if (got.isEmpty() && (pids.size > 1 || !grouped)) {
            got = pids.fold(emptyMap()) { all, p -> all + request(listOf(p)) }
            // The car answers one at a time but not in groups.
            if (got.size > 1) grouped = false
        }
        for (p in pids) got[p].let { if (it == null) values.remove(p) else values[p] = it }
        return got
    }

    private suspend fun request(pids: List<Pid>) =
        Obd.readings(link.command("01" + pids.joinToString("") { "%02X".format(it.code) })).filterKeys { it in pids }

    private fun snapshot(): Readings {
        val (lateral, forward) = motion()
        val boost = values[Pid.MANIFOLD]?.let { (it - (values[Pid.AIR_PRESSURE] ?: SEA_LEVEL)) / 100f }
        return Readings(
            timeMs = clock(), speed = values[Pid.SPEED], rpm = values[Pid.RPM], gLateral = lateral, gForward = forward,
            outside = values[Pid.OUTSIDE], fuelLevel = values[Pid.FUEL_LEVEL],
            fuelRate = values[Pid.FUEL_RATE] ?: values[Pid.AIR_FLOW]?.let { it * LITRES_PER_HOUR },
            channels = listOf(
                Channel.OIL to values[Pid.OIL], Channel.COOLANT to values[Pid.COOLANT], Channel.INTAKE to values[Pid.INTAKE],
                Channel.BOOST to boost, Channel.BATTERY to volts, Channel.LOAD to values[Pid.LOAD],
                Channel.THROTTLE to values[Pid.THROTTLE], Channel.TIMING to values[Pid.TIMING],
                Channel.FUEL_LOW to values[Pid.FUEL_LOW], Channel.FUEL_HIGH to values[Pid.FUEL_HIGH],
            ).mapNotNull { (c, v) -> v?.let { c to it } }.toMap(),
        )
    }

    /**
     * Collects the raw answers needed to add the BMW-only readings. The three BMW requests, for the N54 only, ask
     * the engine computer to report a current state (service 30, option 01); they do not operate anything.
     * The report leaves out the chassis number.
     */
    override suspend fun check(): String {
        if (values[Pid.SPEED] != 0f) return "Stop the car with the ignition on, then run the check again."
        val out = StringBuilder("Z4 gauges car check, ${engine.code}\n")
        suspend fun log(name: String, command: String) {
            val reply = link.command(command).split('\r', '\n').map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" | ")
            out.append("$name  $command  ->  ${reply.take(300)}\n")
        }
        log("Dongle", "STI"); log("Protocol", "ATDP"); log("Battery", "ATRV")
        out.append("Now: ${snapshot().channels.entries.joinToString { "${it.key.label} ${it.key.format(it.value)}" }}\n")
        for (base in listOf(0x00, 0x20, 0x40)) log("Supported", "01%02X".format(base))
        if (!engine.bmwRequests) return out.toString()
        try {
            for (c in listOf("ATH1", "ATSH6F1", "ATCEA12", "ATCRA612", "ATFCSH6F1", "ATFCSD12300000", "ATFCSM1")) link.command(c)
            log("Oil sensor", "300E01"); log("High fuel pressure", "301A01"); log("Low fuel pressure", "303F01")
        } finally {
            // Back to normal requests, even when the check is cut short; the reset also undoes the BMW addressing.
            withContext(NonCancellable) {
                withTimeoutOrNull(6_000) {
                    try {
                        setUpDongle()
                        for (c in listOf("ATSP6", "ATSH$header", "ATCRA7E8")) link.command(c)
                    } catch (_: CarProblem) { /* the next request reports the lost connection */ }
                } ?: out.clear()
            }
        }
        if (out.isEmpty()) throw CarProblem("The dongle stopped answering")
        return out.toString()
    }

    companion object {
        /** Waits longer after about a minute without answers, so a parked car can go to sleep. */
        fun pause(tries: Int) = if (tries < 40) 1_000L else 20_000L
        private const val SILENT_LIMIT = 3
        private const val SEA_LEVEL = 101.3f
        /** From grams of air per second, with 14.7 g of air for each gram of petrol and 745 g of petrol in a litre. */
        const val LITRES_PER_HOUR = 3600f / (14.7f * 745f)
        /** The first one the car has is used. */
        private val FUEL = listOf(Pid.FUEL_RATE, Pid.AIR_FLOW)
        private val FAST = listOf(Pid.SPEED, Pid.RPM, Pid.MANIFOLD, Pid.THROTTLE, Pid.LOAD, Pid.TIMING)
        private val SLOW = listOf(Pid.COOLANT, Pid.INTAKE, Pid.OIL, Pid.AIR_PRESSURE, Pid.OUTSIDE, Pid.FUEL_HIGH, Pid.FUEL_LOW, Pid.FUEL_LEVEL)
    }
}

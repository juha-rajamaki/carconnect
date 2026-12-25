package com.z4gauges.app.car

import com.z4gauges.app.data.Channel
import com.z4gauges.app.data.Engine
import com.z4gauges.app.data.DriveMode
import com.z4gauges.app.data.Gear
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
    /** The gear needs its own requests to the gearbox, so it is asked only when it is shown. */
    private val wantGear: () -> Boolean = { false },
    /** The driving mode likewise, from the body computer. */
    private val wantMode: () -> Boolean = { false },
) : EngineReader {
    private val battery = Module(0x07, 0xDDBC, 30_000, long = true)
    private val gearbox = Module(0x18, 0xDA2E, 1_000, long = false)
    /** This number can be written too, with another service, which this app never uses. */
    private val body = Module(0x40, 0xE468, 3_000, long = false)
    private val modules = listOf(gearbox, body, battery)
    private var mode: DriveMode? = null
    private var charge: Float? = null
    private var gear: Gear? = null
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
            modules.forEach { it.reset() }
            return true
        }
        return false
    }

    /** One round of requests. Values the car stops answering disappear instead of standing still. */
    override suspend fun read(): Readings {
        val fast = ask(FAST)
        silent = if (fast.isEmpty()) silent + 1 else 0
        if (!answering) { values.clear(); charge = null; gear = null; mode = null; modules.forEach { it.reset() } }
        val now = clock()
        if (answering && now - slowAt >= 2_000) { slowAt = now; ask(SLOW) }
        if (!wantFuel()) FUEL.forEach(values::remove)
        else if (answering && now - fuelAt >= 500) { fuelAt = now; ask(FUEL.filter { it.code in supported }.take(1)) }
        if (engine.moduleRequests && answering) {
            // Forgetting the time makes a gauge that comes back on the screen ask at once.
            val wanted = mapOf(gearbox to wantGear(), body to wantMode(), battery to true)
            wanted.forEach { (m, on) -> if (!on) m.at = null }
            if (wanted[gearbox] == false) gear = null
            if (wanted[body] == false) mode = null
            // One in each round, the one that has waited longest, so that the speed and the revs do not stop for long.
            when (val m = modules.filter { wanted[it] == true && it.due(now) }.minByOrNull { it.at ?: Long.MIN_VALUE }) {
                gearbox -> gear = askModule(m, now)?.let(Obd::gear)
                body -> mode = askModule(m, now)?.let(Obd::driveMode)
                battery -> charge = askModule(m, now)?.let(Obd::hybridCharge)
            }
        }
        if (now - voltsAt >= 5_000) { voltsAt = now; volts = Obd.volts(link.command("ATRV")) }
        if (!answering) delay(pause(silent))
        return snapshot()
    }

    /**
     * Another computer in the car, [address], with the value asked from it. A [long] answer comes in parts, which the dongle has to
     * confirm. One that does not answer is asked only now and then.
     */
    private class Module(val address: Int, val code: Int, val everyMs: Long, val long: Boolean) {
        var at: Long? = null
        var misses = 0
        fun due(now: Long) = at.let { it == null || now - it >= if (misses < 3) everyMs else 120_000 }
        fun reset() { at = null; misses = 0 }
    }

    /** Asks for one value with service 22, read data, and turns the dongle back to the engine computer. */
    private suspend fun askModule(m: Module, now: Long): IntArray? {
        m.at = now
        val a = "%02X".format(m.address)
        for (c in listOf("ATH1", "ATSH6F1", "ATCEA$a", "ATCRA6$a")) link.command(c)
        if (m.long) for (c in listOf("ATFCSH6F1", "ATFCSD${a}300000", "ATFCSM1")) link.command(c)
        var data: IntArray? = null
        for (attempt in 1..2) {
            val reply = link.command("22%04X".format(m.code))
            data = Obd.module(reply, m.address, m.code)
            // 7F2278 means that the answer is still coming.
            if (data != null || "7F2278" !in reply.replace(" ", "")) break
        }
        if (m.long) link.command("ATFCSM0")
        for (c in listOf("ATCEA", "ATH0", "ATSH$header", "ATCRA7E8")) link.command(c)
        if (data != null) m.misses = 0 else m.misses++
        return data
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
            fuelRate = values[Pid.FUEL_RATE] ?: values[Pid.AIR_FLOW]?.let { it * LITRES_PER_HOUR }, gear = gear, mode = mode,
            channels = listOf(
                Channel.OIL to values[Pid.OIL], Channel.COOLANT to values[Pid.COOLANT], Channel.INTAKE to values[Pid.INTAKE],
                Channel.BOOST to boost, Channel.BATTERY to volts, Channel.LOAD to values[Pid.LOAD],
                Channel.THROTTLE to values[Pid.THROTTLE], Channel.TIMING to values[Pid.TIMING],
                Channel.FUEL_LOW to values[Pid.FUEL_LOW], Channel.FUEL_HIGH to values[Pid.FUEL_HIGH], Channel.HYBRID to charge,
            ).mapNotNull { (c, v) -> v?.let { c to it } }.toMap(),
        )
    }

    /**
     * Collects the raw answers needed to add the BMW-only readings. The three BMW requests for the N54 ask
     * the engine computer to report a current state (service 30, option 01); they do not operate anything. The three for the G20 only read (service 22).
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
        if (!engine.bmwRequests && !engine.moduleRequests) return out.toString()
        try {
            if (engine.moduleRequests) {
                link.command("ATH1"); link.command("ATSH6F1"); link.command("ATFCSH6F1")
                for ((name, m) in listOf("Hybrid battery" to battery, "Gear" to gearbox, "Drive mode" to body)) {
                    val a = "%02X".format(m.address)
                    for (c in listOf("ATCEA$a", "ATCRA6$a", "ATFCSD${a}300000", "ATFCSM1")) link.command(c)
                    log(name, "22%04X".format(m.code))
                }
                return out.toString()
            }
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

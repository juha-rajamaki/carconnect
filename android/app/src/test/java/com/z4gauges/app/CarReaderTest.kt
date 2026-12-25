package com.z4gauges.app

import com.z4gauges.app.car.*
import com.z4gauges.app.data.Channel
import com.z4gauges.app.data.DriveMode
import com.z4gauges.app.data.Engine
import com.z4gauges.app.data.Gear
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** Answers like an OBDLink with an engine behind it. */
class FakeCar(var ignition: Boolean = true, val groups: Boolean = true, val oil: Boolean = false, val shared: Boolean = false) : Link {
    val sent = mutableListOf<String>()
    var speed = 0
    private var header = ""
    var extra = emptyMap<Int, String>()
    /** Answers of other computers, by header and request. */
    var modules = emptyMap<Pair<String, String>, String>()
    private val data get() = mapOf(
        0x04 to "80", 0x05 to "82", 0x0B to "C8", 0x0C to "1AF8", 0x0D to "%02X".format(speed), 0x0E to "90", 0x0F to "46", 0x11 to "FF",
        0x33 to "64", 0x46 to "2F") + (if (oil) mapOf(0x5C to "8C") else emptyMap()) + extra

    override suspend fun command(text: String, timeoutMs: Long): String {
        sent += text
        if (text.startsWith("ATSH")) header = text.drop(4)
        return when {
            text == "ATRV" -> "14.2V\r\r"
            text.startsWith("AT") || text == "STI" -> "OK\r\r"
            !ignition || (shared && header == "7E0") -> "NO DATA\r\r"
            text.startsWith("30") -> "612F1057F3022\r\r"
            text.startsWith("22") -> modules[header to text] ?: "NO DATA\r\r"
            text in listOf("0100", "0120", "0140") -> bitmap(text.drop(2).toInt(16))
            else -> values(text.drop(2).chunked(2).map { it.toInt(16) })
        }
    }
    private fun bitmap(base: Int): String {
        var bits = 0L
        for (p in data.keys + listOf(0x20, 0x40)) if (p in base + 1..base + 32) bits = bits or (1L shl (32 - (p - base)))
        return "41%02X%08X\r\r".format(base, bits)
    }
    private fun values(pids: List<Int>): String {
        if (pids.size > 1 && !groups) return "NO DATA\r\r"
        val hex = "41" + pids.filter { it in data }.joinToString("") { "%02X".format(it) + data[it] }
        if (hex.length <= 14) return "$hex\r\r"
        val padded = hex.padEnd(12 + ((hex.length - 12 + 13) / 14) * 14, '0')
        return "%03X\r0:%s\r".format(hex.length / 2, padded.take(12)) +
            padded.drop(12).chunked(14).mapIndexed { i, s -> "%X:%s\r".format((i + 1) % 16, s) }.joinToString("") + "\r"
    }
}

private val SETTINGS = setOf(
    "ATWS", "ATE0", "ATL0", "ATS0", "ATH0", "ATAT1", "ATRV", "ATSP6", "ATSH7E0", "ATCRA7E8", "ATDP",
    "ATH1", "ATSH6F1", "ATCEA12", "ATCRA612", "ATFCSH6F1", "ATFCSD12300000", "ATFCSM1",
)

class CarReaderTest {
    private var time = 0L
    private fun reader(car: FakeCar) = CarReader(car, { time += 100; time })

    @Test fun readsTheCar() = runBlocking {
        val car = FakeCar()
        val r = reader(car).run { setUpDongle(); assertTrue(findEngine()); assertEquals(9, sensorCount); read() }
        assertEquals(1726f, r.rpm!!, 0.01f); assertEquals(0f, r.speed!!, 0f); assertEquals(7f, r.outside!!, 0f)
        assertEquals(90f, r[Channel.COOLANT]!!, 0f); assertEquals(1.0f, r[Channel.BOOST]!!, 0.001f)
        assertEquals(8f, r[Channel.TIMING]!!, 0f); assertEquals(14.2f, r[Channel.BATTERY]!!, 0.001f)
        assertNull("oil must not be made up", r[Channel.OIL])
        assertTrue(car.sent.contains("010D0C0B11040E"))
    }

    @Test fun theB48sGearAndHybridBatteryAreRead() = runBlocking {
        var want = true
        val car = FakeCar().apply { modules = mapOf(("6F1" to "22DDBC") to "607F1100962DDBC0201\r607F121034D006EFFFF\r\r", ("6F1" to "22DA2E") to "618F10562DA2E0703\r\r") }
        val reader = CarReader(car, { time += 100; time }, engine = Engine.B48, wantGear = { want })
        reader.setUpDongle(); assertTrue(reader.findEngine())
        assertNull("one of them in each round", reader.read()[Channel.HYBRID])
        val r = reader.read()
        assertEquals(51.3f, r[Channel.HYBRID]!!, 0.01f); assertEquals(Gear(5, false), r.gear); assertEquals(1726f, r.rpm!!, 0.01f)
        assertEquals("back to the engine", listOf("ATCEA", "ATH0", "ATSH7E0", "ATCRA7E8"), car.sent.takeLast(4))
        want = false; car.sent.clear()
        assertNull(reader.read().gear); assertTrue(car.sent.none { it.startsWith("22") })
        // A car without a hybrid battery is asked less and less.
        val plain = FakeCar(); val other = CarReader(plain, { time += 40_000; time }, engine = Engine.B48)
        other.setUpDongle(); other.findEngine(); repeat(9) { assertNull(other.read()[Channel.HYBRID]) }
        assertTrue(plain.sent.count { it == "22DDBC" } in 4..7)
        val n54 = FakeCar(); reader(n54).run { setUpDongle(); findEngine(); read() }; assertTrue(n54.sent.none { it.startsWith("22") })
    }

    @Test fun theDrivingModeIsReadOnlyWhenShown() = runBlocking {
        var want = false
        val car = FakeCar().apply { modules = mapOf(("6F1" to "22E468") to "640F10462E46814\r\r") }
        val reader = CarReader(car, { time += 4_000; time }, engine = Engine.B48, wantMode = { want })
        reader.setUpDongle(); assertTrue(reader.findEngine())
        assertNull(reader.read().mode); assertTrue("22E468" !in car.sent)
        want = true; assertEquals(DriveMode.ELECTRIC, reader.read().mode)
        want = false; assertNull(reader.read().mode); want = true; assertEquals("asked at once when it is back", DriveMode.ELECTRIC, reader.read().mode)
        car.modules = mapOf(("6F1" to "22E468") to "640F1037F2231\r\r"); reader.read(); assertNull("an old mode must not stay", reader.read().mode)
        assertTrue("the mode is never changed", car.sent.none { it.startsWith("2E") })
        fun mode(hex: String) = Obd.module("640F10462E468$hex\r", 0x40, 0xE468)?.let(Obd::driveMode)
        assertEquals(DriveMode.HYBRID_SPORT, mode("0F")); assertEquals(DriveMode.COMFORT, mode("04")); assertEquals(DriveMode.BATTERY_CONTROL, mode("16"))
        for (bad in listOf("00", "0B", "3F", "FF", "")) assertNull(bad, mode(bad))
    }

    @Test fun readsGearsAndNeverGuesses() {
        fun gear(hex: String) = Obd.module("618F10562DA2E$hex\r", 0x18, 0xDA2E)?.let(Obd::gear)
        assertEquals(Gear(Gear.PARK, null), gear("0007")); assertEquals(Gear(Gear.REVERSE, null), gear("0101")); assertEquals(Gear(Gear.NEUTRAL, null), gear("0202"))
        assertEquals(Gear(1, false), gear("0303")); assertEquals(Gear(7, true), gear("0904")); assertEquals(Gear(8, false), gear("1003")); assertEquals(Gear(2, null), gear("0409")); assertEquals("S changes gear by itself", Gear(3, false), gear("0505"))
        assertNull(gear("FF03")); assertNull(gear("0A03"))
        for (bad in listOf("", "NO DATA", "618F1037F2231", "618F1037F2278", "607F10562DA2E0303", "618F10562DA120303", "618F105", "618F1", "618F121034D006EFFFF"))
            assertNull(bad, Obd.module(bad, 0x18, 0xDA2E))
        assertNull(Obd.hybridCharge(intArrayOf(0xFF, 0xFF))); assertNull(Obd.hybridCharge(intArrayOf(1)))
        assertEquals(90.7f, Obd.hybridCharge(Obd.module("607 F1 10 09 62 DD BC 03 8B\r607 F1 21 03 0C 00 F6 FF FF", 0x07, 0xDDBC)!!)!!, 0.01f)
    }

    @Test fun theB48IsOnlySentReadRequests() = runBlocking {
        val car = FakeCar(oil = true)
        val reader = CarReader(car, { time += 100; time }, engine = Engine.B48)
        reader.setUpDongle(); assertTrue(reader.findEngine())
        val r = reader.read()
        assertEquals(1726f, r.rpm!!, 0.01f); assertEquals(1.0f, r[Channel.BOOST]!!, 0.001f); assertEquals(100f, r[Channel.OIL]!!, 0f)
        val report = reader.check()
        assertTrue(report, report.startsWith("Z4 gauges car check, B48") && "0140" in report)
        assertTrue(report, "22DDBC" in report && "22DA2E" in report && "22E468" in report)
        val modules = setOf("ATFCSM0", "ATCEA", "ATCEA07", "ATCRA607", "ATFCSD07300000", "ATCEA18", "ATCRA618", "ATFCSD18300000", "22DDBC", "22DA2E", "ATCEA40", "ATCRA640", "ATFCSD40300000", "22E468")
        val allowed = SETTINGS - setOf("ATCEA12", "ATCRA612", "ATFCSD12300000") + modules + "STI"
        assertEquals(emptyList<String>(), car.sent.filter { it !in allowed && !it.startsWith("01") })
    }

    @Test fun readsOilWhenTheCarHasIt() = runBlocking {
        assertEquals(100f, reader(FakeCar(oil = true)).run { setUpDongle(); findEngine(); read() }[Channel.OIL]!!, 0f)
    }

    @Test fun readsFuelOnlyWhenItIsShown() = runBlocking {
        var want = false
        suspend fun first(car: FakeCar): Pair<CarReader, Float?> {
            val r = CarReader(car, { time += 100; time }, wantFuel = { want })
            r.setUpDongle(); r.findEngine(); return r to r.read().fuelRate
        }
        val direct = FakeCar().apply { extra = mapOf(0x2F to "80", 0x5E to "00C8", 0x10 to "03E8") }
        val (reader, none) = first(direct)
        assertNull(none); assertTrue(direct.sent.none { it == "015E" || it == "0110" })
        want = true
        val r = reader.read()
        assertEquals(10f, r.fuelRate!!, 0f); assertEquals(50.2f, r.fuelLevel!!, 0.1f); assertTrue("0110" !in direct.sent)
        assertEquals("from air flow", 3.29f, first(FakeCar().apply { extra = mapOf(0x10 to "03E8") }).second!!, 0.01f)
        assertNull("not made up", first(FakeCar()).second)
        want = false
        assertNull(reader.read().fuelRate)
    }

    @Test fun fallsBackToSingleRequests() = runBlocking {
        val car = FakeCar(groups = false)
        val r = reader(car).run { setUpDongle(); findEngine(); read(); car.sent.clear(); read() }
        assertEquals(1726f, r.rpm!!, 0.01f)
        assertTrue(car.sent.none { it.length > 4 })
    }

    @Test fun fallsBackToTheSharedAddress() = runBlocking {
        val car = FakeCar(shared = true)
        assertTrue(reader(car).run { setUpDongle(); findEngine() })
        assertTrue(car.sent.contains("ATSH7DF"))
    }

    @Test fun valuesDisappearWithTheIgnitionAndComeBack() = runBlocking {
        val car = FakeCar()
        val reader = reader(car)
        assertTrue(reader.run { setUpDongle(); findEngine() })
        reader.read()
        car.ignition = false
        val off = reader.read()
        assertNull(off.speed); assertNull(off.rpm)
        reader.read(); val later = reader.read()
        assertFalse(reader.answering)
        assertEquals(setOf(Channel.BATTERY), later.channels.keys)
        car.ignition = true
        assertNotNull(reader.read().speed); assertTrue(reader.answering)
        assertFalse(reader(FakeCar(ignition = false)).run { setUpDongle(); findEngine() })
    }

    @Test fun carCheckOnlyRunsStandingStillAndRestoresTheDongle() = runBlocking {
        val car = FakeCar()
        val reader = reader(car)
        reader.setUpDongle(); reader.findEngine()
        car.speed = 30; reader.read(); car.sent.clear()
        assertTrue(reader.check().startsWith("Stop the car")); assertTrue(car.sent.isEmpty())
        car.speed = 0; reader.read(); car.sent.clear()
        assertTrue(reader.check().contains("300E01  ->  612F1057F3022"))
        assertEquals(listOf("ATSP6", "ATSH7E0", "ATCRA7E8"), car.sent.takeLast(3))
        assertNotNull(reader.read().rpm)
    }

    @Test fun onlyReadRequestsAreSent() = runBlocking {
        val car = FakeCar(oil = true)
        reader(car).run { setUpDongle(); findEngine(); read(); check() }
        for (c in car.sent) assertTrue(c, c in SETTINGS || c == "STI" || c.startsWith("01") || c in listOf("300E01", "301A01", "303F01"))
    }

    @Test fun aCheckCutShortStillRestoresTheDongle() = runBlocking {
        val car = FakeCar()
        val stuck = object : Link {
            override suspend fun command(text: String, timeoutMs: Long): String {
                if (text == "300E01") kotlinx.coroutines.awaitCancellation()
                kotlinx.coroutines.yield()
                return car.command(text, timeoutMs)
            }
        }
        val reader = CarReader(stuck, { time += 100; time })
        reader.setUpDongle(); reader.findEngine(); reader.read()
        val job = launch { reader.check() }
        while ("ATFCSM1" !in car.sent) kotlinx.coroutines.yield()
        job.cancelAndJoin()
        assertEquals(listOf("ATSP6", "ATSH7E0", "ATCRA7E8"), car.sent.takeLast(3))
    }

    @Test fun brokenAnswersGiveNothing() {
        for (bad in listOf("", "?", "NO DATA", "CAN ERROR", "UNABLE TO CONNECT", "BUFFER FULL", "41", "410C1A", "7F0112", "00A\r0:410C1AF8", "01\r02", "FFFFFF:zz", "-12\r0:410C1AF8"))
            assertTrue(bad, Obd.readings(bad).isEmpty())
        assertNull(Obd.supported("NO DATA", 0)); assertNull(Obd.volts("?"))
    }

    @Test fun motionFollowsTheTiltOfTheScreen() {
        val (right, forward) = MotionSensor.carAxes(floatArrayOf(0f, 9.81f, 0f), 0)!!
        assertArrayEquals(floatArrayOf(1f, 0f, 0f), right, 0.001f); assertArrayEquals(floatArrayOf(0f, 0f, -1f), forward, 0.001f)
        // A phone turned on its side: natural top points left.
        assertArrayEquals(floatArrayOf(0f, 0f, -1f), MotionSensor.carAxes(floatArrayOf(9.81f, 0f, 0f), 1)!!.second, 0.001f)
        // Leaning back 45 degrees keeps forward level.
        val f = MotionSensor.carAxes(floatArrayOf(0f, 6.94f, 6.94f), 0)!!.second
        assertEquals(0f, f[1] + f[2], 0.001f); assertTrue(f[2] < 0)
    }
}

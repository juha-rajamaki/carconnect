package com.z4gauges.app

import com.z4gauges.app.car.*
import com.z4gauges.app.data.Channel
import com.z4gauges.app.data.Engine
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

    @Test fun theB48IsOnlySentStandardRequests() = runBlocking {
        val car = FakeCar(oil = true)
        val reader = CarReader(car, { time += 100; time }, engine = Engine.B48)
        reader.setUpDongle(); assertTrue(reader.findEngine())
        val r = reader.read()
        assertEquals(1726f, r.rpm!!, 0.01f); assertEquals(1.0f, r[Channel.BOOST]!!, 0.001f); assertEquals(100f, r[Channel.OIL]!!, 0f)
        val report = reader.check()
        assertTrue(report, report.startsWith("Z4 gauges car check, B48") && "0140" in report)
        val allowed = SETTINGS - setOf("ATH1", "ATSH6F1", "ATCEA12", "ATCRA612", "ATFCSH6F1", "ATFCSD12300000", "ATFCSM1") + "STI"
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

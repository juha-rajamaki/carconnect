package com.z4gauges.app

import com.z4gauges.app.car.BmwBus
import com.z4gauges.app.car.BmwReader
import com.z4gauges.app.car.BmwValue
import com.z4gauges.app.car.CarProblem
import com.z4gauges.app.car.ObdOverBmw
import com.z4gauges.app.car.SocketBus
import com.z4gauges.app.car.Telegram
import com.z4gauges.app.data.Channel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import kotlin.concurrent.thread

private fun hex(text: String) = text.replace(" ", "").chunked(2).map { it.toInt(16).toByte() }.toByteArray()

/** Answers like an engine computer that knows the values in [raw]. */
private class FakeEngine(val raw: Map<Int, Int>, val records: Boolean = true) : BmwBus {
    var awake = true
    private var record: List<Pair<Int, Int>>? = null
    fun forget() { record = null }
    override suspend fun ask(request: ByteArray, timeoutMs: Int): ByteArray? = if (awake) reply(request) else null

    fun reply(r: ByteArray): ByteArray {
        fun refuse(why: Int) = byteArrayOf(0x7F, r[0], why.toByte())
        return when (r[0].toInt()) {
            0x2C -> {
                if (!records) return refuse(0x11)
                if (r[2].toInt() == 4) { record = null; return hex("6CF0") }
                val list = r.drop(2).chunked(6).map { d -> ((d[3].toInt() and 0xFF) shl 8 or (d[4].toInt() and 0xFF)) to d[2].toInt() }
                if (list.any { it.first !in raw }) return refuse(0x31)
                record = list
                hex("6CF0")
            }
            0x21 -> record?.fold(hex("61F0")) { all, (code, size) ->
                val v = raw.getValue(code)
                all + if (size == 2) byteArrayOf((v shr 8).toByte(), v.toByte()) else byteArrayOf(v.toByte())
            } ?: refuse(0x31)
            0x01 -> when (r[1].toInt()) {
                0 -> hex("4100 00180000") // revs and speed
                0x0C -> hex("410C 0C80")
                0x0D -> hex("410D 32")
                else -> refuse(0x12)
            }
            else -> refuse(0x11)
        }
    }
}

private val DRIVING = mapOf(
    0x4807 to 3000, 0x4202 to 21708, 0x4201 to 12060, 0x580D to 90, 0x4402 to 985, 0x4300 to 184, 0x4200 to 104, 0x460A to 947,
    0x480B to 128, 0x5A4B to 128, 0x5A49 to 135, 0x4204 to 80, 0x5A2E to 1885, 0x5A2F to 18844, 0x583B to 33, 0x5ABC to 6400,
)

class BmwReaderTest {
    @Test fun buildsShortAndLongMessages() {
        assertArrayEquals(hex("82 12 F1 21 F0 96"), Telegram.build(hex("21F0")))
        val long = Telegram.build(ByteArray(98) { 1 })
        assertEquals(4 + 98 + 1, long.size)
        assertArrayEquals(hex("80 12 F1 62"), long.copyOf(4))
    }

    @Test fun findsAnswersInPiecesAmongEchoesAndNoise() {
        val stream = hex("00 FF") + Telegram.build(hex("21F0")) + Telegram.build(hex("61F00BB8"), to = 0xF1, from = 0x12)
        for (cut in 1 until stream.size) {
            val reader = Telegram.Reader()
            val found = reader.add(stream.copyOf(cut)) + reader.add(stream.copyOfRange(cut, stream.size))
            assertEquals("cut at $cut", 1, found.size)
            assertArrayEquals(hex("61F00BB8"), found[0])
        }
    }

    @Test fun damagedMessageIsNotUsed() {
        val bad = Telegram.build(hex("61F00BB8"), to = 0xF1, from = 0x12).also { it[5] = 0x55 }
        assertTrue(Telegram.Reader().add(bad).isEmpty())
    }

    @Test fun readsEveryValue() = runBlocking {
        val reader = BmwReader(FakeEngine(DRIVING), { 5L }, wantFuel = { true })
        assertTrue(reader.findEngine())
        assertEquals(BmwValue.entries.size - 1, reader.sensorCount)
        val r = reader.read()
        assertEquals(3000f, r.rpm); assertEquals(90f, r.speed)
        assertEquals(0.8f, r[Channel.BOOST]!!, 0.001f)
        assertEquals(98.5f, r[Channel.OIL]!!, 0.01f)
        assertEquals(90f, r[Channel.COOLANT]!!, 0.01f)
        assertEquals(30f, r[Channel.INTAKE]!!, 0.01f)
        assertEquals(14.2f, r[Channel.BATTERY]!!, 0.01f)
        assertEquals(15f, r[Channel.TIMING]!!, 0.01f)
        assertEquals(12f, r.outside!!, 0.01f)
        assertEquals(5f, r[Channel.FUEL_LOW]!!, 0.01f)
        assertEquals(100f, r[Channel.FUEL_HIGH]!!, 0.01f)
        assertEquals(60f, r.fuelLevel!!, 0.01f)
        assertEquals(18.3f, r.fuelRate!!, 0.1f)
    }

    @Test fun oilBelowZero() = runBlocking {
        val reader = BmwReader(FakeEngine(DRIVING + (0x4402 to 0xFFCE)), { 0L })
        reader.findEngine()
        assertEquals(-5f, reader.read()[Channel.OIL]!!, 0.01f)
    }

    @Test fun leavesOutValuesTheCarDoesNotKnow() = runBlocking {
        val reader = BmwReader(FakeEngine(DRIVING - 0x4402), { 0L })
        assertTrue(reader.findEngine())
        val r = reader.read()
        assertNull(r[Channel.OIL])
        assertEquals(3000f, r.rpm)
    }

    @Test fun usesStandardRequestsWhenThereAreNoRecords() = runBlocking {
        val reader = BmwReader(FakeEngine(DRIVING, records = false), { 0L })
        assertTrue(reader.findEngine())
        val r = reader.read()
        assertEquals(800f, r.rpm); assertEquals(50f, r.speed)
        assertEquals(2, reader.sensorCount)
    }

    @Test fun startsAgainAfterTheIgnitionWasOff() = runBlocking {
        val engine = FakeEngine(DRIVING)
        val reader = BmwReader(engine, { 0L })
        reader.findEngine(); reader.read()
        engine.awake = false; engine.forget()
        assertNull(reader.read().rpm) // an old value is never shown as a new one
        assertTrue(reader.answering)
        repeat(2) { reader.read() }
        assertFalse(reader.answering)
        assertNull(reader.read().rpm)
        engine.awake = true
        assertEquals(3000f, reader.read().rpm)
        assertTrue(reader.answering)
    }

    @Test fun shortOrCutAnswersAreNotUsed() = runBlocking {
        val engine = FakeEngine(DRIVING)
        var cut = false
        val reader = BmwReader(object : BmwBus {
            override suspend fun ask(request: ByteArray, timeoutMs: Int) = engine.ask(request, timeoutMs).let { if (cut) it?.copyOf(5) else it }
        }, { 0L })
        reader.findEngine()
        cut = true
        assertNull(reader.read().rpm)
        cut = false
        assertEquals(3000f, reader.read().rpm)
        assertFalse(Telegram.answers(hex("21F0"), hex("7F21")))
        assertFalse(Telegram.answers(hex("21F0"), hex("61")))
        assertFalse(Telegram.answers(hex("21F0"), hex("61F1")))
    }

    @Test fun onlyKnownRequestsReachTheCar() = runBlocking {
        val sent = mutableListOf<String>()
        val obd = ObdOverBmw(object : BmwBus {
            override suspend fun ask(request: ByteArray, timeoutMs: Int): ByteArray? { sent += request.joinToString("") { "%02X".format(it) }; return null }
        })
        for (c in listOf("ATZ", "04", "300E07", "300E01", "010C0D")) obd.command(c)
        assertEquals(listOf("300E01", "010C", "010D"), sent)
    }

    @Test(expected = CarProblem::class) fun closedConnectionIsAProblemAndNotACrash() {
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
            val bus = SocketBus(Socket(server.inetAddress, server.localPort))
            server.accept().close()
            runBlocking { bus.ask(hex("21F0")); bus.ask(hex("21F0")) }
        }
    }

    @Test fun noAnswerMeansNoEngine() = runBlocking {
        assertFalse(BmwReader(FakeEngine(DRIVING).also { it.awake = false }, { 0L }).findEngine())
    }

    /** The real socket code against an adapter that echoes, says it is busy or working, and cuts answers in two. */
    @Test fun worksOverARealSocket() = runBlocking {
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
            val engine = FakeEngine(DRIVING)
            thread(isDaemon = true) {
                server.accept().use { s ->
                    val buffer = ByteArray(1024)
                    var turn = 0
                    while (true) {
                        val n = s.getInputStream().read(buffer)
                        if (n < 0) break
                        val sent = buffer.copyOf(n)
                        val data = sent.copyOfRange(if (sent[0] == 0x80.toByte()) 4 else 3, n - 1)
                        fun back(d: ByteArray) = Telegram.build(d, to = 0xF1, from = 0x12)
                        s.getOutputStream().run {
                            write(sent)
                            when (turn++ % 3) {
                                0 -> write(back(byteArrayOf(0x7F, data[0], 0x21)))
                                1 -> { write(back(byteArrayOf(0x7F, data[0], 0x78))); write(back(engine.reply(data))) }
                                else -> { val a = back(engine.reply(data)); write(a, 0, 3); flush(); Thread.sleep(30); write(a, 3, a.size - 3) }
                            }
                            flush()
                        }
                    }
                }
            }
            SocketBus(Socket(server.inetAddress, server.localPort)).use { bus ->
                val reader = BmwReader(bus, { 0L })
                assertTrue(reader.findEngine())
                repeat(4) { assertEquals(3000f, reader.read().rpm) }
            }
        }
    }
}

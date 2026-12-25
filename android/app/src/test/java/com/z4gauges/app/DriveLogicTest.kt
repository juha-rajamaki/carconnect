package com.z4gauges.app

import com.z4gauges.app.data.*
import org.junit.Assert.*
import org.junit.Test

class DriveLogicTest {
    @Test fun simulatedDriveStaysInsideTheGauges() {
        for (ms in 0L..120_000L step 33) {
            val r = SimulatedDrive.at(ms)
            assertTrue("speed at $ms", r.speed!! in 0f..140f)
            assertTrue("rpm at $ms", r.rpm!! in 700f..7000f)
            assertTrue("boost at $ms", r[Channel.BOOST]!! in -1f..1.5f)
            assertTrue("oil at $ms", r[Channel.OIL]!! in 20f..OilLimits.HOT)
            assertEquals(Channel.entries.toSet(), r.channels.keys)
        }
    }

    @Test fun launchTimerMeasuresZeroToHundred() {
        val timer = LaunchTimer()
        var ms = 0L
        while (!timer.finished && ms < 10_000) { timer.update(SimulatedDrive.at(ms).speed!!, ms); ms += 33 }
        assertEquals(4.9f, timer.seconds!!, 0.1f)
        val result = timer.seconds
        timer.update(130f, ms + 3000)
        assertEquals(result, timer.seconds)
    }

    @Test fun launchTimerIgnoresARollingStart() {
        val timer = LaunchTimer()
        timer.update(60f, 0); timer.update(110f, 3000)
        assertNull(timer.seconds)
        assertFalse(timer.finished)
    }

    @Test fun launchTimerDropsARunThatSlowsDownOrDrags() {
        val slowed = LaunchTimer()
        slowed.update(0f, 0); slowed.update(60f, 3000); slowed.update(50f, 4000); slowed.update(110f, 9000)
        assertNull(slowed.seconds); assertFalse(slowed.finished)
        val dragged = LaunchTimer()
        dragged.update(0f, 0); dragged.update(60f, 5000); dragged.update(61f, 31_000); dragged.update(101f, 40_000)
        assertNull(dragged.seconds); assertFalse(dragged.finished)
    }

    @Test fun alarmRaisesOnceUntilCooled() {
        val alarm = OilAlarm()
        assertFalse(alarm.update(129.9f))
        assertTrue(alarm.update(130f))
        assertFalse(alarm.update(140f))
        assertFalse(alarm.update(125f))
        assertFalse(alarm.update(131f))
        assertFalse(alarm.update(119f))
        assertTrue(alarm.update(130f))
    }

    @Test fun oilStatesFollowLimits() {
        assertEquals(OilState.COLD, OilState.of(59.9f))
        assertEquals(OilState.WARMING, OilState.of(60f))
        assertEquals(OilState.READY, OilState.of(80f))
        assertEquals(OilState.HOT, OilState.of(130f))
    }

    @Test fun numbersUseARealMinusAndNoNegativeZero() {
        assertEquals("−0.72", number(-0.72f, 2))
        assertEquals("0.0", number(-0.01f, 1))
        assertEquals("0", number(-0.4f, 0))
        assertEquals("14.2 V", Channel.BATTERY.format(14.2f))
    }

    @Test fun blackCarIsTheDefault() {
        assertEquals(Car.BLACK, Car.named(null)); assertEquals(Car.BLACK, Car.named("gone")); assertEquals(Car.RED, Car.named("RED"))
        assertEquals("not a Z4", Car.BLACK, Car.named("G20"))
    }

    @Test fun eachEngineHasItsOwnCars() {
        assertEquals(listOf(Car.G20), Car.with(Engine.B48)); assertEquals(listOf(Car.BLACK, Car.RED), Car.with(Engine.N54))
    }

    @Test fun theChosenEngineIsRemembered() {
        assertEquals(Engine.N54, Engine.named(null)); assertEquals(Engine.B48, Engine.named("B48")); assertEquals("not ready", Engine.N54, Engine.named("N52"))
    }

    @Test fun lowFuelWarnsOnceUntilFilledUp() {
        val a = FuelAlarm(25f)
        assertFalse(a.update(60f, 0)); assertFalse("a short dip", a.update(20f, 1_000)); assertFalse(a.update(30f, 5_000)); assertFalse(a.update(25f, 20_000)); assertFalse(a.update(null, 25_000))
        assertFalse(a.update(25f, 30_000)); assertFalse(a.update(25f, 39_000)); assertTrue(a.update(24f, 40_000)); assertFalse("only once", a.update(24f, 90_000))
        assertFalse(a.update(27f, 100_000)); assertFalse(a.update(24f, 120_000)); assertFalse("fuel moved about", a.update(24f, 140_000))
        assertFalse(a.update(80f, 150_000)); a.update(24f, 200_000); assertTrue("low again", a.update(24f, 211_000))
    }

    @Test fun n54AndB48AreEnabled() = assertEquals(listOf(Engine.N54, Engine.B48), Engine.entries.filter { it.enabled })
}

package com.z4gauges.app

import com.z4gauges.app.data.*
import com.z4gauges.app.data.Metric.*
import org.junit.Assert.*
import org.junit.Test

class DashboardTest {
    private var stored: String? = null
    private fun editor() = DashboardEditor(stored) { stored = it }

    @Test fun startsWithTheOriginalGauges() {
        val e = editor()
        assertEquals(listOf(OIL, COOLANT, BATTERY, INTAKE, BOOST), e.shown.gauges); assertNull(e.step)
    }

    @Test fun aGaugeShownTwiceChangesPlaces() {
        val b = Dashboard("a").with(0, BOOST)
        assertEquals(listOf(BOOST, COOLANT, BATTERY, INTAKE, OIL), b.gauges)
        assertEquals(b, b.with(0, BOOST)); assertEquals(SPEED, b.with(2, SPEED).gauges[2])
    }

    @Test fun doneSavesAndSurvivesARestart() {
        editor().run { edit(); put(1, SPEED); assertNull("not before Done", stored); done() }
        assertEquals(SPEED, editor().shown.gauges[1])
        editor().run { edit(); reset(); done() }
        assertEquals(Dashboard.STANDARD, editor().shown.gauges)
    }

    @Test fun saveAsNewLeavesTheOldOneAlone() {
        editor().run {
            edit(); put(0, RPM); go(EditStep.Boards()); go(EditStep.Name(null, "")); type(" Track "); saveName(); done()
        }
        val e = editor()
        assertEquals(listOf("Daily", "Track"), e.saved.all.map { it.name }); assertEquals("Track", e.shown.name); assertEquals(RPM, e.shown.gauges[0])
        e.edit(); e.use(0)
        assertEquals(Dashboard.STANDARD, e.shown.gauges); assertNull(e.step); assertEquals(0, editor().saved.used)
    }

    @Test fun editsRenamesAndDeletes() {
        val e = editor()
        e.edit(); e.go(EditStep.Name(null, "")); e.type("Track"); e.saveName(); e.put(1, LOAD)
        e.go(EditStep.Name(1, "Track")); e.type("daily"); e.saveName()
        assertTrue("name is taken", e.step is EditStep.Name)
        e.type("Race"); e.saveName(); e.editBoard(0)
        assertEquals(listOf("Daily", "Race"), e.saved.all.map { it.name })
        assertEquals("the change was kept", LOAD, e.saved.all[1].gauges[1]); assertEquals("Daily", e.shown.name)
        e.delete(0)
        assertEquals("Race", e.shown.name); assertEquals(LOAD, e.shown.gauges[1])
        e.delete(0); e.done()
        assertEquals("the last one stays", listOf("Race"), editor().saved.all.map { it.name })
        assertEquals(1, Dashboards(List(3) { Dashboard("$it") }, 2).remove(0).used)
    }

    @Test fun unfinishedChangesAreStoredInTheBackground() {
        val e = editor(); e.edit(); e.put(1, SPEED); e.keepSafe()
        assertEquals(SPEED, editor().shown.gauges[1])
        e.go(EditStep.Name(null, "New")); e.saveName()
        assertEquals("the old one is still untouched", COOLANT, editor().saved.all[0].gauges[1])
        assertEquals("x".repeat(15), Dashboard.cleanName("x".repeat(15) + "\uD83D\uDE97"))
    }

    @Test fun backGoesOneStepAtATime() {
        val e = editor()
        e.edit(); e.go(EditStep.Boards()); e.go(EditStep.Name(null, "x")); e.back(); assertEquals(EditStep.Boards(), e.step)
        e.go(EditStep.Boards(0)); e.back(); e.back(); assertEquals(EditStep.Gauges, e.step)
        e.go(EditStep.Pick(2)); e.back(); e.back(); assertNull(e.step)
    }

    @Test fun brokenSavesFallBack() {
        for (bad in listOf(null, "", "x", "9\n", "0\nOIL,OIL\t")) assertEquals(bad, Dashboards(), Dashboards.load(bad))
        for (gauges in listOf("OIL,OIL,BOOST,LOAD,RPM", "OIL,GONE,BOOST,LOAD,RPM", ""))
            assertEquals(Dashboards(listOf(Dashboard("A"))), Dashboards.load("7\n$gauges\tA"))
        val many = Dashboards(listOf(Dashboard("Tab, ä"), Dashboard("B").with(3, OUTSIDE)), 1)
        assertEquals(many, Dashboards.load(many.save()))
        assertEquals("ab", Dashboard.cleanName("a\n\tb")); assertEquals(16, Dashboard.cleanName("x".repeat(99)).length)
    }

    private fun at(ms: Long, speed: Float?, fuel: Float? = null) = Readings(ms, speed, null, 0f, 0f, null, emptyMap(), fuelRate = fuel)

    @Test fun tripAddsUpAndSkipsGaps() {
        val t = TripMeter()
        assertEquals(Trip(), t.update(at(0, 100f)))
        var trip = Trip()
        for (s in 1..36) trip = t.update(at(s * 1000L, 100f, 10f))
        assertEquals(1f, trip.km!!, 0.001f); assertEquals(0.6f, trip.minutes!!, 0.001f)
        assertEquals(100f, trip.averageSpeed!!, 0.01f); assertEquals(10f, trip.fuelUse!!, 0.01f)
        t.update(at(37_000, null)); trip = t.update(at(500_000, 100f)); assertEquals(1f, trip.km!!, 0.001f)
        trip = t.update(at(510_000, 100f)); assertEquals("long gap", 1f, trip.km!!, 0.001f)
        trip = t.update(at(511_000, 100f)); assertEquals("no fuel reading, no change", 10f, trip.fuelUse!!, 0.01f)
        val short = TripMeter(); short.update(at(0, 100f, 10f)); assertNull(short.update(at(1000, 100f, 10f)).fuelUse)
    }

    @Test fun textsAndScales() {
        assertEquals("Ice risk outside", OUTSIDE.title(3f)); assertEquals(Tone.BAD, OUTSIDE.tone(3f))
        assertEquals("Outside", OUTSIDE.title(3.1f)); assertEquals("Outside", OUTSIDE.title(null))
        assertEquals("1:05", TRIP_TIME.text(65.9f)); assertEquals("6350", RPM.text(6354f)); assertEquals("–", FUEL_USE.text(null))
        assertEquals("99.9", TRIP_DISTANCE.text(99.9f)); assertEquals("100", TRIP_DISTANCE.text(99.97f))
        assertEquals(listOf("20", "40", "60", "80", "100", "120", "140", "160"), OIL.scale); assertEquals(28, OIL.segments)
        assertEquals(listOf("−1", "−0.5", "0", "0.5", "1", "1.5"), BOOST.scale); assertEquals(25, BOOST.segments)
        for (m in Metric.entries) { assertTrue(m.name, m.scale.size in 4..9); assertEquals(0, m.segments % (m.scale.size - 1)) }
    }
}

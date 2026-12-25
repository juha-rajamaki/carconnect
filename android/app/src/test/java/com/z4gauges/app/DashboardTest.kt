package com.z4gauges.app

import com.z4gauges.app.data.*
import com.z4gauges.app.data.Metric.*
import org.junit.Assert.*
import org.junit.Test

class DashboardTest {
    private var stored: String? = null
    private fun editor(page: Page = Page.DAILY) = DashboardEditor(page, stored) { stored = it }

    @Test fun startsWithTheOriginalGauges() {
        val e = editor()
        assertEquals(listOf(RPM, MUSIC, BOOST, ENERGY, OIL), e.shown.gauges); assertNull(e.step)
        assertEquals("the oil is a dial", Look.DIAL, e.shown.grid.look(4, OIL, false, e.shown.styles[OIL]))
        for (p in Page.entries) { assertTrue(p.title, p.accepts(p.gauges)); assertEquals(p.title, Dashboards(p).current.name) }
        assertEquals(3, Page.entries.map { it.key }.toSet().size)
    }

    @Test fun aGaugeShownTwiceChangesPlaces() {
        val p = Page.DAILY
        val b = p.put(p.gauges, 0, MUSIC)
        assertEquals(listOf(MUSIC, RPM, BOOST, ENERGY, OIL), b)
        assertEquals(b, p.put(b, 0, MUSIC)); assertEquals(SPEED, p.put(b, 4, SPEED)[4])
    }

    @Test fun largeGaugesStayOutOfSmallPlaces() {
        val t = Page.TRACK; val g = Grid.TRACK
        val all = listOf(BOOST, SPEED, G_FORCE, LAUNCH, PEAK_BOOST, PEAK_RPM, OIL, COOLANT)
        assertFalse(g.fits(3, MUSIC)); assertFalse(g.fits(7, G_FORCE)); assertTrue(g.fits(2, MUSIC)); assertTrue(Page.DAILY.grid.fits(4, MUSIC))
        val changed = t.put(all, 2, OIL, g)
        assertEquals(OIL, changed[2]); assertTrue("$changed", t.accepts(changed, g)); assertFalse(G_FORCE in changed)
        for (slot in all.indices) for (m in Metric.entries) if (g.fits(slot, m)) assertTrue("$slot $m", t.accepts(t.put(all, slot, m, g), g))
        assertEquals("G-force does not fit there", t.gauges, Dashboards.load("0\nBOOST,SPEED,OIL,G_FORCE,LAUNCH,RPM,LOAD,COOLANT\tA", t).current.gauges)
        assertEquals("saved by an older version", Dashboard("A", all, g), Dashboards.load("0\n${all.joinToString(",") { it.name }}\tA", t).current)
    }

    @Test fun theListTellsHowAGaugeLooks() {
        assertEquals(Look.DIAL, Place.TILE.look(BOOST)); assertEquals(Look.DIAL, Place.TILE.look(SPEED)); assertEquals(Look.NUMBER, Place.SMALL.look(BOOST)); assertEquals(Look.NUMBER, Place.NUMBER.look(BOOST))
        assertEquals(Look.BAR, Place.TILE.look(BATTERY)); assertEquals(Look.DIAL, Place.DIAL.look(BATTERY)); assertEquals(Look.DIAL, Place.MAIN.look(ENERGY))
        assertEquals(Look.LEVEL, Place.TILE.look(HYBRID)); assertEquals(Look.NUMBER, Place.SMALL.look(HYBRID))
        assertEquals(Look.LIST, Place.SMALL.look(GEAR)); assertEquals(Look.WORD, Place.SMALL.look(DRIVE_MODE)); assertEquals(Look.LIST, Place.TILE.look(DRIVE_MODE))
        assertEquals(Look.PICTURE, Place.TILE.look(WEATHER)); for (p in Place.entries) assertEquals(Look.PICTURE, p.look(CAR)); assertEquals(Look.BUTTONS, Place.DIAL.look(MUSIC)); assertEquals(Look.DIAL, Place.TILE.look(G_FORCE))
    }

    @Test fun lowPlacesOfAPhoneShowOnlyTheModeInUse() {
        for ((g, slot) in listOf(Grid.SEVEN to 1, Grid.THREE to 3, Grid.REV_SIX to 0, Grid.TRIPLE_THREE to 1, Grid.TRIPLE_DIALS to 6)) {
            assertEquals("$g", Look.WORD, g.look(slot, DRIVE_MODE, true)); assertEquals("$g", Look.LIST, g.look(slot, DRIVE_MODE, false))
        }
        for (g in listOf(Grid.CENTRE, Grid.FIVE, Grid.SIX_DIALS, Grid.EIGHT)) assertEquals("$g", Look.LIST, g.look(1, DRIVE_MODE, true))
    }

    @Test fun dialsBesideTheMainOneAreAttachedToIt() {
        // A phone: cells of 66 x 33 dp and gaps of 10.
        fun pull(g: Grid, slot: Int, m: Metric) = g.attached(slot, m, 66f, 33f, 10f)?.shift ?: 0f
        assertTrue(pull(Grid.CENTRE, 2, BOOST) < -5f); assertEquals(-pull(Grid.CENTRE, 2, BOOST), pull(Grid.CENTRE, 1, BOOST), 0.01f)
        assertEquals(pull(Grid.FIVE, 4, BATTERY), pull(Grid.FIVE, 2, BATTERY), 0.01f); assertTrue(pull(Grid.FIVE, 2, BATTERY) < -5f)
        assertEquals("tiles stay", 0f, pull(Grid.CENTRE, 2, BATTERY), 0f); assertEquals("the car has the frame of a dial", pull(Grid.CENTRE, 2, BOOST), pull(Grid.CENTRE, 2, CAR), 0f); assertTrue(pull(Grid.CENTRE, 2, CAR) != 0f)
        assertEquals("not beside it", 0f, pull(Grid.SIDE, 2, BOOST), 0f); assertTrue(pull(Grid.SIDE, 1, BOOST) < 0f)
        for (g in listOf(Grid.TRIPLE, Grid.TRIPLE_FOUR, Grid.TRIPLE_THREE, Grid.TRIPLE_DIALS, Grid.SIX_DIALS, Grid.TWIN)) for (slot in g.cells.indices) assertEquals("$g $slot", 0f, pull(g, slot, BOOST), 0f)
    }

    @Test fun attachedDialsAreLargeButCoverNothing() {
        assertTrue("larger than its column", Grid.CENTRE.attached(2, BOOST, 66f, 33f, 10f)!!.side > 1.05f * (3 * 66f - 10f))
        for ((w, h) in listOf(700f to 340f, 780f to 388f, 1292f to 585f, 1292f to 640f)) for (g in Grid.entries) for (m in listOf(BOOST, SPEED, BATTERY, CAR)) {
            val column = w / 12; val row = h / 12; val gap = 10f
            /** Left, top, right and bottom of what is drawn. */
            fun box(slot: Int): List<Float> {
                val c = g.cells[slot]
                val a = g.attached(slot, m, column, row, gap) ?: return listOf(c.x * column, c.y * row, (c.x + c.w) * column - gap, (c.y + c.h) * row - gap)
                val x = (c.x + c.w / 2) * column - gap / 2 + a.shift; val y = (c.y + c.h / 2) * row - gap / 2; val r = a.side * 0.453f
                assertTrue("$g $slot is not smaller", a.side >= minOf(c.w * column, c.h * row) - gap - 0.01f)
                return listOf(x - r, y - r, x + r, y + r)
            }
            for (a in g.cells.indices) if (g.attached(a, m, column, row, gap) != null) {
                val p = box(a)
                assertTrue("$g $a $m on the page", p[0] >= -0.1f && p[1] >= -0.1f && p[2] <= w - gap + 0.1f && p[3] <= h - gap + 0.1f)
                for (b in g.cells.indices) if (b != a && g.cells[b].place != Place.MAIN) box(b).let { q ->
                    assertTrue("$g $a $b $m", p[3] <= q[1] + 0.1f || q[3] <= p[1] + 0.1f || p[2] <= q[0] + 0.1f || q[2] <= p[0] + 0.1f)
                }
            }
        }
    }

    @Test fun musicGivesItsSpareHeightToTheTileInItsColumn() {
        fun beside(g: Grid, slot: Int, place: Place = Place.TILE) = g.besideMusic(slot) { if (g.cells[it].place == Place.MAIN) Place.MAIN else place }
        assertEquals(3, beside(Grid.CENTRE, 1)); assertEquals(1, beside(Grid.CENTRE, 3)); assertEquals(2, beside(Grid.CENTRE, 4))
        assertNull("a dial stays as it is", beside(Grid.CENTRE, 1, Place.DIAL)); assertNull("rows stay even", beside(Grid.SIX, 0)); assertNull(beside(Grid.FIVE, 1))
        for (g in Grid.entries) for (slot in g.cells.indices) beside(g, slot)?.let { assertEquals("$g $slot", g.cells[slot].x, g.cells[it].x, 0f) }
    }

    @Test fun aGaugeCanBeDigitalOrAnalog() {
        assertEquals(Look.DIAL, Place.TILE.look(BATTERY, Style.ANALOG)); assertEquals(Look.BAR, Place.TILE.look(BOOST, Style.DIGITAL)); assertEquals(Look.DIAL, Place.NUMBER.look(OIL, Style.ANALOG))
        assertEquals(Look.NUMBER, Place.MAIN.look(RPM, Style.DIGITAL)); assertEquals(Look.LEVEL, Place.DIAL.look(ENERGY, Style.DIGITAL)); assertEquals(Look.NUMBER, Place.SMALL.look(OIL, Style.ANALOG))
        for (p in Place.entries) for (s in Style.entries) for (m in Metric.entries) if (!m.hasStyles) assertEquals("$p $m", p.look(m), p.look(m, s))
        val e = editor(); e.edit()
        e.put(1, BATTERY, Style.ANALOG); e.put(2, BOOST, Style.DIGITAL); e.put(0, RPM, Style.ANALOG)
        assertEquals("the usual one is not saved", mapOf(BATTERY to Style.ANALOG, BOOST to Style.DIGITAL, OIL to Style.ANALOG), e.shown.styles)
        e.use(Grid.SIX); assertEquals(Style.ANALOG, e.shown.styles[BATTERY]); e.use(Grid.CENTRE); e.done()
        assertEquals(e.shown, editor().shown); assertEquals(listOf(RPM, BATTERY, BOOST, ENERGY, OIL), editor().shown.gauges)
        e.edit(); e.put(1, BATTERY, Style.DIGITAL); assertNull(e.shown.styles[BATTERY])
        e.put(2, LOAD, Style.DIGITAL); assertEquals("gone with its gauge", mapOf(OIL to Style.ANALOG), e.shown.styles)
        e.put(4, OIL, Style.DIGITAL); assertTrue(e.shown.styles.isEmpty()); e.reset(); assertEquals(Page.DAILY.styles, e.shown.styles)
        val odd = Dashboards.load("0\nCENTRE:RPM@X,BATTERY@ANALOG,MUSIC@,ENERGY,BOOST\tA", Page.DAILY).current
        assertEquals(mapOf(BATTERY to Style.ANALOG), odd.styles); assertEquals(listOf(RPM, BATTERY, MUSIC, ENERGY, BOOST), odd.gauges)
    }

    @Test fun aGaugeKeepsItsStyleUntilTheUserChooses() {
        val e = editor(); e.edit()
        e.put(1, SPEED); assertEquals(Page.DAILY.styles, e.shown.styles); assertEquals(Look.DIAL, e.shown.grid.look(1, SPEED, false, e.shown.styles[SPEED]))
        e.put(1, BATTERY, Style.ANALOG); e.put(2, BATTERY); assertEquals("moves with its gauge", Style.ANALOG, e.shown.styles[BATTERY])
        e.put(4, BATTERY); e.done(); e.edit()
        val without = Grid.entries.first { g -> e.page.accepts(g.fill(e.shown.gauges + e.page.gauges), g) && BATTERY !in g.fill(e.shown.gauges + e.page.gauges) }
        e.use(without); assertNull(e.shown.styles[BATTERY]); e.use(Grid.CENTRE)
        assertEquals("comes back with its gauge", Style.ANALOG, e.shown.styles[BATTERY])
    }

    @Test fun theFourLargeDialsDoNotTouch() {
        // The space for the gauges on a phone and on a tablet.
        for ((w, h) in listOf(780f to 388f, 1292f to 585f, 1292f to 640f)) {
            val dials = Grid.FOUR.cells.map { Triple((it.x + it.w / 2) * w / 12, (it.y + it.h / 2) * h / 12, minOf(it.w * w, it.h * h) / 12) }
            for (i in dials.indices) for (j in 0 until i) assertTrue("$w $i $j", kotlin.math.hypot(dials[i].first - dials[j].first, dials[i].second - dials[j].second) >= dials[i].third)
            assertTrue("larger than two rows", dials[0].third > h / 2)
        }
    }

    @Test fun gridsKeepTheirPlacesInsideAndApart() {
        for (g in Grid.entries) for (phone in listOf(true, false)) {
            val cells = g.shown(phone)
            assertEquals("$g: slots", cells.size, cells.map { it.first }.toSet().size)
            for ((slot, a) in cells) {
                assertTrue("$g $a", a.x >= 0 && a.y >= 0 && a.x + a.w <= 12.001f && a.y + a.h <= 12.001f)
                assertEquals("$g $slot: small on a phone too", g.cells[slot].place, a.place)
                for ((other, b) in cells) if (other > slot && g != Grid.FOUR && !(a.place == Place.MAIN && b.place == Place.DIAL && g.title.startsWith("Triple"))) assertTrue(
                    "$g $slot $other", a.x + a.w <= b.x + 0.001f || b.x + b.w <= a.x + 0.001f || a.y + a.h <= b.y + 0.001f || b.y + b.h <= a.y + 0.001f,
                )
            }
        }
    }

    @Test fun everyPageTakesEveryGrid() {
        for (p in Page.entries) for (g in Grid.entries) {
            val e = DashboardEditor(p, null) { stored = it }
            e.edit(); e.go(EditStep.Grids); e.use(g)
            assertTrue("$p $g", p.accepts(e.shown.gauges, g)); assertEquals(EditStep.Gauges, e.step)
            for (slot in g.cells.indices) for (m in Metric.entries) if (g.fits(slot, m)) assertTrue("$g $slot $m", p.accepts(p.put(e.shown.gauges, slot, m, g), g))
            e.done()
            val again = DashboardEditor(p, if (g == p.grid) null else stored) {}
            assertEquals(g, again.shown.grid); assertEquals(e.shown, again.shown)
        }
    }

    @Test fun changingTheGridKeepsTheGauges() {
        val e = editor()
        e.edit(); e.put(1, LOAD); e.use(Grid.EIGHT)
        assertEquals(listOf(RPM, LOAD, BOOST, ENERGY, OIL), e.shown.gauges.take(5))
        e.use(Grid.CENTRE); assertEquals(listOf(RPM, LOAD, BOOST, ENERGY, OIL), e.shown.gauges)
        e.go(EditStep.Grids); e.back(); assertEquals(EditStep.Gauges, e.step)
        e.use(Grid.SIX); e.reset(); assertEquals(Page.DAILY.grid, e.shown.grid); assertEquals(Page.DAILY.gauges, e.shown.gauges)
        assertEquals("unknown grid", Dashboards(Page.DAILY), Dashboards.load("0\nGONE:OIL,COOLANT,BATTERY,INTAKE,BOOST\tDaily", Page.DAILY))
    }

    @Test fun doneSavesAndSurvivesARestart() {
        editor().run { edit(); put(1, SPEED); assertNull("not before Done", stored); done() }
        assertEquals(SPEED, editor().shown.gauges[1])
        editor().run { edit(); reset(); done() }
        assertEquals(Page.DAILY.gauges, editor().shown.gauges)
    }

    @Test fun saveAsNewLeavesTheOldOneAlone() {
        editor().run {
            edit(); put(0, SPEED); go(EditStep.Boards()); go(EditStep.Name(null, "")); type(" Track "); saveName(); done()
        }
        val e = editor()
        assertEquals(listOf("Daily", "Track"), e.saved.all.map { it.name }); assertEquals("Track", e.shown.name); assertEquals(SPEED, e.shown.gauges[0])
        e.edit(); e.use(0)
        assertEquals(Page.DAILY.gauges, e.shown.gauges); assertNull(e.step); assertEquals(0, editor().saved.used)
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
        assertEquals(1, Dashboards(List(3) { Dashboard("$it", Page.DAILY.gauges) }, 2).remove(0).used)
    }

    @Test fun unfinishedChangesAreStoredInTheBackground() {
        val e = editor(); e.edit(); e.put(1, SPEED); e.keepSafe()
        assertEquals(SPEED, editor().shown.gauges[1])
        e.go(EditStep.Name(null, "New")); e.saveName()
        assertEquals("the old one is still untouched", MUSIC, editor().saved.all[0].gauges[1])
        assertEquals("x".repeat(15), Dashboard.cleanName("x".repeat(15) + "\uD83D\uDE97"))
    }

    @Test fun backGoesOneStepAtATime() {
        val e = editor()
        e.edit(); e.go(EditStep.Boards()); e.go(EditStep.Name(null, "x")); e.back(); assertEquals(EditStep.Boards(), e.step)
        e.go(EditStep.Boards(0)); e.back(); e.back(); assertEquals(EditStep.Gauges, e.step)
        e.go(EditStep.Pick(2)); e.back(); e.back(); assertNull(e.step)
    }

    @Test fun brokenSavesFallBack() {
        for (bad in listOf(null, "", "x", "9\n", "0\nOIL,OIL\t")) assertEquals(bad, Dashboards(Page.DAILY), Dashboards.load(bad, Page.DAILY))
        for (gauges in listOf("OIL,OIL,BOOST,LOAD,RPM", "OIL,GONE,BOOST,LOAD,RPM", ""))
            assertEquals(Dashboards(listOf(Dashboard("A", Page.DAILY.gauges, styles = Page.DAILY.styles))), Dashboards.load("7\n$gauges\tA", Page.DAILY))
        val old = Dashboards.load("0\nBOOST,RPM,OIL,INTAKE,PEAK_BOOST\tMine", Page.SPORT).current
        assertEquals("Sport had another grid then", Dashboard("Mine", listOf(BOOST, RPM, OIL, INTAKE, PEAK_BOOST), Grid.CENTRE), old)
        assertEquals("saved by an older version", listOf(OIL, COOLANT, BATTERY, INTAKE, BOOST), Dashboards.load("0\nOIL,COOLANT,BATTERY,INTAKE,BOOST\tDaily", Page.DAILY).current.gauges)
        val many = Dashboards(listOf(Dashboard("Tab, ä", Page.DAILY.gauges), Dashboard("B", listOf(OIL, SPEED, RPM, OUTSIDE, MUSIC))), 1)
        assertEquals(many, Dashboards.load(many.save(), Page.DAILY))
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
        assertEquals(listOf("20", "40", "60", "80", "100", "120", "140", "160"), OIL.scale()); assertEquals(28, OIL.segments())
        assertEquals(listOf("−1", "−0.5", "0", "0.5", "1", "1.5"), BOOST.scale()); assertEquals(25, BOOST.segments())
        for (m in Metric.entries) { assertTrue(m.name, m.scale().size in 4..9); assertEquals(0, m.segments() % (m.scale().size - 1)) }
    }

    @Test fun readsTheWeather() {
        val w = Weather.parse("""{"current":{"temperature_2m":-4.2,"weather_code":71,"is_day":0,"wind_speed_10m":2.3}}""")!!
        assertEquals(Weather(-4.2f, 2.3f, "Light snow", Sky.SNOW, true), w)
        assertNull(Weather.parse("""{"current":{"temperature_2m":4,"weather_code":999}}""")!!.wind)
        for (bad in listOf("", "x", "[]", "{}", "{\"current\":{}}", "{\"current\":{\"temperature_2m\":999,\"weather_code\":0}}", "{\"current\":{\"temperature_2m\":null,\"weather_code\":0}}"))
            assertNull(bad, Weather.parse(bad))
        for (code in listOf(0, 1, 2, 3, 45, 48, 51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 71, 73, 75, 77, 80, 81, 82, 85, 86, 95, 96, 97, 99))
            assertNotEquals("$code", "Weather", Weather.describe(code).first)
    }

    @Test fun onlyARoughPositionIsSent() {
        val a = Weather.address(61.23456, -149.98765)
        assertTrue(a, "latitude=61.2&longitude=-150.0&" in a); assertFalse("61.23" in a); assertTrue(a.startsWith("https://"))
    }

    @Test fun milesAndFahrenheit() {
        val us = Units(miles = true, fahrenheit = true)
        assertEquals("62", SPEED.text(100f, units = us)); assertEquals("266", OIL.text(130f, units = us)); assertEquals("−40", OUTSIDE.text(-40f, units = us))
        assertEquals("6.2", TRIP_DISTANCE.text(10f, units = us)); assertEquals("14.1", BATTERY.text(14.1f, units = us)); assertEquals("–", OIL.text(null, units = us))
        assertEquals("212 °F", Channel.OIL.format(100f, us)); assertEquals("100 °C", Channel.OIL.format(100f)); assertEquals("0.50 bar", Channel.BOOST.format(0.5f, us))
        assertEquals("22 mph", us.text(10f, "m/s", 0) + " " + us.name("m/s"))
        assertEquals("only one changed", "km/h", Units(fahrenheit = true).name("km/h"))
        assertEquals("the limit does not move", Tone.BAD, OUTSIDE.tone(3f))
        for (m in Metric.entries) {
            val dial = Dial(m, us)
            assertTrue("$m", m.scale(us).size in 4..10); assertEquals(0, m.segments(us) % (m.scale(us).size - 1))
            assertTrue("$m", dial.fraction(m.min) >= 0f && dial.fraction(m.max) <= 1f)
            assertEquals("$m", 0.5f, Dial(m, Units()).fraction((m.min + m.max) / 2), 0.001f)
        }
        assertEquals(listOf("40", "80", "120", "160", "200", "240", "280", "320"), OIL.scale(us)); assertEquals("180", SPEED.scale(us).last())
    }

    @Test fun psiMpgAndSixty() {
        val us = Units(miles = true, psi = true, fuel = FuelUnit.MPG_US); val uk = Units(fuel = FuelUnit.MPG_UK)
        assertEquals("14.5", BOOST.text(1f, big = true, us)); assertEquals("15", BOOST.text(1f, units = us)); assertEquals("73", FUEL_LOW.text(5f, units = us))
        assertEquals("14.5 psi", Channel.BOOST.format(1f, us)); assertEquals("9.5°", Channel.TIMING.format(9.5f, us)); assertEquals("60 %", Channel.LOAD.format(60f, us))
        assertEquals("23.5", FUEL_USE.text(10f, units = us)); assertEquals("28.2", FUEL_USE.text(10f, units = uk)); assertEquals("mpg", uk.name("l/100"))
        assertEquals("no fuel used", "–", FUEL_USE.text(0f, units = us)); assertEquals("–", FUEL_USE.text(null, units = us))
        assertEquals("0–60 mph", LAUNCH.title(null, us)); assertEquals("0–100 km/h", LAUNCH.title(null, uk))
        for (m in Metric.entries) { assertTrue("$m", m.scale(us).size in 4..10); assertEquals(0, m.segments(us) % (m.scale(us).size - 1)) }
        for (m in listOf(BOOST, FUEL_LOW, FUEL_HIGH)) assertTrue("$m", Dial(m, us).fraction(m.min) >= 0f && Dial(m, us).fraction(m.max) <= 1f)
        assertEquals(listOf("−15", "−10", "−5", "0", "5", "10", "15", "20", "25"), BOOST.scale(us))
        val timer = LaunchTimer(us.launchSpeed)
        timer.update(0f, 0); timer.update(96f, 4000); assertFalse(timer.finished); timer.update(97f, 4100)
        assertTrue(timer.finished); assertEquals(4.1f, timer.seconds!!, 0.001f)
    }
}

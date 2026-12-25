package com.z4gauges.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.z4gauges.app.Live
import com.z4gauges.app.Screen
import com.z4gauges.app.data.Channel
import com.z4gauges.app.data.Dashboard
import com.z4gauges.app.data.DashboardEditor
import com.z4gauges.app.data.Dial
import com.z4gauges.app.data.EditStep
import com.z4gauges.app.data.Grid
import com.z4gauges.app.data.Metric
import com.z4gauges.app.data.Origin
import com.z4gauges.app.data.Place
import com.z4gauges.app.data.Tone
import com.z4gauges.app.data.drawnFor
import com.z4gauges.app.data.isDigitalDial
import java.util.Date
import kotlinx.coroutines.delay

private fun Tone.color(big: Boolean) = when (this) {
    Tone.BAD -> Z4.Alert
    Tone.COLD -> Z4.Second
    Tone.INFO -> if (big) Z4.Main else Z4.Second
    Tone.NORMAL -> Z4.Main
}

/** [size], or less when the text would be wider than [width]. */
fun fitted(text: String, size: Int, width: Float): Int {
    val wide = text.sumOf { if (it == '.' || it == ':') 0.28 else 0.58 }
    return minOf(size, (width / wide).toInt())
}

@Composable
private fun MetricGauge(m: Metric, live: Live, side: Dp, textSize: Int, foot: Boolean = false, digital: Boolean = false) {
    if (m == Metric.G_FORCE) { GForce(live, side); return }
    if (m == Metric.MUSIC) { MusicGauge(side); return }
    if (m == Metric.GEAR) { GearGauge(live.now.gear, side); return }
    if (m == Metric.ENERGY && digital) { FramedEnergy(live, side); return }
    if (m == Metric.ENERGY) { EnergyGauge(live, side, foot); return }
    if (m == Metric.DRIVE_MODE) { ModeGauge(live.now.mode, side); return }
    val v = m.value(live)
    val units = LocalUnits.current
    val text = m.text(v, big = true, units)
    val dial = Dial(m, units)
    Gauge(
        m.heading(live), text, dial.unit, if (m.wordOnly) null else v?.let(dial::fraction), m.scale(units), m.segments(units), if (v == null) Z4.Grey else m.tone(v, live).color(big = true),
        // At idle the revs have three numbers. They keep the size of four, so that they do not push the name into the scale.
        side, fitted(if (m == Metric.RPM) text.padStart(4, '0') else text, textSize, side.value * if (digital) 0.74f else 0.46f), redFrom = m.redFrom?.let(dial::fraction),
        // While editing, the "Change" sign is there.
        second = if (m == Metric.RPM && LocalLive.current) Metric.SPEED.text(live.now.speed, units = units) to units.name(Metric.SPEED.unit) else null,
        foot = foot, lowTo = if (m == Metric.FUEL_LEVEL) dial.fraction(live.lowFuel) else null,
        sign = if (!m.isLevel || !LocalLive.current) null else if (m == Metric.HYBRID) DrawScope::bolt else DrawScope::pump,
        digital = digital,
    )
}

@Composable
private fun MetricTile(m: Metric, live: Live, width: Dp, height: Dp) {
    val compact = LocalCompact.current
    val modifier = Modifier.size(width, height)
    // Three tiles above each other: smaller text, and on a tablet no numbers below the bar.
    val low = height < if (compact) 140.dp else 230.dp
    when (m) {
        Metric.MUSIC -> { Panel(modifier, if (compact) 14.dp else 20.dp) { MusicControls(Modifier.fillMaxSize().padding(if (compact) 12.dp else 22.dp)) }; return }
        Metric.GEAR, Metric.DRIVE_MODE -> {
            // While editing, the "Change" sign is at the bottom.
            val sign = if (LocalLive.current) 0.dp else if (compact) 18.dp else 30.dp
            Panel(modifier, if (compact) 14.dp else 20.dp) {
                val inside = Modifier.fillMaxSize().padding(if (compact) 12.dp else if (low) 14.dp else 22.dp).padding(bottom = sign)
                if (m == Metric.GEAR) GearControls(live.now.gear, inside) else ModeControls(live.now.mode, inside)
            }
            return
        }
        Metric.FUEL_LEVEL, Metric.HYBRID, Metric.ENERGY -> {
            val sign = if (LocalLive.current) 0.dp else if (compact) 18.dp else 30.dp
            Panel(modifier, if (compact) 14.dp else 20.dp) {
                val inside = Modifier.fillMaxSize().padding(if (compact) 14.dp else 22.dp, if (compact) 10.dp else if (low) 14.dp else 20.dp).padding(bottom = sign)
                if (m == Metric.ENERGY) EnergyControls(live, inside) else LevelControls(m, live, inside, low)
            }
            return
        }
        Metric.WEATHER -> { WeatherTile(live.weather, modifier, low); return }
        Metric.G_FORCE -> { BoxWithConstraints(modifier, Alignment.Center) { GForce(live, minOf(maxWidth, maxHeight)) }; return }
        else -> Unit
    }
    val v = m.value(live)
    val units = LocalUnits.current
    val dial = Dial(m, units)
    val text = m.text(v, units = units)
    val color = if (v == null) Z4.Grey else m.tone(v, live).color(big = false)
    val unitSize = if (compact) 18 else 28
    val room = width.value - (if (compact) 28f else 44f) - 6f - dial.unit.length * unitSize * 0.75f
    Panel(modifier, if (compact) 14.dp else 20.dp) {
        Column(
            Modifier.fillMaxSize().padding(if (compact) 14.dp else 22.dp, if (compact) 12.dp else if (low) 14.dp else 22.dp),
            Arrangement.SpaceBetween,
        ) {
            Label(m.heading(live), if (compact) 20 else 26, color = if (color == Z4.Alert) Z4.Alert else Z4.Grey)
            Row {
                Title(text, fitted(text, if (compact) (if (low) 38 else 48) else if (low) 64 else 100, room), Modifier.alignByBaseline(), if (color == Z4.Alert) Z4.Alert else Z4.White)
                UnitText(dial.unit, unitSize, Modifier.alignByBaseline().padding(start = 6.dp))
            }
            val fraction = if (v == null) 0f else dial.fraction(v)
            if (m.wordOnly) Box(Modifier.height(if (compact) 14.dp else 34.dp))
            else if (compact) SlantBar(fraction, color, Modifier.fillMaxWidth().height(14.dp), 12.dp, 3.dp)
            else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SlantBar(fraction, color, Modifier.fillMaxWidth().height(34.dp))
                if (!low) Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    val per = if (m == Metric.TRIP_TIME) m.per else 1f
                    Label(Metric.scaleText(dial.min / per), 20); Label(Metric.scaleText(dial.max / per), 20)
                }
            }
        }
    }
}

/** A weather gauge is headed by the weather itself, or by the reason why there is none. */
@Composable
private fun Metric.heading(live: Live) = when (this) {
    Metric.WEATHER -> live.weather?.text ?: LocalExtras.current.weatherNote ?: label
    else -> title(value(live), LocalUnits.current)
}

/** A large number, for the middle of the Track grid. */
@Composable
private fun MetricNumber(m: Metric, live: Live, width: Float, textSize: Int) {
    val v = m.value(live)
    val units = LocalUnits.current
    val text = m.text(v, units = units)
    val bad = v != null && m.tone(v, live) == Tone.BAD
    Column(Modifier.fillMaxSize(), Arrangement.SpaceEvenly, Alignment.CenterHorizontally) {
        Label(m.heading(live), 26, color = if (bad) Z4.Alert else Z4.Grey)
        Title(text, fitted(text, textSize, width), color = if (bad) Z4.Alert else Z4.White)
        UnitText(units.name(m.unit), 24)
    }
}

@Composable
private fun Stat(m: Metric, live: Live, width: Float, tight: Boolean = false) {
    val size = if (tight) 28 else 34
    val v = m.value(live)
    val units = LocalUnits.current
    val color = if (v != null && m.tone(v, live) == Tone.BAD) Z4.Alert else if (m == Metric.LAUNCH && live.timerDone) Z4.Main else Z4.White
    Column(verticalArrangement = Arrangement.spacedBy(if (tight) 0.dp else 2.dp)) {
        Label(m.heading(live), if (tight) 18 else 20)
        Row {
            val text = m.text(v, units = units)
            Title(text, if (m == Metric.DRIVE_MODE) fitted(text, size, width) else size, Modifier.alignByBaseline(), color)
            UnitText(units.name(m.unit), if (tight) 18 else 20, Modifier.alignByBaseline().padding(start = 6.dp))
        }
    }
}

/** Where the "Change" sign goes while editing. Small places only get a frame, so that the value stays visible. */
private enum class Sign { MIDDLE, BAR, NONE }

/** While editing, tapping the gauge in [slot] opens the list of gauges. */
@Composable
private fun Slot(editor: DashboardEditor, slot: Int, modifier: Modifier, sign: Sign = Sign.BAR, content: @Composable () -> Unit) {
    if (editor.step == null) {
        val extras = LocalExtras.current
        val ask = editor.shown.gauges[slot] == Metric.WEATHER && extras.weatherNote != null
        Box(if (ask) modifier.clickable(onClickLabel = "Get weather", role = Role.Button, onClick = extras.onWeather) else modifier, Alignment.CenterStart) { content() }
        return
    }
    val compact = LocalCompact.current
    val shape = CutShape(if (sign == Sign.NONE) 8.dp else if (compact) 14.dp else 20.dp)
    Box(
        modifier.clip(shape).clickable(onClickLabel = "Change this gauge", role = Role.Button) { editor.go(EditStep.Pick(slot)) }
            .border(if (sign == Sign.NONE) 2.dp else 3.dp, Z4.Second, shape),
        Alignment.CenterStart,
    ) {
        CompositionLocalProvider(LocalLive provides false, content = content)
        if (sign != Sign.NONE) Box(
            (if (sign == Sign.MIDDLE) Modifier.padding(bottom = if (compact) 22.dp else 34.dp) else Modifier.fillMaxWidth())
                .align(Alignment.BottomCenter).background(Z4.Second).padding(24.dp, if (compact) 3.dp else 9.dp),
            Alignment.Center,
        ) { Title("Change", if (compact) 17 else 24, color = Z4.Ground) }
    }
}

/** The buttons on the right are the tabs, or while editing the ones for that. */
@Composable
private fun PhoneFrame(modifier: Modifier, screen: Screen, open: (Screen) -> Unit, editor: DashboardEditor? = null, content: @Composable () -> Unit) =
    Row(modifier.padding(12.dp), Arrangement.spacedBy(12.dp)) {
        Box(Modifier.weight(1f).fillMaxHeight()) { content() }
        if (editor?.step == null) SideTabs(screen, open)
        else Column(Modifier.width(120.dp).fillMaxHeight(), Arrangement.spacedBy(10.dp)) {
            val button = Modifier.weight(1f).fillMaxWidth()
            DoneButton(editor, button, 24)
            GridButton(editor, button, 24)
            BoardsButton(editor, button, 17)
        }
    }

/** A page of gauges in the grid of its dashboard. While editing it has buttons for that in place of the tabs. */
@Composable
fun GaugeScreen(live: Live, screen: Screen, editor: DashboardEditor, source: String, problem: String?, modifier: Modifier, reset: () -> Unit, open: (Screen) -> Unit) {
    val editing = editor.step != null
    val grid = editor.shown.grid
    val units = LocalUnits.current
    // The user's own text is above the gauges, but not on Track. A problem with the connection takes its line. On a phone it goes above the column
    // with the music when there is room, so that the big gauge stays as large as it is.
    val told = problem != null && !grid.hasMain
    val inColumn = LocalCompact.current && editor.shown.musicPair()?.let { (music, _) -> grid.cells[music].h >= 6f } == true
    val anyText = LocalOwnText.current.takeIf { it.isNotEmpty() && screen != Screen.TRACK && !editing && !told }
    val ownText = anyText.takeIf { !inColumn }
    if (LocalCompact.current) {
        PhoneFrame(modifier, screen, open, editor) {
            Column(Modifier.fillMaxSize(), Arrangement.spacedBy(10.dp)) {
                if (!grid.hasMain && problem != null) Problem(problem, 40.dp, 18)
                if (ownText != null) Title(ownText, 24, Modifier.height(28.dp).wrapContentHeight(), Z4.Main)
                if (grid.revBar) Panel(Modifier.fillMaxWidth().height(if (grid == Grid.REV_SIX) 50.dp else 66.dp), 14.dp) {
                    val rpm = live.now.rpm ?: 0f
                    SlantBar(rpm / 8000f, revColor(rpm), Modifier.fillMaxSize().padding(14.dp, 9.dp), 17.dp, 4.dp, 0.875f)
                }
                Places(live, editor, problem, 10.dp, Modifier.weight(1f).fillMaxWidth(), anyText.takeIf { inColumn })
            }
        }
        return
    }
    // Without the top row there is more space for the gauges.
    val top = editing || screen != Screen.SPORT && !grid.revBar
    Column(modifier.padding(24.dp, 16.dp), Arrangement.spacedBy(14.dp)) {
        if (top) Row(Modifier.fillMaxWidth().height(56.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Row(Modifier.weight(1f), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                if (editing) {
                    Title("Editing", 28); Title(editor.shown.name, 28, color = Z4.Main)
                    Label("Tap a gauge to change it", 24, Modifier.padding(start = 14.dp), Z4.Second)
                } else {
                    if (ownText != null && problem == null) Title(ownText, 40, Modifier.padding(end = 14.dp), Z4.Main)
                    UnitText(problem ?: source, 20, color = if (problem == null) Z4.Second else Z4.Alert)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(if (editing) 12.dp else 32.dp), verticalAlignment = Alignment.CenterVertically) {
                if (editing) {
                    GridButton(editor, Modifier.width(130.dp).fillMaxHeight(), 24)
                    BoardsButton(editor, Modifier.width(200.dp).fillMaxHeight(), 24)
                    DoneButton(editor, Modifier.width(130.dp).fillMaxHeight(), 24)
                } else {
                    UnitText("Outside ${Metric.OUTSIDE.text(live.now.outside, units = units)} ${units.name("°C")}", 20)
                    UnitText(clock(), 20, color = Z4.White)
                    if (screen == Screen.TRACK) ResetButton(reset)
                }
            }
        }
        if (!top && !grid.hasMain && problem != null) Problem(problem, 48.dp, 24)
        if (!top && ownText != null) Title(ownText, 40, Modifier.height(48.dp).wrapContentHeight(), Z4.Main)
        if (grid.revBar) RevBar(live.now.rpm, if (editing) null else reset)
        Places(live, editor, problem, 12.dp, Modifier.weight(1f).fillMaxWidth())
        if (!editing) BottomTabs(screen, open)
    }
}

private fun revColor(rpm: Float) = if (rpm > 6600f) Z4.Alert else Z4.Main

/** Lies on top of a page until it is tapped. */
@Composable
fun FuelBanner(level: Float?, modifier: Modifier, onDismiss: () -> Unit) {
    val compact = LocalCompact.current
    Row(
        modifier.padding(if (compact) 12.dp else 24.dp).fillMaxWidth().height(if (compact) 72.dp else 96.dp).clip(CutShape(20.dp)).background(Z4.Alert)
            .clickable(onClickLabel = "Got it", role = Role.Button, onClick = onDismiss).padding(horizontal = if (compact) 24.dp else 36.dp),
        Arrangement.SpaceBetween, Alignment.CenterVertically,
    ) {
        val text = if (level == null) "Low fuel" else "Low fuel, ${Metric.FUEL_LEVEL.text(level)} % left"
        Title(text, if (compact) 32 else 46, Modifier.semantics { liveRegion = LiveRegionMode.Assertive }, Z4.Ground)
        Title("Got it", if (compact) 24 else 32, color = Z4.Ground)
    }
}

/** Tells about the connection when no dial does. */
@Composable
private fun Problem(text: String, height: Dp, size: Int) = Box(Modifier.fillMaxWidth().height(height).clip(CutShape(12.dp)).background(Z4.Grey), Alignment.Center) {
    Title(text, if (text.length > 50) size * 3 / 4 else size, Modifier.padding(horizontal = 14.dp), Z4.Ground, TextAlign.Center, lines = 2)
}

@Composable
private fun ResetButton(reset: () -> Unit) = CutButton("Reset peaks", Modifier.size(182.dp, 56.dp), 22, Z4.Second, Z4.Ground, 12.dp, onClick = reset)

/** The revs across the top of a tablet. */
@Composable
private fun RevBar(rpm: Float?, reset: (() -> Unit)?) = Panel(Modifier.fillMaxWidth().height(110.dp)) {
    Row(Modifier.fillMaxSize().padding(24.dp, 8.dp), Arrangement.spacedBy(24.dp), Alignment.CenterVertically) {
        val color = revColor(rpm ?: 0f)
        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
            SlantBar((rpm ?: 0f) / 8000f, color, Modifier.fillMaxWidth().height(60.dp), 21.dp, 5.dp, 0.875f)
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { (0..8).forEach { Label("$it", 20) } }
        }
        Column(Modifier.width(140.dp), horizontalAlignment = Alignment.End) {
            Title(Metric.RPM.text(rpm), 50, color = if (color == Z4.Alert) Z4.Alert else Z4.White)
            Label("rpm", 20)
        }
        if (reset != null) ResetButton(reset)
    }
}

/** The places of the music gauge and of the tile that gets its spare height, or null when there is no such tile. */
private fun Dashboard.musicPair(): Pair<Int, Int>? {
    val music = gauges.indexOf(Metric.MUSIC)
    if (music < 0) return null
    return grid.besideMusic(music) { grid.cells[it].place.drawnFor(gauges[it], styles[gauges[it]]) }?.let { music to it }
}

/** The gauges, each in its place in the grid. [columnText] is above the column with the music. */
@Composable
private fun Places(live: Live, editor: DashboardEditor, problem: String?, gap: Dp, modifier: Modifier, columnText: String? = null) = BoxWithConstraints(modifier) {
    val column = (maxWidth + gap) / 12
    val row = (maxHeight + gap) / 12
    val board = editor.shown
    // The music gauge is only as high as its buttons, and a tile above or below it gets the rest.
    val (music, other) = (if (editor.step == null) board.musicPair() else null) ?: (-1 to -1)
    val spare = if (music < 0) 0.dp else (row * board.grid.cells[music].h - gap - musicHeight()).coerceAtLeast(0.dp)
    val lift = if (columnText == null || music < 0) 0.dp else 28.dp + gap
    if (lift > 0.dp) {
        val c = board.grid.cells[music]
        val width = column * c.w - gap
        Title(columnText.orEmpty(), fitted(columnText.orEmpty(), 24, width.value), Modifier.offset(x = column * c.x).size(width, 28.dp).wrapContentHeight(), Z4.Main)
    }
    board.grid.shown(LocalCompact.current).forEach { (slot, c) ->
        key(slot) {
            // While editing every dial is in its own place, so that the main one does not take its taps.
            val m = board.gauges[slot]
            val width = column * c.w - gap
            val height = row * c.h - gap + if (slot == music) -spare else if (slot == other) spare - lift else 0.dp
            // The upper one of the two begins below the text, and the lower one where the upper one ends.
            val pair = slot == music || slot == other
            val lower = pair && c.y == maxOf(board.grid.cells[music].y, board.grid.cells[other].y)
            val y = row * c.y + if (!pair) 0.dp else if (!lower) lift else if (slot == music) spare else lift - spare
            val attached = if (editor.step != null) null else board.grid.attached(slot, m, column.value, row.value, gap.value, board.styles[m])
            val w = attached?.side?.dp ?: width
            val h = attached?.side?.dp ?: height
            Box(Modifier.offset(column * c.x + (width - w) / 2 + (attached?.shift ?: 0f).dp, y + (height - h) / 2).zIndex(if (c.place == Place.MAIN) 1f else 0f)) {
                PlacedGauge(live, editor, slot, m, c.place, problem, w, h)
            }
        }
    }
}

@Composable
private fun PlacedGauge(live: Live, editor: DashboardEditor, slot: Int, m: Metric, cell: Place, problem: String?, width: Dp, height: Dp) {
    val style = editor.shown.styles[m]
    val place = cell.drawnFor(m, style)
    val digital = cell.isDigitalDial(m, style)
    val compact = LocalCompact.current
    val all = Modifier.size(width, height)
    if (m == Metric.CAR) {
        val round = place != Place.SMALL
        val side = minOf(width, height)
        Box(all, Alignment.Center) {
            Slot(editor, slot, if (round) Modifier.size(side) else all, if (round) Sign.MIDDLE else Sign.NONE) {
                // Its own layer, so that it is not drawn again with every reading.
                val layer = Modifier.fillMaxSize().graphicsLayer()
                if (round) FramedCar(LocalCar.current, side, layer, foot = place == Place.MAIN) else CarCard(LocalCar.current, layer)
            }
            if (place == Place.MAIN && editor.step == null) StatusFoot(live.now[Channel.OIL], problem, side, live.fuelIsLow)
        }
        return
    }
    when (place) {
        Place.MAIN, Place.DIAL -> Box(all, Alignment.Center) {
            val side = minOf(width, height)
            val foot = place == Place.MAIN && editor.step == null
            Slot(editor, slot, Modifier.size(side), Sign.MIDDLE) { MetricGauge(m, live, side, (side.value * if (digital) 0.28f else if (place == Place.MAIN) 0.247f else if (side < SMALL_DIAL) 0.23f else 0.165f).toInt(), foot, digital) }
            if (foot) StatusFoot(live.now[Channel.OIL], problem, side, live.fuelIsLow)
        }
        Place.NUMBER -> Slot(editor, slot, all) {
            val side = if (compact) 16.dp else 26.dp
            Panel(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().padding(side, if (compact) 10.dp else 16.dp)) { Middle(m, live, (width - side * 2).value, minOf(width.value * 0.45f, height.value * 0.42f).toInt()) }
            }
        }
        Place.TILE -> Slot(editor, slot, all) { MetricTile(m, live, width, height) }
        Place.SMALL -> Slot(editor, slot, all, Sign.NONE) {
            Panel(Modifier.fillMaxSize(), 8.dp) {
                if (m == Metric.GEAR) GearControls(live.now.gear, Modifier.fillMaxSize().padding(if (compact) 8.dp else 14.dp, if (compact) 4.dp else 8.dp), oneRow = true)
                else Box(Modifier.fillMaxSize().padding(start = if (compact) 10.dp else 18.dp), Alignment.CenterStart) { Stat(m, live, width.value - if (compact) 14f else 24f, tight = height < 68.dp) }
            }
        }
    }
}

@Composable
private fun DoneButton(editor: DashboardEditor, modifier: Modifier, size: Int) = CutButton("Done", modifier, size, Z4.Main, Z4.Ground, 12.dp) { editor.done() }

@Composable
private fun BoardsButton(editor: DashboardEditor, modifier: Modifier, size: Int) = CutButton("Dashboards", modifier, size, corner = 12.dp) { editor.go(EditStep.Boards()) }

@Composable
private fun GridButton(editor: DashboardEditor, modifier: Modifier, size: Int) = CutButton("Grid", modifier, size, corner = 12.dp) { editor.go(EditStep.Grids) }

@Composable
private fun clock(): String {
    val context = LocalContext.current
    val format = remember(context) { android.text.format.DateFormat.getTimeFormat(context) }
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(5_000) } }
    return format.format(now)
}

/** A gauge as a large number. */
@Composable
private fun Middle(m: Metric, live: Live, width: Float, textSize: Int) = when (m) {
    Metric.MUSIC -> MusicControls(Modifier.fillMaxSize())
    Metric.FUEL_LEVEL, Metric.HYBRID -> LevelControls(m, live, Modifier.fillMaxSize().padding(bottom = if (LocalLive.current) 0.dp else 30.dp))
    Metric.ENERGY -> EnergyControls(live, Modifier.fillMaxSize().padding(bottom = if (LocalLive.current) 0.dp else 30.dp))
    Metric.DRIVE_MODE -> ModeControls(live.now.mode, Modifier.fillMaxSize().padding(bottom = if (LocalLive.current) 0.dp else 30.dp))
    Metric.GEAR -> GearControls(live.now.gear, Modifier.fillMaxSize().padding(bottom = if (LocalLive.current) 0.dp else 30.dp))
    Metric.G_FORCE -> BoxWithConstraints(Modifier.fillMaxSize(), Alignment.Center) { GForce(live, minOf(maxWidth, maxHeight)) }
    else -> MetricNumber(m, live, width, textSize)
}

@Composable
private fun GForce(live: Live, side: Dp) {
    val measurer = rememberTextMeasurer()
    val style = labelStyle(20)
    Canvas(Modifier.size(side)) {
        val c = size.width / 2
        val g = size.width * 120f / 340f
        val u = size.width / 340f
        val grid = lerp(Z4.Line, Z4.White, 0.05f)
        val frame = octagon(center, c * 0.98f)
        drawPath(frame, Z4.Face)
        drawPath(frame, Z4.Line, style = Stroke(2 * u))
        drawCircle(grid, g, style = Stroke(2 * u))
        drawCircle(grid, g / 2, style = Stroke(2 * u, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6 * u, 6 * u))))
        drawLine(grid, Offset(c, 26 * u), Offset(c, size.height - 26 * u), 2 * u)
        drawLine(grid, Offset(26 * u, c), Offset(size.width - 26 * u, c), 2 * u)
        if (side >= 250.dp) {
            drawText(measurer.measure("0.5 g", style), topLeft = Offset(c + 8 * u, c - g / 2 - 26 * u))
            drawText(measurer.measure("1.0 g", style), topLeft = Offset(c + 8 * u, c - g - 26 * u))
        }
        fun at(p: Pair<Float, Float>) = Offset(c + p.first * g, c + p.second * g)
        val trail = Path().apply { live.trail.forEachIndexed { i, p -> at(p).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
        drawPath(trail, Z4.Second, style = Stroke(5 * u, join = StrokeJoin.Round))
        val dot = at(live.now.gLateral to live.now.gForward)
        fun diamond(r: Float) = Path().apply {
            moveTo(dot.x, dot.y - r); lineTo(dot.x + r, dot.y); lineTo(dot.x, dot.y + r); lineTo(dot.x - r, dot.y); close()
        }
        drawPath(diamond(26 * u), Z4.Main.copy(alpha = 0.2f))
        drawPath(diamond(16 * u), Z4.Main)
    }
}

@Composable
fun DataScreen(live: Live, modifier: Modifier, action: String, onAction: () -> Unit, open: (Screen) -> Unit) {
    if (LocalCompact.current) {
        PhoneFrame(modifier, Screen.DATA, open) {
            Column(Modifier.fillMaxSize(), Arrangement.spacedBy(10.dp)) {
                Title("All readings", 24, color = Z4.Main)
                Table(live, Modifier.weight(1f).fillMaxWidth(), false, 46.dp, 21, action, onAction)
            }
        }
        return
    }
    Column(modifier.padding(24.dp, 20.dp), Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth().height(52.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Title("All readings", 32, color = Z4.Main)
            CutButton(action, Modifier.width(190.dp).fillMaxHeight(), 22, corner = 12.dp, onClick = onAction)
        }
        Table(live, Modifier.weight(1f).fillMaxWidth(), true, 46.dp, 24)
        BottomTabs(Screen.DATA, open)
    }
}

@Composable
private fun Table(live: Live, modifier: Modifier, withOrigin: Boolean, rowHeight: Dp, size: Int, action: String? = null, onAction: () -> Unit = {}) =
    Column(modifier.clip(CutShape(18.dp)).background(Z4.Face)) {
        @Composable
        fun Line(cells: List<@Composable (Modifier) -> Unit>, extra: Modifier = Modifier) = Row(
            extra.fillMaxWidth().height(rowHeight).padding(horizontal = 24.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            val weights = if (withOrigin) listOf(30f, 18f, 16f, 16f, 20f) else listOf(40f, 20f, 20f, 20f)
            cells.forEachIndexed { i, cell -> cell(Modifier.weight(weights[i]).padding(start = if (i == 4) 48.dp else 0.dp)) }
        }
        fun head(t: String, align: TextAlign): @Composable (Modifier) -> Unit = { Label(t, size - 2, it, Z4.Ground, align) }
        Line(
            listOf(head("Reading", TextAlign.Start), head("Now", TextAlign.End), head("Lowest", TextAlign.End), head("Highest", TextAlign.End)) +
                if (withOrigin) listOf(head("Source", TextAlign.Start)) else emptyList(),
            Modifier.fill(Z4.Main),
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Channel.entries.forEach { c ->
                val check = c.origin == Origin.CHECK
                val range = live.ranges[c]
                val units = LocalUnits.current
                fun side(v: Float?): @Composable (Modifier) -> Unit = { UnitText(c.format(v, units), size - 3, it, align = TextAlign.End) }
                Line(
                    listOf<@Composable (Modifier) -> Unit>(
                        { Label(c.label, size, it, Z4.White) },
                        { Title(c.format(live.now[c], units), size, it, if (check) Z4.White else Z4.Main, TextAlign.End) },
                        side(range?.low), side(range?.high),
                    ) + if (withOrigin) listOf<@Composable (Modifier) -> Unit>({ Label(c.origin.label, size - 1, it, if (check) Z4.Second else Z4.Grey) }) else emptyList(),
                )
                Box(Modifier.fillMaxWidth().height(1.dp).background(Z4.Track))
            }
            if (action != null) CutButton(action, Modifier.padding(24.dp, 12.dp).fillMaxWidth().height(56.dp), 22, onClick = onAction)
        }
    }

/** The raw answers from the car check, to read or share. */
@Composable
fun ReportScreen(report: String, modifier: Modifier, onShare: () -> Unit, onClose: () -> Unit) {
    val compact = LocalCompact.current
    Column(modifier.padding(if (compact) 12.dp else 24.dp), Arrangement.spacedBy(if (compact) 8.dp else 16.dp)) {
        Title("Car check", if (compact) 28 else 40, color = Z4.Main)
        Panel(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(if (compact) 16.dp else 26.dp)) {
                report.trim().lines().forEach { Label(it, if (compact) 18 else 22, color = Z4.White, lines = 6) }
            }
        }
        Row(Modifier.fillMaxWidth().height(if (compact) 60.dp else 76.dp), Arrangement.spacedBy(12.dp)) {
            CutButton("Close", Modifier.weight(1f).fillMaxHeight(), 26, onClick = onClose)
            CutButton("Share", Modifier.weight(1f).fillMaxHeight(), 26, Z4.Main, Z4.Ground, onClick = onShare)
        }
    }
}

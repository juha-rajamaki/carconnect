package com.z4gauges.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.z4gauges.app.Live
import com.z4gauges.app.Screen
import com.z4gauges.app.data.Channel
import com.z4gauges.app.data.DashboardEditor
import com.z4gauges.app.data.EditStep
import com.z4gauges.app.data.Metric
import com.z4gauges.app.data.NONE
import com.z4gauges.app.data.OilState
import com.z4gauges.app.data.Origin
import com.z4gauges.app.data.Tone
import com.z4gauges.app.data.number
import kotlinx.coroutines.delay
import java.util.Date
import kotlin.math.roundToInt

private val BOOST_SCALE = listOf("−1", "−0.5", "0", "0.5", "1", "1.5")

private fun OilState.color() = when (this) {
    OilState.HOT -> Z4.Red
    OilState.COLD -> Z4.Cyan
    else -> Z4.Yellow
}

private fun Tone.color(big: Boolean) = when (this) {
    Tone.BAD -> Z4.Red
    Tone.COLD -> Z4.Cyan
    Tone.INFO -> if (big) Z4.Yellow else Z4.Cyan
    Tone.NORMAL -> Z4.Yellow
}

/** [size], or less when the text would be wider than [width]. */
private fun fitted(text: String, size: Int, width: Float): Int {
    val wide = text.sumOf { if (it == '.' || it == ':') 0.28 else 0.58 }
    return minOf(size, (width / wide).toInt())
}

@Composable
private fun MetricGauge(m: Metric, live: Live, side: Dp, textSize: Int) {
    val v = m.value(live)
    val text = m.text(v, big = true)
    Gauge(
        m.title(v), text, m.unit, v, m.min, m.max, m.scale, m.segments, if (v == null) Z4.Grey else m.tone(v).color(big = true),
        side, fitted(text, textSize, side.value * 0.46f), redFrom = m.redFrom?.let { (it - m.min) / (m.max - m.min) },
    )
}

@Composable
private fun BoostGauge(boost: Float?, side: Dp, textSize: Int) =
    Gauge("Boost", number(boost, 2), "bar", boost, -1f, 1.5f, BOOST_SCALE, 25, Z4.Yellow, side, textSize)

@Composable
private fun MetricTile(m: Metric, live: Live, modifier: Modifier) {
    val compact = LocalCompact.current
    val v = m.value(live)
    val text = m.text(v)
    val color = if (v == null) Z4.Grey else m.tone(v).color(big = false)
    val unitSize = if (compact) 18 else 28
    val room = (if (compact) 160f else 272f) - 6f - m.unit.length * unitSize * 0.6f
    Panel(modifier, if (compact) 14.dp else 20.dp) {
        Column(
            Modifier.fillMaxSize().padding(if (compact) 14.dp else 26.dp, if (compact) 12.dp else 22.dp),
            Arrangement.SpaceBetween,
        ) {
            Label(m.title(v), if (compact) 20 else 26, color = if (color == Z4.Red) Z4.Red else Z4.Grey)
            Row {
                Title(text, fitted(text, if (compact) 48 else 100, room), Modifier.alignByBaseline(), if (color == Z4.Red) Z4.Red else Z4.White)
                UnitText(m.unit, unitSize, Modifier.alignByBaseline().padding(start = 6.dp))
            }
            val fraction = if (v == null) 0f else (v - m.min) / (m.max - m.min)
            if (compact) SlantBar(fraction, color, Modifier.fillMaxWidth().height(14.dp), 12.dp, 3.dp)
            else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SlantBar(fraction, color, Modifier.fillMaxWidth().height(34.dp))
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    val per = if (m == Metric.TRIP_TIME) m.per else 1f
                    Label(Metric.scaleText(m.min / per), 20); Label(Metric.scaleText(m.max / per), 20)
                }
            }
        }
    }
}

/** While editing, the gauge in [slot] gets a "Change" sign and opens the list of gauges when tapped. */
@Composable
private fun Slot(editor: DashboardEditor, slot: Int, modifier: Modifier, content: @Composable () -> Unit) {
    if (editor.step == null) { Box(modifier) { content() }; return }
    val compact = LocalCompact.current
    val shape = CutShape(if (compact) 14.dp else 20.dp)
    Box(
        modifier.clip(shape).clickable(onClickLabel = "Change this gauge", role = Role.Button) { editor.go(EditStep.Pick(slot)) }
            .border(3.dp, Z4.Cyan, shape),
    ) {
        content()
        val sign = if (slot == 0) Modifier.padding(bottom = if (compact) 22.dp else 34.dp) else Modifier.fillMaxWidth()
        Box(
            sign.align(Alignment.BottomCenter).background(Z4.Cyan).padding(24.dp, if (compact) 3.dp else 9.dp), Alignment.Center,
        ) { Title("Change", if (compact) 17 else 24, color = Z4.Ground) }
    }
}

private fun revs(rpm: Float?) = if (rpm == null) NONE else ((rpm / 10).roundToInt() * 10).toString()

@Composable
private fun StatusBar(oil: Float?, problem: String?, size: Int, modifier: Modifier) {
    val state = oil?.let { OilState.of(it) }
    Box(modifier.clip(CutShape(16.dp)).background(state?.color() ?: Z4.Grey), Alignment.Center) {
        val text = state?.message ?: problem ?: "No oil temperature yet"
        Title(text, if (text.length > 32) size * 5 / 8 else size, Modifier.padding(horizontal = 14.dp), Z4.Ground, TextAlign.Center, lines = 2)
    }
}

@Composable
private fun PhoneFrame(modifier: Modifier, screen: Screen, open: (Screen) -> Unit, content: @Composable () -> Unit) =
    Row(modifier.padding(12.dp), Arrangement.spacedBy(12.dp)) {
        Box(Modifier.weight(1f).fillMaxHeight()) { content() }
        SideTabs(screen, open)
    }

@Composable
fun DailyScreen(live: Live, editor: DashboardEditor, source: String, problem: String?, modifier: Modifier, open: (Screen) -> Unit) {
    val oil = live.now[Channel.OIL]
    val gauges = editor.shown.gauges
    val editing = editor.step != null
    if (LocalCompact.current) {
        PhoneFrame(modifier, Screen.DAILY, open) {
            Row(Modifier.fillMaxSize(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Slot(editor, 0, Modifier.size(380.dp)) { MetricGauge(gauges[0], live, 380.dp, 94) }
                Column(Modifier.weight(1f).fillMaxHeight(), Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.fillMaxWidth().height(58.dp), Arrangement.spacedBy(10.dp)) {
                        if (editing) CutButton("Dashboards", Modifier.weight(1f).fillMaxHeight(), 20) { editor.go(EditStep.Boards()) }
                        else StatusBar(oil, problem, 20, Modifier.weight(1f).fillMaxHeight())
                        EditButton(editor, Modifier.width(if (editing) 110.dp else 76.dp).fillMaxHeight(), 20)
                    }
                    for (row in listOf(1, 3)) Row(Modifier.weight(1f), Arrangement.spacedBy(10.dp)) {
                        for (i in row..row + 1) Slot(editor, i, Modifier.weight(1f).fillMaxHeight()) { MetricTile(gauges[i], live, Modifier.fillMaxSize()) }
                    }
                }
            }
        }
        return
    }
    Column(modifier.padding(24.dp, 16.dp), Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth().height(56.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            if (editing) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { Title("Editing", 28); Title(editor.shown.name, 28, color = Z4.Yellow) }
            else Row(
                Modifier.fillMaxHeight().clickable(onClickLabel = "Change engine", role = Role.Button) { open(Screen.ENGINE) },
                Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
            ) { Title("Z4 E89", 28, color = Z4.Yellow); Title("N54", 28) }
            Row(horizontalArrangement = Arrangement.spacedBy(if (editing) 12.dp else 32.dp), verticalAlignment = Alignment.CenterVertically) {
                if (editing) CutButton("Dashboards", Modifier.width(200.dp).fillMaxHeight(), 24, corner = 12.dp) { editor.go(EditStep.Boards()) }
                else {
                    UnitText(problem ?: source, 20, color = if (problem == null) Z4.Cyan else Z4.Red)
                    UnitText("Outside ${number(live.now.outside, 0)} °C", 20)
                    UnitText(clock(), 20, color = Z4.White)
                }
                EditButton(editor, Modifier.width(130.dp).fillMaxHeight(), 24)
            }
        }
        Row(Modifier.weight(1f).fillMaxWidth(), Arrangement.spacedBy(20.dp)) {
            TileColumn(live, editor, 1, 3, Modifier.weight(1f))
            Column(Modifier.width(540.dp).fillMaxHeight(), Arrangement.SpaceBetween, Alignment.CenterHorizontally) {
                Slot(editor, 0, Modifier.size(540.dp)) { MetricGauge(gauges[0], live, 540.dp, 132) }
                if (editing) Box(Modifier.fillMaxWidth().height(64.dp), Alignment.Center) { Title("Tap a gauge to change it", 28, color = Z4.Cyan) }
                else StatusBar(oil, problem, 32, Modifier.fillMaxWidth().height(64.dp))
            }
            TileColumn(live, editor, 2, 4, Modifier.weight(1f))
        }
        BottomTabs(Screen.DAILY, open)
    }
}

@Composable
private fun EditButton(editor: DashboardEditor, modifier: Modifier, size: Int) =
    if (editor.step == null) CutButton("Edit", modifier, size, corner = 12.dp) { editor.edit() }
    else CutButton("Done", modifier, size, Z4.Yellow, Z4.Ground, 12.dp) { editor.done() }

@Composable
private fun TileColumn(live: Live, editor: DashboardEditor, top: Int, bottom: Int, modifier: Modifier) =
    Column(modifier.fillMaxHeight(), Arrangement.spacedBy(16.dp)) {
        for (i in listOf(top, bottom)) Slot(editor, i, Modifier.weight(1f).fillMaxWidth()) {
            MetricTile(editor.shown.gauges[i], live, Modifier.fillMaxSize())
        }
    }

@Composable
private fun clock(): String {
    val context = LocalContext.current
    val format = remember(context) { android.text.format.DateFormat.getTimeFormat(context) }
    var now by remember { mutableStateOf(Date()) }
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(5_000) } }
    return format.format(now)
}

@Composable
private fun Stat(label: String, text: String, unit: String) = Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Label(label, 20)
    Row {
        Title(text, 34, Modifier.alignByBaseline())
        UnitText(unit, 20, Modifier.alignByBaseline().padding(start = 6.dp))
    }
}

@Composable
fun SportScreen(live: Live, modifier: Modifier, reset: () -> Unit, open: (Screen) -> Unit) {
    val now = live.now
    val rpm = now.rpm ?: 0f
    val red = rpm > 6600f
    val revColor = if (red) Z4.Red else Z4.Yellow
    val speed = number(now.speed, 0)
    if (LocalCompact.current) {
        PhoneFrame(modifier, Screen.SPORT, open) {
            Column(Modifier.fillMaxSize(), Arrangement.spacedBy(10.dp)) {
                Panel(Modifier.fillMaxWidth().height(66.dp), 14.dp) {
                    SlantBar(rpm / 8000f, revColor, Modifier.fillMaxSize().padding(14.dp, 9.dp), 17.dp, 4.dp, 0.875f)
                }
                Row(Modifier.weight(1f), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    BoostGauge(now[Channel.BOOST], 306.dp, 50)
                    Panel(Modifier.weight(1f).fillMaxHeight()) {
                        Column(Modifier.fillMaxSize().padding(22.dp, 12.dp), Arrangement.SpaceBetween) {
                            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Title(speed, 150); Label("km/h", 24)
                            }
                            Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                                Stat("0–100", live.timer, "s")
                                Stat("Peak boost", number(live.peaks.boost, 2), "bar")
                                Stat("Engine oil", number(now[Channel.OIL], 0), "°C")
                            }
                        }
                    }
                }
            }
        }
        return
    }
    Column(modifier.padding(24.dp, 20.dp), Arrangement.spacedBy(14.dp)) {
        Panel(Modifier.fillMaxWidth().height(114.dp)) {
            Row(Modifier.fillMaxSize().padding(24.dp, 10.dp), Arrangement.spacedBy(24.dp), Alignment.CenterVertically) {
                Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                    SlantBar(rpm / 8000f, revColor, Modifier.fillMaxWidth().height(60.dp), 21.dp, 5.dp, 0.875f)
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { (0..8).forEach { Label("$it", 20) } }
                }
                Column(Modifier.width(150.dp), horizontalAlignment = Alignment.End) {
                    Title(revs(now.rpm), 50, color = if (red) Z4.Red else Z4.White)
                    Label("rpm", 20)
                }
            }
        }
        Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            BoostGauge(now[Channel.BOOST], 410.dp, 68)
            Panel(Modifier.size(410.dp, 360.dp), 28.dp) {
                Column(Modifier.fillMaxSize().padding(vertical = 16.dp), Arrangement.SpaceBetween, Alignment.CenterHorizontally) {
                    Title(speed, 184)
                    Label("km/h", 26)
                    Row {
                        Label("0–100", 26, Modifier.alignByBaseline().padding(end = 12.dp))
                        Title(live.timer + " s", 44, Modifier.alignByBaseline(), if (live.timerDone) Z4.Yellow else Z4.White)
                    }
                }
            }
            GForce(live, 340.dp)
        }
        Panel(Modifier.fillMaxWidth().height(88.dp)) {
            Row(Modifier.fillMaxSize().padding(start = 28.dp, end = 22.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Stat("Peak boost", number(live.peaks.boost, 2), "bar")
                Stat("Peak revs", revs(live.peaks.rpm), "rpm")
                Stat("Peak force", number(live.peaks.g, 2), "g")
                Stat("Engine oil", number(now[Channel.OIL], 0), "°C")
                Stat("Intake air", number(now[Channel.INTAKE], 0), "°C")
                CutButton("Reset peaks", Modifier.size(182.dp, 60.dp), 22, Z4.Cyan, Z4.Ground, 12.dp, onClick = reset)
            }
        }
        BottomTabs(Screen.SPORT, open)
    }
}

@Composable
private fun GForce(live: Live, side: Dp) {
    val measurer = rememberTextMeasurer()
    val style = labelStyle(20)
    Canvas(Modifier.size(side)) {
        val c = size.width / 2
        val g = size.width * 120f / 340f
        val u = size.width / 340f
        val grid = Color(0xFF45454B)
        val frame = octagon(center, c * 0.98f)
        drawPath(frame, Z4.Face)
        drawPath(frame, Z4.Line, style = Stroke(2 * u))
        drawCircle(grid, g, style = Stroke(2 * u))
        drawCircle(grid, g / 2, style = Stroke(2 * u, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6 * u, 6 * u))))
        drawLine(grid, Offset(c, 26 * u), Offset(c, size.height - 26 * u), 2 * u)
        drawLine(grid, Offset(26 * u, c), Offset(size.width - 26 * u, c), 2 * u)
        drawText(measurer.measure("0.5 g", style), topLeft = Offset(c + 8 * u, c - g / 2 - 26 * u))
        drawText(measurer.measure("1.0 g", style), topLeft = Offset(c + 8 * u, c - g - 26 * u))
        fun at(p: Pair<Float, Float>) = Offset(c + p.first * g, c + p.second * g)
        val trail = Path().apply { live.trail.forEachIndexed { i, p -> at(p).let { if (i == 0) moveTo(it.x, it.y) else lineTo(it.x, it.y) } } }
        drawPath(trail, Z4.Cyan, style = Stroke(5 * u, join = StrokeJoin.Round))
        val dot = at(live.now.gLateral to live.now.gForward)
        fun diamond(r: Float) = Path().apply {
            moveTo(dot.x, dot.y - r); lineTo(dot.x + r, dot.y); lineTo(dot.x, dot.y + r); lineTo(dot.x - r, dot.y); close()
        }
        drawPath(diamond(26 * u), Z4.Yellow.copy(alpha = 0.2f))
        drawPath(diamond(16 * u), Z4.Yellow)
    }
}

@Composable
fun DataScreen(live: Live, modifier: Modifier, action: String, onAction: () -> Unit, open: (Screen) -> Unit) {
    if (LocalCompact.current) {
        PhoneFrame(modifier, Screen.DATA, open) { Table(live, Modifier.fillMaxSize(), false, 46.dp, 21, action, onAction) }
        return
    }
    Column(modifier.padding(24.dp, 20.dp), Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth().height(52.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Title("All readings", 32, color = Z4.Yellow)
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
            Modifier.background(Z4.Yellow),
        )
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
            Channel.entries.forEach { c ->
                val check = c.origin == Origin.CHECK
                val range = live.ranges[c]
                fun side(v: Float?): @Composable (Modifier) -> Unit = { UnitText(c.format(v), size - 3, it, align = TextAlign.End) }
                Line(
                    listOf<@Composable (Modifier) -> Unit>(
                        { Label(c.label, size, it, Z4.White) },
                        { Title(c.format(live.now[c]), size, it, if (check) Z4.White else Z4.Yellow, TextAlign.End) },
                        side(range?.low), side(range?.high),
                    ) + if (withOrigin) listOf<@Composable (Modifier) -> Unit>({ Label(c.origin.label, size - 1, it, if (check) Z4.Cyan else Z4.Grey) }) else emptyList(),
                )
                Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF2A2A2F)))
            }
            if (action != null) CutButton(action, Modifier.padding(24.dp, 12.dp).fillMaxWidth().height(56.dp), 22, onClick = onAction)
        }
    }

/** The raw answers from the car check, to read or share. */
@Composable
fun ReportScreen(report: String, modifier: Modifier, onShare: () -> Unit, onClose: () -> Unit) {
    val compact = LocalCompact.current
    Column(modifier.padding(if (compact) 12.dp else 24.dp), Arrangement.spacedBy(if (compact) 8.dp else 16.dp)) {
        Title("Car check", if (compact) 28 else 40, color = Z4.Yellow)
        Panel(Modifier.weight(1f).fillMaxWidth()) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(if (compact) 16.dp else 26.dp)) {
                report.trim().lines().forEach { Label(it, if (compact) 18 else 22, color = Z4.White, lines = 6) }
            }
        }
        Row(Modifier.fillMaxWidth().height(if (compact) 60.dp else 76.dp), Arrangement.spacedBy(12.dp)) {
            CutButton("Close", Modifier.weight(1f).fillMaxHeight(), 26, onClick = onClose)
            CutButton("Share", Modifier.weight(1f).fillMaxHeight(), 26, Z4.Yellow, Z4.Ground, onClick = onShare)
        }
    }
}

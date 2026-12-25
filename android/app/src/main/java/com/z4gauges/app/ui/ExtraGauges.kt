package com.z4gauges.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.z4gauges.app.Live
import com.z4gauges.app.Music
import com.z4gauges.app.WeatherSource
import com.z4gauges.app.data.Car
import com.z4gauges.app.data.DriveMode
import com.z4gauges.app.data.Gear
import com.z4gauges.app.data.Metric
import com.z4gauges.app.data.ModeKind
import com.z4gauges.app.data.Sky
import com.z4gauges.app.data.Tone
import com.z4gauges.app.data.Units
import com.z4gauges.app.data.Weather

/** What the gauges that do not come from the car need. [weatherNote] tells why there is no weather. */
class Extras(val music: Music, private val weather: WeatherSource, val onWeather: () -> Unit) {
    val weatherNote get() = weather.note
}

/** The units chosen in Settings. */
val LocalUnits = compositionLocalOf { Units() }

val LocalExtras = staticCompositionLocalOf<Extras> { error("No extras") }

/** False while gauges are being changed, so that a tap reaches the gauge and not the buttons on it. */
val LocalLive = staticCompositionLocalOf { true }

@Composable
fun WeatherTile(w: Weather?, modifier: Modifier, low: Boolean = false) {
    val units = LocalUnits.current
    val compact = LocalCompact.current
    val extras = LocalExtras.current
    Panel(modifier, if (compact) 14.dp else 20.dp) {
        Column(Modifier.fillMaxSize().padding(if (compact) 14.dp else 26.dp, if (compact) 12.dp else if (low) 14.dp else 22.dp), Arrangement.SpaceBetween) {
            Label(w?.text ?: "Weather", if (compact) 20 else 26)
            if (w == null) Title(extras.weatherNote ?: "Finding weather", if (compact) 18 else 28, color = Z4.Second, lines = 3)
            else Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Row {
                    Title(units.text(w.temperature, "°C", 0), if (compact) (if (low) 36 else 48) else if (low) 60 else 92, Modifier.alignByBaseline())
                    UnitText(units.name("°C"), if (compact) 18 else 28, Modifier.alignByBaseline().padding(start = 4.dp))
                }
                Canvas(Modifier.size(if (compact) (if (low) 34.dp else 40.dp) else 78.dp)) { sky(w.sky, w.night) }
            }
            val wind = w?.wind?.let { "Wind ${units.text(it, "m/s", 0)} ${units.name("m/s")}" }
            if (compact) Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Label(wind ?: "", 18, color = Z4.White)
                Label("Open-Meteo", 13)
            } else Column {
                if (wind != null) Label(wind, 24, color = Z4.White)
                Label("Open-Meteo.com", 18)
            }
        }
    }
}

private fun DrawScope.sky(sky: Sky, night: Boolean) {
    val s = size.minDimension
    fun sun(at: Offset, r: Float) {
        val color = if (night) Z4.White else Z4.Main
        drawCircle(color, r, at)
        if (!night) repeat(8) { i -> rotate(i * 45f, at) { drawLine(color, at + Offset(0f, -r * 1.35f), at + Offset(0f, -r * 1.75f), s * 0.05f) } }
    }
    fun cloud(color: Color) {
        drawCircle(color, s * 0.17f, Offset(s * 0.27f, s * 0.52f))
        drawCircle(color, s * 0.24f, Offset(s * 0.5f, s * 0.42f))
        drawCircle(color, s * 0.18f, Offset(s * 0.74f, s * 0.51f))
        drawRect(color, Offset(s * 0.27f, s * 0.45f), Size(s * 0.47f, s * 0.24f))
    }
    when (sky) {
        Sky.CLEAR -> sun(center, s * 0.27f)
        Sky.PARTLY -> { sun(Offset(s * 0.7f, s * 0.28f), s * 0.15f); cloud(Z4.White) }
        Sky.CLOUDY -> cloud(Z4.White)
        Sky.FOG -> for (i in 0..3) drawLine(Z4.White, Offset(s * 0.12f, s * (0.26f + i * 0.17f)), Offset(s * 0.88f, s * (0.26f + i * 0.17f)), s * 0.07f, StrokeCap.Round)
        Sky.RAIN -> { cloud(Z4.White); for (i in 0..2) drawLine(Z4.Second, Offset(s * (0.34f + i * 0.18f), s * 0.77f), Offset(s * (0.28f + i * 0.18f), s * 0.95f), s * 0.06f, StrokeCap.Round) }
        Sky.SNOW -> { cloud(Z4.White); for (i in 0..2) drawCircle(Z4.Second, s * 0.05f, Offset(s * (0.32f + i * 0.18f), s * (if (i == 1) 0.92f else 0.8f))) }
        Sky.STORM -> {
            cloud(Z4.White)
            drawPath(Path().apply {
                moveTo(s * 0.54f, s * 0.6f); lineTo(s * 0.38f, s * 0.84f); lineTo(s * 0.5f, s * 0.84f); lineTo(s * 0.44f, s * 1.0f)
                lineTo(s * 0.64f, s * 0.76f); lineTo(s * 0.52f, s * 0.76f); close()
            }, Z4.Main)
        }
    }
}

/** The user's own text on the gauge pages, or an empty one. */
val LocalOwnText = compositionLocalOf { "" }

/** The height a music tile needs. */
@Composable
fun musicHeight(): Dp {
    val compact = LocalCompact.current
    val text = LocalOwnText.current.isNotEmpty()
    return if (compact) (if (text) 128.dp else 88.dp) else if (text) 206.dp else 144.dp
}

/** Buttons for previous, play or pause, and next, below [text], which only a tile has room for. The app does not know what is playing. */
@Composable
fun MusicControls(modifier: Modifier, text: String = "") {
    val compact = LocalCompact.current
    val music = LocalExtras.current.music
    val on = LocalLive.current
    BoxWithConstraints(modifier) {
        val width = maxWidth.value
        Column(Modifier.fillMaxSize(), Arrangement.spacedBy(if (compact) 8.dp else 14.dp, Alignment.CenterVertically)) {
            if (text.isNotEmpty()) Title(text, fitted(text, if (compact) 26 else 40, width), Modifier.height(if (compact) 32.dp else 48.dp).wrapContentHeight(), Z4.Main)
            Row(Modifier.fillMaxWidth().weight(1f, fill = false).height(if (compact) 64.dp else 100.dp), Arrangement.spacedBy(if (compact) 6.dp else 10.dp)) {
                val button = Modifier.weight(1f).fillMaxHeight()
                val icon = if (compact) 24.dp else 38.dp
                IconButton("Previous song", button, icon, enabled = on, onClick = music::previous) { skip(-1f) }
                IconButton("Play or pause", button, icon, Z4.Main, on, music::playOrPause) { playPause() }
                IconButton("Next song", button, icon, enabled = on, onClick = music::next) { skip(1f) }
            }
        }
    }
}

@Composable
fun MusicGauge(side: Dp) = Box(Modifier.size(side), Alignment.Center) {
    Canvas(Modifier.fillMaxSize()) {
        val frame = octagon(center, size.width * 0.49f)
        drawPath(frame, Z4.Face); drawPath(frame, Z4.Line, style = Stroke(2.dp.toPx()))
    }
    MusicControls(Modifier.size(side * 0.68f, side * 0.46f))
}

/** The fuel and the hybrid battery as numbers, in the frame of a dial. */
@Composable
fun FramedEnergy(live: Live, side: Dp) = Box(Modifier.size(side), Alignment.Center) {
    Canvas(Modifier.fillMaxSize()) {
        val frame = octagon(center, size.width * 0.49f)
        drawPath(frame, Z4.Face); drawPath(frame, Z4.Line, style = Stroke(2.dp.toPx()))
    }
    EnergyControls(live, Modifier.size(side * 0.62f, side * 0.5f))
}

/** The car chosen in Settings. */
val LocalCar = staticCompositionLocalOf { Car.BLACK }

private const val CELLS = 10

/** The fuel level as a scale that rises from E to F, or the charge of the hybrid battery as a battery. */
@Composable
fun LevelControls(m: Metric, live: Live, modifier: Modifier, low: Boolean = false) {
    val compact = LocalCompact.current
    val v = m.value(live)
    val fuel = m == Metric.FUEL_LEVEL
    val color = levelColor(m, live)
    val bad = color == Z4.Alert
    val fraction = (v ?: 0f) / 100f
    Column(modifier, Arrangement.spacedBy(if (compact) 2.dp else 6.dp)) {
        Label(m.label, if (compact) 20 else 26, color = if (bad) Z4.Alert else Z4.Grey)
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Row {
                Title(m.text(v), if (compact) (if (low) 34 else 48) else if (low) 60 else 92, Modifier.alignByBaseline(), if (bad) Z4.Alert else Z4.White)
                UnitText(m.unit, if (compact) 18 else 28, Modifier.alignByBaseline().padding(start = 6.dp))
            }
            Canvas(Modifier.size(if (compact) (if (low) 26.dp else 36.dp) else if (low) 46.dp else 64.dp)) { if (fuel) pump(color) else bolt(color) }
        }
        Row(Modifier.weight(1f).fillMaxWidth(), Arrangement.spacedBy(if (compact) 6.dp else 10.dp), Alignment.Bottom) {
            if (fuel) Label("E", if (compact) 18 else 24, Modifier.clearAndSetSemantics {}, color = Z4.Alert)
            Canvas(Modifier.weight(1f).fillMaxHeight()) { if (fuel) fuelScale(fraction, live.lowFuel / 100f, color) else battery(fraction, color) }
            if (fuel) Label("F", if (compact) 18 else 24, Modifier.clearAndSetSemantics {}, color = Z4.White)
        }
    }
}

fun levelColor(m: Metric, live: Live): Color {
    val tone = m.value(live)?.let { m.tone(it, live) }
    return if (tone == Tone.BAD) Z4.Alert else if (m == Metric.FUEL_LEVEL || tone == Tone.NORMAL) Z4.Main else Z4.Second
}

fun Modifier.energyDescription(live: Live) = clearAndSetSemantics {
    fun part(m: Metric) = m.label + " " + (m.value(live)?.let { m.text(it) + " %" } ?: "not known")
    contentDescription = part(Metric.FUEL_LEVEL) + ", " + part(Metric.HYBRID)
}

/** The fuel and the hybrid battery above each other. */
@Composable
fun EnergyControls(live: Live, modifier: Modifier) {
    val compact = LocalCompact.current
    Column(modifier.energyDescription(live), Arrangement.spacedBy(if (compact) 4.dp else 10.dp)) {
        for (m in listOf(Metric.FUEL_LEVEL, Metric.HYBRID)) BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            val color = levelColor(m, live)
            val text = minOf(maxHeight.value * 0.5f, maxWidth.value * 0.26f, 92f)
            val bar = (maxHeight * 0.2f).coerceAtMost(30.dp)
            Column(verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 6.dp)) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Row {
                        Title(m.text(m.value(live)), text.toInt(), Modifier.alignByBaseline(), if (color == Z4.Alert) Z4.Alert else Z4.White)
                        UnitText(m.unit, (text * 0.42f).toInt().coerceAtLeast(14), Modifier.alignByBaseline().padding(start = 5.dp))
                    }
                    Canvas(Modifier.size((text * 0.8f).dp)) { if (m == Metric.FUEL_LEVEL) pump(color) else bolt(color) }
                }
                SlantBar((m.value(live) ?: 0f) / 100f, color, Modifier.fillMaxWidth().height(bar), 12.dp, 3.dp)
            }
        }
    }
}

/** Blocks that get higher towards the full end. Those below [reserve] are dark red when empty. */
private fun DrawScope.fuelScale(fraction: Float, reserve: Float, color: Color) {
    val most = minOf(size.height, size.width * 0.34f)
    val step = size.width / CELLS
    val gap = step * 0.18f
    val paint = barPaint(color)
    for (i in 0 until CELLS) {
        val h = most * (0.4f + 0.6f * i / (CELLS - 1))
        val at = Offset(i * step, size.height - h)
        drawRect(if ((i + 0.5f) / CELLS < reserve) Z4.AlertZone else Z4.Track, at, Size(step - gap, h))
        val part = (fraction * CELLS - i).coerceIn(0f, 1f)
        if (part > 0f) drawRect(paint, at, Size((step - gap) * part, h))
    }
}

private fun DrawScope.battery(fraction: Float, color: Color) {
    val h = minOf(size.height, size.width * 0.34f)
    val top = size.height - h
    val line = h * 0.07f
    val pole = h * 0.13f
    val w = size.width - pole
    drawRoundRect(Z4.Grey, Offset(line / 2, top + line / 2), Size(w - line, h - line), CornerRadius(h * 0.12f), style = Stroke(line))
    drawRect(Z4.Grey, Offset(w, top + h * 0.3f), Size(pole * 0.8f, h * 0.4f))
    val edge = line * 2
    val paint = barPaint(color)
    val step = (w - edge * 2 + step(w)) / CELLS
    for (i in 0 until CELLS) {
        val at = Offset(edge + i * step, top + edge)
        val cell = Size(step - step(w), h - edge * 2)
        drawRect(Z4.Track, at, cell)
        val part = (fraction * CELLS - i).coerceIn(0f, 1f)
        if (part > 0f) drawRect(paint, at, Size(cell.width * part, cell.height))
    }
}

/** The gap between the cells of a battery [width] wide. */
private fun step(width: Float) = width * 0.018f

fun DrawScope.pump(color: Color) {
    val s = size.minDimension
    drawRect(color, Offset(s * 0.12f, s * 0.08f), Size(s * 0.48f, s * 0.78f))
    drawRect(Z4.Face, Offset(s * 0.21f, s * 0.18f), Size(s * 0.3f, s * 0.22f))
    drawRect(color, Offset(s * 0.04f, s * 0.86f), Size(s * 0.64f, s * 0.09f))
    drawPath(Path().apply {
        moveTo(s * 0.6f, s * 0.5f); lineTo(s * 0.72f, s * 0.5f); lineTo(s * 0.72f, s * 0.76f); lineTo(s * 0.9f, s * 0.76f); lineTo(s * 0.9f, s * 0.32f); lineTo(s * 0.74f, s * 0.16f)
    }, color, style = Stroke(s * 0.08f))
}

fun DrawScope.bolt(color: Color) {
    val s = size.minDimension
    drawPath(Path().apply {
        moveTo(s * 0.6f, s * 0.02f); lineTo(s * 0.18f, s * 0.56f); lineTo(s * 0.46f, s * 0.56f); lineTo(s * 0.38f, s * 0.98f)
        lineTo(s * 0.82f, s * 0.4f); lineTo(s * 0.54f, s * 0.4f); close()
    }, color)
}

/** Every gear, with the one in use highlighted. None is marked when the gear is not known. */
@Composable
fun GearControls(gear: Gear?, modifier: Modifier, oneRow: Boolean = false) {
    val compact = LocalCompact.current
    val lever = when (gear?.manual) { true -> "manual"; false -> "automatic"; null -> null }
    Column(
        modifier.clearAndSetSemantics { contentDescription = listOfNotNull("Gear", gear?.let { Gear.name(it.number) } ?: "not known", lever).joinToString() },
        Arrangement.spacedBy(if (oneRow) 4.dp else if (compact) 6.dp else 12.dp),
    ) {
        val head = if (oneRow || compact) 20 else 26
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Label("Gear", head)
            if (lever != null) Box(Modifier.clip(CutShape(3.dp)).background(Z4.Second).padding(horizontal = if (oneRow) 8.dp else 10.dp)) { Title(if (gear?.manual == true) "M" else "A", head - 2, color = Z4.Ground) }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), Alignment.Center) {
            val gap = if (oneRow) 2.dp else if (compact) 4.dp else 6.dp
            // P, R and N above two rows of four, or only two rows when there is little height.
            val rows = if (oneRow) listOf(Gear.ALL.toList()) else if (maxHeight < maxWidth * 0.55f) Gear.ALL.chunked(6) else listOf(Gear.ALL.take(3)) + Gear.ALL.drop(3).chunked(4)
            // In one row the gears are narrow, so the one in use gets more room.
            val wide = if (oneRow) 2f else 1f
            val most = rows.maxOf { it.size } + wide - 1
            val height = minOf((maxHeight - gap * (rows.size - 1)) / rows.size, if (oneRow) 44.dp else maxHeight)
            val text = minOf(height.value * 0.72f, (maxWidth - gap * (most - 1)).value / most * if (oneRow) 1.3f else 0.95f, if (compact) 34f else 56f).toInt()
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                rows.forEach { row ->
                    Row(Modifier.fillMaxWidth().height(height), Arrangement.spacedBy(gap)) {
                        row.forEach { n ->
                            val on = n == gear?.number
                            Box(Modifier.weight(if (on) wide else 1f).fillMaxHeight().clip(CutShape(if (oneRow) 3.dp else if (compact) 5.dp else 8.dp)).fill(if (on) Z4.Main else Z4.Button), Alignment.Center) {
                                Title(Gear.name(n), if (on && oneRow) minOf(height.value * 0.72f, text * 1.7f).toInt() else text, color = if (on) Z4.Ground else Z4.Grey)
                            }
                        }
                        if (row.size == 5) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/** The kinds of driving mode, with the one in use highlighted. What tells it apart from others of its kind is in the heading. */
@Composable
fun ModeControls(mode: DriveMode?, modifier: Modifier) {
    val compact = LocalCompact.current
    Column(
        modifier.clearAndSetSemantics { contentDescription = listOfNotNull("Drive mode", mode?.kind?.label, mode?.detail).joinToString() + if (mode == null) ", not known" else "" },
        Arrangement.spacedBy(if (compact) 6.dp else 12.dp),
    ) {
        Label(mode?.detail ?: "Drive mode", if (compact) 20 else 26, color = if (mode?.detail == null) Z4.Grey else Z4.Second)
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val gap = if (compact) 4.dp else 6.dp
            fun height(columns: Int) = (ModeKind.entries.size / columns).let { (maxHeight - gap * (it - 1)) / it }
            // The longest name has eight letters.
            fun text(columns: Int) = minOf(height(columns).value * 0.6f, ((maxWidth - gap * (columns - 1)) / columns).value / 4.7f, 40f).toInt()
            val columns = if (text(3) > text(2)) 3 else 2
            val text = text(columns)
            if (text < 13) {
                // Too small to read, so only the one in use.
                val one = minOf(maxHeight.value * 0.6f, maxWidth.value / 5f, 40f).toInt()
                Box(Modifier.fillMaxSize().clip(CutShape(8.dp)).fill(if (mode?.kind == null) Z4.Button else Z4.Main), Alignment.Center) {
                    Title(mode?.kind?.label ?: "–", one, color = if (mode?.kind == null) Z4.Grey else Z4.Ground)
                }
                return@BoxWithConstraints
            }
            val rows = ModeKind.entries.chunked(columns)
            val height = height(columns)
            Column(verticalArrangement = Arrangement.spacedBy(gap)) {
                rows.forEach { row ->
                    Row(Modifier.fillMaxWidth().height(height), Arrangement.spacedBy(gap)) {
                        row.forEach { kind ->
                            val on = kind == mode?.kind
                            Box(Modifier.weight(1f).fillMaxHeight().clip(CutShape(if (compact) 5.dp else 8.dp)).fill(if (on) Z4.Main else Z4.Button), Alignment.Center) {
                                Title(kind.label, text, color = if (on) Z4.Ground else Z4.Grey)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GearGauge(gear: Gear?, side: Dp) = Octagon(side) { GearControls(gear, Modifier.size(side * 0.68f, side * 0.6f)) }

@Composable
fun ModeGauge(mode: DriveMode?, side: Dp) = Octagon(side) { ModeControls(mode, Modifier.size(side * 0.74f, side * 0.56f)) }

@Composable
private fun Octagon(side: Dp, content: @Composable () -> Unit) = Box(Modifier.size(side), Alignment.Center) {
    Canvas(Modifier.fillMaxSize()) {
        val frame = octagon(center, size.width * 0.49f)
        drawPath(frame, Z4.Face); drawPath(frame, Z4.Line, style = Stroke(2.dp.toPx()))
    }
    content()
}

private fun DrawScope.triangle(color: Color, x: Float, width: Float) = drawPath(Path().apply {
    moveTo(x, size.height * 0.12f); lineTo(x + width, size.height / 2); lineTo(x, size.height * 0.88f); close()
}, color)

private fun DrawScope.bar(color: Color, x: Float, width: Float) = drawRect(color, Offset(x, size.height * 0.12f), Size(width, size.height * 0.76f))

/** Both signs, because it is not known whether music plays. */
private fun DrawScope.playPause() {
    triangle(Z4.Ground, 0f, size.width * 0.5f); bar(Z4.Ground, size.width * 0.6f, size.width * 0.14f); bar(Z4.Ground, size.width * 0.84f, size.width * 0.14f)
}
private fun DrawScope.skip(way: Float) = rotate(if (way < 0) 180f else 0f) {
    triangle(Z4.White, size.width * 0.14f, size.width * 0.56f); bar(Z4.White, size.width * 0.74f, size.width * 0.13f)
}

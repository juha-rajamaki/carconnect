package com.z4gauges.app.ui

import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.z4gauges.app.Live
import com.z4gauges.app.Screen
import com.z4gauges.app.data.Channel
import com.z4gauges.app.data.Metric
import com.z4gauges.app.data.OilState
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** Rectangle with the top right and bottom left corners cut off. */
data class CutShape(val corner: Dp) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val c = with(density) { corner.toPx() }
        return Outline.Generic(Path().apply {
            moveTo(0f, 0f); lineTo(size.width - c, 0f); lineTo(size.width, c)
            lineTo(size.width, size.height); lineTo(c, size.height); lineTo(0f, size.height - c); close()
        })
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, corner: Dp = 20.dp, content: @Composable BoxScope.() -> Unit) {
    val shape = remember(corner) { CutShape(corner) }
    Box(modifier.clip(shape).background(Z4.Face).border(2.dp, Z4.Line, shape), content = content)
}

@Composable
fun CutButton(
    text: String, modifier: Modifier = Modifier, size: Int = 26, fill: Color = Z4.Button, ink: Color = Z4.White,
    corner: Dp = 16.dp, enabled: Boolean = true, onClick: () -> Unit,
) = Box(
    modifier.clip(CutShape(corner)).fill(fill).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
    contentAlignment = Alignment.Center,
) { Title(text, size, color = ink) }

/** Square button with a drawn picture. [label] is read aloud by TalkBack. */
@Composable
fun IconButton(label: String, modifier: Modifier, icon: Dp, fill: Color = Z4.Button, enabled: Boolean = true, onClick: () -> Unit, draw: DrawScope.() -> Unit) = Box(
    modifier.clip(CutShape(12.dp)).fill(fill)
        // Without clickable, a tap goes on to whatever is behind.
        .then(if (enabled) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
        .semantics { contentDescription = label },
    Alignment.Center,
) { Canvas(Modifier.size(icon), draw) }

fun DrawScope.gear() {
    val r = size.minDimension / 2
    repeat(8) { i -> rotate(i * 45f) { drawRect(Z4.White, Offset(center.x - r * 0.2f, center.y - r), Size(r * 0.4f, r * 0.5f)) } }
    drawCircle(Z4.White, r * 0.56f, style = Stroke(r * 0.36f))
}

private val TABS = listOf(Screen.DAILY to "Daily", Screen.SPORT to "Sport", Screen.TRACK to "Track", Screen.DATA to "Data")

/** The last press of a page button. Kept outside the pages, because the press often opens another page with its own buttons. */
private class Press(val screen: Screen) {
    private val at = SystemClock.uptimeMillis()
    /** True only just after the press, so that a border cut short by leaving the page is not drawn when the user comes back. */
    val fresh get() = SystemClock.uptimeMillis() - at < 400
}
private var press by mutableStateOf<Press?>(null)

@Composable
private fun Tab(screen: Screen, label: String, on: Boolean, size: Int, modifier: Modifier, open: (Screen) -> Unit) {
    val drawn = remember { Animatable(0f) }
    val fade = remember { Animatable(0f) }
    val mine = press?.takeIf { it.screen == screen }
    LaunchedEffect(mine) {
        fade.snapTo(0f); drawn.snapTo(0f)
        if (mine?.fresh != true) return@LaunchedEffect
        fade.snapTo(1f)
        drawn.animateTo(1f, tween(520, easing = FastOutSlowInEasing))
        fade.animateTo(0f, tween(420, 160))
        if (press === mine) press = null
    }
    CutButton(
        label, modifier.drawnBorder(TabShape, { drawn.value }, { fade.value }).semantics { selected = on }, size, if (on) Z4.Main else Z4.Button, if (on) Z4.Ground else Z4.White, TabShape.corner,
    ) { press = Press(screen); open(screen) }
}
private val TabShape = CutShape(16.dp)

/** A border around [shape] that is drawn from its start as far as [share], on top of the content. */
private fun Modifier.drawnBorder(shape: Shape, share: () -> Float, alpha: () -> Float) = drawWithCache {
    val around = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
    val measure = PathMeasure().apply { setPath(around, true) }
    val part = Path()
    val wide = Stroke(9.dp.toPx(), join = StrokeJoin.Round)
    val line = Stroke(3.5.dp.toPx(), join = StrokeJoin.Miter)
    onDrawWithContent {
        drawContent()
        if (alpha() <= 0f || share() <= 0f) return@onDrawWithContent
        // White where the other colour would not stand out from the button.
        val color = if (Z4.theme.rainbow) Z4.White else Z4.Second
        val whole = share() >= 1f
        if (!whole) { part.rewind(); measure.getSegment(0f, measure.length * share(), part) }
        val path = if (whole) around else part
        drawPath(path, color, 0.3f * alpha(), wide)
        drawPath(path, color, alpha(), line)
    }
}

/** Sign with a blunt point to the left. */
private object BackShape : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val (w, h) = size
        return Outline.Generic(Path().apply {
            moveTo(0f, h * 0.41f); lineTo(h * 0.41f, 0f); lineTo(w, 0f)
            lineTo(w, h); lineTo(h * 0.41f, h); lineTo(0f, h * 0.59f); close()
        })
    }
}

/** The way back to the car picture, beside the Daily tab. It lights up when pressed. */
@Composable
private fun BackButton(modifier: Modifier, open: (Screen) -> Unit) {
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val focused by touch.collectIsFocusedAsState() // with a keyboard
    val push by animateFloatAsState(if (pressed || focused) 1f else 0f, tween(if (pressed) 60 else 220), label = "back")
    val arrow = remember { Path() }
    Canvas(
        modifier.clip(BackShape).background(Z4.Face)
            .clickable(touch, null, role = Role.Button) { open(Screen.CONNECT) }.semantics { contentDescription = "Back to the car" },
    ) {
        val u = size.height / 68
        drawRect(Z4.Main, alpha = push)
        // Half of the line falls outside the shape and is clipped away.
        drawOutline(BackShape.createOutline(size, layoutDirection, this), Z4.Main, style = Stroke(6.2f * u))
        // Two chevrons, 66 units wide together and a little right of the middle because of the point.
        val left = size.width / 2 - 30 * u - 4 * u * push
        arrow.rewind()
        for (x in listOf(left, left + 29 * u)) {
            val y = size.height / 2
            arrow.moveTo(x, y); arrow.lineTo(x + 22 * u, y - 22 * u); arrow.lineTo(x + 37 * u, y - 22 * u)
            arrow.lineTo(x + 15 * u, y); arrow.lineTo(x + 37 * u, y + 22 * u); arrow.lineTo(x + 22 * u, y + 22 * u); arrow.close()
        }
        drawPath(arrow, lerp(Z4.Main, Z4.Ground, push))
    }
}

@Composable
fun BottomTabs(current: Screen, open: (Screen) -> Unit) =
    Row(Modifier.fillMaxWidth().height(68.dp), Arrangement.spacedBy(12.dp)) {
        BackButton(Modifier.padding(end = 24.dp).width(140.dp).fillMaxHeight(), open) // apart from the pages
        TABS.forEach { (s, l) -> Tab(s, l, s == current, 26, Modifier.weight(1f).fillMaxHeight(), open) }
    }

@Composable
fun SideTabs(current: Screen, open: (Screen) -> Unit) =
    Column(Modifier.width(96.dp).fillMaxHeight(), Arrangement.spacedBy(10.dp)) {
        BackButton(Modifier.padding(bottom = 18.dp).fillMaxWidth().height(54.dp), open)
        TABS.forEach { (s, l) -> Tab(s, l, s == current, 22, Modifier.weight(1f).fillMaxWidth(), open) }
    }

/** Bar with slanted gaps. [redFrom] marks where the red zone starts, as a fraction. */
@Composable
fun SlantBar(fraction: Float, color: Color, modifier: Modifier, step: Dp = 16.dp, gap: Dp = 4.dp, redFrom: Float? = null) =
    Canvas(modifier) {
        drawRect(Z4.Track)
        if (redFrom != null) drawRect(Z4.AlertZone, Offset(size.width * redFrom, 0f))
        drawRect(barPaint(color), size = Size(size.width * fraction.coerceIn(0f, 1f), size.height))
        clipRect {
            val lean = size.height * 0.36f
            var x = step.toPx()
            while (x < size.width + lean) {
                drawLine(Z4.Face, Offset(x + lean / 2, -1f), Offset(x - lean / 2, size.height + 1f), gap.toPx())
                x += step.toPx()
            }
        }
    }

private const val RADIUS = 158f
private fun point(radius: Float, fraction: Float): Offset {
    val a = Math.toRadians(135.0 + 270.0 * fraction)
    return Offset(200 + radius * cos(a).toFloat(), 200 + radius * sin(a).toFloat())
}

/** Path along the faceted dial from the start to [fraction]. */
private fun facets(path: Path, segments: Int, from: Float, to: Float) {
    fun at(f: Float): Offset {
        val i = floor(f * segments).toInt().coerceIn(0, segments - 1)
        val a = point(RADIUS, i.toFloat() / segments)
        val b = point(RADIUS, (i + 1f) / segments)
        return a + (b - a) * (f * segments - i)
    }
    path.reset()
    at(from).let { path.moveTo(it.x, it.y) }
    for (i in 1 until segments) {
        val f = i.toFloat() / segments
        if (f > from && f < to) at(f).let { path.lineTo(it.x, it.y) }
    }
    at(to).let { path.lineTo(it.x, it.y) }
}

fun octagon(center: Offset, radius: Float): Path = Path().apply {
    for (k in 0 until 8) {
        val a = Math.toRadians(22.5 + 45.0 * k)
        val x = center.x + radius * cos(a).toFloat()
        val y = center.y + radius * sin(a).toFloat()
        if (k == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

val SMALL_DIAL = 195.dp

/** Faceted 270 degree gauge in an octagon. Drawn in a 400x400 space and scaled to [side]. [value] and [redFrom] are fractions of the scale. [foot] leaves room for a [StatusFoot].
 * The scale is red up to [lowTo] as well, and [sign] is a small picture in the open end of the dial.
 * [digital] leaves out the scale, for numbers alone. A dial below [SMALL_DIAL] has no room for the numbers of its scale. */
@Composable
fun Gauge(
    label: String, text: String, unit: String, value: Float?, scale: List<String>,
    segments: Int, color: Color, side: Dp, textSize: Int, redFrom: Float? = null,
    second: Pair<String, String>? = null, foot: Boolean = false, lowTo: Float? = null, sign: (DrawScope.(Color) -> Unit)? = null, digital: Boolean = false,
) {
    val fraction = value?.coerceIn(0f, 1f) ?: 0f
    val measurer = rememberTextMeasurer()
    val path = remember { Path() }
    val k = side.value / 400f
    val small = side < SMALL_DIAL
    Box(Modifier.size(side), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = size.width / 400f
            drawContext.transform.scale(s, s, Offset.Zero)
            val frame = octagon(Offset(200f, 200f), 196f)
            drawPath(frame, Z4.Face)
            drawPath(frame, Z4.Line, style = Stroke(2f))
            brackets()
            if (digital) return@Canvas
            facets(path, segments, 0f, 1f)
            drawPath(path, Z4.Track, style = Stroke(28f))
            if (redFrom != null) {
                facets(path, segments, redFrom, 1f)
                drawPath(path, Z4.AlertZone, style = Stroke(28f))
            }
            if (lowTo != null) {
                facets(path, segments, 0f, lowTo)
                drawPath(path, Z4.AlertZone, style = Stroke(28f))
            }
            if (fraction > 0f) {
                facets(path, segments, 0f, fraction)
                val paint = dialPaint(color)
                drawPath(path, paint, 0.17f, Stroke(48f))
                drawPath(path, paint, style = Stroke(28f))
            }
            for (i in 0..segments) {
                val f = i.toFloat() / segments
                drawLine(Z4.Face, point(142f, f), point(174f, f), 4f)
            }
            if (value != null) rotate(135f + 270f * fraction, Offset(200f, 200f)) {
                drawPath(Path().apply { moveTo(382f, 200f); lineTo(342f, 191f); lineTo(342f, 209f); close() }, Z4.White)
            }
        }
        if (!small && !digital) Canvas(Modifier.fillMaxSize()) {
            scale.forEachIndexed { i, t ->
                val at = point(116f, i.toFloat() / (scale.size - 1)) * (size.width / 400f)
                val layout = measurer.measure(t, labelStyle((21 * k).toInt().coerceAtLeast(16), Z4.White))
                drawText(layout, topLeft = at - Offset(layout.size.width / 2f, layout.size.height / 2f))
            }
        }
        Column(Modifier.offset(y = if (digital && (second != null || sign != null)) (-20 * k).dp else if (foot) (-6 * k).dp else 0.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (small) Label(label, 16, Modifier.width(side * 0.58f), align = TextAlign.Center, lines = 2) else Label(label, (21 * k).toInt().coerceAtLeast(if (side < 250.dp) 16 else 20))
            Title(text, textSize, color = if (digital && color == Z4.Alert) Z4.Alert else Z4.White)
            if (unit.isNotEmpty()) UnitText(unit, if (small) 14 else (19 * k).toInt().coerceAtLeast(18))
        }
        if (sign != null) Canvas(Modifier.align(Alignment.BottomCenter).padding(bottom = side * if (foot) 0.17f else 0.1f).size(side * 0.11f)) { sign(color) }
        // Another value and its unit, in the open end of the dial.
        if (second != null && !small) Row(Modifier.align(Alignment.BottomCenter).padding(bottom = side * if (foot) 0.14f else 0.075f), Arrangement.spacedBy((7 * k).dp)) {
            Title(second.first, ((if (foot) 42 else 50) * k).toInt(), Modifier.alignByBaseline())
            UnitText(second.second, (19 * k).toInt().coerceAtLeast(16), Modifier.alignByBaseline())
        }
    }
}

/** One dial for the fuel, rising on the left, and the hybrid battery, rising on the right. Both are full at the top. The same 400x400 space as [Gauge]. */
@Composable
fun EnergyGauge(live: Live, side: Dp, foot: Boolean) {
    val fuel = live.now.fuelLevel
    val charge = live.now[Channel.HYBRID]
    val fuelColor = levelColor(Metric.FUEL_LEVEL, live)
    val chargeColor = levelColor(Metric.HYBRID, live)
    val path = remember { Path() }
    val k = side.value / 400f
    Box(Modifier.size(side).energyDescription(live), Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = size.width / 400f
            drawContext.transform.scale(s, s, Offset.Zero)
            val frame = octagon(Offset(200f, 200f), 196f)
            drawPath(frame, Z4.Face)
            drawPath(frame, Z4.Line, style = Stroke(2f))
            brackets()
            fun arc(from: Float, to: Float, color: Color, width: Float = 28f, alpha: Float = 1f) { facets(path, 20, from, to); drawPath(path, dialPaint(color), alpha, Stroke(width)) }
            arc(0f, 0.5f, Z4.Track); arc(0.5f, 1f, Z4.Track)
            arc(0f, live.lowFuel / 200f, Z4.AlertZone)
            val f = (fuel ?: 0f).coerceIn(0f, 100f) / 200f
            val c = (charge ?: 0f).coerceIn(0f, 100f) / 200f
            if (f > 0f) { arc(0f, f, fuelColor, 48f, 0.17f); arc(0f, f, fuelColor) }
            if (c > 0f) { arc(1f - c, 1f, chargeColor, 48f, 0.17f); arc(1f - c, 1f, chargeColor) }
            for (i in 0..20) (i / 20f).let { drawLine(Z4.Face, point(142f, it), point(174f, it), if (i == 10) 14f else 4f) }
        }
        Column(Modifier.offset(y = if (foot) (-14 * k).dp else 0.dp), Arrangement.spacedBy((6 * k).dp), Alignment.CenterHorizontally) {
            for ((value, color, isFuel) in listOf(Triple(fuel, fuelColor, true), Triple(charge, chargeColor, false))) {
                Row(horizontalArrangement = Arrangement.spacedBy((12 * k).dp), verticalAlignment = Alignment.CenterVertically) {
                    Canvas(Modifier.size((50 * k).dp)) { if (isFuel) pump(color) else bolt(color) }
                    Title(Metric.HYBRID.text(value), (76 * k).toInt(), color = if (color == Z4.Alert) Z4.Alert else Z4.White)
                    UnitText("%", (32 * k).toInt().coerceAtLeast(12))
                }
            }
        }
    }
}

/**
 * The state of the oil in the foot of a big gauge [side] wide, or [lowFuel] when the oil needs no attention. A [problem] with the connection is told first,
 * in a taller foot, because there are no values to cover then. Uses the same 400x400 space as [Gauge].
 */
@Composable
fun StatusFoot(oil: Float?, problem: String?, side: Dp, lowFuel: Boolean = false) {
    val state = if (problem == null) oil?.let { OilState.of(it) } else null
    val fuel = lowFuel && problem == null && (state == null || state == OilState.READY)
    val fill = if (fuel) Z4.Alert else when (state) { null -> Z4.Grey; OilState.HOT -> Z4.Alert; OilState.COLD -> Z4.Second; else -> Z4.Main }
    val text = problem ?: if (fuel) "Low fuel" else state?.message?.replace(", ", ",\n") ?: "No oil temperature yet"
    val top = if (problem == null) 340f else 300f
    val k = side.value / 400f
    Box(Modifier.size(side)) {
        Canvas(Modifier.fillMaxSize()) {
            val s = size.width / 400f
            // The lower edge of the octagon, and half its width there. The sides rise from it at 45 degrees.
            val low = 381f
            val half = 75f
            val wide = minOf(half + low - top, if (problem == null) 200f else 96f)
            val turn = low - (wide - half)
            drawPath(Path().apply {
                moveTo((200 - wide) * s, top * s); lineTo((200 + wide) * s, top * s); lineTo((200 + wide) * s, turn * s)
                lineTo((200 + half) * s, low * s); lineTo((200 - half) * s, low * s); lineTo((200 - wide) * s, turn * s); close()
            }, fill)
        }
        Box(Modifier.padding(top = (top * k).dp).align(Alignment.TopCenter).size((168 * k).dp, ((381 - top) * k).dp), Alignment.Center) {
            val size = if (text.length <= 14) 20 else if (text.length <= 40) 17 else 15
            Title(text, (size * k).toInt(), color = Z4.Ground, align = TextAlign.Center, lines = if (problem == null) 2 else 5)
        }
    }
}

fun DrawScope.brackets() {
    val c = 181.1f // half the octagon's width at radius 196
    val h = 75f
    for (sx in listOf(-1f, 1f)) for (sy in listOf(-1f, 1f)) {
        val corner = Offset(200 + sx * c, 200 + sy * h)
        drawLine(Z4.Second, corner, corner + Offset(0f, -sy * 24), 3f)
        drawLine(Z4.Second, corner, corner + Offset(-sx * 17, sy * 17), 3f)
    }
}

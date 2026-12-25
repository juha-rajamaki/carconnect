package com.z4gauges.app.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.z4gauges.app.Adapter
import com.z4gauges.app.Connection
import com.z4gauges.app.data.Car
import com.z4gauges.app.data.Channel
import com.z4gauges.app.data.Engine
import com.z4gauges.app.data.Metric
import com.z4gauges.app.data.OilLimits
import com.z4gauges.app.data.Page
import com.z4gauges.app.data.Readings

// ---------- Engine choice

@Composable
fun EngineScreen(modifier: Modifier, onSettings: () -> Unit, onConnect: (Engine) -> Unit) {
    val compact = LocalCompact.current
    Column(modifier.padding(if (compact) 12.dp else 24.dp, if (compact) 12.dp else 20.dp), Arrangement.spacedBy(if (compact) 10.dp else 22.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Title("Choose your engine", if (compact) 30 else 52)
            Row(horizontalArrangement = Arrangement.spacedBy(if (compact) 16.dp else 28.dp), verticalAlignment = Alignment.CenterVertically) {
                Label("BMW Z4 E89 and 3 Series G20", if (compact) 18 else 26)
                GearButton(if (compact) 48.dp else 60.dp, onSettings)
            }
        }
        Row(Modifier.weight(1f), Arrangement.spacedBy(if (compact) 10.dp else 16.dp)) {
            Engine.entries.forEach { EngineCard(it, Modifier.weight(if (it.enabled) 1.3f else 1f).fillMaxHeight()) { onConnect(it) } }
        }
    }
}

@Composable
private fun EngineCard(engine: Engine, modifier: Modifier, onConnect: () -> Unit) {
    val compact = LocalCompact.current
    val on = engine.enabled
    val ink = if (on) Z4.Ground else Color(0xFFC9C9C4)
    val sub = if (on) lerp(Z4.Ground, Z4.Main, 0.2f) else Z4.Grey
    Column(
        modifier.clip(CutShape(if (compact) 18.dp else 28.dp)).fill(if (on) Z4.Main else lerp(Z4.Button, Color.Black, 0.2f))
            .padding(if (compact) 18.dp else 28.dp),
        Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 8.dp)) {
            Title(engine.code, if (compact) 60 else 104, color = ink)
            Title(engine.models, if (compact) 20 else 28, color = ink, lines = 2)
            Label(engine.kind, if (compact) 20 else 26, color = sub)
        }
        Column {
            // "Engine speed" is too long for the narrow cards on a phone.
            for (page in listOf(Page.DAILY, Page.SPORT)) Spec(page.title, page.gauges[0].let { if (it == Metric.RPM) "Revs" else it.label }, ink, sub)
        }
        CutButton(
            if (on) "Connect" else "Coming later", Modifier.fillMaxWidth().height(if (compact) 60.dp else 84.dp).semantics { if (on) contentDescription = "Connect ${engine.code}" }, if (compact) 22 else 28,
            if (on) Z4.Ground else Z4.Track, if (on) Z4.Main else Z4.Grey, enabled = on, onClick = onConnect,
        )
    }
}

@Composable
private fun Spec(name: String, value: String, ink: Color, sub: Color) {
    val compact = LocalCompact.current
    Row(
        Modifier.fillMaxWidth().drawBehind { drawLine(sub.copy(alpha = 0.45f), Offset.Zero, Offset(size.width, 0f), 1.dp.toPx()) }
            .padding(vertical = if (compact) 4.dp else 9.dp),
        Arrangement.SpaceBetween,
    ) { Label(name, if (compact) 19 else 24, color = sub); Label(value, if (compact) 19 else 24, color = ink) }
}

// ---------- Connection

@Composable
private fun GearButton(side: Dp, onClick: () -> Unit) = IconButton("Settings", Modifier.size(side), side * 0.6f, onClick = onClick) { gear() }

@Composable
fun ConnectScreen(modifier: Modifier, engine: Engine, car: Car, adapter: Adapter, state: Connection, opened: Boolean, onSettings: () -> Unit, onRetry: () -> Unit, onSimulate: () -> Unit, onOpen: () -> Unit) {
    val compact = LocalCompact.current
    val connected = state.step >= 3
    val steps = listOf(adapter.step to state.dongle, "${engine.code} engine computer" to state.engine, "Sensors" to "${state.sensors} found")
    Column(
        modifier.padding(if (compact) 12.dp else 24.dp, if (compact) 10.dp else 20.dp), Arrangement.spacedBy(if (compact) 8.dp else 14.dp),
    ) {
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(16.dp), Alignment.CenterVertically) {
            Title(
                if (connected) "${engine.car} connected" else state.problem ?: "Connecting to your ${engine.car}", if (compact) 26 else if (state.problem != null) 36 else 68,
                Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, if (connected) Z4.Main else if (state.failed) Z4.Alert else Z4.White, lines = 2,
            )
            GearButton(if (compact) 48.dp else 72.dp, onSettings)
        }
        CarPicture(car, Modifier.weight(1f).fillMaxWidth())
        Row(Modifier.fillMaxWidth().height(if (compact) 70.dp else 108.dp), Arrangement.spacedBy(if (compact) 10.dp else 14.dp)) {
            steps.forEachIndexed { i, (name, result) ->
                val (text, color) = when {
                    state.step > i -> result to Z4.Main
                    state.step == i && state.failed -> "Not connected" to Z4.Alert
                    state.step == i -> "Connecting" to Z4.Second
                    else -> "Waiting" to Z4.Grey
                }
                Panel(Modifier.weight(1f).fillMaxHeight(), if (compact) 14.dp else 20.dp) {
                    Column(Modifier.fillMaxSize().padding(horizontal = if (compact) 16.dp else 26.dp), Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
                        Label(name, if (compact) 20 else 26)
                        Title(text, if (compact) 22 else 32, color = color)
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().height(if (compact) 62.dp else 84.dp), Arrangement.spacedBy(if (compact) 10.dp else 14.dp)) {
            CutButton(
                if (connected) "Reconnect" else "Simulated drive", Modifier.width(if (compact) 220.dp else 320.dp).fillMaxHeight(),
                if (compact) 22 else 28, corner = 20.dp, onClick = if (connected) onRetry else onSimulate,
            )
            // Once opened, the gauges can always be reached, also while the app reconnects.
            val active = connected || state.failed || opened
            CutButton(
                if (state.failed) "Try again" else "Open gauges", Modifier.weight(1f).fillMaxHeight(), if (compact) 24 else 34,
                if (active) Z4.Main else Z4.Track, if (active) Z4.Ground else Z4.Grey, 20.dp, enabled = active,
                onClick = if (state.failed) onRetry else onOpen,
            )
        }
    }
}

/** The car in front of a bright slab, so that even a black one stands out from the black screen. */
@Composable
private fun CarPicture(car: Car, modifier: Modifier) = Box(modifier, Alignment.Center) {
    // Keeps its shape in a tall card: the slab follows the car, not the space around it.
    BoxWithConstraints(Modifier.fillMaxSize(), Alignment.Center) {
        val height = minOf(maxHeight, maxWidth * 0.46f)
        Canvas(Modifier.fillMaxWidth().height(height)) {
            val floor = size.height * 0.8f
            val top = size.height * 0.16f
            val cut = size.height * 0.14f
            val slab = Path().apply {
                moveTo(0f, top); lineTo(size.width - cut, top); lineTo(size.width, top + cut)
                lineTo(size.width, floor); lineTo(cut, floor); lineTo(0f, floor - cut); close()
            }
            drawPath(slab, barPaint(Z4.Main))
            drawPath(slab, Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.27f)), top, floor))
            clipPath(slab) {
                val step = size.height * 0.2f
                var x = size.width * 0.74f
                repeat(3) {
                    drawLine(Z4.Ground, Offset(x + step, top), Offset(x + step - (floor - top) * 0.6f, floor), step * 0.42f)
                    x += step
                }
            }
            drawLine(Z4.Second, Offset(cut, floor + 6.dp.toPx()), Offset(size.width, floor + 6.dp.toPx()), 3.dp.toPx())
            // Shadow under the car
            scale(1f, 0.09f, Offset(size.width / 2, size.height * 0.93f)) {
                val r = size.height * 1.15f
                val c = Offset(size.width / 2, size.height * 0.93f)
                drawCircle(Brush.radialGradient(0f to Color.Black, 0.6f to Color(0xD9000000), 1f to Color.Transparent, center = c, radius = r), r, c)
            }
        }
        Image(painterResource(car.picture), "${car.color}, plate ${car.plate}", Modifier.fillMaxWidth().height(height))
        CarLights(car, Modifier.fillMaxWidth().height(height))
    }
}

/** The front of the car up close, in the same frame as the dials. All the pictures have the front on the left. [foot] leaves room for the state of the oil. */
@Composable
fun FramedCar(car: Car, side: Dp, modifier: Modifier, foot: Boolean) = Box(modifier, Alignment.Center) {
    Canvas(Modifier.fillMaxSize()) { drawPath(octagon(center, size.width * 0.49f), Z4.Face) }
    Box(Modifier.fillMaxSize().clip(DialShape), Alignment.Center) {
        CarCard(car, Modifier.offset(side * 0.23f, side * if (foot) -0.02f else 0.04f).requiredSize(side * 1.42f, side))
    }
    Canvas(Modifier.fillMaxSize()) {
        scale(size.width / 400f, Offset.Zero) {
            drawPath(octagon(Offset(200f, 200f), 196f), Z4.Line, style = Stroke(2f))
            brackets()
        }
    }
}
private val DialShape = GenericShape { size, _ -> addPath(octagon(Offset(size.width / 2, size.height / 2), size.width * 0.49f)) }

/** The whole car, with nothing behind it. The picture is lit brighter, because a black car would disappear into the black page. */
@Composable
fun CarCard(car: Car, modifier: Modifier) = BoxWithConstraints(modifier, Alignment.Center) {
    val whole = ImageBitmap.imageResource(car.picture)
    val drawn = with(LocalDensity.current) { maxWidth.roundToPx() }
    val bitmap = remember(whole, drawn) { whole.halvedTo(drawn) }
    Image(bitmap, "${car.color}, plate ${car.plate}", Modifier.fillMaxSize(), colorFilter = when (car) { Car.RED -> RedLight; Car.BLACK -> BlackLight; Car.G20 -> G20Light })
    CarLights(car, Modifier.fillMaxSize())
}

/** Every colour times [gain], and [lift] of 255 more, which shows most in the darkest parts. */
private fun light(gain: Float, lift: Float) = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(gain, 0f, 0f, 0f, lift, 0f, gain, 0f, 0f, lift, 0f, 0f, gain, 0f, lift, 0f, 0f, 0f, 1f, 0f)))
private val BlackLight = light(1.7f, 22f)
private val G20Light = light(1.4f, 14f) // its photo is lighter
private val RedLight = light(1.25f, 0f)

/** Halved until it is less than twice [width] pixels wide. Drawn small at once, the large picture would have jagged lines. */
private fun ImageBitmap.halvedTo(width: Int): ImageBitmap {
    var b = asAndroidBitmap()
    while (width > 0 && b.width >= width * 2) b = Bitmap.createScaledBitmap(b, b.width / 2, b.height / 2, true)
    return b.asImageBitmap()
}

// ---------- Oil alert

/** In the same colours in every theme, so that it always looks like a warning. */
@Composable
fun AlertScreen(now: Readings, onDismiss: () -> Unit) {
    val compact = LocalCompact.current
    Column(Modifier.fillMaxSize().background(Z4.Warning), horizontalAlignment = Alignment.CenterHorizontally) {
        Hazard()
        Row(
            Modifier.weight(1f).fillMaxWidth().padding(horizontal = if (compact) 48.dp else 56.dp),
            Arrangement.SpaceBetween, Alignment.CenterVertically,
        ) {
            val units = LocalUnits.current
            val text = units.text(now[Channel.OIL], "°C", 0) + "°"
            val size = if (compact) 190 else 290
            Box {
                Title(text, size, Modifier.padding(start = if (compact) 6.dp else 10.dp, top = if (compact) 5.dp else 7.dp).semantics { contentDescription = "" }, Theme.RACE.alert)
                Title(text, size, color = Z4.Ground)
            }
            Column(Modifier.width(if (compact) 370.dp else 430.dp), Arrangement.spacedBy(if (compact) 10.dp else 22.dp)) {
                Title("Oil too hot", if (compact) 56 else 80, Modifier.semantics { liveRegion = LiveRegionMode.Assertive }, Z4.Ground, lines = 2)
                Label(
                    "Ease off and drive gently until it drops below ${units.text(OilLimits.COOLED, "°C", 0)} degrees.", if (compact) 26 else 34,
                    color = Z4.Ground, lines = 3,
                )
                Spacer(Modifier.height(2.dp))
                CutButton("Got it", Modifier.fillMaxWidth().height(if (compact) 80.dp else 104.dp), if (compact) 32 else 40, Z4.Ground, Z4.Warning, 22.dp, onClick = onDismiss)
            }
        }
        Hazard()
    }
}

@Composable
private fun Hazard() = Canvas(Modifier.fillMaxWidth().height(if (LocalCompact.current) 44.dp else 84.dp).clipToBounds()) {
    drawRect(Z4.Warning, size = Size(size.width, size.height))
    val step = 113.dp.toPx()
    var x = -size.height
    while (x < size.width) {
        drawPath(Path().apply {
            moveTo(x, size.height); lineTo(x + size.height, 0f); lineTo(x + size.height + step / 2, 0f); lineTo(x + step / 2, size.height); close()
        }, Z4.Ground)
        x += step
    }
}

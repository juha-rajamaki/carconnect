package com.z4gauges.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** What the page behind the gauges is made of. */
enum class Backdrop { WEAVE, STRIPES, HONEYCOMB, CHEQUERED, FORGED }

/**
 * The looks of the app. The names of the entries are saved, so they must stay the same. [main] is for readings and chosen things,
 * [second] for cold readings and edges. The page is made of [light] and [dark], and [tint] colours the panels a little.
 * [alert] is only for warnings: red, and yellow in the red theme.
 */
enum class Theme(val title: String, val main: Color, val second: Color, val light: Color, val dark: Color, val backdrop: Backdrop, private val tint: Color? = null, val rainbow: Boolean = false,
    val alert: Color = Color(0xFFFF3B52), val alertZone: Color = Color(0xFF6E1B28)) {
    RACE("Race", Color(0xFFFCEE0A), Color(0xFF00E5FF), Color(0xFF202024), Color(0xFF0C0C0E), Backdrop.WEAVE),
    ORANGE("Orange", Color(0xFFFF9A1A), Color(0xFF4FD8FF), Color(0xFF2A1B0E), Color(0xFF130D08), Backdrop.STRIPES, Color(0xFFFF9A1A)),
    GREEN("Green", Color(0xFF4BE66A), Color(0xFF6FC8FF), Color(0xFF1B3A24), Color(0xFF07130B), Backdrop.HONEYCOMB, Color(0xFF4BE66A)),
    RED("Red", Color(0xFFFF5A55), Color(0xFF9ADCFF), Color(0xFF451A1C), Color(0xFF160809), Backdrop.HONEYCOMB, Color(0xFFFF5A55), alert = Color(0xFFFFE014), alertZone = Color(0xFF6B5E0C)),
    PURPLE("Purple", Color(0xFFBE86FF), Color(0xFF6FE3FF), Color(0xFF2C1A4A), Color(0xFF0F091B), Backdrop.WEAVE, Color(0xFFBE86FF)),
    MONO("Black and white", Color(0xFFF4F4F4), Color(0xFF7CC8F0), Color(0xFF242424), Color(0xFF050505), Backdrop.CHEQUERED),
    FORGED("Forged carbon", Color(0xFF4DA3FF), Color(0xFFD6F1FF), Color(0xFF263B5C), Color(0xFF090D14), Backdrop.FORGED, Color(0xFF4DA3FF)),
    RAINBOW("Rainbow", Color(0xFFFF7AC8), Color(0xFF5CE1FF), Color(0xFF232329), Color(0xFF0B0B0F), Backdrop.WEAVE, rainbow = true);

    val face = mix(Color(0xFF0A0A0C), 0.035f)
    val line = mix(Color(0xFF3C3C42), 0.22f)
    val track = mix(Color(0xFF26262B), 0.12f)
    val button = mix(Color(0xFF1B1B1F), 0.1f)

    private fun mix(color: Color, share: Float) = if (tint == null) color else lerp(color, tint, share)

    companion object {
        /** The theme saved under [name], or the original one. What was Blue for a while is Purple now. */
        fun named(name: String?) = entries.firstOrNull { it.name == name } ?: if (name == "BLUE") PURPLE else RACE
    }
}

/** From the start of a scale to its end. No red, which is for warnings. */
private val RAINBOW = listOf(Color(0xFFFF6FB5), Color(0xFFFFA63D), Color(0xFFFFE93D), Color(0xFF52E86B), Color(0xFF35D6FF), Color(0xFF6E92FF), Color(0xFFC07BFF))

/** The rainbow along the scale of a dial, in the 400x400 space of the dials. It changes ends in the opening at the bottom. */
private val DialRainbow = Brush.sweepGradient(
    *Array(73) { i ->
        val turn = i / 72f
        val scale = ((turn * 360 - 135 + 360) % 360) / 270
        turn to rainbowAt(if (scale <= 1f) scale else if (scale < 1.167f) 1f else 0f)
    }, center = Offset(200f, 200f),
)

private fun rainbowAt(share: Float): Color {
    val at = share.coerceIn(0f, 1f) * (RAINBOW.size - 1)
    val i = at.toInt().coerceAtMost(RAINBOW.size - 2)
    return lerp(RAINBOW[i], RAINBOW[i + 1], at - i)
}

/** What to paint [color] with on a dial: the main colour is a rainbow in that theme, and warnings stay as they are. */
fun dialPaint(color: Color, theme: Theme = Z4.theme): Brush = if (theme.rainbow && color == theme.main) DialRainbow else SolidColor(color)

/** The same for a bar from the left to the right edge. */
fun DrawScope.barPaint(color: Color, theme: Theme = Z4.theme): Brush =
    if (theme.rainbow && color == theme.main) Brush.horizontalGradient(RAINBOW, 0f, size.width) else SolidColor(color)

/** Like background, but the main colour is a rainbow in that theme. */
fun Modifier.fill(color: Color) = if (Z4.theme.rainbow && color == Z4.Main) background(Brush.horizontalGradient(RAINBOW)) else background(color)

/** How long the colours of the rainbow page take to go around. */
private const val ROUND = 40_000L

/**
 * The page behind everything. In the rainbow theme its colours move slowly. It is a layer of its own, so that what is on it
 * is not drawn again for that, and ten steps a second are enough. It stands still when animations are turned off in Android's settings.
 */
@Composable
fun PageBackdrop() {
    var turn by remember { mutableFloatStateOf(0f) }
    if (Z4.theme.rainbow) LaunchedEffect(Unit) {
        val motion = coroutineContext[MotionDurationScale]
        while (true) {
            // Frames stop while the app is in the background.
            val now = withFrameMillis { (it % ROUND) / ROUND.toFloat() }
            // Checked every time, because the setting can change while the app is open.
            if (motion?.scaleFactor != 0f) turn = now
            delay(100)
        }
    }
    Spacer(Modifier.fillMaxSize().graphicsLayer().page({ Z4.theme }) { turn })
}

/** The page of [theme], drawn once into a tile and repeated. [turn], from 0 to 1, moves the colours of the rainbow. */
fun Modifier.page(theme: () -> Theme, turn: () -> Float = { 0f }) = drawWithCache {
    val t = theme()
    val tile = when (t.backdrop) {
        Backdrop.WEAVE -> tile(28, 28) { weave(t) }
        Backdrop.STRIPES -> tile(36, 36) { stripes(t) }
        Backdrop.HONEYCOMB -> tile(36, 63) { honeycomb(t) }
        Backdrop.CHEQUERED -> tile(72, 72) { chequered(t) }
        Backdrop.FORGED -> (FORGED_SIDE * density.coerceIn(1f, 2.5f)).roundToInt().let { side -> tile(side, side) { forged(t) } }
    }
    val brush = ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
    onDrawBehind {
        drawRect(brush)
        if (t.rainbow) {
            // Half of the rainbow at a time, and from its end back to its start.
            val colors = List(7) { i -> ((turn() + i / 12f) % 1f * RAINBOW.size).let { lerp(RAINBOW[it.toInt() % RAINBOW.size], RAINBOW[(it.toInt() + 1) % RAINBOW.size], it % 1f) } }
            drawRect(Brush.linearGradient(colors, Offset.Zero, Offset(size.width, size.height)), alpha = 0.18f)
        }
    }
}

private fun androidx.compose.ui.draw.CacheDrawScope.tile(width: Int, height: Int, draw: DrawScope.() -> Unit) = ImageBitmap(width, height).also {
    CanvasDrawScope().draw(this, layoutDirection, Canvas(it), Size(width.toFloat(), height.toFloat()), draw)
}

/** Woven carbon. */
private fun DrawScope.weave(t: Theme) {
    val c = size.width / 2
    fun square(x: Float, y: Float, top: Color, bottom: Color) = drawRect(Brush.verticalGradient(listOf(top, bottom), y, y + c), Offset(x, y), Size(c, c))
    val shade = lerp(t.light, t.dark, 0.55f)
    val lit = lerp(t.dark, t.light, 0.35f)
    square(0f, 0f, t.light, shade); square(c, c, t.light, shade)
    square(c, 0f, t.dark, lit); square(0f, c, t.dark, lit)
}

private fun DrawScope.stripes(t: Theme) {
    drawRect(t.dark)
    val w = size.width
    for (i in -1..1) drawLine(t.light, Offset(i * w - w, w * 2), Offset(i * w + w * 2, -w), w * 0.3f)
}

private fun DrawScope.honeycomb(t: Theme) {
    drawRect(t.dark)
    val (w, h) = size
    val s = h / 6
    val line = Path().apply {
        moveTo(0f, s); lineTo(w / 2, 0f); lineTo(w, s); lineTo(w, s * 3); lineTo(w / 2, s * 4); lineTo(0f, s * 3); close()
        moveTo(w / 2, s * 4); lineTo(w / 2, h)
    }
    drawPath(line, t.light, style = Stroke(w * 0.09f))
}

private fun DrawScope.chequered(t: Theme) {
    drawRect(t.dark)
    val c = size.width / 2
    drawRect(t.light, size = Size(c, c)); drawRect(t.light, Offset(c, c), Size(c, c))
}

private const val FORGED_SIDE = 300

/** Short flakes of carbon pressed together at random, each catching the light in its own way. The same every time. Flakes over an edge go on at the opposite one. */
private fun DrawScope.forged(t: Theme) {
    drawRect(t.dark)
    val side = size.width
    val unit = side / FORGED_SIDE
    val random = Random(11)
    repeat(420) {
        val at = Offset(random.nextFloat() * side, random.nextFloat() * side)
        val angle = random.nextFloat() * 6.2832f
        val long = (9 + random.nextFloat() * 21) * unit
        val wide = (4 + random.nextFloat() * 9) * unit
        val along = Offset(cos(angle), sin(angle))
        val across = Offset(-along.y, along.x)
        fun corner(x: Float, y: Float) = along * (x * long * (0.75f + random.nextFloat() * 0.35f)) + across * (y * wide * (0.6f + random.nextFloat() * 0.6f))
        val corners = listOf(corner(-1f, -0.5f), corner(-0.2f, -1f), corner(1f, -0.6f), corner(0.8f, 0.7f), corner(-0.1f, 1f), corner(-0.9f, 0.5f))
        val flake = Path().apply { corners.forEachIndexed { i, c -> if (i == 0) moveTo(c.x, c.y) else lineTo(c.x, c.y) }; close() }
        // Most flakes are dark, a few are bright.
        val light = random.nextFloat().let { it * it }
        val brush = Brush.linearGradient(listOf(lerp(t.dark, t.light, light), lerp(t.dark, t.light, light * 0.25f)), across * -wide, across * wide)
        val reach = long * 1.6f
        for (dx in listOf(-side, 0f, side)) for (dy in listOf(-side, 0f, side)) {
            val c = at + Offset(dx, dy)
            if (c.x > -reach && c.y > -reach && c.x < side + reach && c.y < side + reach) translate(c.x, c.y) { drawPath(flake, brush) }
        }
    }
}

/** A small dial and bar in the colours of [theme], for choosing it. */
fun DrawScope.themeSign(theme: Theme) {
    val s = size.minDimension / 400f
    drawContext.transform.scale(s, s, Offset.Zero)
    val frame = octagon(Offset(200f, 200f), 196f)
    drawPath(frame, theme.face)
    drawPath(frame, theme.line, style = Stroke(6f))
    val box = Offset(62f, 62f)
    val all = Size(276f, 276f)
    drawArc(theme.track, 135f, 270f, false, box, all, style = Stroke(52f))
    drawArc(dialPaint(theme.main, theme), 135f, 190f, false, box, all, style = Stroke(52f))
    drawLine(theme.second, Offset(140f, 300f), Offset(260f, 300f), 26f)
}

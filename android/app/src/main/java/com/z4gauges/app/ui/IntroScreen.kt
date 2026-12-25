package com.z4gauges.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// The gauge of drawable/ic_front.xml, in its own 108-unit space with the middle of the dial at 0,0.
private const val RADIUS = 26f
private const val STROKE = 8f
private const val INNER = RADIUS - STROKE / 2
private const val START = 135f
private const val SWEEP = 270f
private const val ICON_LEVEL = 2 / 3f // where the icon's needle points
private const val RED = 0.86f

/** The system start screen draws the 108-unit icon this many dp wide. */
private const val ICON_DP = 288f

/**
 * Plays over the first screen when the app is opened: the icon's gauge drops to zero, revs twice up to
 * the limiter, and then grows past the edges so that the screen below appears through the dial.
 * A tap skips it. With animations turned off in Android's settings it ends at once.
 */
@Composable
fun IntroScreen(systemSplashGone: () -> Boolean, onDone: () -> Unit) {
    val gone by rememberUpdatedState(systemSplashGone)
    val done by rememberUpdatedState(onDone)
    val drop = remember { Animatable(0f) } // 0 = exactly the icon, 1 = a gauge at rest
    val level = remember { Animatable(0f) }
    val zoom = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        // Not every start has a system start screen, so do not wait for long.
        withTimeoutOrNull(700) { snapshotFlow { gone() }.first { it } }
        drop.animateTo(1f, tween(420, 60, FastOutSlowInEasing))
        level.animateTo(0.66f, tween(300, easing = FastOutSlowInEasing))
        level.animateTo(0.36f, tween(190, easing = FastOutSlowInEasing))
        level.animateTo(1f, tween(480, easing = CubicBezierEasing(0.45f, 0f, 0.35f, 1f)))
        coroutineScope {
            launch { repeat(3) { level.animateTo(0.955f, tween(45, easing = LinearEasing)); level.animateTo(1f, tween(45, easing = LinearEasing)) } }
            launch { zoom.animateTo(1f, tween(620, 130, CubicBezierEasing(0.6f, 0f, 0.4f, 1f))) }
        }
        done()
    }
    // Real density: the app's own one is scaled to the design size, but the system's icon is not.
    val density = LocalContext.current.resources.displayMetrics.density
    val hole = remember { Path() }
    val needle = remember { Path() }
    Canvas(Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { done() } }) {
        val z = zoom.value
        val unit = ICON_DP * density / 108f
        val full = size.center.getDistance() / (INNER * unit) * 1.05f
        // Multiplying up instead of adding makes the growth look even.
        val scale = unit * Math.pow(full.toDouble(), z.toDouble()).toFloat()
        hole.rewind()
        hole.fillType = PathFillType.EvenOdd
        hole.addRect(Rect(Offset.Zero, size))
        val open = INNER * scale * (z * 2.5f).coerceAtMost(1f)
        if (open > 0f) hole.addOval(Rect(center, open))
        drawPath(hole, Z4.Ground)
        withTransform({ translate(center.x, center.y); scale(scale, scale, Offset.Zero) }) {
            gauge(drop.value, level.value, 1f - (z * 3f).coerceAtMost(1f), 1f - z, needle)
        }
    }
}

/** [inside] fades what is within the ring and [glow] the light around it, so nothing is left in front of the screen that opens there. */
private fun DrawScope.gauge(drop: Float, level: Float, inside: Float, glow: Float, needle: Path) {
    // The icon has the colours of Race. The rest of the way is in those of the chosen theme.
    val main = lerp(Theme.RACE.main, Z4.Main, drop)
    // The icon is all yellow; that drains away before the needle starts to fill it again.
    val lit = if (drop < 1f) 1f - drop else level
    val heat = ((level - 0.3f) / 0.7f).coerceIn(0f, 1f)
    arc(0f, 1f, Z4.Track, STROKE, drop)
    arc(RED, 1f, Z4.AlertZone, STROKE, drop)
    if (heat > 0f) for (i in 1..4) arc(0f, lit, main, STROKE + i * 2.5f, 0.07f * heat * glow)
    // Before the drop is over the red zone would show in the yellow icon.
    arc(0f, if (drop < 1f) lit else minOf(lit, RED), main, STROKE)
    if (drop >= 1f && lit > RED) arc(RED, lit, Z4.Alert, STROKE)

    for (i in 0..8) rotate(START + SWEEP * i / 8, Offset.Zero) {
        val hit = drop >= 1f && level >= i / 8f - 0.01f
        drawLine(if (hit) Z4.White else Z4.Line, Offset(INNER - 1.2f, 0f), Offset(INNER - 3.4f, 0f), 0.9f, alpha = drop * inside)
    }

    val bar = 12f * if (drop < 1f) 1f - drop * 0.8f else lerp(0.2f, 1f, level)
    drawLine(lerp(Theme.RACE.second, Z4.Second, drop), Offset(-bar, 22f), Offset(bar, 22f), 4f, alpha = inside)

    // Pointing right along x: from the icon's slanted sliver to a needle turning around the middle.
    needle.rewind()
    needle.moveTo(lerp(19.8f, 18.5f, drop), 0f)
    needle.lineTo(lerp(-4.24f, -5f, drop), lerp(4.24f, -2f, drop))
    needle.lineTo(lerp(-2.83f, -5f, drop), lerp(8.49f, 2f, drop))
    needle.close()
    val at = if (drop < 1f) ICON_LEVEL * (1f - drop) else level
    rotate(START + SWEEP * at, Offset.Zero) { drawPath(needle, Z4.White, alpha = inside) }
    drawCircle(Z4.White, 3.2f * drop, Offset.Zero, alpha = inside)
    drawCircle(Z4.Ground, 1.3f * drop, Offset.Zero, alpha = inside)
}

private fun DrawScope.arc(from: Float, to: Float, color: Color, width: Float, alpha: Float = 1f) {
    if (to <= from || alpha <= 0f) return
    drawArc(color, START + SWEEP * from, SWEEP * (to - from), false, Offset(-RADIUS, -RADIUS), Size(RADIUS * 2, RADIUS * 2), alpha, Stroke(width))
}

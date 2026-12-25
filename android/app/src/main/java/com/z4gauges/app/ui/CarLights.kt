package com.z4gauges.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import com.z4gauges.app.data.Car

/**
 * Switches the lights of the car on, over a picture that [modifier] places the same way.
 * With animations turned off in Android's settings they are on from the start.
 */
@Composable
fun CarLights(car: Car, modifier: Modifier) = when (car) {
    Car.RED -> Z4Lights(RedLamps, modifier)
    Car.G20 -> G20Lights(modifier)
    Car.BLACK -> Z4Lights(BlackLamps, modifier)
}

// ---------- The Z4s: ordinary bulbs

/** The headlight of a Z4, in pixels of its picture, which is [size] large. [glass] is its outline and [ground] where its light falls. */
private class Lamps(val size: Size, val inner: Offset, val outer: Offset, val ring: Size, val ground: Offset, val glass: FloatArray)

private val RedLamps = Lamps(
    Size(1712f, 736f), Offset(451f, 407f), Offset(529f, 400f), Size(32f, 48f), Offset(250f, 700f),
    floatArrayOf(357f, 443f, 390f, 388f, 440f, 359f, 515f, 362f, 565f, 355f, 628f, 343f, 688f, 351f, 647f, 383f, 602f, 412f, 560f, 428f, 460f, 435f),
)
private val BlackLamps = Lamps(
    Size(1732f, 745f), Offset(473f, 408f), Offset(556f, 402f), Size(33f, 49f), Offset(259f, 700f),
    floatArrayOf(374f, 447f, 409f, 389f, 462f, 357f, 541f, 360f, 598f, 353f, 665f, 342f, 722f, 350f, 682f, 390f, 636f, 415f, 598f, 430f, 495f, 443f),
)
private val Bulb = Color(0xFFFFB35C)
private val Lit = Color(0xFFFFF3DC)

@Composable
private fun Z4Lights(lamps: Lamps, modifier: Modifier) {
    val rings = remember { Animatable(0f) }
    val beam = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        // First the parking light rings, which warm up slowly.
        rings.animateTo(1f, tween(650, 700, FastOutSlowInEasing))
        // Then the headlights: a flash, a dip and a rise to full.
        beam.animateTo(1f, keyframes {
            durationMillis = 1100
            0f at 250 using LinearEasing
            0.85f at 320 using LinearEasing
            0.3f at 430 using FastOutSlowInEasing
        })
    }
    val glass = remember(lamps) { shape(*lamps.glass) }
    Canvas(modifier) {
        val r = rings.value
        val b = beam.value
        if (r == 0f) return@Canvas
        // Same place and size as the picture: whole, in the middle.
        val s = minOf(size.width / lamps.size.width, size.height / lamps.size.height)
        withTransform({
            translate((size.width - lamps.size.width * s) / 2, (size.height - lamps.size.height * s) / 2)
            scale(s, s, Offset.Zero)
        }) {
            // Bulbs are orange when they start to glow.
            val ring = lerp(Bulb, Lit, r)
            clipPath(glass) { glow((lamps.inner + lamps.outer) / 2f, 190f, ring, 0.22f * r + 0.06f * b, 0.55f) }
            for (lamp in listOf(lamps.inner, lamps.outer)) {
                glow(lamp, 46f, ring, 0.35f * r, 1.3f)
                ellipse(lamp, lamps.ring, ring, 0.35f * r, 9f)
                ellipse(lamp, lamps.ring, ring, r, 3.5f)
            }
            if (b == 0f) return@withTransform
            for ((lamp, power) in listOf(lamps.inner to 0.8f, lamps.outer to 1f)) {
                glow(lamp, 210f * power, Lit, 0.24f * b, 0.8f)
                glow(lamp, 40f * power, Color.White, 0.6f * b, 1.4f)
                glow(lamp, 19f, Color.White, b, 1.4f)
                // Streak, as in a photo of a bright lamp
                glow(lamp, 330f * power, Lit, 0.55f * b, 0.022f)
            }
            // Light on the ground in front of the car
            glow(lamps.ground, 420f, Lit, 0.26f * b, 0.13f)
        }
    }
}

// ---------- The G20: LEDs, which are white at once. Everything below is in pixels of the original 1808x870 photo.

/** The part of the photo that g20_car_black.webp has. */
private val G20_CORNER = Offset(42f, 44f)
private val G20_SIZE = Size(1743f, 800f)
private val Led = Color(0xFFEAF3FF)
private val NEAR_LAMPS = listOf(Offset(478f, 513f), Offset(580f, 506f))

private fun shape(vararg p: Float) = Path().apply {
    moveTo(p[0], p[1])
    for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1])
    close()
}

@Composable
private fun G20Lights(modifier: Modifier) {
    val strips = remember { Animatable(0f) }
    val beam = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        // First the daytime running light: a short blink, and then up to full.
        strips.animateTo(1f, keyframes {
            durationMillis = 1500
            0f at 700 using LinearEasing
            0.45f at 780 using LinearEasing
            0.1f at 900 using FastOutSlowInEasing
        })
        beam.animateTo(1f, tween(500, 150, FastOutSlowInEasing))
    }
    // The light strip goes around the whole lamp. Of the lamp on the other side only a corner is seen.
    val near = remember {
        shape(
            392f, 505f, 420f, 500f, 480f, 491f, 540f, 482f, 600f, 475f, 648f, 470f, 682f, 471f, 697f, 476f, 688f, 486f, 677f, 496f, 664f, 508f,
            648f, 519f, 624f, 532f, 600f, 541f, 564f, 549f, 510f, 553f, 503f, 540f, 480f, 540f, 468f, 546f, 454f, 555f, 388f, 555f, 394f, 551f,
            444f, 548f, 456f, 545f, 476f, 536f, 512f, 534f, 518f, 546f, 564f, 543f, 588f, 539f, 612f, 531f, 636f, 518f, 650f, 507f, 660f, 493f,
            665f, 481f, 662f, 478f, 648f, 478f, 600f, 489f, 564f, 494f, 516f, 499f, 480f, 501f, 420f, 507f, 394f, 509f,
        )
    }
    val far = remember {
        shape(107f, 433f, 116f, 426f, 116f, 440f, 121f, 449f, 128f, 460f, 126f, 469f, 120f, 468f, 107f, 454f, 101f, 445f).apply {
            addPath(shape(104f, 487f, 110f, 485f, 116f, 498f, 122f, 509f, 123f, 514f, 116f, 513f, 108f, 505f, 105f, 493f))
        }
    }
    Canvas(modifier) {
        val on = strips.value
        val b = beam.value
        val s = minOf(size.width / G20_SIZE.width, size.height / G20_SIZE.height)
        withTransform({
            translate((size.width - G20_SIZE.width * s) / 2, (size.height - G20_SIZE.height * s) / 2)
            scale(s, s, Offset.Zero)
            translate(-G20_CORNER.x, -G20_CORNER.y)
        }) {
            // The strips are white in the photo, so they are darkened while they are off.
            for (strip in listOf(near, far)) {
                if (on < 1f) drawPath(strip, Color(0xFF15181C), 0.72f * (1f - on))
                drawPath(strip, Led, 0.10f * on, Stroke(26f, join = StrokeJoin.Round), blendMode = BlendMode.Plus)
                drawPath(strip, Led, 0.18f * on, Stroke(11f, join = StrokeJoin.Round), blendMode = BlendMode.Plus)
                drawPath(strip, Color.White, 0.9f * on)
            }
            glow(Offset(549f, 512f), 230f, Led, 0.30f * on, 0.5f)
            glow(Offset(115f, 467f), 90f, Led, 0.30f * on, 1f)
            if (b == 0f) return@withTransform
            for (lamp in NEAR_LAMPS) {
                glow(lamp, 120f, Led, 0.35f * b, 0.8f)
                glow(lamp, 20f, Color.White, b, 0.9f)
                glow(lamp, 260f, Led, 0.45f * b, 0.022f)
            }
            // Light on the ground in front of the car
            glow(Offset(264f, 814f), 420f, Led, 0.22f * b, 0.1f)
        }
    }
}

/** Light is added to what is below, so it never darkens the car. [tall] is the height compared to the width. */
private fun DrawScope.glow(at: Offset, radius: Float, color: Color, alpha: Float, tall: Float) = scale(1f, tall, at) {
    val brush = Brush.radialGradient(0f to color, 0.35f to color.copy(alpha = 0.42f), 0.7f to color.copy(alpha = 0.09f), 1f to color.copy(alpha = 0f), center = at, radius = radius)
    drawCircle(brush, radius, at, alpha.coerceIn(0f, 1f), blendMode = BlendMode.Plus)
}

private fun DrawScope.ellipse(at: Offset, size: Size, color: Color, alpha: Float, width: Float) =
    drawOval(color, Offset(at.x - size.width / 2, at.y - size.height / 2), size, alpha, Stroke(width), blendMode = BlendMode.Plus)

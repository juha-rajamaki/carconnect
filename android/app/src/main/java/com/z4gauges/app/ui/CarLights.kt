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
    Car.RED -> RedCarLights(modifier)
    Car.G20 -> G20Lights(modifier)
    Car.BLACK -> Unit // its picture already has the lights on
}

// ---------- The red car: ordinary bulbs. Everything below is in pixels of z4_car_red.webp.

private val RED_SIZE = Size(1708f, 733f)
private val INNER_LAMP = Offset(451f, 407f)
private val OUTER_LAMP = Offset(529f, 400f)
private val RING = Size(32f, 48f)
private val Bulb = Color(0xFFFFB35C)
private val Lit = Color(0xFFFFF3DC)

@Composable
private fun RedCarLights(modifier: Modifier) {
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
    val glass = remember {
        Path().apply {
            moveTo(357f, 443f); lineTo(390f, 388f); lineTo(440f, 359f); lineTo(515f, 362f); lineTo(565f, 355f); lineTo(628f, 343f)
            lineTo(688f, 351f); lineTo(647f, 383f); lineTo(602f, 412f); lineTo(560f, 428f); lineTo(460f, 435f); close()
        }
    }
    Canvas(modifier) {
        val r = rings.value
        val b = beam.value
        if (r == 0f) return@Canvas
        // Same place and size as the picture: whole, in the middle.
        val s = minOf(size.width / RED_SIZE.width, size.height / RED_SIZE.height)
        withTransform({
            translate((size.width - RED_SIZE.width * s) / 2, (size.height - RED_SIZE.height * s) / 2)
            scale(s, s, Offset.Zero)
        }) {
            // Bulbs are orange when they start to glow.
            val ring = lerp(Bulb, Lit, r)
            clipPath(glass) { glow(Offset(500f, 402f), 190f, ring, 0.22f * r + 0.06f * b, 0.55f) }
            for (lamp in listOf(INNER_LAMP, OUTER_LAMP)) {
                glow(lamp, 46f, ring, 0.35f * r, 1.3f)
                ellipse(lamp, RING, ring, 0.35f * r, 9f)
                ellipse(lamp, RING, ring, r, 3.5f)
            }
            if (b == 0f) return@withTransform
            for ((lamp, power) in listOf(INNER_LAMP to 0.8f, OUTER_LAMP to 1f)) {
                glow(lamp, 210f * power, Lit, 0.24f * b, 0.8f)
                glow(lamp, 40f * power, Color.White, 0.6f * b, 1.4f)
                glow(lamp, 19f, Color.White, b, 1.4f)
                // Streak, as in a photo of a bright lamp
                glow(lamp, 330f * power, Lit, 0.55f * b, 0.022f)
            }
            // Light on the ground in front of the car
            glow(Offset(250f, 700f), 420f, Lit, 0.26f * b, 0.13f)
        }
    }
}

// ---------- The G20: LEDs, which are white at once. Everything below is in pixels of the original 1808x870 photo.

/** The part of the photo that g20_car_black.webp has. */
private val G20_CORNER = Offset(42f, 50f)
private val G20_SIZE = Size(1739f, 792f)
private val Led = Color(0xFFEAF3FF)
private val NEAR_LAMPS = listOf(Offset(474f, 511f), Offset(576f, 507f))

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
            392f, 507f, 560f, 483f, 650f, 471f, 682f, 473f, 692f, 477f, 676f, 495f, 655f, 511f, 630f, 526f, 600f, 539f, 560f, 549f, 507f, 553f,
            500f, 540f, 478f, 539f, 462f, 549f, 450f, 555f, 383f, 555f, 390f, 550f, 448f, 549f, 475f, 535f, 508f, 535f, 514f, 547f, 560f, 543f,
            600f, 530f, 640f, 508f, 652f, 495f, 661f, 481f, 655f, 479f, 580f, 488f, 500f, 500f, 394f, 510f,
        )
    }
    val far = remember {
        shape(103f, 432f, 112f, 422f, 113f, 440f, 126f, 463f, 121f, 468f, 106f, 446f).apply {
            addPath(shape(100f, 480f, 106f, 482f, 112f, 498f, 120f, 508f, 120f, 514f, 105f, 501f))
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
            glow(Offset(545f, 512f), 230f, Led, 0.30f * on, 0.5f)
            glow(Offset(112f, 465f), 90f, Led, 0.30f * on, 1f)
            if (b == 0f) return@withTransform
            for (lamp in NEAR_LAMPS) {
                glow(lamp, 120f, Led, 0.35f * b, 0.8f)
                glow(lamp, 20f, Color.White, b, 0.9f)
                glow(lamp, 260f, Led, 0.45f * b, 0.022f)
            }
            // Light on the ground in front of the car
            glow(Offset(260f, 812f), 420f, Led, 0.22f * b, 0.1f)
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

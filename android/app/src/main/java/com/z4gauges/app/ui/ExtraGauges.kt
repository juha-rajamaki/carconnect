package com.z4gauges.app.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.z4gauges.app.Music
import com.z4gauges.app.WeatherSource
import com.z4gauges.app.data.Sky
import com.z4gauges.app.data.Units
import com.z4gauges.app.data.Weather

/** What the gauges that do not come from the car need. [weatherNote] tells why there is no weather. */
class Extras(val music: Music, private val weather: WeatherSource, val onWeather: () -> Unit, val onSong: () -> Unit) {
    val weatherNote get() = weather.note
}

/** The units chosen in Settings. */
val LocalUnits = compositionLocalOf { Units() }

val LocalExtras = staticCompositionLocalOf<Extras> { error("No extras") }

/** False while gauges are being changed, so that a tap reaches the gauge and not the buttons on it. */
val LocalLive = staticCompositionLocalOf { true }

@Composable
fun WeatherTile(w: Weather?, modifier: Modifier) {
    val units = LocalUnits.current
    val compact = LocalCompact.current
    val extras = LocalExtras.current
    Panel(modifier, if (compact) 14.dp else 20.dp) {
        Column(Modifier.fillMaxSize().padding(if (compact) 14.dp else 26.dp, if (compact) 12.dp else 22.dp), Arrangement.SpaceBetween) {
            Label(w?.text ?: "Weather", if (compact) 20 else 26)
            if (w == null) Title(extras.weatherNote ?: "Finding weather", if (compact) 18 else 28, color = Z4.Cyan, lines = 3)
            else Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Row {
                    Title(units.text(w.temperature, "°C", 0), if (compact) 48 else 92, Modifier.alignByBaseline())
                    UnitText(units.name("°C"), if (compact) 18 else 28, Modifier.alignByBaseline().padding(start = 4.dp))
                }
                Canvas(Modifier.size(if (compact) 40.dp else 78.dp)) { sky(w.sky, w.night) }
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
        val color = if (night) Z4.White else Z4.Yellow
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
        Sky.RAIN -> { cloud(Z4.White); for (i in 0..2) drawLine(Z4.Cyan, Offset(s * (0.34f + i * 0.18f), s * 0.77f), Offset(s * (0.28f + i * 0.18f), s * 0.95f), s * 0.06f, StrokeCap.Round) }
        Sky.SNOW -> { cloud(Z4.White); for (i in 0..2) drawCircle(Z4.Cyan, s * 0.05f, Offset(s * (0.32f + i * 0.18f), s * (if (i == 1) 0.92f else 0.8f))) }
        Sky.STORM -> {
            cloud(Z4.White)
            drawPath(Path().apply {
                moveTo(s * 0.54f, s * 0.6f); lineTo(s * 0.38f, s * 0.84f); lineTo(s * 0.5f, s * 0.84f); lineTo(s * 0.44f, s * 1.0f)
                lineTo(s * 0.64f, s * 0.76f); lineTo(s * 0.52f, s * 0.76f); close()
            }, Z4.Yellow)
        }
    }
}

/** The playing song with buttons for previous, play or pause, and next. */
@Composable
fun MusicControls(modifier: Modifier) {
    val compact = LocalCompact.current
    val extras = LocalExtras.current
    val music = extras.music
    val on = LocalLive.current
    Column(modifier, Arrangement.SpaceBetween) {
        val tap = if (on && !music.allowed) Modifier.clickable(role = Role.Button, onClick = extras.onSong) else Modifier
        Column(Modifier.fillMaxWidth().then(tap), Arrangement.spacedBy(6.dp)) {
            if (!compact) Label("Music", 26)
            if (music.allowed) {
                Title(music.song ?: "Nothing playing", if (compact) 18 else 28)
                music.artist?.let { Label(it, if (compact) 17 else 24) }
            } else Title("Show song name", if (compact) 17 else 26, color = Z4.Cyan)
        }
        Row(Modifier.fillMaxWidth().height(if (compact) 60.dp else 92.dp), Arrangement.spacedBy(if (compact) 6.dp else 10.dp)) {
            val button = Modifier.weight(1f).fillMaxHeight()
            val icon = if (compact) 24.dp else 38.dp
            IconButton("Previous song", button, icon, enabled = on, onClick = music::previous) { skip(-1f) }
            IconButton(if (music.playing) "Pause" else if (music.allowed) "Play" else "Play or pause", button, icon, Z4.Yellow, on, music::playOrPause) {
                if (music.playing) pause() else if (music.allowed) play() else playPause()
            }
            IconButton("Next song", button, icon, enabled = on, onClick = music::next) { skip(1f) }
        }
    }
}

@Composable
fun MusicGauge(side: Dp) = Box(Modifier.size(side), Alignment.Center) {
    Canvas(Modifier.fillMaxSize()) {
        val frame = octagon(center, size.width * 0.49f)
        drawPath(frame, Z4.Face); drawPath(frame, Z4.Line, style = Stroke(2.dp.toPx()))
    }
    MusicControls(Modifier.size(side * 0.68f, side * 0.5f))
}

private fun DrawScope.triangle(color: Color, x: Float, width: Float) = drawPath(Path().apply {
    moveTo(x, size.height * 0.12f); lineTo(x + width, size.height / 2); lineTo(x, size.height * 0.88f); close()
}, color)

private fun DrawScope.bar(color: Color, x: Float, width: Float) = drawRect(color, Offset(x, size.height * 0.12f), Size(width, size.height * 0.76f))

private fun DrawScope.play() = triangle(Z4.Ground, size.width * 0.2f, size.width * 0.7f)
private fun DrawScope.pause() { bar(Z4.Ground, size.width * 0.2f, size.width * 0.22f); bar(Z4.Ground, size.width * 0.58f, size.width * 0.22f) }
/** For when it is not known whether music plays. */
private fun DrawScope.playPause() {
    triangle(Z4.Ground, 0f, size.width * 0.5f); bar(Z4.Ground, size.width * 0.6f, size.width * 0.14f); bar(Z4.Ground, size.width * 0.84f, size.width * 0.14f)
}
private fun DrawScope.skip(way: Float) = rotate(if (way < 0) 180f else 0f) {
    triangle(Z4.White, size.width * 0.14f, size.width * 0.56f); bar(Z4.White, size.width * 0.74f, size.width * 0.13f)
}

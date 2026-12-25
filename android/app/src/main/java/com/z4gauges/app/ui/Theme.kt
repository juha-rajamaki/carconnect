package com.z4gauges.app.ui

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.z4gauges.app.R

object Z4 {
    /** The look in use. Everything drawn with these colours changes with it at once. */
    var theme by mutableStateOf(Theme.RACE)

    val Main get() = theme.main
    val Second get() = theme.second
    val Face get() = theme.face
    val Line get() = theme.line
    val Track get() = theme.track
    val Button get() = theme.button
    /** For warnings, and the end of a scale where they start. */
    val Alert get() = theme.alert
    val AlertZone get() = theme.alertZone

    /** The rest are the same in every theme. */
    val Warning = Color(0xFFFCEE0A)
    val White = Color(0xFFF4F4EC)
    val Grey = Color(0xFFA9A9A2)
    val Ground = Color(0xFF0B0B0D)

    val Title = FontFamily(Font(R.font.chakra_petch_bold, FontWeight.Bold), Font(R.font.chakra_petch_semibold, FontWeight.SemiBold))
    val Label = FontFamily(Font(R.font.rajdhani_semibold, FontWeight.SemiBold))
}

/** True on phones, which get the 915x412 layouts. */
val LocalCompact = staticCompositionLocalOf { false }

fun titleStyle(size: Int, color: Color = Z4.White, weight: FontWeight = FontWeight.Bold) = TextStyle(
    color = color, fontSize = size.sp, lineHeight = (size * 1.05f).sp, fontFamily = Z4.Title, fontWeight = weight,
    fontFeatureSettings = "tnum", platformStyle = PlatformTextStyle(includeFontPadding = false),
)

fun labelStyle(size: Int, color: Color = Z4.Grey) = TextStyle(
    color = color, fontSize = size.sp, lineHeight = (size * 1.15f).sp, fontFamily = Z4.Label, fontWeight = FontWeight.SemiBold,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

@Composable
fun Title(text: String, size: Int, modifier: Modifier = Modifier, color: Color = Z4.White, align: TextAlign = TextAlign.Start, lines: Int = 1) =
    BasicText(text, modifier, titleStyle(size, color).copy(textAlign = align), overflow = TextOverflow.Ellipsis, maxLines = lines, softWrap = lines > 1)

@Composable
fun Label(text: String, size: Int, modifier: Modifier = Modifier, color: Color = Z4.Grey, align: TextAlign = TextAlign.Start, lines: Int = 1) =
    BasicText(text, modifier, labelStyle(size, color).copy(textAlign = align), overflow = TextOverflow.Ellipsis, maxLines = lines, softWrap = lines > 1)

/** Units use the title face: its degree sign is clearer than the label face's. */
@Composable
fun UnitText(text: String, size: Int, modifier: Modifier = Modifier, color: Color = Z4.Grey, align: TextAlign = TextAlign.Start) =
    BasicText(text, modifier, titleStyle(size, color, FontWeight.SemiBold).copy(textAlign = align), maxLines = 1, softWrap = false)

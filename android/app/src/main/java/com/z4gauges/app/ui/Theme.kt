package com.z4gauges.app.ui

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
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
    val Yellow = Color(0xFFFCEE0A)
    val Cyan = Color(0xFF00E5FF)
    val Red = Color(0xFFFF3B52)
    val White = Color(0xFFF4F4EC)
    val Grey = Color(0xFFA9A9A2)
    val Ground = Color(0xFF0B0B0D)
    val Face = Color(0xFF0A0A0C)
    val Line = Color(0xFF3C3C42)
    val Track = Color(0xFF26262B)
    val Button = Color(0xFF1B1B1F)
    val RedZone = Color(0xFF6E1B28)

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

/** Black carbon weave, drawn once into a tile and repeated. */
fun Modifier.carbon() = drawWithCache {
    val cell = 14
    val tile = ImageBitmap(cell * 2, cell * 2)
    val c = cell.toFloat()
    CanvasDrawScope().draw(this, layoutDirection, Canvas(tile), Size(c * 2, c * 2)) {
        fun weave(x: Float, y: Float, top: Color, bottom: Color) =
            drawRect(Brush.verticalGradient(listOf(top, bottom), y, y + c), Offset(x, y), Size(c, c))
        weave(0f, 0f, Color(0xFF202024), Color(0xFF151517))
        weave(c, c, Color(0xFF202024), Color(0xFF151517))
        weave(c, 0f, Color(0xFF0C0C0E), Color(0xFF131315))
        weave(0f, c, Color(0xFF0C0C0E), Color(0xFF131315))
    }
    val brush = ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated))
    onDrawBehind { drawRect(brush) }
}

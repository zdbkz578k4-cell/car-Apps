package app.darb.car.ui.cockpit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.TextUnitType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import net.prototux.aare.R

/** The two looks' lettering, Arabic and Latin, and their numbers: Alexandria (SIL Open Font License 1.1). */
internal val Alexandria = FontFamily(
    Font(R.font.darb_alexandria_light, FontWeight.Light),
    Font(R.font.darb_alexandria_regular, FontWeight.Normal),
    Font(R.font.darb_alexandria_medium, FontWeight.Medium),
    Font(R.font.darb_alexandria_semibold, FontWeight.SemiBold),
    Font(R.font.darb_alexandria_bold, FontWeight.Bold),
)

/** One of the drawing's units where this is, and how much bigger than them the lettering is. */
internal val LocalUnit = compositionLocalOf { 1.dp }
internal val LocalLetters = compositionLocalOf { 1f }

/** [size] of the drawing's units on this screen. */
@Composable
@ReadOnlyComposable
internal fun u(size: Number): Dp = LocalUnit.current * size.toFloat()

/**
 * Lettering [size] units high, its line [line] times that with the letters in its middle. Like the
 * rest of the drawing it follows the screen's size and not the text-size setting, which is for lists.
 */
@Composable
@ReadOnlyComposable
internal fun letters(size: Number, weight: FontWeight = FontWeight.Medium, line: Float = 1.35f, spacing: Float = 0f): TextStyle {
    val high = LocalUnit.current * (size.toFloat() * LocalLetters.current)
    return TextStyle(
        fontFamily = Alexandria, fontWeight = weight,
        fontSize = with(LocalDensity.current) { high.toSp() },
        lineHeight = TextUnit(line, TextUnitType.Em),
        lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        letterSpacing = spacing.em,
    )
}

/** Numbers that keep their places as they change: every digit as wide as the next. */
@Composable
@ReadOnlyComposable
internal fun numbers(size: Number, weight: FontWeight = FontWeight.Medium, spacing: Float = 0f, line: Float = 1.2f): TextStyle =
    letters(size, weight, line, spacing).copy(fontFeatureSettings = "tnum, lnum")

/**
 * A gradient across a box at [degrees], reckoned as the drawings' CSS does: 0 goes up, 90 to the
 * right, and the first and last of [stops] lie on the corners it comes from and goes to.
 */
@Immutable
internal data class Slanted(val degrees: Float, val stops: List<Pair<Float, Color>>) : ShaderBrush() {
    override fun createShader(size: Size): Shader {
        val t = Math.toRadians(degrees.toDouble())
        val dx = sin(t).toFloat()
        val dy = -cos(t).toFloat()
        val half = (abs(size.width * dx) + abs(size.height * dy)) / 2
        val c = size.center
        return LinearGradientShader(Offset(c.x - dx * half, c.y - dy * half), Offset(c.x + dx * half, c.y + dy * half), stops.map { it.second }, stops.map { it.first })
    }
}

/** [Slanted] from one colour to another. */
internal fun slanted(degrees: Float, from: Color, to: Color) = Slanted(degrees, listOf(0f to from, 1f to to))

internal fun slantedAt(degrees: Float, vararg stops: Pair<Float, Color>) = Slanted(degrees, stops.toList())

/** One colour, as a brush like the others. */
internal fun plain(color: Color) = slanted(180f, color, color)

/** The colour at [t], 0 to 1, of [stops]. */
internal fun colorAt(stops: List<Pair<Float, Color>>, t: Float): Color {
    val i = stops.indexOfFirst { t <= it.first }
    if (i == 0) return stops.first().second
    if (i < 0) return stops.last().second
    val (p, a) = stops[i - 1]
    val (q, b) = stops[i]
    return androidx.compose.ui.graphics.lerp(a, b, if (q > p) (t - p) / (q - p) else 1f)
}

/** "#rrggbb" with an opacity, as the drawings write their colours. */
internal fun rgb(hex: Long, alpha: Float = 1f): Color = Color(0xFF000000 or hex).copy(alpha = alpha)

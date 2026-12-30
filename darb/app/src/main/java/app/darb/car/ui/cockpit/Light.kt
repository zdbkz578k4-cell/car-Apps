package app.darb.car.ui.cockpit

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp

/** The light a cover sends on what's round it: the colours of its upper and its lower half, never so strong that letters on them can't be read. */
internal class Glow(val above: Color, val below: Color) {
    companion object {
        /** Of [cover], for letters that are [light] or dark. */
        fun of(cover: ImageBitmap, light: Boolean): Glow {
            val small = Bitmap.createScaledBitmap(cover.asAndroidBitmap(), CELLS, CELLS, true)
            fun half(rows: IntRange): Color {
                var r = 0f; var g = 0f; var b = 0f; var all = 0f
                for (y in rows) for (x in 0 until CELLS) {
                    val c = Color(small.getPixel(x, y))
                    // What has a colour counts for more than the greys round it.
                    val weight = .08f + maxOf(c.red, c.green, c.blue) - minOf(c.red, c.green, c.blue)
                    r += c.red * weight; g += c.green * weight; b += c.blue * weight; all += weight
                }
                return kept(Color(r / all, g / all, b / all), light)
            }
            return Glow(half(0 until CELLS / 2), half(CELLS / 2 until CELLS))
        }

        /** [color], darker or lighter until letters stand out on it. */
        private fun kept(color: Color, light: Boolean): Color {
            var shown = color
            repeat(12) { if (if (light) shown.luminance() > MOST_UNDER_WHITE else shown.luminance() < LEAST_UNDER_BLACK) shown = lerp(shown, if (light) Color.Black else Color.White, .12f) }
            return shown
        }

        private const val CELLS = 16
        private const val MOST_UNDER_WHITE = .16f
        private const val LEAST_UNDER_BLACK = .55f
    }
}

/** [cover]'s light on a card, from the cover's middle [x] and [y] outwards, [side] being the cover's width. */
@Composable
internal fun Modifier.lit(cover: ImageBitmap?, x: Dp, y: Dp, side: Dp): Modifier {
    val light = LocalLook.current.ink.luminance() > .5f
    val glow = remember(cover, light) { cover?.let { Glow.of(it, light) } } ?: return this
    val strength = if (light) .85f else .62f
    return drawWithCache {
        val far = side.toPx() * 2.1f
        fun shine(color: Color, dy: Float) = Brush.radialGradient(0f to color.copy(alpha = strength), .42f to color.copy(alpha = strength * .52f), 1f to color.copy(alpha = 0f), center = Offset(x.toPx(), y.toPx() + dy), radius = far)
        val (above, below) = shine(glow.above, -side.toPx() * .30f) to shine(glow.below, side.toPx() * .42f)
        onDrawBehind {
            drawRect(above)
            drawRect(below)
        }
    }
}

/** A light goes once round the card when what plays in it changes, and is gone. */
@Composable
internal fun Modifier.beam(plays: Any?, radius: Dp): Modifier {
    val look = LocalLook.current
    val still = LocalPicturesNow.current
    var last by remember { mutableStateOf(plays) }
    val at = remember { Animatable(1f) }
    LaunchedEffect(plays) {
        val changed = last != plays
        last = plays
        if (changed && plays != null && !still) {
            at.snapTo(0f)
            at.animateTo(1f, tween(BEAM_MS, easing = CubicBezierEasing(.35f, 0f, .25f, 1f)))
        }
    }
    val wide = u(2.4f)
    return drawWithCache {
        val line = wide.toPx()
        val way = PathMeasure().apply {
            val r = CornerRadius(radius.toPx() - line / 2)
            setPath(Path().apply { addRoundRect(RoundRect(Rect(Offset.Zero, size).deflate(line / 2), r)) }, true)
        }
        val parts = List(TAIL) { Path() }
        onDrawWithContent {
            drawContent()
            val t = at.value
            if (t < 1f) {
                // From the corner it starts at to the same one again, its tail behind it; it fades as it arrives.
                val head = way.length * t * (1 + LONG)
                val fades = ((1 - t) / .25f).coerceIn(0f, 1f)
                parts.forEachIndexed { i, part ->
                    part.rewind()
                    val (from, to) = head - way.length * LONG * (TAIL - i) / TAIL to head - way.length * LONG * (TAIL - i - 1) / TAIL
                    if (to <= 0 || from >= way.length) return@forEachIndexed
                    way.getSegment(from.coerceAtLeast(0f), to.coerceAtMost(way.length), part, true)
                    val near = (i + 1f) / TAIL
                    drawPath(part, lerp(look.accent, Color.White, near * near * .7f), alpha = near * near * fades, style = Stroke(line, cap = StrokeCap.Butt))
                }
            }
        }
    }
}

private const val BEAM_MS = 1_500
/** The light's length, of the way round, and in how many parts it's drawn. */
private const val LONG = .22f
private const val TAIL = 14

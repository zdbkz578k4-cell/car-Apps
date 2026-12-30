package app.darb.car.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance

/** How far [a] and [b] stand apart, as WCAG reckons it: 4.5 is what running text needs, 3 big letters and symbols. */
internal fun contrast(a: Color, b: Color): Float {
    val x = a.luminance() + .05f
    val y = b.luminance() + .05f
    return maxOf(x, y) / minOf(x, y)
}

/** [color], which lies on [page] with [strength] of its own: only as much darker or lighter as letters in [ink] need to be read there. */
internal fun underLetters(color: Color, ink: Color, page: Color, strength: Float): Color {
    val end = if (ink.luminance() > page.luminance()) 0f else 1f
    var shown = color
    var part = 0f
    while (contrast(ink, shown.copy(alpha = strength).compositeOver(page)) < READ && part < 1f) {
        part += .05f
        fun c(v: Float) = (v + (end - v) * part).coerceIn(0f, 1f)
        shown = Color(c(color.red), c(color.green), c(color.blue))
    }
    return shown
}

/** What running text needs. */
private const val READ = 4.5f

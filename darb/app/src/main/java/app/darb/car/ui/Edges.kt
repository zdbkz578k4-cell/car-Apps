package app.darb.car.ui

import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt
import net.prototux.aare.car.PixelAspect
import net.prototux.aare.car.ProjectionLayout
import net.prototux.aare.car.pixelAspect

/**
 * What lies between the interface and the edge of the car's screen, in the interface's own pixels. The
 * car shows it but asks for nothing to be put there: a round corner, a sloping top, a bar of its own.
 * The look's picture and a map go on into it ([toTheEdge]); what's to be read or touched doesn't.
 */
@Immutable
internal data class Edges(val left: Int = 0, val top: Int = 0, val right: Int = 0, val bottom: Int = 0) {
    val none: Boolean get() = left == 0 && top == 0 && right == 0 && bottom == 0

    companion object {
        /** Those of [layout], whose interface is laid out for pixels of the shape [aspect] (see [PixelAspect]). */
        fun of(layout: ProjectionLayout, aspect: Float): Edges {
            val (w, h) = PixelAspect.logicalSize(layout.contentWidth, layout.contentHeight, aspect)
            fun across(px: Int) = (px * w.toFloat() / layout.contentWidth).roundToInt()
            fun down(px: Int) = (px * h.toFloat() / layout.contentHeight).roundToInt()
            return Edges(across(layout.insetLeft), down(layout.insetTop), across(layout.insetRight), down(layout.insetBottom))
        }
    }
}

/** This screen's; the car may change them at any time. */
internal val LocalEdges = staticCompositionLocalOf { Edges() }

/**
 * [content] in the part of the car's picture that [layout] leaves to it, for pixels of the shape [aspect];
 * it's told of the [Edges] around it. The car means its left and its right, whatever the language's direction.
 */
@Composable
internal fun InFrame(layout: ProjectionLayout, aspect: Float = 1f, content: @Composable (Modifier) -> Unit) {
    val place = with(LocalDensity.current) { Modifier.absolutePadding(layout.padLeft.toDp(), layout.padTop.toDp(), layout.padRight.toDp(), layout.padBottom.toDp()) }
    CompositionLocalProvider(LocalEdges provides Edges.of(layout, aspect)) { content(place.pixelAspect(aspect)) }
}

/** For what fills the interface: it keeps its place, and goes on over [edges] to the end of the screen. */
internal fun Modifier.toTheEdge(edges: Edges): Modifier = if (edges.none) this else layout { measurable, within ->
    val (w, h) = within.maxWidth to within.maxHeight
    val whole = measurable.measure(Constraints.fixed(w + edges.left + edges.right, h + edges.top + edges.bottom))
    layout(w, h) { whole.place(-edges.left, -edges.top) }
}

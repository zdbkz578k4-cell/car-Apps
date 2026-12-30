package app.darb.car.ui.cockpit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import net.prototux.aare.ui.car.carClickable

/** The way the words are written, inside a drawing that is placed from left to right in every language. */
internal val LocalWritten = staticCompositionLocalOf { LayoutDirection.Rtl }

/** How far the cards have come in at the start of a drive, 0 to 1. */
internal val LocalOpening = staticCompositionLocalOf<() -> Float> { { 1f } }

/** The home screen's parts lie on the drawing by their places, whatever the language; what's in them is written its way. */
@Composable
internal fun Part(plan: Plan, spot: Spot, modifier: Modifier = Modifier, align: Alignment = Alignment.TopStart, placed: Boolean = true, content: @Composable BoxScope.() -> Unit) {
    val place = if (placed) Modifier.absoluteOffset(plan.unit * spot.at.left, plan.unit * spot.at.top) else Modifier
    Box(place.size(plan.unit * spot.at.width, plan.unit * spot.at.height).then(modifier)) {
        CompositionLocalProvider(LocalUnit provides plan.unit * spot.k, LocalLetters provides spot.letters, LocalContentColor provides LocalLook.current.ink,
            LocalLayoutDirection provides LocalWritten.current) { Box(Modifier.fillMaxSize(), contentAlignment = align, content = content) }
    }
}

/** Comes in after the gauge, one part a little after the other ([order]). */
@Composable
internal fun Modifier.comesIn(order: Int): Modifier {
    val opening = LocalOpening.current
    val rise = LocalUnit.current * 26
    return graphicsLayer {
        val t = ease((opening() - .46f - order * .045f) / .26f)
        alpha = t
        translationY = rise.toPx() * (1 - t)
    }
}

/** A card of the look's glass or metal, at its place. With [onClick] the whole card is a button. */
@Composable
internal fun Card(
    plan: Plan,
    spot: Spot,
    order: Int,
    radius: Float = LocalLook.current.radius,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(plan.unit * spot.k * radius)
    Part(plan, spot, Modifier.comesIn(order).cardSurface(shape, plan.unit * spot.at.left, plan.unit * spot.at.top).carClickable(shape, card = true, onClick = onClick), content = content)
}

/** The look's own surface in [shape], [left] and [top] from the screen's corner: glass shows what's behind it there. */
@Composable
internal fun Modifier.cardSurface(shape: Shape, left: Dp, top: Dp): Modifier {
    val look = LocalLook.current
    val behind = LocalBehind.current
    val unit = LocalUnit.current
    return dropShadow(shape, Shadow(radius = unit * look.shadow.soft, color = look.shadow.color, offset = DpOffset(0.dp, unit * look.shadow.below)))
        .clip(shape)
        .drawBehind {
            if (look.glass && behind != null) behind.draw(this, behind.soft, left.toPx(), top.toPx())
            drawRect(look.card)
        }
        .border(unit * look.edgeWidth, look.edge, shape)
}

/** A round button with a symbol, on [paint]. */
@Composable
internal fun RoundButton(icon: ImageVector, label: String, size: Number, symbol: Number, paint: Brush, ink: Color, modifier: Modifier = Modifier, glow: Color? = null, onClick: () -> Unit) {
    val lit = if (glow == null) Modifier else Modifier.dropShadow(CircleShape, Shadow(radius = u(26), color = glow, offset = DpOffset(0.dp, u(8))))
    Box(modifier.then(lit).size(u(size)).clip(CircleShape).background(paint).carClickable(CircleShape, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, Modifier.size(u(symbol)), tint = ink)
    }
}

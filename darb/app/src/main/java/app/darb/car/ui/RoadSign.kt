package app.darb.car.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.border
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import net.prototux.aare.ui.car.carClickable

/** How big one of the design's points is on this screen, in dp: the signs grow with the screen. */
internal val LocalSignScale = compositionLocalOf { 1f }

/** [size] of the design's points on this screen. */
@Composable
@ReadOnlyComposable
internal fun pt(size: Int): Dp = (size * LocalSignScale.current).dp

/**
 * A sign's lettering, [size] of the design's points high: like the sign it's on, it follows the
 * screen's size and not the text-size setting, which is for the lists.
 */
@Composable
@ReadOnlyComposable
internal fun signText(size: Int, weight: FontWeight = FontWeight.SemiBold): TextStyle =
    TextStyle(fontFamily = SignFont, fontSize = with(LocalDensity.current) { pt(size).toSp() }, fontWeight = weight)

/** Big numbers: the font's line is as high as the digits and a little more, with the digits in its middle. */
@Composable
@ReadOnlyComposable
internal fun signDigits(size: Int, weight: FontWeight = FontWeight.Black): TextStyle {
    val font = with(LocalDensity.current) { pt(size).toSp() }
    return TextStyle(fontFamily = DigitFont, fontSize = font, fontWeight = weight, letterSpacing = font * -0.02f)
}

/** Everything inside in [paint]: lettering and icons in its ink, the knob's focus ring in a colour that shows on it. */
@Composable
internal fun SignInk(paint: SignPaint, content: @Composable () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val inked = remember(scheme, paint) {
        scheme.copy(primary = paint.focus, surface = paint.face, onSurface = paint.ink, onSurfaceVariant = paint.ink)
    }
    MaterialTheme(colorScheme = inked) { CompositionLocalProvider(LocalContentColor provides paint.ink, content = content) }
}

/**
 * A road sign: its face in the sign's colour, and a line in the ink's just inside the edge.
 * [selected] puts a white frame around it. With [onClick], the whole sign is a button.
 */
@Composable
internal fun RoadSign(
    paint: SignPaint,
    modifier: Modifier = Modifier,
    corner: Dp = pt(16),
    /** From the edge to the line, and the line's own width. */
    edge: Dp = pt(5),
    line: Dp = pt(3),
    selected: Boolean = false,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
    onClick: (() -> Unit)? = null,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit,
) {
    val shape = RoundedCornerShape(corner)
    val frame = pt(4)
    SignInk(paint) {
        Box(
            modifier
                .drawBehind { if (selected) roundRing(Color.White, -frame.toPx() / 2, frame.toPx(), corner.toPx()) }
                .clip(shape)
                .background(paint.face)
                .drawBehind { roundRing(paint.ink, edge.toPx() + line.toPx() / 2, line.toPx(), corner.toPx()) }
                .carClickable(shape, enabled, onLongClick, onLongClickLabel, onClick = onClick),
            contentAlignment = contentAlignment,
            content = content,
        )
    }
}

/** A line of [width] around the drawing area, its middle [inset] inside the edge (negative: outside), its corners following [corner]'s. */
private fun DrawScope.roundRing(color: Color, inset: Float, width: Float, corner: Float) {
    val r = (corner - inset).coerceAtLeast(0f)
    drawRoundRect(color, topLeft = Offset(inset, inset), size = Size(size.width - 2 * inset, size.height - 2 * inset),
        cornerRadius = CornerRadius(r, r), style = Stroke(width))
}

/** A round button on a sign, in its ink: an outline, or [filled] with the icon in the sign's colour. */
@Composable
internal fun SignButton(
    icon: ImageVector,
    label: String,
    paint: SignPaint,
    size: Dp,
    iconSize: Dp,
    filled: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        Modifier.size(size).clip(CircleShape)
            .then(if (filled) Modifier.background(paint.ink) else Modifier.border(pt(3), paint.ink, CircleShape))
            .carClickable(CircleShape, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = if (filled) paint.face else paint.ink, modifier = Modifier.size(iconSize)) }
}

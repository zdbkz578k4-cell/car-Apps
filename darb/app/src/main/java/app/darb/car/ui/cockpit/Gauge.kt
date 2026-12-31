package app.darb.car.ui.cockpit

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.ComposeShader
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.graphics.SweepGradient
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import net.prototux.aare.R

/** The dial starts here, in degrees clockwise from the right as the screen has them, and goes this far for a full scale. */
private const val FROM = 160f
private const val SWEEP = 220f

/** The gauge's own drawing: its radius, and its half with everything that shines past the ring, in units. */
private const val RING = Dial.RING
private const val HALF = 260f

/** The pictures' own pixels to a unit (design/trail.py and design/pack.py). */
private const val STRIP_PX = 2f
private const val DIAL_PX = 900 / 520f

/**
 * What the gauge says: [part] of its scale (1: all of it), written out in the middle as [big] over
 * [small], and the numbers around it if the dial has room for them, the high ones from [high] on.
 * [more]: what else it says after [small], on a line of its own if the dial has one. [above]: a word over
 * the number, in the look's own colour when it's [urgent].
 */
internal class Reading(
    val part: Float, val big: String, val small: String, val marks: List<String>, val spoken: String, val high: Int = marks.size, val size: Float = 1f,
    val more: String? = null, val above: String? = null, val urgent: Boolean = false,
)

/** The gauge at [plan]'s place, dressed by the look. [opening]: how far the lamp test at the start of a drive is, 1 when it's done. */
@Composable
internal fun Gauge(plan: Plan, reading: Reading, opening: () -> Float) {
    val g = plan.unit * (plan.gauge.r / RING)
    Face(g, reading, opening, small = false, Modifier.absoluteOffset(plan.unit * plan.gauge.x - g * HALF, plan.unit * plan.gauge.y - g * HALF))
}

/** The same small, [r] units from its middle to its edge: its light and its number, bigger beside it, without the numbers round it. */
@Composable
internal fun SmallGauge(reading: Reading, r: Float) {
    val reach = if (LocalLook.current.gauge.whole) Dial.RIM else Dial.MARKS + 6
    Face(u(r / reach), reading, { 1f }, small = true, Modifier.requiredSize(u(2 * r)))
}

/** The gauge with [g] to a unit of its own drawing. */
@Composable
private fun Face(g: Dp, reading: Reading, opening: () -> Float, small: Boolean, modifier: Modifier) {
    val look = LocalLook.current
    val now = animateFloatAsState(reading.part.coerceIn(0f, 1.09f), tween(900), label = "gauge")
    Box(modifier.requiredSize(g * (2 * HALF)).clearAndSetSemantics { contentDescription = reading.spoken }) {
        CompositionLocalProvider(LocalUnit provides g, LocalLetters provides 1f) {
            val shown = remember(now, opening) { { swept(now, opening()) } }
            when (val gauge = look.gauge) {
                is GaugeLook.Trail -> Trail(gauge, shown)
                is GaugeLook.Instrument -> {
                    Instrument(gauge, if (small) emptyList() else reading.marks, reading.high, shown)
                    // The maker's name, where a watch has it.
                    if (!small) Text(stringResource(R.string.app_name), Modifier.align(Alignment.Center).absoluteOffset(y = g * 119), style = letters(20, FontWeight.SemiBold), color = look.dim.copy(alpha = .62f), maxLines = 1, softWrap = false)
                }
            }
            // The light changes at a touch on the moon, or when the car's lamps go on: its gauge is there by then.
            PicturesAhead(look.other.gauge.pictures, sample(g, if (look.gauge.whole) DIAL_PX else STRIP_PX))
            val shadow = Shadow(look.speedShadow, Offset(0f, with(LocalDensity.current) { (g * 3).toPx() }), with(LocalDensity.current) { (g * 22).toPx() })
            val high = look.speedSize * reading.size * if (small) 1.2f else 1f
            Text(reading.big, Modifier.align(Alignment.Center).absoluteOffset(y = -g * if (small) 18 else 13),
                style = numbers(high, look.speedWeight, spacing = -.04f).copy(shadow = shadow), color = look.ink, maxLines = 1, softWrap = false)
            @Composable
            fun word(text: String, y: Int, high: Number, weight: FontWeight = FontWeight.Medium, color: Color = look.dim) =
                Text(text, Modifier.align(Alignment.Center).absoluteOffset(y = g * y), style = letters(high, weight).copy(shadow = shadow), color = color, maxLines = 1, softWrap = false)
            // An arc is open under the number for one line; an instrument has room for two, but between its numbers.
            val two = reading.more != null && look.gauge.whole
            word(if (reading.more != null && !two) "${reading.small} · ${reading.more}" else reading.small, if (small) 80 else if (two) 53 else 61, if (small) 41 else if (reading.more != null && !two) 20 else 22.5)
            if (two) word(reading.more!!, 81, 22.5)
            if (reading.above != null && !small) word(reading.above, -66, if (look.gauge.whole) 22.5 else 20.5, if (reading.urgent) FontWeight.Bold else FontWeight.Medium, if (reading.urgent) look.accent else look.dim)
        }
    }
}

/** How small the pictures of a gauge drawn [g] to a unit may be read, when they have [px] to a unit themselves: at its own size they don't shimmer. */
@Composable
private fun sample(g: Dp, px: Float): Int = with(LocalDensity.current) { g.toPx() / px }.let { if (it <= .27f) 4 else if (it <= .53f) 2 else 1 }

/** The lamp test: up the whole scale and back down to [now]. */
private fun swept(now: State<Float>, opening: Float): Float = when {
    opening >= 1f -> now.value
    opening < .5f -> ease(opening / .5f)
    else -> 1f + (now.value - 1f) * ease((opening - .5f) / .5f)
}

internal fun ease(t: Float): Float = t.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

private fun angle(part: Float): Double = Math.toRadians((FROM + SWEEP * part).toDouble())

private fun DrawScope.around(radius: Float, angle: Double) = Offset(size.width / 2 + radius * cos(angle).toFloat(), size.height / 2 + radius * sin(angle).toFloat())

// ---------------------------------------------------------------- the trail of light

@Composable
private fun Trail(gauge: GaugeLook.Trail, part: () -> Float) {
    // What stays: a pool of shade for the number, the ring and its marks.
    Box(Modifier.fillMaxSize().drawWithCache {
        val k = size.width / (2 * HALF)
        val pool = Brush.radialGradient(*gauge.backing.toTypedArray(), center = Offset(size.width / 2, size.height / 2), radius = RING * 1.3f * k)
        onDrawBehind {
            drawCircle(pool, RING * 1.3f * k)
            fun ring(r: Float, width: Float, color: Color) = drawArc(color, FROM, SWEEP, false, Offset(size.width / 2 - r * k, size.height / 2 - r * k), Size(2 * r * k, 2 * r * k), style = Stroke(width * k))
            ring(RING, 2f, gauge.ring)
            ring(RING - 9, 1f, gauge.rails)
            ring(RING + 9, 1f, gauge.rails)
            for (i in 0..MARKS) mark(i, gauge.tick, k)
        }
    })
    val strip = rememberPicture(gauge.strip, sample(LocalUnit.current, STRIP_PX)) ?: return
    val light = remember(strip, gauge.shines) { Strip(strip, gauge.shines) }
    val shine = if (gauge.shines) BlendMode.Plus else BlendMode.SrcOver
    // What moves, in a layer of its own: nothing else is drawn again for it.
    Box(Modifier.fillMaxSize().graphicsLayer { }.drawBehind {
        val now = part()
        val k = size.width / (2 * HALF)
        if (now <= .002f) return@drawBehind
        for (i in 0..MARKS) if (i <= now * MARKS + .01f) mark(i, colorAt(gauge.along, (i / (now * MARKS)).coerceAtMost(1f)).copy(alpha = .95f), k)
        // The first few km/h have no room for all the strands: they come up with the speed.
        val strength = (now / .06f).coerceAtMost(1f)
        drawIntoCanvas { light.draw(it.nativeCanvas, size.width / 2, size.height / 2, RING * k, k, SWEEP * now, strength) }
        val at = angle(now)
        val head = around(RING * k, at)
        for ((r, a) in FLARE) {
            val c = lerp(gauge.head, Color.White, if (r < 20) .85f else .15f)
            val round = r * k
            drawCircle(Brush.radialGradient(listOf(c.copy(alpha = a * strength), gauge.head.copy(alpha = 0f)), head, round), round, head, blendMode = shine)
        }
        rotate(Math.toDegrees(at).toFloat(), head) {
            val w = 30 * k
            val h = 2.1f * k
            drawOval(Brush.horizontalGradient(0f to Color.White.copy(alpha = 0f), .5f to Color(0xFFFFF5EB).copy(alpha = .95f * strength), 1f to Color.White.copy(alpha = 0f),
                startX = head.x - w * 1.13f, endX = head.x + w * 1.13f), Offset(head.x - w, head.y - h), Size(2 * w, 2 * h), blendMode = shine)
        }
    })
}

/** The light at the end of the trail: circles of this radius and strength. */
private val FLARE = listOf(70f to .30f, 34f to .45f, 15f to .90f)

/** The marks around the scale, every second one bigger. */
private const val MARKS = 22

private fun DrawScope.mark(i: Int, color: Color, k: Float) {
    val big = i % 2 == 0
    val a = angle(i / MARKS.toFloat())
    drawLine(color, around((RING + 19) * k, a), around((RING + 19 + if (big) 11 else 6) * k, a), (if (big) 2.4f else 1.6f) * k, StrokeCap.Butt)
}

/** The unrolled light (design/trail.py), bent round the dial: along it from standing still to now, across it 48 units to each side of the ring. */
private class Strip(private val bitmap: Bitmap, shines: Boolean) {
    private val corners = FloatArray((ALONG + 1) * 4)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { if (shines) xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD) }

    fun draw(canvas: android.graphics.Canvas, x: Float, y: Float, ring: Float, k: Float, degrees: Float, strength: Float) {
        var n = 0
        for (side in intArrayOf(-1, 1)) for (i in 0..ALONG) {
            val a = Math.toRadians((FROM + degrees * i / ALONG).toDouble())
            val r = ring + side * ACROSS * k
            corners[n++] = x + r * cos(a).toFloat()
            corners[n++] = y + r * sin(a).toFloat()
        }
        paint.alpha = (255 * strength).roundToInt()
        canvas.drawBitmapMesh(bitmap, ALONG, 1, corners, 0, null, 0, paint)
    }

    private companion object {
        const val ALONG = 80
        const val ACROSS = 48f
    }
}

// ---------------------------------------------------------------- the turned instrument

@Composable
private fun Instrument(gauge: GaugeLook.Instrument, marks: List<String>, high: Int, part: () -> Float) {
    val sample = sample(LocalUnit.current, DIAL_PX)
    val dial = rememberPicture(gauge.dial, sample)
    val lit = rememberPicture(gauge.lit, sample)
    val image = remember(dial) { dial?.asImageBitmap() }
    val measurer = rememberTextMeasurer(cacheSize = 16)
    val style = numbers(15.5, FontWeight.SemiBold)
    Box(Modifier.fillMaxSize().drawBehind {
        if (image != null) drawImage(image, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Medium)
    })
    if (lit != null) {
        val lamp = remember(lit) { Lamp(lit) }
        Box(Modifier.fillMaxSize().graphicsLayer { }.drawBehind { drawIntoCanvas { lamp.draw(it.nativeCanvas, size.width, SWEEP * part()) } })
    }
    Box(Modifier.fillMaxSize().drawWithCache {
        val k = size.width / (2 * HALF)
        val drawn = marks.map { measurer.measure(it, style, maxLines = 1, softWrap = false) }
        onDrawBehind {
            drawn.forEachIndexed { i, text ->
                val at = around(136 * k, angle(i / (marks.size - 1f)))
                drawText(text, if (i >= high) gauge.high else gauge.digits, Offset(at.x - text.size.width / 2f, at.y - text.size.height / 2f))
            }
        }
    })
}

/** The instrument with its lamp lit, shown from a little before the scale's beginning as far as the speed. */
private class Lamp(private val lit: Bitmap) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val picture = BitmapShader(lit, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
    private val matrix = Matrix()

    fun draw(canvas: android.graphics.Canvas, side: Float, degrees: Float) {
        val c = side / 2
        val far = LEAD + degrees
        fun at(d: Float) = (d / 360).coerceIn(0f, 1f)
        val sector = SweepGradient(c, c, SHOWN, floatArrayOf(0f, at(FADE), at(far - SOFT), at(far + SOFT), 1f))
        matrix.setRotate(FROM - LEAD, c, c)
        sector.setLocalMatrix(matrix)
        matrix.setScale(side / lit.width, side / lit.height)
        picture.setLocalMatrix(matrix)
        paint.shader = ComposeShader(picture, sector, PorterDuff.Mode.DST_IN)
        canvas.drawRect(0f, 0f, side, side, paint)
    }

    private companion object {
        const val LEAD = 26f
        const val FADE = 8f
        const val SOFT = 1.2f
        val SHOWN = intArrayOf(0, android.graphics.Color.BLACK, android.graphics.Color.BLACK, 0, 0)
    }
}

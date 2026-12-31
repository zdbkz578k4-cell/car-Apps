package app.darb.car.ui.cockpit

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Log
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import app.darb.car.library.Art
import app.darb.car.library.LibraryNow
import app.darb.car.library.Section
import app.darb.car.library.signs.Covers
import app.darb.car.library.signs.Finish
import app.darb.car.library.signs.SignFace
import app.darb.car.library.signs.SignPainter
import app.darb.car.ui.Edges
import app.darb.car.ui.toTheEdge
import java.lang.ref.SoftReference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.prototux.aare.BuildConfig
import net.prototux.aare.ui.car.NowPlaying

/** Pictures are there at once instead of a moment later: for a drawn picture of the screen. */
internal val LocalPicturesNow = staticCompositionLocalOf { false }

/** The looks' own pictures: read off the screen's thread, and kept while there's memory for them. */
internal object Pictures {
    private val kept = HashMap<Pair<Int, Int>, SoftReference<Bitmap>>()

    @Synchronized fun kept(id: Int, sample: Int): Bitmap? = kept[id to sample]?.get()

    /** The picture [id], a [sample]-th of its size each way. */
    fun read(context: Context, id: Int, sample: Int = 1): Bitmap {
        kept(id, sample)?.let { return it }
        val options = BitmapFactory.Options().apply { inScaled = false; inSampleSize = sample }
        val read = BitmapFactory.decodeResource(context.resources, id, options)
        synchronized(this) { kept[id to sample] = SoftReference(read) }
        return read
    }
}

/** The picture [id], null until it's read. */
@Composable
internal fun rememberPicture(@DrawableRes id: Int, sample: Int = 1): Bitmap? {
    val context = LocalContext.current
    val now = LocalPicturesNow.current
    var picture by remember(id, sample) { mutableStateOf(if (now) Pictures.read(context, id, sample) else Pictures.kept(id, sample)) }
    LaunchedEffect(id, sample) {
        if (picture == null) picture = withContext(Dispatchers.IO) { runCatching { Pictures.read(context, id, sample) }.getOrNull() }
    }
    return picture
}

/**
 * Reads the pictures [ids] before they're needed, and holds on to them while this is on the screen: the ones that
 * take the place of what's shown when the light changes. Read only then, there'd be a moment with nothing in it.
 */
@Composable
internal fun PicturesAhead(ids: List<Int>, sample: Int = 1) {
    for (id in ids) key(id) { rememberPicture(id, sample) }
}

/** In whose light the library's photographs are on this screen (see [Finish]): the cockpit's look says; elsewhere they're as the library hands them out. */
internal val LocalFinish = staticCompositionLocalOf { Finish.CITY }

/** One of the library's pictures as it's shown somewhere, [side] pixels wide; a photograph square, or cut [wide]. */
private data class Drawn(val art: Art, val finish: Finish, val side: Int, val wide: Boolean) {
    fun read(context: Context): Bitmap? = runCatching {
        when (art) {
            is Art.Photo -> SignPainter.photo(context, art, finish, side, wide)
            is Art.Web -> if (Covers.kept(context, art.url)) context.contentResolver.openInputStream(Covers.uri(context, art))?.use(BitmapFactory::decodeStream) else copy(art = art.until).read(context)
            is Art.Plate -> SignFace.of(listOf(art.section.id, art.face))?.let { SignPainter.row(context, it, finish, side) }
        }
    }.onFailure { Log.w("DarbCovers", "no picture for $art", it) }.getOrNull()

    companion object {
        /** The ones shown last: they come back at once when the way leads home. */
        val last = LruCache<Drawn, ImageBitmap>(24)
    }
}

/** [art] in this look's light, [side] wide; null until it's there. The one before stays until then. */
@Composable
internal fun rememberCover(art: Art, side: Dp, wide: Boolean = false): ImageBitmap? {
    val context = LocalContext.current
    val now = LocalPicturesNow.current
    val drawn = Drawn(art, LocalFinish.current, with(LocalDensity.current) { side.roundToPx() }.coerceIn(16, SignPainter.SIZE), wide)
    // A show's own picture may come later, from the web.
    val come = if (art is Art.Web) Covers.come.collectAsState().value else 0
    var cover by remember { mutableStateOf<ImageBitmap?>(null) }
    val known = remember(drawn, come) { Drawn.last[drawn]?.takeIf { art !is Art.Web } ?: if (now) drawn.read(context)?.asImageBitmap() else null }
    LaunchedEffect(drawn, come) {
        cover = known ?: withContext(Dispatchers.IO) { drawn.read(context)?.asImageBitmap() }?.also { Drawn.last.put(drawn, it) } ?: cover
    }
    return known ?: cover
}

/** For what plays without a picture of its own, and for when nothing does. */
private val OTHER = Art.Photo(Section.RADIO, 0)

/** The cover of what plays: one of the library's photographs in this look's light, or the picture its app gives. */
@Composable
internal fun rememberCoverOf(np: NowPlaying?, side: Dp): ImageBitmap? {
    val photo by LibraryNow.photo.collectAsState()
    val ours = photo?.takeIf { np?.appId == LibraryNow.APP_ID } ?: OTHER.takeIf { np?.art == null }
    return if (ours != null) rememberCover(ours, side) else remember(np?.art) { np?.art?.asImageBitmap() }
}

/** [art] of what [packageName] plays, or the library's own photograph for it, in this screen's light and [side] wide. */
@Composable
internal fun rememberArtOf(packageName: String, art: Bitmap?, side: Dp): Bitmap? {
    val photo by LibraryNow.photo.collectAsState()
    val ours = photo?.takeIf { packageName == BuildConfig.APPLICATION_ID } ?: return art
    return rememberCover(ours, side)?.asAndroidBitmap() ?: art
}

/** The plate where it lies on the screen, in pixels, so that a card can show softly what's behind it; it covers the screen and its [edges]. */
internal class Behind(val soft: ImageBitmap, val left: Float, val top: Float, val width: Float, val height: Float, val mirrored: Boolean, val edges: Edges = Edges()) {
    /** Draws [picture], the plate itself or its soft copy, seen from ([x], [y]) of the screen. */
    fun draw(scope: DrawScope, picture: ImageBitmap, x: Float = 0f, y: Float = 0f, alpha: Float = 1f) = with(scope) {
        withTransform({
            translate(left - x, top - y)
            if (mirrored) scale(-1f, 1f, Offset(width / 2, 0f))
            scale(width / picture.width, height / picture.height, Offset.Zero)
        }) { drawImage(picture, alpha = alpha, filterQuality = FilterQuality.Low) }
    }
}

internal val LocalBehind = staticCompositionLocalOf<Behind?> { null }

/** Where the plate lies: its road ends at the gauge's middle, and it covers the whole of [plan]'s screen and the [edges] around it. */
@Composable
internal fun rememberBehind(plan: Plan, look: Look, edges: Edges): Behind {
    val context = LocalContext.current
    val unit = with(LocalDensity.current) { plan.unit.toPx() }
    return remember(plan, look, unit, edges) {
        val tall = plan.height > plan.width
        val soft = Pictures.read(context, if (tall) look.plate.tallSoft else look.plate.wideSoft).asImageBitmap()
        val (left, right, up, down) = if (tall) Plate.TALL else Plate.WIDE
        val g = plan.gauge
        // The driver on the right has the road's wide side on the left.
        val mirrored = g.x > plan.width / 2 + 1
        val (toLeft, toRight) = if (mirrored) right to left else left to right
        fun covers(from: Float, edge: Int, plate: Float) = (from * unit + edge) / plate
        val k = maxOf(g.r * unit / 172, maxOf(covers(g.x, edges.left, toLeft), covers(plan.width - g.x, edges.right, toRight)), maxOf(covers(g.y, edges.top, up), covers(plan.height - g.y, edges.bottom, down)))
        Behind(soft, g.x * unit - toLeft * k, g.y * unit - up * k, (left + right) * k, (up + down) * k, mirrored, edges)
    }
}

/**
 * The plate over the whole screen: softly at once, then sharp as soon as it's read; [sharp] false leaves
 * it soft, under an app. [modifier] gives it the screen with its edges (see [toTheEdge]).
 */
@Composable
internal fun PlateBehind(plan: Plan, look: Look, behind: Behind, sharp: Boolean, modifier: Modifier) {
    val id = if (plan.height > plan.width) look.plate.tall else look.plate.wide
    // As many of its pixels as the screen can show: it's drawn at 1.25 to a unit.
    val drawn = if (plan.height > plan.width) Plate.TALL else Plate.WIDE
    val sample = if (behind.width / ((drawn[0] + drawn[1]) * PLATE_PX) < .62f) 2 else 1
    val picture = if (sharp) rememberPicture(id, sample) else null
    val shown = remember(id) { Animatable(if (picture != null) 1f else 0f) }
    LaunchedEffect(picture != null, id) { if (picture != null && shown.value < 1f) shown.animateTo(1f, tween(450)) }
    val image = remember(picture) { picture?.asImageBitmap() }
    Box(modifier.drawBehind {
        val x = -behind.edges.left.toFloat()
        val y = -behind.edges.top.toFloat()
        if (image == null || shown.value < 1f) behind.draw(this, behind.soft, x, y)
        if (image != null) behind.draw(this, image, x, y, shown.value) else if (!sharp) drawRect(look.veil)
    })
}

/** The plates' pixels to a unit (design/plates.sh). */
private const val PLATE_PX = 1.25f

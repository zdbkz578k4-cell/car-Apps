package app.darb.car.library.signs

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.vector.PathParser
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import app.darb.car.library.Art
import app.darb.car.ui.RoadIcons
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import net.prototux.aare.R

/**
 * The library's own pictures: a photograph for what plays and for what's kept (see [Finish]), and for
 * the rows of its lists a number, a letter or a symbol, on the colours of its section's photograph.
 */
internal object SignPainter {
    const val SIZE = 560

    /** [photo] in the light of [finish], [size] pixels wide, a square or [wide]. Blocking: not on the main thread. */
    fun photo(context: Context, photo: Art.Photo, finish: Finish = Finish.CITY, size: Int = SIZE, wide: Boolean = false): Bitmap {
        val cut = finish.photos(photo.section)[photo.which]
        val options = BitmapFactory.Options().apply { inScaled = false; inJustDecodeBounds = true }
        val id = if (wide) cut.wide else cut.square
        BitmapFactory.decodeResource(context.resources, id, options)
        options.inJustDecodeBounds = false
        while (options.outWidth / (options.inSampleSize.coerceAtLeast(1) * 2) >= size) options.inSampleSize = options.inSampleSize.coerceAtLeast(1) * 2
        val read = BitmapFactory.decodeResource(context.resources, id, options)
        return if (read.width <= size) read else read.scale(size, (read.height * size.toFloat() / read.width).roundToInt()).also { read.recycle() }
    }

    /** What stands before a row: [sign], [size] pixels wide. Blocking: not on the main thread. */
    fun row(context: Context, sign: SignFace, finish: Finish = Finish.CITY, size: Int = 192): Bitmap {
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)
        // The photograph's colours alone, as if it lay far out of focus, and darker, so that white is read on them.
        val far = photo(context, Photos.of(sign.section, sign.face.toIntOrNull() ?: sign.face[0].code), finish, 70)
        val colours = far.scale(COLOURS, COLOURS)
        canvas.drawBitmap(smooth(colours, size), 0f, 0f, null)
        canvas.drawColor(SHADE)
        val brush = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply { color = -0x1 }
        val symbol = when (sign.face) {
            SignFace.RADIO -> RoadIcons.RADIO
            SignFace.RECITERS -> RoadIcons.VOICE
            SignFace.LANGUAGES -> RoadIcons.GLOBE
            else -> null
        }
        if (symbol != null) symbol(canvas, symbol, brush, size) else words(context, canvas, if (sign.face == SignFace.LETTERS) "أبجد" else sign.face, brush, size)
        return bitmap
    }

    /** [small], a handful of pixels, spread out over [size] without a step between them. */
    private fun smooth(small: Bitmap, size: Int): Bitmap {
        var picture = small
        while (picture.width < size) picture = picture.scale(min(picture.width * 2, size), min(picture.height * 2, size))
        return picture
    }

    private fun words(context: Context, canvas: Canvas, words: String, brush: Paint, size: Int) {
        brush.typeface = ResourcesCompat.getFont(context, R.font.darb_alexandria_semibold)
        brush.textSize = size * if (words.length == 1) .52f else .44f
        val drawn = Rect()
        brush.getTextBounds(words, 0, words.length, drawn)
        val room = size * .72f
        if (drawn.width() > room) { brush.textSize *= room / drawn.width(); brush.getTextBounds(words, 0, words.length, drawn) }
        // About the middle of what's drawn: letters hang below their line or stand above it.
        canvas.drawText(words, size / 2f - drawn.exactCenterX(), size / 2f - drawn.exactCenterY(), brush)
    }

    private fun symbol(canvas: Canvas, path: String, brush: Paint, size: Int) {
        val side = size * .5f
        val drawn = Path(PathParser().parsePathString(path).toPath().asAndroidPath())
        drawn.transform(Matrix().apply { setScale(side / 24, side / 24); postTranslate((size - side) / 2, (size - side) / 2) })
        canvas.drawPath(drawn, brush.apply { style = Paint.Style.STROKE; strokeWidth = max(1f, side / 24 * 1.9f); strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND })
    }

    /** This many colours each way are left of a photograph behind a row's number. */
    private const val COLOURS = 3
    private const val SHADE = 0x59000000
}

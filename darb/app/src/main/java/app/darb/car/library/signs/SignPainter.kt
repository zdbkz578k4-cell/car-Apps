package app.darb.car.library.signs

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import app.darb.car.library.Section
import app.darb.car.ui.RoadIcons
import app.darb.car.ui.SignPaint
import net.prototux.aare.R

/** Draws the library's pictures as small road signs, in the paint of the section's own sign on the home screen. */
internal object SignPainter {
    const val SIZE = 288

    fun paint(context: Context, sign: SignFace, size: Int = SIZE): Bitmap {
        val bitmap = createBitmap(size, size)
        val canvas = Canvas(bitmap)
        val paint = colors(sign.section)
        val s = size.toFloat()
        val brush = Paint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG)
        brush.color = paint.face.toArgb()
        canvas.drawRoundRect(RectF(0f, 0f, s, s), s * 0.17f, s * 0.17f, brush)
        // The line that runs inside a road sign's edge.
        brush.color = paint.ink.toArgb()
        brush.style = Paint.Style.STROKE
        brush.strokeWidth = s * 0.032f
        val inset = s * 0.062f
        canvas.drawRoundRect(RectF(inset, inset, s - inset, s - inset), s * 0.12f, s * 0.12f, brush)
        val symbol = when (sign.face) {
            SignFace.RADIO -> RoadIcons.RADIO
            SignFace.RECITERS -> RoadIcons.VOICE
            SignFace.LANGUAGES -> RoadIcons.GLOBE
            else -> null
        }
        if (symbol != null) symbol(canvas, symbol, s, brush) else text(context, canvas, sign, s, brush)
        return bitmap
    }

    private fun symbol(canvas: Canvas, path: String, size: Float, brush: Paint) {
        val scale = size * 0.6f / 24
        val drawn = Path(PathParser().parsePathString(path).toPath().asAndroidPath())
        brush.strokeWidth = 2.2f
        brush.strokeCap = Paint.Cap.ROUND
        brush.strokeJoin = Paint.Join.ROUND
        canvas.save()
        canvas.translate(size * 0.2f, size * 0.2f)
        canvas.scale(scale, scale)
        canvas.drawPath(drawn, brush)
        canvas.restore()
    }

    private fun text(context: Context, canvas: Canvas, sign: SignFace, size: Float, brush: Paint) {
        val text = if (sign.face == SignFace.LETTERS) "أبجد" else sign.face
        brush.style = Paint.Style.FILL
        brush.typeface = ResourcesCompat.getFont(context, if (sign.isNumber) R.font.darb_overpass_black else R.font.darb_kufi_extrabold)
        brush.textSize = size * when {
            sign.isNumber -> if (text.length < 3) 0.56f else 0.42f
            text.length > 1 -> 0.32f
            else -> 0.54f
        }
        // Centred by what is drawn: letters hang below the line or stand above it.
        val bounds = Rect()
        brush.getTextBounds(text, 0, text.length, bounds)
        canvas.drawText(text, size / 2 - bounds.exactCenterX(), size / 2 - bounds.exactCenterY(), brush)
    }

    private fun colors(section: Section) = when (section) {
        Section.QURAN -> SignPaint.Green
        Section.PODCAST -> SignPaint.Blue
        Section.ADAB -> SignPaint.Brown
        Section.RADIO -> SignPaint.Orange
    }
}

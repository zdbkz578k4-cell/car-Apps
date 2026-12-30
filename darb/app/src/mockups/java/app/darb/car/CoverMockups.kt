package app.darb.car

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.darb.car.library.Art
import app.darb.car.library.Section
import app.darb.car.library.signs.Finish
import app.darb.car.library.signs.SignFace
import app.darb.car.library.signs.SignPainter
import java.io.File
import org.junit.Rule
import org.junit.Test

/** The library's own pictures on one sheet, its photographs and what stands before its lists' rows (see [SignPainter]): draws build/covers.png. */
class CoverMockups {
    @get:Rule val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5, supportsRtl = true)

    private val rows = listOf("1", "2", "18", "36", "112", "م", "ع", "letters").map { SignFace(Section.QURAN, it) } +
        listOf("radio", "reciters", "languages", "س").map { SignFace(Section.RADIO, it) }

    @Test fun covers() {
        val context = paparazzi.context
        val photos = Section.entries.flatMap { section -> Finish.CITY.photos(section).indices.map { Art.Photo(section, it) } }
        val sheet = Bitmap.createBitmap(photos.size * 210 + 10, 2 * 310, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(sheet)
        fun put(picture: Bitmap, x: Float, y: Float, corner: Float) {
            canvas.save()
            canvas.clipPath(Path().apply { addRoundRect(RectF(x, y, x + picture.width, y + picture.height), corner, corner, Path.Direction.CW) })
            canvas.drawBitmap(picture, x, y, null)
            canvas.restore()
        }
        Finish.entries.forEachIndexed { row, finish ->
            val top = row * 310f
            canvas.drawRect(0f, top, sheet.width.toFloat(), top + 310, Paint().apply { color = if (row == 0) 0xFF1B1430.toInt() else 0xFF17191C.toInt() })
            canvas.drawRect(sheet.width / 2f, top, sheet.width.toFloat(), top + 310, Paint().apply { color = Color.rgb(243, 245, 250) })
            photos.forEachIndexed { i, photo -> put(SignPainter.photo(context, photo, finish, 200), 10 + i * 210f, top + 10, 24f) }
            rows.forEachIndexed { i, sign -> put(SignPainter.row(context, sign, finish, 72), 10 + i * 170f, top + 224, 14f) }
        }
        File("build/covers.png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}

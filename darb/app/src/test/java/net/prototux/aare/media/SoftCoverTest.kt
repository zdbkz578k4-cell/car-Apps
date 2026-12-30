package net.prototux.aare.media

import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import app.darb.car.ui.contrast
import net.prototux.aare.ui.theme.CarThemes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The player's page takes the colours of the cover: its words stay readable on them, in every theme, by day and by night. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class)
class SoftCoverTest {
    private val parts = listOf(0f, .25f, .5f, .75f, 1f)
    private val covers = parts.flatMap { r -> parts.flatMap { g -> parts.map { b -> Color(r, g, b) } } }

    @Test fun `words stand out on every colour`() {
        val poor = mutableListOf<String>()
        for (theme in CarThemes.all) for ((mode, scheme, backdrop) in listOf(Triple("night", theme.night, theme.nightBackdrop), Triple("day", theme.day, theme.dayBackdrop))) {
            val soft = SoftCover(scheme, theme)
            for (cover in covers) for (page in backdrop.ifEmpty { listOf(scheme.background) }) for (ink in listOf(scheme.onSurface, scheme.onSurfaceVariant)) {
                val c = contrast(ink, soft.changed(cover).copy(alpha = soft.strength).compositeOver(page))
                if (c < 4.5f) poor += "${theme.id} $mode, cover $cover: $c"
            }
        }
        assertTrue(poor.take(12).joinToString("\n"), poor.isEmpty())
    }

    @Test fun `every dot of the picture is changed`() {
        val art = Bitmap.createBitmap(300, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.White.toArgb()); for (y in 0 until 200) for (x in 0 until 150) setPixel(x, y, Color.Red.toArgb()) }
        val soft = outOfFocus(art) { Color(it.red / 2, it.green / 2, it.blue / 2) }
        for (y in 0 until soft.height) for (x in 0 until soft.width) assertTrue(Color(soft.getPixel(x, y)).run { maxOf(red, green, blue) } <= .51f)
        assertEquals(1.5f, soft.width / soft.height.toFloat(), .1f)
    }
}

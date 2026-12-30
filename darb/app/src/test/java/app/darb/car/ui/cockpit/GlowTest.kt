package app.darb.car.ui.cockpit

import android.graphics.Bitmap
import android.graphics.Color as Paint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import app.darb.car.ui.contrast
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A cover's light never makes the letters on the card hard to read, whatever the cover. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class)
class GlowTest {
    @Test fun `white and dark letters stand out on every light`() {
        val plain = listOf(Paint.WHITE, Paint.BLACK, Paint.YELLOW, Paint.RED, Paint.CYAN, Paint.GREEN, Paint.BLUE, Paint.GRAY)
        val covers = plain.map { above -> plain.map { below -> Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(above); for (y in 32 until 64) for (x in 0 until 64) setPixel(x, y, below) } } }.flatten()
        for (cover in covers) for ((light, ink) in listOf(true to Color.White, false to Color(0xFF14181F))) {
            val glow = Glow.of(cover.asImageBitmap(), light)
            for (lit in listOf(glow.above, glow.below)) assertTrue("$lit under ${if (light) "white" else "dark"} letters: ${contrast(lit, ink)}", contrast(lit, ink) >= 4.5f)
        }
    }
}

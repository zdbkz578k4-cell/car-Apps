package app.darb.car.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.util.TypedValue
import net.prototux.aare.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.hypot

/**
 * The app's icon: a car's start button with the name on it. Each Android takes it from other files, so none of them may be missing,
 * and no phone's mask (a circle, a drop, a square) may cut the button. The files are drawn by design/icon/icon.py.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class)
class AppIconTest {
    private val app: Application get() = RuntimeEnvironment.getApplication()

    /** The file this Android takes the app's icon from. */
    private fun file(): String = TypedValue().also { app.resources.getValue(app.applicationInfo.icon, it, true) }.string.toString()

    /** [this] drawn [dp] dp a side, one pixel for a quarter of a dp. */
    private fun Drawable.drawn(dp: Int): Bitmap = Bitmap.createBitmap(dp * 4, dp * 4, Bitmap.Config.ARGB_8888).also {
        setBounds(0, 0, it.width, it.height)
        draw(Canvas(it))
    }

    /** How far, in dp, the parts of [this] that can be seen (more than a shadow does) reach from its middle; 0 when it is empty. */
    private fun Bitmap.reach(): Double {
        var far = 0.0
        for (y in 0 until height) for (x in 0 until width) {
            if (Color.alpha(getPixel(x, y)) > 190) far = maxOf(far, hypot(x + .5 - width / 2.0, y + .5 - height / 2.0) / 4)
        }
        return far
    }

    @Test @Config(sdk = [26, 36]) fun `from Android 8 on the button is whole under every phone's mask`() {
        assertEquals(R.mipmap.ic_launcher, app.applicationInfo.icon)
        assertTrue(file(), file().endsWith(".xml"))
        val icon = app.getDrawable(app.applicationInfo.icon) as AdaptiveIconDrawable

        val back = icon.background.drawn(108)
        for (y in 0 until back.height step 9) for (x in 0 until back.width step 9) assertEquals("nothing behind the button at $x, $y", 255, Color.alpha(back.getPixel(x, y)))

        val button = icon.foreground.drawn(108)
        assertTrue("the button reaches ${button.reach()} dp", button.reach() in 28.0..SAFE)
        // The name on it: white on black, right across the button's face.
        val white = (0 until button.width).filter { x -> (0 until button.height).any { y -> button.getPixel(x, y).let { Color.red(it) > 240 && Color.green(it) > 240 && Color.blue(it) > 240 && hypot(x - 216.0, y - 216.0) < 88 } } }
        assertTrue("the name is ${(white.last() - white.first()) / 4} dp wide", white.last() - white.first() > 34 * 4)
    }

    @Test @Config(sdk = [36]) fun `a themed icon keeps the button's outlines`() {
        val outlines = (app.getDrawable(app.applicationInfo.icon) as AdaptiveIconDrawable).monochrome!!.drawn(108)
        assertTrue("they reach ${outlines.reach()} dp", outlines.reach() in 28.0..SAFE)
        assertEquals("clear between the rim and the name", 0, Color.alpha(outlines.getPixel(216, 216 - 22 * 4)))
    }

    /** Android 7 knows no layers: without a picture of its own it would show the green robot. */
    @Test @Config(sdk = [25]) fun `Android 7 has a picture of its own`() = assertTrue(file(), file().endsWith("/ic_launcher.webp"))

    @Test @Config(sdk = [36]) fun `and it is there for every density`() {
        for ((density, side) in mapOf("mdpi" to 48, "hdpi" to 72, "xhdpi" to 96, "xxhdpi" to 144, "xxxhdpi" to 192)) {
            val picture = BitmapFactory.decodeFile(File("src/main/res/mipmap-$density/ic_launcher.webp").path)
            assertEquals(density, side to side, picture.width to picture.height)
            assertEquals("$density: the corner is clear", 0, Color.alpha(picture.getPixel(0, 0)))
            assertEquals("$density: the middle is not", 255, Color.alpha(picture.getPixel(side / 2, side / 2)))
        }
    }

    /** The status bar keeps only the shape, in a colour of its own: anything but white on clear would become a filled disc. */
    @Test @Config(sdk = [36]) fun `the status bar's icon is an outline`() {
        val icon = app.getDrawable(R.drawable.ic_notification)!!.drawn(24)
        assertTrue("it reaches ${icon.reach()} dp", icon.reach() in 9.0..11.0)
        var clear = 0
        for (y in 0 until icon.height) for (x in 0 until icon.width) {
            val c = icon.getPixel(x, y)
            if (Color.alpha(c) < 10) clear++ else if (Color.alpha(c) == 255) assertEquals(Color.WHITE, c)
        }
        assertTrue("clear: $clear", clear > icon.width * icon.height / 2)
    }

    private companion object {
        /** Whatever shape a phone cuts icons to, it leaves the middle 66 dp whole. */
        const val SAFE = 33.0
    }
}

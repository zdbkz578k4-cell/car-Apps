package app.darb.car.ui.cockpit

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.darb.car.drive.ShownSpeed
import app.darb.car.ui.DrawnScreen
import java.time.Duration
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import net.prototux.aare.R
import net.prototux.aare.ui.theme.CarTheme
import net.prototux.aare.ui.theme.CarThemes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The light on the gauge ends at the speed that's written in its middle: read off the drawn picture, not off the code that draws it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ar-ldrtl-w1280dp-h720dp-land-mdpi", application = android.app.Application::class)
class NeedleTest {
    /** The light in each look: how far from the middle to look for it, and whether it's a bar or a trail behind a bright head. */
    private enum class Light(val look: String, val at: Float, val head: Boolean) { CITY(Look.CITY, 172f - 24f, true), TITANIUM(Look.TITANIUM, 187f, false) }

    @Test fun `the light ends at the written speed`() {
        for (light in Light.entries) for (night in listOf(true, false)) for (miles in listOf(false, true)) {
            val still = picture(light, night, 0, miles)
            val top = if (miles) 110 else 220
            for (speed in listOf(top / 11, top / 4, top / 2 - 7, top / 2 + 9, top * 3 / 4, top)) {
                val moving = picture(light, night, speed, miles)
                val shine = (0..470).map { i -> i / 2f to changed(still, moving, light.at, i / 2f) }
                // From where the scale begins, in degrees; the whole scale is 220 of them.
                val end = if (light.head) shine.maxBy { it.second }.first else shine.last { it.second > 40 }.first
                val written = speed * 220f / top
                assertTrue("$light ${if (night) "by night" else "by day"}: at $speed ${if (miles) "mph" else "km/h"} the light ends at $end degrees, not $written", abs(end - written) <= 2.5f)
            }
        }
    }

    @Test fun `each number stands where the light ends at that speed`() {
        for (miles in listOf(false, true)) {
            var marks = emptyList<String>()
            var parts = emptyList<Float>()
            screen { marks = speedReading(ShownSpeed(0, miles)).marks; parts = marks.map { speedReading(ShownSpeed(it.toInt(), miles)).part } }.use { it.nodes() }
            assertEquals((0..11).map { "${it * if (miles) 10 else 20}" }, marks)
            parts.forEachIndexed { i, part -> assertEquals("at ${marks[i]}", i / 11f, part, .0001f) }
        }
    }

    @Test fun `the instrument's long marks are at the numbers`() {
        val dial = BitmapFactory.decodeResource(RuntimeEnvironment.getApplication().resources, R.drawable.darb_dial_night, BitmapFactory.Options().apply { inScaled = false })
        val unit = dial.width / 520f
        fun bright(degrees: Float) = (0..2).maxOf { i -> grey(dial, dial.width / 2f, dial.height / 2f, (159f + i) * unit, degrees) }
        for (n in 0..11) {
            val on = bright(n * 20f)
            for (beside in listOf(-6f, -3f, 3f, 6f)) assertTrue("the mark at ${n * 20}: $on, and ${bright(n * 20 + beside)} beside it", on > bright(n * 20 + beside) + 60)
        }
    }

    @Test fun `when the light changes the gauge has its new face at once`() {
        for (light in Light.entries) for (night in listOf(true, false)) {
            val (before, after) = listOf(night, !night).map { picture(light, it, 96, false) }
            // As at the start of a drive: nothing has been read yet.
            Pictures::class.java.getDeclaredField("kept").run { isAccessible = true; (get(Pictures) as MutableMap<*, *>).clear() }
            var now by mutableStateOf(night)
            screen { Dressed(light, now, 96, false, atOnce = false) }.use { screen ->
                val late = System.nanoTime() + 20_000_000_000
                val pictures = listOf(night, !night).flatMap { Look.of(CarThemes.byId(light.look), it).gauge.pictures }
                while (!screen.picture().sameAs(before) || pictures.any { id -> listOf(1, 2, 4).none { Pictures.kept(id, it) != null } }) {
                    assertTrue("$light ${if (night) "by night" else "by day"}: the gauge isn't ready, or the other light's not read ahead", System.nanoTime() < late)
                    Thread.sleep(20)
                }
                now = !night
                // The very next picture: there's no time to read anything.
                shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(17))
                val next = Bitmap.createBitmap(1280, 720, Bitmap.Config.ARGB_8888).also { screen.activity.window.decorView.draw(Canvas(it)) }
                assertTrue("$light, from ${if (night) "night to day" else "day to night"}: the first picture isn't the whole gauge", next.sameAs(after))
            }
        }
    }

    private val plan = Plan.of(1280.dp, 720.dp, whole = true)

    private fun screen(content: @Composable () -> Unit) = DrawnScreen(Robolectric.buildActivity(ComponentActivity::class.java).setup(), 1280, 720).also { it.activity.setContent(content = content) }

    private fun picture(light: Light, night: Boolean, speed: Int, miles: Boolean): Bitmap = screen { Dressed(light, night, speed, miles, atOnce = true) }.use { it.picture() }

    @Composable
    private fun Dressed(light: Light, night: Boolean, speed: Int, miles: Boolean, atOnce: Boolean) = CarTheme(night, theme = CarThemes.byId(light.look)) {
        CompositionLocalProvider(LocalLook provides Look.of(CarThemes.byId(light.look), night), LocalPicturesNow provides atOnce, LocalUnit provides plan.unit,
            // Places are reckoned from the left in every language, as in the cockpit.
            LocalLayoutDirection provides LayoutDirection.Ltr) { Box(Modifier.fillMaxSize()) { Gauge(plan, speedReading(ShownSpeed(speed, miles))) { 1f } } }
    }

    /** How much the two pictures differ, [r] units from the gauge's middle and [degrees] past the scale's beginning. */
    private fun changed(a: Bitmap, b: Bitmap, r: Float, degrees: Float): Int {
        val k = plan.unit.value * plan.gauge.r / Dial.RING
        val (x, y) = plan.gauge.x * plan.unit.value to plan.gauge.y * plan.unit.value
        return abs(grey(a, x, y, r * k, degrees) - grey(b, x, y, r * k, degrees))
    }

    private fun grey(b: Bitmap, x: Float, y: Float, r: Float, degrees: Float): Int {
        val a = Math.toRadians(160.0 + degrees)
        val c = b.getPixel((x + r * cos(a)).roundToInt().coerceIn(0, b.width - 1), (y + r * sin(a)).roundToInt().coerceIn(0, b.height - 1))
        val alpha = c ushr 24
        return ((c shr 16 and 255) * 3 + (c shr 8 and 255) * 6 + (c and 255)) / 10 * alpha / 255
    }
}

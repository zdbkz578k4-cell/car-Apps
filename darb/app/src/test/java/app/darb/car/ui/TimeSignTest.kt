package app.darb.car.ui

import android.provider.Settings
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import net.prototux.aare.R
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.theme.CarTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.Locale
import java.util.TimeZone

/** The time and its day/night button share one line of the sign, tight on the smallest screen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ar-ldrtl-w800dp-h480dp-land-mdpi", application = android.app.Application::class)
class TimeSignTest {
    private val zone = TimeZone.getDefault()

    @After fun zoneBack() = TimeZone.setDefault(zone)

    private class Shown(val button: Rect, val time: Rect, val size: Float)

    @Test fun `the button keeps its size and its distance, whatever the time`() {
        val sizes = listOf(20 to 8, 11 to 11, 12 to 45, 0 to 0, 9 to 41).associateWith { (h, m) ->
            val shown = at(h, m)
            assertEquals("$h:$m: as wide as high", shown.button.height, shown.button.width, 0.5f)
            assertEquals("$h:$m: 48 points", 48f, shown.button.width, 0.5f)
            assertTrue("$h:$m: apart by ${shown.time.left - shown.button.right}", shown.time.left - shown.button.right >= 8f)
            shown.size
        }
        assertEquals("the same size from one minute to the next: $sizes", sizes[20 to 8], sizes[11 to 11])
        assertTrue("fewer digits, larger: $sizes", sizes[9 to 41]!! > sizes[12 to 45]!!)
    }

    private fun at(hour: Int, minute: Int): Shown {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        val context = RuntimeEnvironment.getApplication()
        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, "24")
        val now = (20_000L * 24 * 60 + hour * 60 + minute) * 60_000
        val labels = listOf(R.string.darb_day_colors, R.string.darb_night_colors).map(context::getString)
        val clock = String.format(Locale.ROOT, "%d:%02d", hour, minute)
        return DrawnScreen.car {
            CarTheme(night = false) { CompositionLocalProvider(LocalWallClock provides { now }) { RoadHome(CarUiState(), DrawnScreen.noActions, Modifier) } }
        }.use { screen ->
            val nodes = screen.nodes()
            val time = nodes.first { it.words == clock }
            Shown(nodes.first { it.called in labels }.parent!!.boundsInRoot, time.boundsInRoot, time.layout!!.layoutInput.style.fontSize.value)
        }
    }
}

package app.darb.car.ui.cockpit

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.DisposableEffect
import app.darb.car.library.LibraryNow
import net.prototux.aare.ui.car.CarScreen
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The way from a page back home: what's built for it and what isn't. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ar-ldrtl-w1280dp-h720dp-land-mdpi", application = android.app.Application::class)
class WayHomeTest {
    @Before @After fun nothingOpen() = LibraryNow.show(null)

    @Test fun `the page that fades out stays itself, and only one home screen is built`() {
        val state = cockpitState(Look.CITY).apply { screen = CarScreen.Dashboard }
        val begun = mutableListOf<String>()
        cockpit(1280, 720, state, map = { app, m -> DisposableEffect(Unit) { begun += "map of ${app.id}"; onDispose { } }; Box(m) }, app = { app, m ->
            DisposableEffect(app.id) { begun += app.id; onDispose { begun += "${app.id} gone" } }
            Box(m)
        }).use { screen ->
            fun after(page: CarScreen): List<String> { begun.clear(); state.screen = page; screen.settle(); screen.picture(); return begun.toList() }
            screen.picture()
            // One page after another, then home: the map's card is begun once, by the home screen that stays.
            assertEquals(listOf("calls"), after(CarScreen.App("calls")))
            assertEquals(listOf(LibraryNow.APP_ID, "calls gone"), after(CarScreen.App(LibraryNow.APP_ID)))
            assertEquals(listOf("map of maps", "${LibraryNow.APP_ID} gone"), after(CarScreen.Dashboard).sorted())
        }
    }
}

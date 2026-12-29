package app.darb.car.ui

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import app.darb.car.library.LibraryNow
import app.darb.car.library.Section
import net.prototux.aare.R
import net.prototux.aare.ui.car.CarAppEntry
import net.prototux.aare.ui.car.CarAppKind
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.NowPlaying
import net.prototux.aare.ui.theme.CarTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The signs and buttons of the home screen, each pressed by a finger in its middle on the smallest screen. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ar-ldrtl-w800dp-h480dp-land-mdpi", application = android.app.Application::class)
class HomeTouchTest {
    @After fun nothingPlays() = LibraryNow.set(null)

    @Test fun `each does what it says, by day and by night`() {
        for (night in listOf(false, true)) {
            LibraryNow.set(Section.QURAN)
            val asked = mutableListOf<String>()
            val actions = DrawnScreen.actions { what, of -> asked += if (of is CarAppEntry) "$what ${of.id}" else if (of != null) "$what $of" else what }
            val state = CarUiState().apply {
                fun app(id: String, kind: CarAppKind) = CarAppEntry(id, "app", id, Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888), kind)
                apps += app(LibraryNow.APP_ID, CarAppKind.MEDIA)
                apps += app("notifications", CarAppKind.NOTIFICATIONS)
                apps += app("calls", CarAppKind.PHONE)
                activeMediaAppId = LibraryNow.APP_ID
                nowPlaying = NowPlaying(LibraryNow.APP_ID, "سورة الكهف", "ماهر المعيقلي", null, true, 60_000, 1_900_000, SystemClock.elapsedRealtime())
                this.night = night
            }
            DrawnScreen.car { CarTheme(night) { RoadHome(state, actions, Modifier) } }.use { screen ->
                val wanted = mapOf(
                    R.string.media_action_previous to "mediaPrevious", R.string.media_action_pause to "mediaPlayPause", R.string.media_action_next to "mediaNext",
                    (if (night) R.string.darb_day_colors else R.string.darb_night_colors) to "switchDayNight",
                    R.string.darb_sign_quran to "openSection QURAN", R.string.darb_sign_podcast to "openSection PODCAST",
                    R.string.darb_sign_adab to "openSection ADAB", R.string.darb_sign_radio to "openSection RADIO",
                    R.string.darb_sign_maps to "openMaps", R.string.darb_sign_call to "openApp calls",
                    R.string.darb_sign_apps to "openLauncher", R.string.darb_sign_voice to "assistant",
                ).mapKeys { (name, _) -> screen.activity.getString(name) }
                val done = wanted.mapValues { (name, _) ->
                    asked.clear()
                    val shown = screen.nodes().last { it.words == name || it.called == name }
                    screen.press(generateSequence(shown) { it.parent }.first { SemanticsActions.OnClick in it.config })
                    asked.joinToString()
                }
                assertEquals(if (night) "by night" else "by day", wanted, done)
            }
        }
    }
}

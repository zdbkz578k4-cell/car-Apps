package app.darb.car.ui

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.compose.ui.Modifier
import app.darb.car.library.LibraryNow
import app.darb.car.library.Section
import net.prototux.aare.ui.car.CarAppEntry
import net.prototux.aare.ui.car.CarAppKind
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.NowPlaying
import net.prototux.aare.ui.theme.CarTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What the home screen's sign says of what plays, read off the screen itself. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ar-ldrtl-w800dp-h480dp-land-mdpi", application = android.app.Application::class)
class PlayerSignTest {
    @After fun nothingPlays() = LibraryNow.set(null)

    @Test fun `a surah that is still loading isn't a broadcast`() {
        val sign = sign(Section.QURAN, playing("سورة البقرة", lengthMs = 0, playing = false, playWanted = true))
        assertFalse("$sign", "مباشر" in sign)
        assertTrue("$sign", "0:00" in sign)
    }

    @Test fun `it goes on from its place, then shows its length`() {
        val loading = sign(Section.QURAN, playing("سورة الكهف", atMs = 432_000, lengthMs = 0, playing = false, playWanted = true))
        assertTrue("$loading", "7:12" in loading)
        val loaded = sign(Section.QURAN, playing("سورة الكهف", atMs = 432_000, lengthMs = 1_900_000, playing = false))
        assertTrue("$loaded", "7:12" in loaded && "31:40" in loaded)
    }

    @Test fun `the time of an episode heard faster goes by faster`() {
        fun at(speed: Float) = sign(Section.PODCAST, NowPlaying(LibraryNow.APP_ID, "حلقة", "", null, true, 60_000, 3_600_000,
            SystemClock.elapsedRealtime() - 60_200, speed = speed))
        at(1f).let { assertTrue("$it", "2:00" in it) }
        at(1.5f).let { assertTrue("$it", "2:30" in it) }
    }

    @Test fun `a station is live, and has no time`() {
        val sign = sign(Section.RADIO, playing("إذاعة القرآن الكريم", atMs = 16_000, lengthMs = 0, playing = true))
        assertTrue("$sign", "مباشر" in sign)
        assertFalse("$sign", "0:16" in sign)
    }

    @Test fun `another app that gives no length isn't called live`() {
        // The radio was on before the other app took over.
        val sign = sign(Section.RADIO, playing("مقطع", atMs = 16_000, lengthMs = 0, playing = false, app = "media:other.app"))
        assertFalse("$sign", "مباشر" in sign)
        assertTrue("$sign", "0:16" in sign)
    }

    @Test fun `the button stops what is still loading`() {
        val loading = sign(Section.QURAN, playing("سورة البقرة", lengthMs = 0, playing = false, playWanted = true))
        assertTrue("$loading", "إيقاف مؤقت" in loading && "تشغيل" !in loading)
        val paused = sign(Section.QURAN, playing("سورة البقرة", lengthMs = 90_000, playing = false))
        assertTrue("$paused", "تشغيل" in paused && "إيقاف مؤقت" !in paused)
        // The strip beside the pages has the same sign, without words for it: only its state is told here.
        assertEquals(true, playing("سورة البقرة", lengthMs = 0, playing = true).playWanted)
    }

    @Test fun `a sound that takes long to come is said to be loading`() {
        val by = "ماهر المعيقلي"
        val loading = "جارٍ التحميل"
        fun surah(playing: Boolean, playWanted: Boolean) = playing("سورة الفاتحة", lengthMs = 0, playing = playing, playWanted = playWanted, by = by)
        LibraryNow.set(Section.QURAN)
        val state = stateWith(surah(playing = false, playWanted = true))
        home(state).use { screen ->
            screen.said().let { assertTrue("$it", by in it && loading !in it) }
            // The screen's own waits are in real time.
            var said = emptySet<String>()
            for (i in 1..80) if (loading !in said) { Thread.sleep(100); said = screen.said() }
            assertTrue("$said", loading in said && by !in said)
            // Heard, or no longer asked for: nothing is on its way.
            state.nowPlaying = surah(playing = true, playWanted = true)
            screen.said().let { assertTrue("$it", by in it && loading !in it) }
            state.nowPlaying = surah(playing = false, playWanted = false)
            screen.said().let { assertTrue("$it", by in it && loading !in it) }
        }
    }

    @Test fun `who recites is written whole, and how only where it fits`() {
        fun by(who: String) = sign(Section.QURAN, playing("سورة البقرة", lengthMs = 90_000, playing = true, by = who))
        assertTrue("عبدالرحمن السديس" in by("عبدالرحمن السديس · حفص عن عاصم، مرتل"))
        assertTrue("الحصري · ورش" in by("الحصري · ورش"))
    }

    private fun playing(title: String, atMs: Long = 0, lengthMs: Long, playing: Boolean, playWanted: Boolean = playing, app: String = LibraryNow.APP_ID, by: String = "") =
        NowPlaying(app, title, by, null, playing, atMs, lengthMs, SystemClock.elapsedRealtime(), playWanted)

    /** Everything written or named on the home screen while [np] plays. */
    private fun sign(section: Section, np: NowPlaying): Set<String> {
        LibraryNow.set(section)
        return home(stateWith(np)).use { it.said() }
    }

    private fun stateWith(np: NowPlaying) = CarUiState().apply {
        apps += CarAppEntry(np.appId, "app", "تطبيق", Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888), CarAppKind.MEDIA)
        activeMediaAppId = np.appId
        nowPlaying = np
    }

    private fun home(state: CarUiState) = DrawnScreen.car { CarTheme(night = false) { RoadHome(state, DrawnScreen.noActions, Modifier) } }

    private fun DrawnScreen<*>.said(): Set<String> = nodes().flatMap { listOfNotNull(it.words, it.called) }.toSet()
}

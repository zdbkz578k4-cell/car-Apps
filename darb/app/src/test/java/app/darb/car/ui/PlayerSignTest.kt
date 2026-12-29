package app.darb.car.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import app.darb.car.library.LibraryNow
import app.darb.car.library.Section
import net.prototux.aare.ui.car.CarActions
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
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.lang.reflect.Proxy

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

    private fun playing(title: String, atMs: Long = 0, lengthMs: Long, playing: Boolean, playWanted: Boolean = playing, app: String = LibraryNow.APP_ID) =
        NowPlaying(app, title, "", null, playing, atMs, lengthMs, SystemClock.elapsedRealtime(), playWanted)

    /** Everything written or named on the home screen while [np] plays. */
    private fun sign(section: Section, np: NowPlaying): Set<String> {
        LibraryNow.set(section)
        val state = CarUiState().apply {
            apps += CarAppEntry(np.appId, "app", "تطبيق", Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888), CarAppKind.MEDIA)
            activeMediaAppId = np.appId
            nowPlaying = np
        }
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        activity.get().setContent { CarTheme(night = false) { RoadHome(state, noActions, Modifier) } }
        val window = activity.get().window.decorView
        window.measure(View.MeasureSpec.makeMeasureSpec(800, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY))
        window.layout(0, 0, 800, 480)
        window.draw(Canvas(Bitmap.createBitmap(800, 480, Bitmap.Config.ARGB_8888)))
        shadowOf(Looper.getMainLooper()).idle()
        return words(root(window)!!.semanticsOwner.rootSemanticsNode).also { activity.pause().stop().destroy() }
    }

    private fun root(view: View): ViewRootForTest? = view as? ViewRootForTest
        ?: (view as? ViewGroup)?.let { group -> (0 until group.childCount).firstNotNullOfOrNull { root(group.getChildAt(it)) } }

    private fun words(node: SemanticsNode): Set<String> =
        node.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text }.toSet() +
            node.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() + node.children.flatMap(::words)

    private val noActions = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(CarActions::class.java)) { _, _, _ -> null } as CarActions
}

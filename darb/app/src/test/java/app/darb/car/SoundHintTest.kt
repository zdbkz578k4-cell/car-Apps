package app.darb.car

import android.content.ComponentName
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import net.prototux.aare.Settings
import net.prototux.aare.host.CarRuntime
import net.prototux.aare.media.MediaApp
import net.prototux.aare.media.MediaHub
import net.prototux.aare.media.PlaybackInfo
import net.prototux.aare.ui.car.CarAppEntry
import net.prototux.aare.ui.car.CarAppKind
import net.prototux.aare.ui.car.CarScreen
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The card "Car audio" over the car screen: who needs it, and how often. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class SoundHintTest {
    private var said = 0
    private val hint = SoundHint { said++ }
    private fun app(pkg: String, kind: CarAppKind) = CarAppEntry("$kind:$pkg", pkg, pkg, null, kind)

    @Test fun `who listens to Darb's library alone is never told`() {
        hint.passes = false
        repeat(5) {
            hint.opened(app(OWN, CarAppKind.MEDIA), OWN)
            hint.plays(OWN, OWN)
            hint.passes = false   // the library paused, and the phone's sound is looked for again
        }
        assertEquals(0, said)
    }

    @Test fun `another app opened is a reason, once a drive`() {
        hint.passes = false
        hint.opened(app("music", CarAppKind.MEDIA), OWN)
        assertEquals(1, said)
        hint.passes = false
        hint.opened(app("maps", CarAppKind.NAVIGATION), OWN)
        hint.plays("music", OWN)
        assertEquals(1, said)
    }

    @Test fun `another app that plays already as the car joins is a reason too`() {
        hint.plays("music", OWN)
        assertEquals("the car's sound isn't known yet", 0, said)
        hint.passes = false
        assertEquals(1, said)
    }

    @Test fun `as long as the phone's apps are heard there's nothing to tell`() {
        hint.passes = true
        hint.opened(app("music", CarAppKind.MEDIA), OWN)
        assertEquals(0, said)
        hint.passes = false
        assertEquals("the permission was taken back on the phone", 1, said)
    }

    @Test fun `only what sounds on the phone counts`() {
        val sounds = CarAppKind.entries.filter { kind ->
            var told = false
            SoundHint { told = true }.apply { passes = false; opened(app("other", kind), OWN) }
            told
        }
        assertEquals(setOf(CarAppKind.NAVIGATION, CarAppKind.MEDIA, CarAppKind.TEMPLATED, CarAppKind.STANDALONE, CarAppKind.BROWSER, CarAppKind.PHONE_SCREEN), sounds.toSet())
    }

    @Test fun `every app opened on the car screen is told of, alone or beside another`() {
        val context = RuntimeEnvironment.getApplication()
        val scope = CoroutineScope(Dispatchers.Unconfined)
        try {
            val runtime = CarRuntime(context, scope, Settings(context), Hub(), primary = false)
            val opened = ArrayList<String>()
            runtime.onOpened = { opened += it.packageName }
            val music = app("music", CarAppKind.MEDIA)
            val maps = app("maps", CarAppKind.NAVIGATION)
            runtime.ui.apps += listOf(music, maps)
            runtime.actions.openApp(music)
            assertEquals(listOf("music"), opened)
            runtime.ui.splitScreenSetting = true
            runtime.ui.screen = CarScreen.App(music.id)
            runtime.actions.openBeside(maps)
            assertEquals(listOf("music", "maps"), opened)
        } finally {
            scope.cancel()
        }
    }

    private class Hub : MediaHub {
        override val apps = MutableStateFlow(listOf(MediaApp("music", ComponentName("music", "Player"), "music", null)))
        override val playback = MutableStateFlow<PlaybackInfo?>(null)
        override fun select(app: MediaApp) {}
        override fun playPause() {}
        override fun next() {}
        override fun previous() {}
        override fun pause() {}
        @Composable override fun Screen(app: MediaApp, driving: Boolean, modifier: Modifier, onShowVideo: (() -> Unit)?) {}
        override fun release() {}
    }

    private companion object { const val OWN = "app.darb.car" }
}

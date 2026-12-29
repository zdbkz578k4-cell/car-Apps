package app.darb.car

import android.content.ComponentName
import android.graphics.Bitmap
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** Which media app the home screen's sign takes up when a car joins. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class LastMediaAppTest {
    private class Hub(vararg packages: String) : MediaHub {
        override val apps = MutableStateFlow(packages.map { MediaApp(it, ComponentName(it, "Library"), it, null) })
        override val playback = MutableStateFlow<PlaybackInfo?>(null)
        var selected: String? = null
        var presses = 0
        override fun select(app: MediaApp) { selected = app.packageName }
        override suspend fun awaitConnection(timeoutMs: Long) = true
        override fun playPause() { presses++ }
        override fun next() {}
        override fun previous() {}
        override fun pause() {}
        @Composable override fun Screen(app: MediaApp, driving: Boolean, modifier: Modifier, onShowVideo: (() -> Unit)?) {}
        override fun release() {}
    }

    private val context = RuntimeEnvironment.getApplication()
    private val settings = Settings(context)
    private val scope = CoroutineScope(Dispatchers.Unconfined)
    private val own = context.packageName

    @After fun close() = scope.cancel()

    /** A drive: the car joins, and what happens then is told by [hub]. */
    private fun joins(hub: Hub, play: Boolean = false) = CarRuntime(context, scope, settings, hub, primary = false).also { it.resumeMedia(play) }

    @Test fun `before any was used it's Darb's own, and it stays quiet`() {
        for (play in listOf(false, true)) {
            val hub = Hub("other", own)
            joins(hub, play)
            assertEquals(own, hub.selected)
            assertEquals(0, hub.presses)
        }
        assertNull(settings.lastMediaApp)
    }

    @Test fun `play pressed is enough for the next drive to go on with it`() {
        val first = Hub("other", own)
        joins(first).apply {
            ui.apps += CarAppEntry("media:$own", own, own, Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888), CarAppKind.MEDIA)
            ui.activeMediaAppId = "media:$own"
            actions.mediaPlayPause()
        }
        assertEquals(1, first.presses)
        val next = Hub("other", own)
        joins(next, play = true)
        assertEquals(own, next.selected)
        assertEquals(1, next.presses)
    }

    @Test fun `another app chosen last is the one taken up`() {
        settings.lastMediaApp = "other"
        val hub = Hub("other", own)
        joins(hub)
        assertEquals("other", hub.selected)
        assertEquals(0, hub.presses)
    }
}

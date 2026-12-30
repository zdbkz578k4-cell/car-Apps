package app.darb.car

import android.content.ComponentName
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import net.prototux.aare.media.MediaApp
import net.prototux.aare.media.MediaHub
import net.prototux.aare.media.PlaybackInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The big play button at the start of a drive, when no media app is connected yet. */
class LastHeardTest {
    /** A player that, like the real one, loses a press that comes before it's connected. */
    private class Hub : MediaHub {
        override val apps = MutableStateFlow<List<MediaApp>>(emptyList())
        override val playback = MutableStateFlow<PlaybackInfo?>(null)
        var selected: String? = null
        var connected = CompletableDeferred<Boolean>()
        var presses = 0
        val chosen = mutableListOf<String>()

        override fun select(app: MediaApp) { selected = app.packageName }
        override suspend fun awaitConnection(timeoutMs: Long) = connected.await()
        override fun playPause() {
            if (playback.value == null && !(connected.isCompleted && selected != null)) return
            presses++
            playback.value = info(playing = playback.value?.playWanted != true)
        }

        /** The app is there, with what was on last, paused. */
        fun connects() { playback.value = info(playing = false); connected.complete(true) }

        private fun info(playing: Boolean) = PlaybackInfo(selected.orEmpty(), "سورة البقرة", "", "", null, playing, 0, 1000, 0)
        override fun play(mediaId: String) { if (connected.isCompleted) chosen += mediaId }
        override fun next() {}
        override fun previous() {}
        override fun pause() {}
        @Composable override fun Screen(app: MediaApp, driving: Boolean, modifier: Modifier, onShowVideo: (() -> Unit)?) {}
        override fun release() {}
    }

    private val hub = Hub()
    private val last = LastHeard(hub, CoroutineScope(Dispatchers.Unconfined))
    private fun found(vararg packages: String) { hub.apps.value = packages.map { MediaApp(it, ComponentName(it, "Library"), it, null) } }

    @Test fun `pressed before anything is connected, it plays once it is`() {
        found("other", "darb")
        last.playPause("darb")
        assertEquals("darb", hub.selected)
        hub.connects()
        assertEquals(true, hub.playback.value?.playWanted)
        assertEquals(1, hub.presses)
    }

    @Test fun `something chosen on the home screen plays once its app is connected, only the last one`() {
        found("other", "darb")
        last.play("darb", "radio/1")
        last.play("darb", "podcast/2")
        assertEquals("darb", hub.selected)
        assertEquals(emptyList<String>(), hub.chosen)
        hub.connects()
        assertEquals(listOf("podcast/2"), hub.chosen)
        assertEquals("nothing is pressed besides", 0, hub.presses)
    }

    @Test fun `pressed again meanwhile, it still plays`() {
        found("darb")
        last.playPause("darb"); last.playPause("darb")
        hub.connects()
        assertEquals(true, hub.playback.value?.playWanted)
        assertEquals(1, hub.presses)
    }

    @Test fun `once something is on, it's the player's own button`() {
        found("darb")
        last.playPause("darb"); hub.connects()
        last.playPause("darb")
        assertEquals(false, hub.playback.value?.playWanted)
        last.playPause("darb")
        assertEquals(true, hub.playback.value?.playWanted)
    }

    @Test fun `as the car joins, what was on is shown and stays paused`() {
        last.takeUp("darb", play = false)
        assertNull("the phone's apps aren't known yet", hub.selected)
        found("darb")
        assertEquals("darb", hub.selected)
        hub.connects()
        assertEquals(false, hub.playback.value?.playWanted)
        assertEquals(0, hub.presses)
    }

    @Test fun `a slow phone may take its time to find its apps`() {
        for (play in listOf(false, true)) {
            val hub = Hub()
            LastHeard(hub, CoroutineScope(Dispatchers.Unconfined), waitMs = 20).takeUp("darb", play)
            Thread.sleep(100)
            hub.apps.value = listOf(MediaApp("darb", ComponentName("darb", "Library"), "darb", null))
            assertEquals("darb", hub.selected)
            hub.connects()
            assertEquals(play, hub.playback.value?.playWanted)
        }
    }

    @Test fun `an app that's gone isn't waited for`() {
        last.takeUp("gone", play = true)
        found("darb")
        found("darb", "gone")
        assertNull("put back during the drive, it doesn't take over", hub.selected)
    }

    @Test fun `with the setting to go on, it plays by itself`() {
        last.takeUp("darb", play = true); found("darb"); hub.connects()
        assertEquals(true, hub.playback.value?.playWanted)
    }

    @Test fun `a press while it's being taken up isn't lost`() {
        last.takeUp("darb", play = false)
        last.playPause("darb")
        found("darb"); hub.connects()
        assertEquals(true, hub.playback.value?.playWanted)
        assertEquals(1, hub.presses)
    }

    @Test fun `an app that can't be reached is left alone, and can be tried again`() {
        found("darb")
        last.playPause("darb")
        hub.connected.complete(false)
        assertNull(hub.playback.value)
        hub.connected = CompletableDeferred()
        last.playPause("darb"); hub.connects()
        assertEquals(true, hub.playback.value?.playWanted)
    }
}

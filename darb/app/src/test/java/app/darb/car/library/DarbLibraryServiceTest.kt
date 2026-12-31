package app.darb.car.library

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.IInterface
import android.os.Looper
import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaBrowser
import androidx.media3.session.MediaController
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.SessionError
import androidx.media3.session.SessionToken
import app.darb.car.LastHeard
import app.darb.car.library.player.AudioCache
import app.darb.car.library.sound.CarSound
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import net.prototux.aare.aap.pcm.PcmFormat
import net.prototux.aare.media.ArtLoader
import net.prototux.aare.media.DefaultMediaHub
import net.prototux.aare.media.MediaApp
import net.prototux.aare.media.MediaConnection
import net.prototux.aare.player.CarPlayerAudio
import net.prototux.aare.ui.car.placeNow
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.io.File
import java.io.IOException
import java.lang.reflect.Proxy
import java.time.Duration
import kotlin.math.abs

/**
 * The library's service as a car screen uses it: connected to by a media browser, with the app's own
 * lists and strings, a player that reads from a server, and a car that takes its sound.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ar", application = android.app.Application::class)
class DarbLibraryServiceTest {
    private lateinit var context: Context
    private lateinit var server: SoundServer
    private lateinit var service: ServiceController<DarbLibraryService>
    private lateinit var browser: MediaBrowser
    private val notices = ArrayList<String>()
    private val changedLists = ArrayList<String>()
    private var car: Car? = null

    @Before fun open() {
        context = RuntimeEnvironment.getApplication()
        Web.open = { throw IOException("the tests don't read the sites") }
        server = SoundServer()
        // The app's own list of reciters, their recordings at the test's server.
        val reciters = context.assets.open("darb/reciters.json").bufferedReader().readText()
        File(context.filesDir, "darb").mkdirs()
        File(context.filesDir, "darb/reciters.json").writeText(Regex("\"server\":\\s*\"https://[^/\"]+/").replace(reciters) { "\"server\":\"${server.url}" })
        start()
    }

    @After fun close() {
        server.holdAfter = null
        stop()
        car?.leave()
        server.close()
        AudioCache.of(context).release()
        AudioCache::class.java.getDeclaredField("cache").apply { isAccessible = true }.set(null, null)
    }

    private fun start() {
        service = Robolectric.buildService(DarbLibraryService::class.java).create()
        answers(service.get().onBind(asked())!!)
        browser = await(MediaBrowser.Builder(context, SessionToken(context, component())).setListener(object : MediaBrowser.Listener {
            override fun onChildrenChanged(browser: MediaBrowser, parentId: String, itemCount: Int, params: MediaLibraryService.LibraryParams?) { changedLists += parentId }
            override fun onError(controller: MediaController, sessionError: SessionError) { notices += sessionError.message }
        }).buildAsync())
    }

    private fun component() = ComponentName(context, DarbLibraryService::class.java)
    private fun asked() = Intent(MediaLibraryService.SERVICE_INTERFACE).setComponent(component())

    private fun stop() {
        browser.release()
        pump(50)
        service.destroy()
        pump(50)
    }

    // ------------------------------------------------------------------ time

    /** Lets the app's main thread and its clock go on for [ms] of real time. */
    private fun pump(ms: Long) {
        val end = System.nanoTime() + ms * 1_000_000
        do {
            ShadowSystemClock.advanceBy(Duration.ofMillis(5))
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(5)
        } while (System.nanoTime() < end)
    }

    private fun until(what: String, seconds: Int = 15, condition: () -> Boolean) {
        val end = System.nanoTime() + seconds * 1_000_000_000L
        while (!condition()) {
            if (System.nanoTime() > end) throw AssertionError("still not: $what. ${told()}")
            pump(10)
        }
    }

    /** Heard for a good while: by the app's clock too, which falls behind the sound here when the computer is busy. */
    private fun wellInto() {
        until("it's heard", seconds = 30) { browser.isPlaying }
        val since = SystemClock.elapsedRealtime()
        until("well into it", seconds = 30) { browser.currentPosition > 4_000 && SystemClock.elapsedRealtime() - since > 4_000 }
    }

    private fun told() = "state ${browser.playbackState}, playWhenReady ${browser.playWhenReady}, held back ${browser.playbackSuppressionReason}, " +
        "at ${browser.currentPosition}, ${browser.currentMediaItem?.mediaId}, error ${browser.playerError?.message}, notices $notices, asked ${server.asked.takeLast(5)}"

    private fun <T> await(future: ListenableFuture<T>): T {
        val end = System.nanoTime() + 15_000_000_000L
        while (!future.isDone) {
            if (System.nanoTime() > end) throw AssertionError("no answer")
            pump(5)
        }
        return future.get()
    }

    // ------------------------------------------------------------------ the car

    /** A car that takes the library's sound at the pace it plays it. */
    private class Car {
        private val source = CarSound.Source(FORMAT).also { it.start() }
        @Volatile private var here = true
        /** It takes no sound for a while. */
        @Volatile var stalls = false
        /** What it heard last, by its tone; 0 for silence. */
        @Volatile var tone = 0
            private set

        private val thread = Thread({
            val part = ByteArray(FORMAT.bytesFor(100))
            while (here) {
                if (stalls) { Thread.sleep(20); continue }
                val n = source.read(part, 0, part.size)
                if (n < 0) break
                tone = toneOf(part)
            }
        }, "the car").also { it.isDaemon = true; it.start() }

        fun leave() {
            here = false
            source.release()
            thread.join(1_000)
            CarPlayerAudio.listener = null
            CarPlayerAudio.mediaFormat = null
        }

        private fun toneOf(pcm: ByteArray): Int {
            var ups = 0
            var before = 0
            var loudest = 0
            for (i in 0 until pcm.size - 3 step 4) {
                val s = (pcm[i].toInt() and 0xff) or (pcm[i + 1].toInt() shl 8)
                loudest = maxOf(loudest, abs(s))
                if (before < 0 && s >= 0) ups++
                before = s
            }
            return if (loudest < 500) 0 else ups * 10
        }

        companion object { val FORMAT = PcmFormat(48_000, 2) }
    }

    private fun carArrives() {
        CarPlayerAudio.mediaFormat = Car.FORMAT
        CarPlayerAudio.listener = {}
        car = Car()
        pump(30)
    }

    private fun carLeaves() {
        car?.leave()
        car = null
        pump(30)
    }

    /** Heard in the car, and known to the screens: the sound has a thread of its own, and may be there before the word of it. */
    private fun heard(surah: Int) = {
        browser.isPlaying && browser.currentMediaItem?.mediaId?.substringAfterLast('/') == "$surah" && abs((car?.tone ?: 0) - SoundServer.tone(surah)) <= 10
    }

    private fun current(): Int = browser.currentMediaItem!!.mediaId.substringAfterLast('/').toInt()

    // ------------------------------------------------------------------ what a screen does

    private fun list(id: String): List<MediaItem> {
        val all = ArrayList<MediaItem>()
        var page = 0
        while (true) {
            val answer: LibraryResult<com.google.common.collect.ImmutableList<MediaItem>> = await(browser.getChildren(id, page++, 50, null))
            assertEquals("list $id", LibraryResult.RESULT_SUCCESS, answer.resultCode)
            all += answer.value!!
            if (answer.value!!.size < 50) return all
        }
    }

    private fun choose(item: MediaItem) {
        browser.setMediaItem(item)
        browser.play()
        browser.prepare()
    }

    private fun title(item: MediaItem) = item.mediaMetadata.title.toString()

    /** The first reciter of the Quran's tab, and their surahs. */
    private fun surahs(): List<MediaItem> {
        val reciter = list("quran").first { it.mediaMetadata.isBrowsable == true }
        val inside = list(reciter.mediaId)
        return if (inside.first().mediaMetadata.isPlayable == true) inside else list(inside.first().mediaId)
    }

    // ------------------------------------------------------------------

    @Test fun `the four sections are its tabs, with their names and icons`() {
        val root = await(browser.getLibraryRoot(null)).value!!
        assertEquals("دروب", title(root))
        val tabs = list(root.mediaId)
        assertEquals(listOf("القرآن", "بودكاست", "أدب", "الراديو"), tabs.map(::title))
        assertTrue(tabs.all { it.mediaMetadata.isBrowsable == true && it.mediaMetadata.isPlayable == false })
        for (tab in tabs) {
            val uri = tab.mediaMetadata.artworkUri!!
            assertEquals("android.resource", uri.scheme)
            assertEquals(context.packageName, uri.authority)
            assertTrue(tab.mediaId, context.resources.getIdentifier(uri.pathSegments[1], uri.pathSegments[0], context.packageName) != 0)
            assertTrue(list(tab.mediaId).isNotEmpty())
        }
    }

    @Test fun `a surah plays in the car, and the next one after it`() {
        carArrives()
        val surahs = surahs()
        assertEquals(114, surahs.size)
        choose(surahs[1])
        until("the second surah in the car", condition = heard(2))
        assertTrue(browser.isPlaying)
        assertTrue("the car's channel is asked for", CarPlayerAudio.library)
        assertEquals("سورة البقرة", browser.mediaMetadata.title.toString())
        assertEquals(114, browser.mediaItemCount)
        assertEquals(Section.QURAN, LibraryNow.section.value)

        browser.seekToNext()
        until("the third", condition = heard(3))
        browser.pause()
        until("paused") { !browser.isPlaying && !CarPlayerAudio.library }
        until("silence") { car!!.tone == 0 }
        browser.play()
        until("on again", condition = heard(3))
    }

    @Test fun `it goes from the phone to the car, and stops when the car leaves`() {
        choose(surahs()[2])
        // The phone here plays as fast as it's given the sound, one surah after another: whichever is on goes to the car.
        until("playing on the phone") { browser.isPlaying }
        assertFalse("the car isn't there yet", CarPlayerAudio.toCar.value)
        carArrives()
        until("in the car") { heard(current())() }
        assertTrue(browser.isPlaying)
        val surah = current()

        carLeaves()
        until("stopped") { !browser.playWhenReady }
        val left = browser.currentPosition
        pump(500)
        assertEquals(left, browser.currentPosition)
        assertEquals(surah, current())
        carArrives()
        browser.play()
        until("in the car again", condition = heard(surah))
        assertTrue("${browser.currentPosition} after $left", browser.currentPosition in left - 1_000..left + 5_000)
        carLeaves()
        browser.play()
        until("on the phone") { browser.isPlaying && !CarPlayerAudio.toCar.value }
    }

    @Test fun `what a site doesn't have is left out, and said`() {
        carArrives()
        server.answers[4] = 404
        val surahs = surahs()
        choose(surahs[3])
        until("the one after it", condition = heard(5))
        assertEquals(surahs[4].mediaId, browser.currentMediaItem?.mediaId)
        assertTrue(notices.toString(), notices.single().contains("سورة النساء"))
        assertNull(browser.playerError)
    }

    @Test fun `a site in trouble stops it with a reason, and play tries again`() {
        carArrives()
        server.answers[4] = 503
        choose(surahs()[3])
        until("an error", seconds = 40) { browser.playerError != null }
        assertEquals(context.getString(net.prototux.aare.R.string.darb_lib_no_answer), browser.playerError?.message)
        assertEquals(Player.STATE_IDLE, browser.playbackState)
        assertFalse(CarPlayerAudio.library)

        server.answers.clear()
        // What the car screen's play button does.
        assertTrue(androidx.media3.common.util.Util.shouldShowPlayButton(browser))
        androidx.media3.common.util.Util.handlePlayButtonAction(browser)
        until("the surah", condition = heard(4))
        assertNull(browser.playerError)
    }

    @Test fun `a road without a network is waited out`() {
        carArrives()
        server.silent = true
        choose(surahs()[5])
        until("a word about it") { notices.isNotEmpty() }
        assertTrue(browser.playWhenReady)
        assertNull(browser.playerError)
        pump(3_000)
        server.silent = false
        until("the surah", seconds = 20, condition = heard(6))
        assertEquals(1, notices.size)
    }

    @Test fun `a wait for the road isn't a stop to the lists`() {
        carArrives()
        await(browser.subscribe("quran", null))
        val surah = surahs()[1]
        server.holdAfter = 5
        choose(surah)
        until("the surah", condition = heard(2))
        changedLists.clear()
        until("no more of it") { browser.playbackState == Player.STATE_BUFFERING }
        pump(300)
        assertTrue(browser.playWhenReady)
        assertEquals(emptyList<String>(), changedLists)
        browser.pause()
        until("it's left there, and the list says so") { "quran" in changedLists }
        server.holdAfter = null
    }

    @Test fun `play with nothing chosen goes on with what was on last`() {
        carArrives()
        val surah = surahs()[6]
        choose(surah)
        wellInto()
        stop()
        notices.clear()
        start()
        until("it's there again, waiting") { browser.currentMediaItem?.mediaId == surah.mediaId }
        assertFalse(browser.playWhenReady)
        androidx.media3.common.util.Util.handlePlayPauseButtonAction(browser)
        until("the same surah", condition = heard(7))
    }

    @Test fun `the car's screens know the place of what plays faster, or stalls`() {
        carArrives()
        choose(surahs()[1])
        until("a surah", condition = heard(2))
        browser.setPlaybackSpeed(1.5f)
        val scope = CoroutineScope(SupervisorJob())
        val app = MediaApp(context.packageName, ComponentName(context, DarbLibraryService::class.java), "دروب", null)
        val screens = MediaConnection(context, scope, app, ArtLoader(context)).also { it.connect() }
        try {
            fun info() = screens.state.value.info
            fun off() = info()!!.let { placeNow(it.positionMs, it.playing, it.sampledAtMs, SystemClock.elapsedRealtime(), it.speed) } - browser.currentPosition
            until("the screens know the pace") { info()?.playing == true && info()?.speed == 1.5f }
            pump(2_500)
            assertTrue("off by ${off()} ms. ${told()}", abs(off()) < 700)
            car!!.stalls = true
            pump(14_000)
            assertTrue("playing, as far as it says", browser.isPlaying)
            // Counted on, it would be a good 16 seconds.
            assertTrue("off by ${off()} ms after a stall. ${told()}", abs(off()) < 8_000)
        } finally {
            screens.release()
            scope.cancel()
        }
    }

    /** The car session's own way to the library, on a phone that answers as [binder] does. */
    private fun joinedThrough(binder: IBinder, test: (DefaultMediaHub, LastHeard) -> Unit) {
        answers(binder)
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val hub = DefaultMediaHub(context, scope)
        try {
            until("the library is found") { hub.apps.value.any { it.packageName == context.packageName } }
            test(hub, LastHeard(hub, scope).also { it.takeUp(context.packageName, play = false) })
        } finally {
            hub.release()
            scope.cancel()
        }
    }

    private fun answers(binder: IBinder) = shadowOf(RuntimeEnvironment.getApplication()).setComponentNameAndServiceForBindService(component(), binder)

    /** So much of the phone's time goes by, without waiting for it. */
    private fun later(ms: Long) = repeat((ms / 100).toInt()) {
        ShadowSystemClock.advanceBy(Duration.ofMillis(100))
        shadowOf(Looper.getMainLooper()).idle()
    }

    @Test fun `a phone busy with the car just joined has its time to answer`() {
        carArrives()
        val real = service.get().onBind(asked())!!
        val type = Class.forName("androidx.media3.session.IMediaSessionService")
        val main = Handler(Looper.getMainLooper())
        // Hears the call at once, and gets round to it twenty seconds later.
        val busy = Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, call, with -> main.postDelayed({ call.invoke(real, *with) }, 20_000); null }
        joinedThrough(Binder().apply { attachInterface(busy as IInterface, type.name) }) { hub, last ->
            later(15_000)
            assertTrue("${hub.connection.value?.status?.value}", hub.connection.value?.status?.value is MediaConnection.Status.Connecting)
            last.playPause(context.packageName)
            later(6_000)
            until("it plays, pressed once", condition = heard(1))
        }
    }

    @Test fun `a press on play tries again when the library couldn't be reached`() {
        carArrives()
        joinedThrough(Binder()) { hub, last ->
            later(90_000)
            assertTrue("${hub.connection.value?.status?.value}", hub.connection.value?.status?.value is MediaConnection.Status.Failed)
            answers(service.get().onBind(asked())!!)
            last.playPause(context.packageName)
            until("it plays, pressed once", condition = heard(1))
        }
    }

    @Test fun `the phone's sound refused is no reason not to play in the car`() {
        carArrives()
        shadowOf(context.getSystemService(AudioManager::class.java)).setNextFocusRequestResponse(AudioManager.AUDIOFOCUS_REQUEST_FAILED)
        choose(surahs()[7])
        until("the surah all the same", condition = heard(8))
        assertTrue(browser.playWhenReady)
    }

    @Test fun `its own buttons follow what plays`() {
        carArrives()
        choose(surahs()[0])
        until("a surah", condition = heard(1))
        fun buttons() = browser.mediaButtonPreferences.map { it.displayName.toString() }
        assertEquals(listOf("كرّر السورة", "أضف إلى مفضّلتك"), buttons())
        browser.mediaButtonPreferences.first().executeAction(browser)
        until("repeating") { browser.repeatMode == Player.REPEAT_MODE_ONE && buttons().first() == "أوقف التكرار" }
    }

    @Test fun `the heart keeps what plays, for the home screen to play again`() {
        carArrives()
        choose(surahs()[1])
        until("a surah", condition = heard(2))
        val library = DarbLibrary.of(context)
        val id = browser.currentMediaItem!!.mediaId
        assertFalse(id in library.kept)
        browser.mediaButtonPreferences.last().executeAction(browser)
        until("kept") { browser.mediaButtonPreferences.last().displayName.toString() == "أزل من مفضّلتك" }
        assertEquals(listOf(id), library.kept.all())
        browser.mediaButtonPreferences.last().executeAction(browser)
        until("let go") { browser.mediaButtonPreferences.last().displayName.toString() == "أضف إلى مفضّلتك" }
        assertEquals(emptyList<String>(), library.kept.all())
    }

    @Test fun `a show goes on with the part that was left last`() {
        carArrives()
        val show = list("podcast").first { it.mediaMetadata.isBrowsable == true }
        val parts = list(show.mediaId)
        val library = DarbLibrary.of(context)
        library.places.save(parts[2].mediaId, 20 * 60_000L, 60 * 60_000L)
        // Chosen only: nothing is fetched before it's to play.
        browser.setMediaItem(MediaItem.Builder().setMediaId(show.mediaId).build())
        until("the third part") { browser.currentMediaItem?.mediaId == parts[2].mediaId }
        assertTrue("from just before where it was left: ${browser.currentPosition}", browser.currentPosition in 20 * 60_000L - 10_000..20 * 60_000L + 60_000)
    }

    @Test fun `searching finds surahs and reciters by what is typed`() {
        val answer = await(browser.search("سورة الكهف", null))
        assertEquals(LibraryResult.RESULT_SUCCESS, answer.resultCode)
        val found = await(browser.getSearchResult("سورة الكهف", 0, 50, null)).value!!
        assertEquals("سورة الكهف", title(found.first()))
        assertTrue(found.first().mediaMetadata.isPlayable == true)
    }

    @Test fun `words said to an assistant play what they name`() {
        carArrives()
        browser.setMediaItem(MediaItem.Builder().setRequestMetadata(MediaItem.RequestMetadata.Builder().setSearchQuery("شغّل سورة يوسف").build()).build())
        browser.play()
        browser.prepare()
        until("Yusuf", condition = heard(12))
        assertEquals("سورة يوسف", browser.mediaMetadata.title.toString())
    }

    @Test fun `every section's rows have pictures and something to play`() {
        for (tab in list("darb")) {
            val rows = list(tab.mediaId)
            for (row in rows) {
                assertNotNull("${row.mediaId} has no picture", row.mediaMetadata.artworkUri)
                assertTrue(row.mediaId, (row.mediaMetadata.isBrowsable == true) != (row.mediaMetadata.isPlayable == true))
            }
            val show = rows.firstOrNull { it.mediaMetadata.isBrowsable == true } ?: continue
            assertTrue(show.mediaId, list(show.mediaId).isNotEmpty())
        }
    }
}

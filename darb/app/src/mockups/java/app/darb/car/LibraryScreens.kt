package app.darb.car

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaLibraryService
import app.darb.car.drive.LocalSpeedSource
import app.darb.car.drive.ShownSpeed
import app.darb.car.library.DarbLibraryService
import app.darb.car.library.Episode
import app.darb.car.library.Feed
import app.darb.car.library.FeedFile
import app.darb.car.library.LibraryNow
import app.darb.car.library.Section
import app.darb.car.library.Show
import app.darb.car.library.SoundServer
import app.darb.car.library.Web
import app.darb.car.library.player.AudioCache
import app.darb.car.ui.LocalWallClock
import net.prototux.aare.aap.pcm.PcmFormat
import net.prototux.aare.media.DefaultMediaHub
import net.prototux.aare.media.MediaApp
import net.prototux.aare.media.MediaUi
import net.prototux.aare.media.MediaView
import net.prototux.aare.player.CarPlayerAudio
import net.prototux.aare.ui.car.CarAppEntry
import net.prototux.aare.ui.car.CarAppKind
import net.prototux.aare.ui.car.CarLayout
import net.prototux.aare.ui.car.CarScreen
import net.prototux.aare.ui.car.CarShell
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.theme.CarTheme
import net.prototux.aare.ui.theme.CarThemes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ServiceController
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowSystemClock
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.time.Duration
import java.util.Locale
import java.util.TimeZone

/**
 * The library on the car's screen, drawn by the real thing: its service with its own lists, the
 * media screens connected to it, inside Darb's shell. What isn't here is a phone, a car and the web:
 * the podcasts' covers and some of their parts are made up. Run
 * `./gradlew -Pmockups :app:testDebugUnitTest --tests '*LibraryScreens*'`; the images land in
 * app/src/test/snapshots/images.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ar-ldrtl-w800dp-h480dp-land-mdpi", application = android.app.Application::class)
class LibraryScreens {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var hub: DefaultMediaHub
    private lateinit var app: MediaApp
    private lateinit var service: ServiceController<DarbLibraryService>
    private val server = SoundServer()

    @Before fun open() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Riyadh"))
        Locale.setDefault(Locale("ar", "SA"))
        Digits.use()
        // The web's part: made-up covers, and nothing else.
        Web.open = { url -> if ("mzstatic" in url.host) MadeUpCover(url) else throw IOException("no web here") }
        // Nor for the covers and the recordings: whatever is asked for goes nowhere.
        for (scheme in listOf("http", "https")) {
            System.setProperty("$scheme.proxyHost", "127.0.0.1")
            System.setProperty("$scheme.proxyPort", "9")
        }
        System.setProperty("http.nonProxyHosts", "127.0.0.1")
        File(context.filesDir, "darb").mkdirs()
        // Some of it heard before.
        val now = System.currentTimeMillis()
        File(context.filesDir, "darb/places").writeText(listOf(
            "quran/s/54/2\t1200000\t7200000\t$now\t0", "quran/s/102/18\t432000\t1900000\t$now\t0").joinToString("\n"))
        val reciters = context.assets.open("darb/reciters.json").bufferedReader().readText()
        File(context.filesDir, "darb/reciters.json").writeText(Regex("\"server\":\\s*\"https://[^/\"]+/").replace(reciters) { "\"server\":\"${server.url}" })
        episodes(Show.parse(context.assets.open("darb/adab_catalog.json").bufferedReader().readText()).first { it.section == Section.PODCAST }.id)
        service = Robolectric.buildService(DarbLibraryService::class.java).create()
        val component = ComponentName(context, DarbLibraryService::class.java)
        shadowOf(RuntimeEnvironment.getApplication()).setComponentNameAndServiceForBindService(component,
            service.get().onBind(Intent(MediaLibraryService.SERVICE_INTERFACE).setComponent(component)))
        hub = DefaultMediaHub(context, scope)
        app = MediaApp(context.packageName, component, "دروب", null)
        CarPlayerAudio.mediaFormat = PcmFormat(48_000, 2)
        CarPlayerAudio.listener = {}
    }

    private class MadeUpCover(url: URL) : HttpURLConnection(url) {
        override fun getResponseCode() = 200
        override fun getInputStream(): InputStream {
            val hue = (url.path.hashCode() and 0xffff) % 360f
            val b = Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)
            val c = Canvas(b)
            c.drawColor(Color.HSVToColor(floatArrayOf(hue, 0.55f, 0.45f)))
            val brush = Paint(Paint.ANTI_ALIAS_FLAG)
            for (i in 0..4) { brush.color = Color.HSVToColor(110, floatArrayOf((hue + 30 + i * 12) % 360, 0.6f, 0.9f)); c.drawCircle(120f + i * 110, 460f - i * 70, 150f - i * 18, brush) }
            return ByteArrayInputStream(ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray())
        }
        override fun connect() = Unit
        override fun disconnect() = Unit
        override fun usingProxy() = false
    }

    /** The first podcast's newest parts, from the tests' own server. */
    private fun episodes(show: String) {
        val titles = listOf("أسئلة الأصدقاء", "ما خلف النقائض", "ديوان الأرق والسهاد")
        FeedFile(File(context.filesDir, "darb/feeds/$show.json")).write(FeedFile.Kept(Feed(false, titles.mapIndexed { i, title ->
            Episode("${server.url}parts/${i + 1}.mp3", title, 5_520_000L - i * 600_000, 1_798_000_000_000 - i * 604_800_000L)
        }), System.currentTimeMillis(), Web.Version(null, null)))
    }

    @After fun close() {
        CarPlayerAudio.listener = null
        CarPlayerAudio.mediaFormat = null
        hub.release()
        pump(50)
        service.destroy()
        pump(50)
        scope.cancel()
        server.close()
        AudioCache.of(context).release()
        AudioCache::class.java.getDeclaredField("cache").apply { isAccessible = true }.set(null, null)
    }

    private fun pump(ms: Long) {
        val end = System.nanoTime() + ms * 1_000_000
        do {
            ShadowSystemClock.advanceBy(Duration.ofMillis(8))
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(2)
        } while (System.nanoTime() < end)
    }

    private fun shot(name: String, look: String, night: Boolean = true, section: Section = Section.QURAN, width: Int = 800, height: Int = 480, go: (MediaUi) -> Unit = {}) {
        LibraryNow.set(section)
        hub.select(app)
        val activity = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val state = CarUiState().apply {
            this.night = night
            theme = CarThemes.byId(look)
            layout = if (look == "darb") CarLayout.ROAD else CarLayout.COCKPIT
            apps += CarAppEntry(LibraryNow.APP_ID, context.packageName, "دروب", Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888), CarAppKind.MEDIA)
            apps += CarAppEntry("phone", context.packageName, "الهاتف", Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888), CarAppKind.PHONE)
            activeMediaAppId = LibraryNow.APP_ID
            screen = CarScreen.App(LibraryNow.APP_ID)
        }
        activity.get().setContent {
            CompositionLocalProvider(LocalSpeedSource provides { ShownSpeed(96, miles = false) }, LocalWallClock provides { 1_799_158_080_000 }) {
                CarTheme(night = night, theme = state.theme) {
                    CarShell(state, DarbMockups.NoActions, appContent = { _, m -> hub.Screen(app, driving = false, modifier = m, onShowVideo = null) }, navMap = { _, _ -> },
                        modifier = Modifier.requiredSize(width.dp, height.dp))
                }
            }
        }
        val connection = hub.connection.value!!
        val ui = hub.uiFor(connection)
        until("connected") { ui.root != null && ui.tabs != null }
        until("the covers") { File(context.filesDir, "darb/covers").list().orEmpty().count { it.endsWith(".jpg") } >= 10 }
        ui.selectTab(section.ordinal)
        settle(ui)
        go(ui)
        settle(ui)
        // Nothing asks for a frame here but this: what's in the lists is laid out when it's drawn, and
        // starts loading its pictures then.
        val view = activity.get().window.decorView
        val drawn = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        repeat(8) {
            view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY))
            view.layout(0, 0, width, height)
            view.draw(Canvas(drawn))
            pump(120)
        }
        drawn.eraseColor(0)
        view.draw(Canvas(drawn))
        val folder = File("src/test/snapshots/images").also { it.mkdirs() }
        File(folder, "app.darb.car_LibraryScreens_$name.png").outputStream().use { drawn.compress(Bitmap.CompressFormat.PNG, 100, it) }
        activity.pause().stop().destroy()
    }

    private fun settle(ui: MediaUi) {
        until("the list") { ui.view != MediaView.BROWSE || ui.level?.loader?.let { it.items.isNotEmpty() && !it.loading } == true }
        pump(200)
    }

    private fun until(what: String, condition: () -> Boolean) {
        val end = System.nanoTime() + 20_000_000_000L
        while (!condition()) {
            if (System.nanoTime() > end) throw AssertionError("still not: $what")
            pump(10)
        }
    }

    private fun MediaUi.open(title: String) = open(level!!.loader.items.first { it.title() == title })
    private fun MediaItem.title() = mediaMetadata.title.toString()

    @Test fun quran() = shot("quran", CITY)
    @Test fun quranLarge() = shot("quranLarge", CITY, width = 1280, height = 720)
    @Test fun quranDay() = shot("quranDay", TITANIUM, night = false)
    @Test fun quranRoads() = shot("quranRoads", "darb")
    @Test fun letters() = shot("letters", TITANIUM) { ui -> ui.open("كل القرّاء بالحروف") }
    @Test fun surahs() = shot("surahs", CITY, night = false) { ui -> ui.open("ماهر المعيقلي") }
    @Test fun podcasts() = shot("podcasts", TITANIUM, section = Section.PODCAST, width = 1280, height = 720)
    @Test fun episodes() = shot("episodes", CITY, section = Section.PODCAST) { ui -> ui.open(ui.level!!.loader.items.first { it.mediaMetadata.isBrowsable == true }) }
    @Test fun adab() = shot("adab", CITY, night = false, section = Section.ADAB)
    @Test fun adabNight() = shot("adabNight", TITANIUM, section = Section.ADAB, width = 1280, height = 720)
    @Test fun radio() = shot("radio", TITANIUM, section = Section.RADIO)
    @Test fun radioDay() = shot("radioDay", CITY, night = false, section = Section.RADIO)
    @Test fun player() = shot("player", CITY, width = 1280, height = 720) { ui -> ui.open(ui.level!!.loader.items.first()); pump(1_000) }
    @Test fun playerPodcast() = shot("playerPodcast", TITANIUM, section = Section.PODCAST) { ui ->
        ui.open(ui.level!!.loader.items.first { it.mediaMetadata.isBrowsable == true })
        settle(ui)
        ui.open(ui.level!!.loader.items.first { it.mediaMetadata.isPlayable == true })
        pump(1_500)
    }
    @Test fun playerRadio() = shot("playerRadio", CITY, night = false, section = Section.RADIO) { ui ->
        ui.open(ui.level!!.loader.items.first { it.mediaMetadata.isPlayable == true })
        pump(1_000)
    }
    @Test fun queue() = shot("queue", TITANIUM, night = false) { ui -> ui.open(ui.level!!.loader.items.first()); pump(500); ui.view = MediaView.QUEUE }
    @Test fun search() = shot("search", CITY) { ui -> ui.search("الكهف") }
    @Test fun playerDay() = shot("playerDay", TITANIUM, night = false) { ui -> ui.open(ui.level!!.loader.items.first()); pump(1_000) }

    private companion object {
        const val CITY = "darb_city"
        const val TITANIUM = "darb_titanium"
    }
}

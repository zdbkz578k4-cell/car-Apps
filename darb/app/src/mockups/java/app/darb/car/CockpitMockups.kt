package app.darb.car

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.darb.car.ui.InFrame
import app.darb.car.drive.LocalSpeedSource
import app.darb.car.drive.LocalTripSource
import app.darb.car.drive.ShownSpeed
import app.darb.car.drive.Trip
import app.darb.car.library.HomeItem
import app.darb.car.library.HomeShelf
import app.darb.car.library.LibraryNow
import app.darb.car.library.Section
import app.darb.car.library.signs.Photos
import app.darb.car.library.signs.SignProvider
import app.darb.car.prayer.Place
import app.darb.car.ui.LocalWallClock
import app.darb.car.ui.cockpit.GaugePage
import app.darb.car.ui.cockpit.LocalFirstPage
import app.darb.car.ui.cockpit.LocalPicturesNow
import app.darb.car.ui.cockpit.NavHostStandIn
import app.darb.car.ui.cockpit.routeTemplate
import com.android.resources.Density
import com.android.resources.LayoutDirection
import com.android.resources.ScreenOrientation
import java.util.Locale
import java.util.TimeZone
import net.prototux.aare.car.ProjectionLayout
import net.prototux.aare.car.Weather
import net.prototux.aare.host.templates.RenderTemplate
import net.prototux.aare.host.templates.wholeMapSize
import net.prototux.aare.notify.PhoneGuidance
import net.prototux.aare.ui.car.CarAppEntry
import net.prototux.aare.ui.car.CarAppKind
import net.prototux.aare.ui.car.CarLayout
import net.prototux.aare.ui.car.CarScreen
import net.prototux.aare.ui.car.CarShell
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.MapStandIn
import net.prototux.aare.ui.car.NowPlaying
import net.prototux.aare.ui.theme.CarTheme
import net.prototux.aare.ui.theme.CarThemes
import net.prototux.aare.ui.theme.OverMap
import org.junit.Rule
import org.junit.Test

/**
 * The cockpit's two looks, drawn on the JVM by Paparazzi with made-up apps and titles: how the real
 * interface code lays itself out on common screens, not a photo of a car. Run
 * `./gradlew -Pmockups :app:recordPaparazziDebug --tests '*CockpitMockups*'`; the images land in
 * app/src/test/snapshots/images.
 */
class CockpitMockups {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = screen(1280, 720), theme = "android:Theme.Material.NoActionBar", supportsRtl = true, useDeviceResolution = true)

    @Test fun cityNight() = shot(1280, 720, "darb_city", night = true)
    @Test fun cityDay() = shot(1280, 720, "darb_city", night = false)
    @Test fun titaniumNight() = shot(1280, 720, "darb_titanium", night = true)
    @Test fun titaniumDay() = shot(1280, 720, "darb_titanium", night = false)

    @Test fun smallCityNight() = shot(800, 480, "darb_city", night = true)
    @Test fun smallTitaniumDay() = shot(800, 480, "darb_titanium", night = false)
    @Test fun wideCityDay() = shot(1920, 720, "darb_city", night = false)
    @Test fun wideTitaniumNight() = shot(1920, 720, "darb_titanium", night = true)
    @Test fun ultraWideCityNight() = shot(1280, 480, "darb_city", night = true)
    // As wide as the seventeen-inch screens of General Motors' cars, up to three times their height.
    @Test fun gmCityNight() = shot(1536, 598, "darb_city", night = true)
    @Test fun gmTitaniumDay() = shot(1536, 598, "darb_titanium", night = false)
    @Test fun gmMapCityNight() = shot(1536, 598, "darb_city", night = true) { screen = CarScreen.App("maps") }
    @Test fun gmLibraryCityDay() = shot(1536, 598, "darb_city", night = false) { screen = CarScreen.App(LibraryNow.APP_ID) }
    @Test fun gmWidestCityDay() = shot(1920, 640, "darb_city", night = false)
    @Test fun gmWidestTitaniumNight() = shot(1920, 640, "darb_titanium", night = true)
    @Test fun gmWidestMapTitaniumDay() = shot(1920, 640, "darb_titanium", night = false) { screen = CarScreen.App("maps") }

    // A screen whose right end is round and whose top slopes: the car asks to keep its buttons and cards off both.
    private val round = listOf(0, 34, 88, 0)
    @Test fun gmRoundCityNight() = shot(1536, 598, "darb_city", night = true, edges = round)
    @Test fun gmRoundTitaniumDay() = shot(1536, 598, "darb_titanium", night = false, edges = round)
    @Test fun gmRoundMapCityNight() = shot(1536, 598, "darb_city", night = true, edges = round) { screen = CarScreen.App("maps") }
    @Test fun gmRoundLibraryTitaniumDay() = shot(1536, 598, "darb_titanium", night = false, edges = round) { screen = CarScreen.App(LibraryNow.APP_ID) }
    @Test fun uprightCityNight() = shot(720, 1280, "darb_city", night = true)
    @Test fun uprightTitaniumDay() = shot(720, 1280, "darb_titanium", night = false)
    @Test fun squareCityDay() = shot(1024, 768, "darb_city", night = false)
    @Test fun rightHand() = shot(1280, 720, "darb_city", night = true) { driverOnRight = true; railOnRight = true }

    @Test fun fresh() = shot(800, 480, "darb_city", night = false, speed = null) { nowPlaying = null; activeMediaAppId = null; weather = null; place = null; shelf = shelf?.copy(begun = false, chosen = false, canKeep = null, goOn = shelf!!.goOn.map { it.copy(heard = null, leftMs = null) }) }
    @Test fun clock() = shot(1280, 720, "darb_titanium", night = true, speed = null) { activeNavAppId = null; phoneGuidance = null }
    @Test fun radio() = shot(800, 480, "darb_titanium", night = true, speed = 0) {
        nowPlaying = NowPlaying(LibraryNow.APP_ID, "إذاعة تلاوات خاشعة", "إذاعات القرآن الكريم", null, playing = true, positionMs = 0, durationMs = 0, updatedAtMs = 0)
        shelf = shelf?.copy(canKeep = "radio/x")
    }
    @Test fun longTitles() = shot(800, 480, "darb_city", night = true) {
        nowPlaying = episode("الحلقة 108: كيف نقرأ الشعر الجاهلي اليوم؟")
        shelf = shelf?.copy(canKeep = "podcast/2")
    }
    @Test fun longTitlesTitanium() = shot(1280, 720, "darb_titanium", night = false) { nowPlaying = episode("الحلقة 108: كيف نقرأ الشعر الجاهلي اليوم؟ مع ضيفين من أهله") }
    @Test fun longNames() = shot(1280, 720, "darb_city", night = false) { shelf = shelf?.copy(atHand = longNames) }
    @Test fun longNamesSmall() = shot(800, 480, "darb_titanium", night = true) { shelf = shelf?.copy(atHand = longNames) }
    @Test fun english() = shot(1280, 720, "darb_city", night = true, arabic = false)
    @Test fun mapCityNight() = shot(1280, 720, "darb_city", night = true) { screen = CarScreen.App("maps") }
    @Test fun mapCityDay() = shot(1280, 720, "darb_city", night = false) { screen = CarScreen.App("maps") }
    @Test fun mapTitaniumDay() = shot(1280, 720, "darb_titanium", night = false) { screen = CarScreen.App("maps") }
    @Test fun mapSmallTitaniumNight() = shot(800, 480, "darb_titanium", night = true) { screen = CarScreen.App("maps") }
    @Test fun mapSmallCityDay() = shot(800, 480, "darb_city", night = false) { screen = CarScreen.App("maps") }
    @Test fun mapUprightCityNight() = shot(720, 1280, "darb_city", night = true) { screen = CarScreen.App("maps") }
    @Test fun mapEnglish() = shot(1280, 720, "darb_city", night = true, arabic = false) { screen = CarScreen.App("maps"); railOnRight = true }
    @Test fun mapQuiet() = shot(1280, 720, "darb_titanium", night = true) { screen = CarScreen.App("maps"); nowPlaying = null }
    @Test fun homeLiveMap() = shot(1280, 720, "darb_city", night = true) { phoneGuidance = null }
    @Test fun musicCity() = shot(1280, 720, "darb_city", night = true) { screen = CarScreen.App("music") }
    @Test fun launcherCityDay() = shot(1280, 720, "darb_city", night = false) { screen = CarScreen.Launcher }
    @Test fun launcherTitanium() = shot(800, 480, "darb_titanium", night = true) { screen = CarScreen.Launcher }

    @Test fun library() = shot(1280, 720, "darb_city", night = false) { screen = CarScreen.App(LibraryNow.APP_ID) }
    @Test fun phoneSmall() = shot(800, 480, "darb_city", night = true) { screen = CarScreen.App("phone") }

    @Test fun tripCityNight() = shot(1280, 720, "darb_city", night = true, trip = Trip(47_300.0, 38 * 60_000L, 38 * 60_000L, 1))
    @Test fun tripCityDay() = shot(1280, 720, "darb_city", night = false, trip = Trip(126_400.0, 102 * 60_000L, 102 * 60_000L, 1))
    @Test fun tripTitaniumNight() = shot(1280, 720, "darb_titanium", night = true, trip = Trip(126_400.0, 102 * 60_000L, 102 * 60_000L, 1))
    @Test fun tripTitaniumDay() = shot(1280, 720, "darb_titanium", night = false, trip = Trip(1_038_000.0, 605 * 60_000L, 131 * 60_000L, 1))
    @Test fun tripSmall() = shot(800, 480, "darb_city", night = true, trip = Trip(231_000.0, 141 * 60_000L, 141 * 60_000L, 1))
    @Test fun tripSmallTitanium() = shot(800, 480, "darb_titanium", night = true, trip = Trip(231_000.0, 141 * 60_000L, 119 * 60_000L, 1))
    @Test fun tripUprightEnglish() = shot(720, 1280, "darb_titanium", night = true, arabic = false, trip = Trip(126_400.0, 102 * 60_000L, 102 * 60_000L, 1))

    /** [trip]: that page of the gauge, with this on it. */
    private fun shot(width: Int, height: Int, look: String, night: Boolean, speed: Int? = 96, arabic: Boolean = true, trip: Trip? = null, edges: List<Int> = listOf(0, 0, 0, 0), change: CarUiState.() -> Unit = {}) {
        paparazzi.unsafeUpdateConfig(deviceConfig = screen(width, height, arabic))
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Riyadh"))
        Locale.setDefault(if (arabic) Locale("ar", "SA") else Locale.UK)
        val state = state(look, night).apply(change)
        val title = state.nowPlaying?.title.orEmpty()
        if (title.startsWith("إذاعة")) plays(Section.RADIO, 0) else if (title.startsWith("الحلقة")) plays(Section.PODCAST, 0) else plays(Section.QURAN, 18)
        paparazzi.snapshot {
            CompositionLocalProvider(
                LocalSpeedSource provides { speed?.let { ShownSpeed(it, miles = false) } }, LocalWallClock provides { if (night) EVENING else MORNING },
                LocalPicturesNow provides true, LocalTripSource provides { trip }, LocalFirstPage provides if (trip != null) GaugePage.TRIP else GaugePage.SPEED,
            ) {
                val (left, top, right, bottom) = with(LocalDensity.current) { edges.map { it.dp.roundToPx() } }
                InFrame(with(LocalDensity.current) { ProjectionLayout(width.dp.roundToPx(), height.dp.roundToPx(), 0, 0, 0, 0, left, top, right, bottom) }) { place -> CarTheme(night = state.night, theme = state.theme) {
                    CarShell(state, DarbMockups.NoActions, appContent = { app, m -> if (app.isNavigation) Route(night, m) else MapStandIn(night, m) }, navMap = { _, m -> MapStandIn(night, m) }, modifier = place)
                } }
            }
        }
    }

    /** A navigation app under way on a made-up map. */
    @Composable
    private fun Route(night: Boolean, modifier: Modifier) = Box(modifier) {
        MapStandIn(night, Modifier.wholeMapSize())
        OverMap { RenderTemplate(remember { routeTemplate(if (night) EVENING else MORNING) }, remember { NavHostStandIn(night, icon("+", 0xFF5F6368.toInt()).asImageBitmap()) }, Modifier.fillMaxSize()) }
    }

    /** Names of one, two and three lines on the tiles. */
    private val longNames = listOf(
        HomeItem("quran/1/18", Section.QURAN, "سورة الكهف", null, Photos.of(Section.QURAN, 18)),
        HomeItem("radio/1", Section.RADIO, "إذاعة القرآن الكريم", null, Photos.of(Section.RADIO, 0)),
        HomeItem("adab/3", Section.ADAB, "قصص العرب التي صارت مضربًا للمثل", null, Photos.of(Section.ADAB, 1)),
    )

    private fun episode(title: String) = NowPlaying(LibraryNow.APP_ID, title, "بودكاست أسمار", null, playing = true, positionMs = 862_000, durationMs = 2_530_000, updatedAtMs = 0)
    private fun plays(section: Section, key: Int) = LibraryNow.set(section, SignProvider.uri(Photos.of(section, key)))

    /** 2027-01-05 in Riyadh: 6:12 in the evening, a little before Isha, and 9:41 in the morning. */
    private val EVENING = 1_799_161_920_000
    private val MORNING = EVENING - 30_660_000

    /** DARB_FINE=1: twice as many pixels, for a picture somebody will look at closely. */
    private val fine get() = if (System.getenv("DARB_FINE") == "1") 2 else 1

    private fun screen(width: Int, height: Int, arabic: Boolean = true) = DeviceConfig.PIXEL_5.copy(
        screenWidth = width * fine, screenHeight = height * fine, xdpi = 160 * fine, ydpi = 160 * fine, density = if (fine == 2) Density.XHIGH else Density.MEDIUM,
        orientation = if (width >= height) ScreenOrientation.LANDSCAPE else ScreenOrientation.PORTRAIT, softButtons = false,
        locale = if (arabic) "ar-rSA" else "en-rGB", layoutDirection = if (arabic) LayoutDirection.RTL else LayoutDirection.LTR,
    )

    private fun state(look: String, night: Boolean) = CarUiState().apply {
        this.night = night
        theme = CarThemes.byId(look)
        layout = CarLayout.COCKPIT
        place = Place(24.71, 46.68)
        weather = Weather(19, "°", if (night) 0 else 2, day = !night, high = 24, low = 13)
        unseen = 2
        apps += listOf(
            app("maps", "الخرائط", CarAppKind.NAVIGATION, 0xFF34A853.toInt()),
            CarAppEntry(LibraryNow.APP_ID, "app.darb.car", "دروب", icon("د", 0xFF0A4F9E.toInt()), CarAppKind.MEDIA),
            app("music", "تطبيق صوت", CarAppKind.MEDIA, 0xFFE8453C.toInt()),
            app("messages", "الرسائل", CarAppKind.MESSAGING, 0xFF1A73E8.toInt()),
            app("phone", "الهاتف", CarAppKind.PHONE, 0xFF0F9D58.toInt()),
            app("notifications", "الإشعارات", CarAppKind.NOTIFICATIONS, 0xFF5F6368.toInt()),
            app("settings", "الإعدادات", CarAppKind.SETTINGS, 0xFF607D8B.toInt()),
        )
        activeNavAppId = "maps"
        activeMediaAppId = LibraryNow.APP_ID
        nowPlaying = NowPlaying(LibraryNow.APP_ID, "سورة الكهف", "محمود خليل الحصري", null, playing = false, positionMs = 862_000, durationMs = 2_530_000, updatedAtMs = 0, playWanted = true)
        phoneGuidance = PhoneGuidance("mock", "maps", "Maps", "300 م", "يمينًا إلى طريق البحر", "6:34 · 14.2 كم", arrow = null, distance = null, instruction = "يمينًا إلى طريق البحر")
        shelf = HomeShelf(
            goOn = listOf(
                HomeItem("adab/1/12", Section.ADAB, "قول على قول", "حسن الكرمي · الحلقة 12", null, heard = .62f, leftMs = 1_060_000),
                HomeItem("podcast/2/108", Section.PODCAST, "بودكاست أسمار", "الحلقة 108", null, heard = .28f, leftMs = 2_465_000),
            ),
            begun = true,
            atHand = listOf(
                HomeItem("quran/1/18", Section.QURAN, "سورة الكهف", null, Photos.of(Section.QURAN, 18)),
                HomeItem("radio/1", Section.RADIO, "إذاعة القرآن", null, Photos.of(Section.RADIO, 0)),
                HomeItem("podcast/2", Section.PODCAST, "بودكاست أسمار", null, Photos.of(Section.PODCAST, 0)),
            ),
            chosen = true, canKeep = null,
        )
    }

    private fun app(id: String, label: String, kind: CarAppKind, color: Int) = CarAppEntry(id, "mock.$id", label, icon(label, color), kind)

    private fun icon(label: String, color: Int): Bitmap {
        val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawRect(0f, 0f, 96f, 96f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = android.graphics.Color.WHITE; textSize = 52f; textAlign = Paint.Align.CENTER }
        c.drawText(label.take(1), 48f, 66f, text)
        return b
    }
}

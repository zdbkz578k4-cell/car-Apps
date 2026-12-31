package app.darb.car

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.darb.car.drive.LocalSpeedSource
import app.darb.car.drive.ShownSpeed
import app.darb.car.library.LibraryNow
import app.darb.car.library.Section
import app.darb.car.phone.LibraryPage
import app.darb.car.phone.PhoneHeader
import app.darb.car.phone.PrayerSection
import app.darb.car.prayer.Place
import app.darb.car.prayer.PrayerRules
import app.darb.car.ui.LocalWallClock
import app.darb.car.ui.cockpit.LocalPicturesNow
import com.android.resources.Density
import com.android.resources.LayoutDirection
import com.android.resources.ScreenOrientation
import java.util.Locale
import java.util.TimeZone
import net.prototux.aare.car.Weather
import net.prototux.aare.notify.PhoneGuidance
import net.prototux.aare.ui.car.CarActions
import net.prototux.aare.ui.car.CarAppEntry
import net.prototux.aare.ui.car.CarAppKind
import net.prototux.aare.ui.car.CarLayout
import net.prototux.aare.ui.car.CarNotice
import net.prototux.aare.ui.car.CarPane
import net.prototux.aare.ui.car.CarScreen
import net.prototux.aare.ui.car.CarShell
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.MapStandIn
import net.prototux.aare.ui.car.NowPlaying
import net.prototux.aare.ui.theme.CarTheme
import net.prototux.aare.ui.theme.CarThemes
import net.prototux.aare.ui.theme.PhoneTheme
import org.junit.Rule
import org.junit.Test

/**
 * Darb's car screen, drawn on the JVM by Paparazzi with made-up apps and titles, in Arabic: how the
 * real interface code lays itself out on common screens, not a photo of a car. Run
 * `./gradlew -Pmockups :app:recordPaparazziDebug --tests '*DarbMockups*'`; the images land in
 * app/src/test/snapshots/images.
 */
class DarbMockups {
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = screen(800, 480), theme = "android:Theme.Material.NoActionBar", supportsRtl = true)

    @Test fun homeNight() = shot(800, 480, night = true)
    @Test fun homeDay() = shot(800, 480, night = false, section = Section.QURAN)
    @Test fun homeHd() = shot(1280, 720, night = true, section = Section.ADAB)
    @Test fun homeWide() = shot(1920, 720, night = false, section = Section.RADIO)
    @Test fun homeUltraWide() = shot(1280, 480, night = true, section = Section.QURAN)
    @Test fun homeTablet() = shot(1024, 768, night = false)
    @Test fun homeUpright() = shot(720, 1280, night = true)
    @Test fun homeSmall() = shot(640, 360, night = false)
    @Test fun homeRightHand() = shot(800, 480, night = true) { driverOnRight = true; railOnRight = true }
    @Test fun homeLoading() = shot(800, 480, night = false, section = Section.QURAN) {
        nowPlaying = NowPlaying(LibraryNow.APP_ID, "سورة البقرة", "محمد صديق المنشاوي · حفص عن عاصم، مرتل", null, playing = false, positionMs = 0, durationMs = 0, updatedAtMs = 0, playWanted = true)
    }
    @Test fun homeOtherApp() = shot(800, 480, night = true, section = null)
    @Test fun homeNothing() = shot(800, 480, night = false) { nowPlaying = null; activeMediaAppId = null; weather = null; place = null }
    @Test fun homeTurn() = shot(800, 480, night = false) { guide() }
    @Test fun homeTurnUpright() = shot(720, 1280, night = false) { guide() }
    @Test fun homeEnglish() = shot(800, 480, night = true, arabic = false)
    @Test fun appLandscape() = shot(800, 480, night = true) { screen = CarScreen.App("maps"); guide() }
    @Test fun appDay() = shot(1280, 720, night = false, section = Section.QURAN) { screen = CarScreen.App("maps") }
    @Test fun appUpright() = shot(720, 1280, night = false) { screen = CarScreen.App("maps") }
    @Test fun apps() = shot(800, 480, night = true) { screen = CarScreen.Launcher }

    private fun shot(
        width: Int, height: Int, night: Boolean, section: Section? = Section.PODCAST, arabic: Boolean = true,
        speed: Int = 96, change: CarUiState.() -> Unit = {},
    ) {
        paparazzi.unsafeUpdateConfig(deviceConfig = screen(width, height, arabic))
        // As on a phone in Riyadh.
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Riyadh"))
        Locale.setDefault(if (arabic) Locale("ar", "SA") else Locale.UK)
        val state = state(night, section).apply(change)
        LibraryNow.set(section)
        paparazzi.snapshot {
            CompositionLocalProvider(LocalSpeedSource provides { ShownSpeed(speed, miles = false) }, LocalWallClock provides { NOW }) {
                CarTheme(night = state.night, theme = state.theme) {
                    CarShell(state, NoActions, appContent = { _, m -> MapStandIn(night, m) }, navMap = { _, m -> MapStandIn(night, m) })
                }
            }
        }
    }

    /** 2027-01-05, 5:08 in the afternoon in Riyadh: a little before Maghrib. */
    private val NOW = 1_799_158_080_000

    private fun screen(width: Int, height: Int, arabic: Boolean = true) = DeviceConfig.PIXEL_5.copy(
        // At 160 dpi, one dp is one pixel.
        screenWidth = width, screenHeight = height, xdpi = 160, ydpi = 160, density = Density.MEDIUM,
        orientation = if (width >= height) ScreenOrientation.LANDSCAPE else ScreenOrientation.PORTRAIT, softButtons = false,
        locale = if (arabic) "ar-rSA" else "en-rGB", layoutDirection = if (arabic) LayoutDirection.RTL else LayoutDirection.LTR,
    )

    private fun CarUiState.guide() {
        phoneGuidance = PhoneGuidance("mock", "maps", "Maps", "300 م", "انعطف يمينًا إلى طريق الملك فهد", "12 د · 8.4 كم",
            arrow = null, distance = null, instruction = "انعطف يمينًا إلى طريق الملك فهد")
    }

    private fun state(night: Boolean, section: Section?) = CarUiState().apply {
        this.night = night
        theme = CarThemes.byId("darb")
        layout = CarLayout.ROAD
        place = Place(24.71, 46.68)
        weather = Weather(31, "°C", 1, day = !night)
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
        activeMediaAppId = if (section != null) LibraryNow.APP_ID else "music"
        nowPlaying = when (section) {
            Section.QURAN -> playing(LibraryNow.APP_ID, "سورة الكهف", "محمد صديق المنشاوي · حفص عن عاصم، مرتل", 432_000, 1_900_000)
            Section.PODCAST -> playing(LibraryNow.APP_ID, "الحلقة الخامسة: كيف تُبنى العادات وكيف تُترك", "أسمار", 1_100_000, 3_125_000)
            Section.ADAB -> playing(LibraryNow.APP_ID, "الحلقة 02", "قول على قول · حسن سعيد الكرمي", 728_000, 4_787_000)
            Section.RADIO -> playing(LibraryNow.APP_ID, "إذاعة تلاوات خاشعة", "إذاعات القرآن الكريم", 0, 0)
            null -> playing("music", "أغنية بعنوان طويل بعض الشيء", "فنان", 95_000, 240_000)
        }
    }

    private fun playing(app: String, title: String, sub: String, position: Long, duration: Long) =
        NowPlaying(app, title, sub, null, playing = false, positionMs = position, durationMs = duration, updatedAtMs = 0)

    private fun app(id: String, label: String, kind: CarAppKind, color: Int) = CarAppEntry(id, "mock.$id", label, icon(label, color), kind)

    private fun icon(label: String, color: Int): Bitmap {
        val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        c.drawRect(0f, 0f, 96f, 96f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = android.graphics.Color.WHITE; textSize = 52f; textAlign = Paint.Align.CENTER }
        c.drawText(label.take(1), 48f, 66f, text)
        return b
    }

    internal object NoActions : CarActions {
        override fun openApp(app: CarAppEntry) = Unit
        override fun goHome() = Unit
        override fun openLauncher() = Unit
        override fun assistant() = Unit
        override fun mediaPlayPause() = Unit
        override fun mediaNext() = Unit
        override fun mediaPrevious() = Unit
        override fun dismissNotice(notice: CarNotice) = Unit
        override fun answerCall() = Unit
        override fun endCall() = Unit
        override fun navigateTo(place: String) = Unit
        override fun openBeside(app: CarAppEntry) = Unit
        override fun closeSplit() = Unit
        override fun commitSplitRatio(raw: Float) = Unit
        override fun focusPane(pane: CarPane) = Unit
        override fun runHomeAction(id: String) = Unit
    }
}

/** The phone app's own screen, at a phone's size. */
class DarbPhoneMockups {
    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(softButtons = false, locale = "ar-rSA", layoutDirection = LayoutDirection.RTL),
        theme = "android:Theme.Material.Light.NoActionBar", supportsRtl = true,
    )

    @Test fun library() = page(false, adab = true)
    @Test fun libraryNight() = page(true, adab = null)

    /** The library's page, with and without the Adab app on the phone. */
    private fun page(night: Boolean, adab: Boolean?) = paparazzi.snapshot {
        PhoneTheme(dark = night) {
            Surface(Modifier.fillMaxSize()) {
                Column(Modifier.padding(horizontal = 20.dp, vertical = 48.dp)) { LibraryPage(adab, {}, 126L * 1024 * 1024, {}) { PrayerSection(null, PrayerRules.UMM_AL_QURA) {} } }
            }
        }
    }

    @Test fun headerDay() = header(false)
    @Test fun headerNight() = header(true)

    /** The top of the phone's page in each look. */
    private fun header(night: Boolean) = paparazzi.snapshot {
        PhoneTheme(dark = night) {
            CompositionLocalProvider(LocalPicturesNow provides true) {
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { for (look in listOf("darb_city", "darb_titanium", "darb")) PhoneHeader(CarThemes.byId(look), night) }
                }
            }
        }
    }
}

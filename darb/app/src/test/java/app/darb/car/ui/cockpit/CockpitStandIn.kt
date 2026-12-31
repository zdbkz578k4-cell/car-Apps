package app.darb.car.ui.cockpit

import android.graphics.Bitmap
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import app.darb.car.drive.LocalSpeedSource
import app.darb.car.drive.LocalTripSource
import app.darb.car.drive.ShownSpeed
import app.darb.car.drive.Trip
import app.darb.car.library.HomeItem
import app.darb.car.library.HomeShelf
import app.darb.car.library.LibraryNow
import app.darb.car.library.Section
import app.darb.car.library.signs.Photos
import app.darb.car.prayer.Place
import app.darb.car.ui.DrawnScreen
import app.darb.car.ui.InFrame
import app.darb.car.ui.LocalWallClock
import net.prototux.aare.car.ProjectionLayout
import net.prototux.aare.car.Weather
import net.prototux.aare.ui.car.CarActions
import net.prototux.aare.ui.car.CarAppEntry
import net.prototux.aare.ui.car.CarAppKind
import net.prototux.aare.ui.car.CarLayout
import net.prototux.aare.ui.car.CarShell
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.NowPlaying
import net.prototux.aare.ui.theme.CarTheme
import net.prototux.aare.ui.theme.CarThemes
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment

/** 2027-01-05, 6:12 in the evening in Riyadh. */
internal const val EVENING = 1_799_161_920_000

/** A car's cockpit with apps, something playing, things begun and kept, the weather and the place. */
internal fun cockpitState(look: String, night: Boolean = true): CarUiState = CarUiState().apply {
    this.night = night
    theme = CarThemes.byId(look)
    layout = CarLayout.COCKPIT
    place = Place(24.71, 46.68)
    weather = Weather(19, "°", 0, day = !night, high = 24, low = 13)
    unseen = 2
    fun app(id: String, label: String, kind: CarAppKind) = CarAppEntry(id, "app.$id", label, Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888), kind)
    apps += listOf(app("maps", "خرائط", CarAppKind.NAVIGATION), app(LibraryNow.APP_ID, "دروب", CarAppKind.MEDIA), app("calls", "مكالمات", CarAppKind.PHONE), app("notifications", "الإشعارات", CarAppKind.NOTIFICATIONS))
    activeNavAppId = "maps"
    activeMediaAppId = LibraryNow.APP_ID
    nowPlaying = NowPlaying(LibraryNow.APP_ID, "سورة الكهف", "محمود خليل الحصري", null, true, 60_000, 1_900_000, SystemClock.elapsedRealtime())
    shelf = HomeShelf(
        goOn = listOf(
            HomeItem("adab/1/12", Section.ADAB, "قول على قول", "حسن الكرمي · الحلقة 12", null, heard = .62f, leftMs = 1_060_000),
            HomeItem("podcast/2/108", Section.PODCAST, "بودكاست أسمار", "الحلقة 108", null, heard = .28f, leftMs = 2_465_000),
        ),
        begun = true,
        atHand = listOf(
            HomeItem("quran/1/18", Section.QURAN, "سورة الكهف", null, Photos.of(Section.QURAN, 18)),
            HomeItem("radio/1", Section.RADIO, "إذاعة القرآن", null, Photos.of(Section.RADIO, 0)),
            HomeItem("podcast/2", Section.PODCAST, "بودكاست سمر", null, Photos.of(Section.PODCAST, 0)),
        ),
        chosen = true, canKeep = null,
    )
}

/** A screen of [w] by [h] whose car wants its sides kept free: a round right end, say. */
internal fun frame(w: Int, h: Int, left: Int = 0, top: Int = 0, right: Int = 0, bottom: Int = 0) = ProjectionLayout(w, h, 0, 0, 0, 0, left, top, right, bottom)

/** [state] on a car's screen of [w] by [h] dp, with [app] where an app would be and [map] where its map would; [frame]: what the car leaves of it. To be closed. */
internal fun cockpit(
    w: Int, h: Int, state: CarUiState, actions: CarActions = DrawnScreen.noActions, speed: () -> Int? = { 96 }, arabic: Boolean = true, trip: Trip? = null, frame: ProjectionLayout = frame(w, h),
    map: @Composable (CarAppEntry, Modifier) -> Unit = { _, m -> Box(m) },
    app: @Composable (CarAppEntry, Modifier) -> Unit = { _, m -> Box(m) },
): DrawnScreen<ComponentActivity> {
    RuntimeEnvironment.setQualifiers("${if (arabic) "ar-ldrtl" else "en-ldltr"}-w${w}dp-h${h}dp-${if (w > h) "land" else "port"}-mdpi")
    return DrawnScreen(Robolectric.buildActivity(ComponentActivity::class.java).setup(), w, h).also {
        it.activity.setContent {
            CompositionLocalProvider(LocalSpeedSource provides { speed()?.let { v -> ShownSpeed(v, miles = false) } }, LocalWallClock provides { EVENING }, LocalPicturesNow provides true,
                LocalTripSource provides { trip }) {
                InFrame(frame) { CarTheme(night = state.night, theme = state.theme) { CarShell(state, actions, appContent = app, navMap = map, modifier = it) } }
            }
        }
    }
}

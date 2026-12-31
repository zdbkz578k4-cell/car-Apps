package app.darb.car

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.DateTimeWithZone
import androidx.car.app.model.Distance
import androidx.car.app.navigation.model.Destination
import androidx.car.app.navigation.model.Maneuver
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.navigation.model.RoutingInfo
import androidx.car.app.navigation.model.Step
import androidx.car.app.navigation.model.TravelEstimate
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.vector.VectorPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.media3.session.MediaLibraryService
import app.darb.car.drive.LocalSpeedSource
import app.darb.car.drive.LocalTripSource
import app.darb.car.drive.ShownSpeed
import app.darb.car.drive.Trip
import app.darb.car.library.DarbLibraryService
import app.darb.car.library.HomeItem
import app.darb.car.library.HomeShelf
import app.darb.car.library.LibraryNow
import app.darb.car.library.Section
import app.darb.car.library.Web
import app.darb.car.library.player.AudioCache
import app.darb.car.library.signs.Finish
import app.darb.car.library.signs.Photos
import app.darb.car.library.signs.SignProvider
import app.darb.car.prayer.Place
import app.darb.car.ui.InFrame
import app.darb.car.ui.LocalWallClock
import app.darb.car.ui.called
import app.darb.car.ui.cockpit.NavHostStandIn
import app.darb.car.ui.words
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.lang.reflect.Proxy
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.time.Duration
import java.util.Locale
import java.util.SimpleTimeZone
import java.util.TimeZone
import java.util.concurrent.Executors
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import net.prototux.aare.R
import net.prototux.aare.aap.PinRefusal
import net.prototux.aare.aap.pcm.PcmFormat
import net.prototux.aare.car.ProjectionLayout
import net.prototux.aare.car.Weather
import net.prototux.aare.host.templates.RenderTemplate
import net.prototux.aare.host.templates.wholeMapSize
import net.prototux.aare.media.DefaultMediaHub
import net.prototux.aare.media.MediaApp
import net.prototux.aare.media.MediaUi
import net.prototux.aare.player.CarPlayerAudio
import net.prototux.aare.service.ProjectionService
import net.prototux.aare.ui.MainActivity
import net.prototux.aare.ui.car.CarActions
import net.prototux.aare.ui.car.CarAppEntry
import net.prototux.aare.ui.car.CarAppKind
import net.prototux.aare.ui.car.CarCall
import net.prototux.aare.ui.car.CarLayout
import net.prototux.aare.ui.car.CarScreen
import net.prototux.aare.ui.car.CarShell
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.NowPlaying
import net.prototux.aare.ui.theme.CarTheme
import net.prototux.aare.ui.theme.CarThemes
import net.prototux.aare.ui.theme.OverMap
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowBuild
import org.robolectric.shadows.ShadowChoreographer

/**
 * The film's screens: the car's own interface code at work, touched by a finger that isn't there and
 * drawn thirty times a second, for a wide screen with a round end. The town on the map is made up.
 * DARB_FILM is the folder the pictures go to, with the town's in its `map`; without it nothing is
 * filmed. Run `./gradlew -Pmockups :app:testDebugUnitTest --tests '*Film*'`.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ar-ldrtl-w1536dp-h598dp-land-xhdpi", application = Application::class)
abstract class Film {
    internal val context: Context get() = RuntimeEnvironment.getApplication()
    internal val folder = System.getenv("DARB_FILM")?.let(::File)

    // ---------------------------------------------------------------- what's on the screen

    internal var clock by mutableLongStateOf(EVENING)
    internal var speed by mutableStateOf<Int?>(96)
    internal var trip by mutableStateOf<Trip?>(Trip(47_300.0, 38 * 60_000L, 38 * 60_000L, 1))
    internal var town by mutableIntStateOf(0)
    internal val drive = folder?.let { JSONObject(File(it, "drive.json").readText()).getJSONArray("frames") } ?: JSONArray()
    internal lateinit var state: CarUiState
    internal lateinit var library: Library

    internal fun begin(look: String, night: Boolean) {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Riyadh"))
        Locale.setDefault(Locale("ar", "SA"))
        Digits.use()
        LibraryNow.set(Section.QURAN, SignProvider.uri(Photos.of(Section.QURAN, 18)))
        fun app(id: String, label: String, kind: CarAppKind) = CarAppEntry(id, "app.$id", label, icon(kind), kind)
        state = CarUiState().apply {
            this.night = night
            theme = CarThemes.byId(look)
            layout = CarLayout.COCKPIT
            place = Place(24.71, 46.68)
            weather = Weather(19, "°", if (night) 0 else 1, day = !night, high = 24, low = 13)
            apps += listOf(app("maps", "الخرائط", CarAppKind.NAVIGATION), app(LibraryNow.APP_ID, "دروب", CarAppKind.MEDIA), app("calls", "الهاتف", CarAppKind.PHONE), app("notifications", "الإشعارات", CarAppKind.NOTIFICATIONS))
            activeNavAppId = "maps"
            activeMediaAppId = LibraryNow.APP_ID
            nowPlaying = playing("سورة الكهف", "ماهر المعيقلي", 432_000, 1_900_000)
            shelf = HomeShelf(goOn = GO_ON, begun = true, atHand = KEPT, chosen = true, canKeep = null)
        }
        guide(0)
    }

    /** An app's icon, drawn for the film: the phone's own aren't here. */
    private fun icon(kind: CarAppKind): Bitmap = Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888).also { b ->
        val c = Canvas(b)
        val brush = Paint(Paint.ANTI_ALIAS_FLAG)
        if (kind == CarAppKind.MEDIA) { context.getDrawable(R.mipmap.ic_launcher)!!.apply { setBounds(0, 0, 192, 192); draw(c) }; return@also }
        val (from, to) = when (kind) { CarAppKind.NAVIGATION -> 0xff3fb27f to 0xff1c7f8a; CarAppKind.PHONE -> 0xff43c06a to 0xff1e8a4a; else -> 0xffffb25a to 0xffe06a2c }
        brush.shader = LinearGradient(0f, 0f, 192f, 192f, from.toInt(), to.toInt(), Shader.TileMode.CLAMP)
        c.drawRoundRect(0f, 0f, 192f, 192f, 52f, 52f, brush)
        val symbol = when (kind) { CarAppKind.NAVIGATION -> Icons.Rounded.Navigation; CarAppKind.PHONE -> Icons.Rounded.Call; else -> Icons.Rounded.Notifications }
        brush.shader = null
        brush.color = 0xffffffff.toInt()
        c.translate(42f, 42f); c.scale(108f / symbol.viewportWidth, 108f / symbol.viewportHeight)
        symbol.root.filterIsInstance<VectorPath>().forEach { c.drawPath(PathParser().addPathNodes(it.pathData).toPath().asAndroidPath(), brush) }
    }

    internal fun playing(title: String, by: String, at: Long, long: Long) =
        NowPlaying(LibraryNow.APP_ID, title, by, null, playing = true, positionMs = at, durationMs = long, updatedAtMs = SystemClock.elapsedRealtime(), playWanted = true)

    private fun left(i: Int) = (drive.getJSONObject(i.coerceIn(0, drive.length() - 1)).getDouble("left"))
    private var ahead by mutableIntStateOf(160)
    private var turned by mutableStateOf(false)

    /** The [i]-th moment of the drive on the map: where the car is, how fast, and what the map app says. */
    internal fun guide(i: Int, fast: Boolean = false) {
        town = i.coerceIn(0, drive.length() - 1)
        val left = left(town)
        turned = left < -6
        ahead = if (turned) 1_200 else (left / 10).roundToInt().coerceAtLeast(1) * 10
        if (fast && town % 9 == 0) speed = drive.getJSONObject(town).getDouble("v").roundToInt()
        state.trip = androidx.car.app.navigation.model.Trip.Builder()
            .addStep(step(turned), TravelEstimate.Builder(distance(ahead), arrival()).build())
            .addDestination(Destination.Builder().setName("المنزل").build(), TravelEstimate.Builder(Distance.create(14.2, Distance.UNIT_KILOMETERS), arrival()).build())
            .build()
    }

    private fun distance(metres: Int) = if (metres >= 1_000) Distance.create(metres / 1_000.0, Distance.UNIT_KILOMETERS) else Distance.create(metres.toDouble(), Distance.UNIT_METERS)
    private fun arrival() = DateTimeWithZone.create(EVENING + 1_320_000, TimeZone.getDefault())
    private fun step(second: Boolean) = if (second) Step.Builder("شارع النخيل").setManeuver(Maneuver.Builder(Maneuver.TYPE_TURN_NORMAL_LEFT).build()).build()
        else Step.Builder("طريق البحر").setManeuver(Maneuver.Builder(Maneuver.TYPE_TURN_NORMAL_RIGHT).build()).build()

    private fun route(ahead: Int, turned: Boolean): NavigationTemplate = NavigationTemplate.Builder()
        .setNavigationInfo(RoutingInfo.Builder().setCurrentStep(step(turned), distance(ahead)).apply { if (!turned) setNextStep(step(true)) }.build())
        .setDestinationTravelEstimate(TravelEstimate.Builder(Distance.create(14.2, Distance.UNIT_KILOMETERS), arrival()).setRemainingTimeSeconds(1_320).build())
        .setActionStrip(ActionStrip.Builder().addAction(Action.Builder().setTitle("إنهاء").setOnClickListener { }.build()).build())
        .build()

    @Composable
    private fun Town(kind: String, modifier: Modifier) {
        val by = if (!state.night) "day" else if (state.theme.id == TITANIUM) "steel" else "night"
        val picture = remember(town, by) { BitmapFactory.decodeFile(File(folder, "map/${by}_${kind}_%04d.jpg".format(Locale.ROOT, town.coerceAtMost(if (kind == "card") 299 else 599))).path).asImageBitmap() }
        Image(picture, null, modifier, contentScale = ContentScale.Crop)
    }

    @Composable
    private fun Route(modifier: Modifier) = Box(modifier) {
        Town("wide", Modifier.wholeMapSize())
        OverMap { RenderTemplate(remember(ahead, turned) { route(ahead, turned) }, remember(state.night) { NavHostStandIn(state.night) }, Modifier.fillMaxSize()) }
    }

    /** What a touch asks for, done as the car's session does it. */
    private val actions = Proxy.newProxyInstance(Film::class.java.classLoader, arrayOf(CarActions::class.java)) { me, method, with ->
        when (method.name) {
            "equals" -> me === with[0]
            "hashCode" -> System.identityHashCode(me)
            else -> { asked(method.name, with?.firstOrNull()); null }
        }
    } as CarActions

    private fun asked(what: String, of: Any?) {
        when (what) {
            "goHome" -> state.screen = CarScreen.Dashboard
            "openLauncher" -> state.screen = CarScreen.Launcher
            "openApp" -> state.screen = CarScreen.App((of as CarAppEntry).id)
            "openMaps" -> state.screen = CarScreen.App("maps")
            "openSection" -> { LibraryNow.show(of as Section); state.screen = CarScreen.App(LibraryNow.APP_ID); library.open(of) }
            "keepAtHand" -> state.shelf = state.shelf?.copy(atHand = listOf(HomeItem("adab/1/12", Section.ADAB, "قول على قول", null, Photos.of(Section.ADAB, 12))) + state.shelf!!.atHand, canKeep = null)
            "answerCall" -> state.call = state.call?.copy(ringing = false, sinceMs = System.currentTimeMillis())
            "endCall" -> state.call = null
            "switchDayNight" -> state.night = !state.night
            "mediaPlayPause" -> state.nowPlaying = state.nowPlaying?.let { NowPlaying(it.appId, it.title, it.subtitle, null, playing = !it.playing, positionMs = it.positionMs, durationMs = it.durationMs, updatedAtMs = SystemClock.elapsedRealtime(), playWanted = !it.playWanted) }
        }
    }

    // ---------------------------------------------------------------- the camera

    /** One shot: [name] is its folder, seen [zoom] times as big from [x], [y] of the screen on. */
    internal inner class Shot(private val name: String, private val zoom: Float, private val x: Float, private val y: Float, private var n: Int) {
        private val screen = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        private val touches = JSONArray()
        private val drawn = Bitmap.createBitmap(W * 2, H * 2, Bitmap.Config.ARGB_8888)
        private val into = File(folder, "ui/$name").also { it.deleteRecursively(); it.mkdirs() }

        init {
            // From now on a frame only as time goes by: the opening isn't over before the first picture.
            ShadowChoreographer.setPaused(true)
            ShadowChoreographer.setFrameDelay(Duration.ofMillis(11))
            screen.get().setContent {
                CompositionLocalProvider(LocalSpeedSource provides { speed?.let { ShownSpeed(it, miles = false) } }, LocalWallClock provides clock.let { now -> remember(now) { { now } } }, LocalTripSource provides { trip }) {
                    val own = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(own.density * zoom, own.fontScale)) {
                        val k = own.density * zoom
                        Box(Modifier.fillMaxSize().clipToBounds().layout { it, within ->
                            val whole = it.measure(Constraints.fixed((W * k).roundToInt(), (H * k).roundToInt()))
                            layout(within.maxWidth, within.maxHeight) { whole.place((-x * k).roundToInt(), (-y * k).roundToInt()) }
                        }) {
                            InFrame(ProjectionLayout((W * k).roundToInt(), (H * k).roundToInt(), 0, 0, 0, 0, 0, (TOP * k).roundToInt(), (RIGHT * k).roundToInt(), 0)) { place ->
                                CarTheme(night = state.night, theme = state.theme) {
                                    CarShell(state, actions, appContent = { app, m -> when {
                                        app.isNavigation -> Route(m)
                                        app.id == LibraryNow.APP_ID -> library.Page(m)
                                        else -> Box(m)
                                    } }, navMap = { _, m -> Town("card", m.clickable(remember { MutableInteractionSource() }, null) { asked("openMaps", null) }) }, modifier = place)
                                }
                            }
                        }
                    }
                }
            }
        }

        private fun root(view: View): ViewRootForTest? = view as? ViewRootForTest
            ?: (view as? ViewGroup)?.let { group -> (0 until group.childCount).firstNotNullOfOrNull { root(group.getChildAt(it)) } }
        private val window get() = screen.get().window.decorView
        private fun all(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::all)
        fun nodes() = all(root(window)!!.semanticsOwner.unmergedRootSemanticsNode)

        private fun lay() {
            window.measure(View.MeasureSpec.makeMeasureSpec(W * 2, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(H * 2, View.MeasureSpec.EXACTLY))
            window.layout(0, 0, W * 2, H * 2)
        }

        private fun pass(ms: Long) {
            var left = ms
            while (left > 0) { val by = minOf(8L, left); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(by)); left -= by }
        }

        /** Lets what's off the screen's thread be done, without a picture and, with [still], without time passing. */
        fun wait(what: String, done: () -> Boolean) {
            val end = System.nanoTime() + 40_000_000_000L
            var turn = 0
            while (!done()) {
                if (System.nanoTime() > end) throw AssertionError("still not: $what")
                if (turn++ % 12 == 0) lay()
                pass(8); Thread.sleep(2)
            }
        }

        /** The library is connected and its lists are there before the film starts, as on a drive that's under way. */
        fun ready(vararg sections: Section) {
            state.screen = CarScreen.App(LibraryNow.APP_ID)
            wait("the library") { library.ready }
            for (section in sections) { library.open(section); wait("the list of $section") { library.listed }; warm(5, ms = 80) }
            if (Section.PODCAST in sections) { wait("the covers") { File(context.filesDir, "darb/covers").list().orEmpty().count { it.endsWith(".jpg") } >= 10 }; library.open(Section.PODCAST); warm(10, ms = 80) }
            state.screen = CarScreen.Dashboard
            warm(8, ms = 400)
        }

        /** The pictures read off the screen's thread are there before the first frame. */
        fun warm(times: Int = 6, ms: Long = 0) = repeat(times) { lay(); window.draw(Canvas(drawn)); pass(ms); shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(80) }

        /** The library answers from threads of its own: it's given the time for it, but the film none. */
        fun answer(until: () -> Boolean = { library.listed }) {
            val end = System.nanoTime() + 4_000_000_000L
            do { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(10) } while (!until() && System.nanoTime() < end)
            repeat(12) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(10) }
        }

        /** [count] pictures, a thirtieth of a second apart; [each] says what is different in the i-th. */
        fun roll(count: Int, each: (Int) -> Unit = {}) = repeat(count) { i ->
            each(i)
            pass(if (n % 3 == 0) 34 else 33)
            lay()
            drawn.eraseColor(0)
            window.draw(Canvas(drawn))
            File(into, "%04d.jpg".format(Locale.ROOT, n++)).outputStream().buffered(1 shl 18).use { drawn.compress(Bitmap.CompressFormat.JPEG, 97, it) }
        }

        /** The spot of what's called or says [what], for a finger. */
        fun spot(what: String, last: Boolean = false): Offset = nodes().filter { it.words == what || it.called == what }.let { if (last) it.last() else it.first() }.boundsInRoot.center

        /** Where the screen has the spot at [x], [y] units of its own. */
        fun point(x: Float, y: Float) = Offset((x - this.x) * 2 * zoom, (y - this.y) * 2 * zoom)

        /** A finger draws from [from] to [to] in [count] pictures. */
        fun drag(from: Offset, to: Offset, count: Int, each: (Int) -> Unit = {}) {
            val view = root(window) as View
            val down = SystemClock.uptimeMillis()
            fun send(action: Int, at: Offset) = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, at.x, at.y, 0).run { view.dispatchTouchEvent(this); recycle() }
            send(MotionEvent.ACTION_DOWN, from)
            touches.put(JSONObject().put("frame", n).put("x", from.x.toDouble()).put("y", from.y.toDouble()).put("tox", to.x.toDouble()).put("toy", to.y.toDouble()).put("long", count).put("what", "drag"))
            repeat(count) { i -> val t = ease((i + 1f) / count); send(MotionEvent.ACTION_MOVE, Offset(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t)); roll(1) { each(i) } }
            send(MotionEvent.ACTION_UP, to)
        }

        /** A finger comes down at [at] and goes up again; the film is told where and when. */
        fun touch(at: Offset, what: String = "") {
            touches.put(JSONObject().put("frame", n).put("x", at.x.toDouble()).put("y", at.y.toDouble()).put("what", what))
            val view = root(window) as View
            val now = SystemClock.uptimeMillis()
            for ((after, action) in listOf(0L to MotionEvent.ACTION_DOWN, 60L to MotionEvent.ACTION_UP)) MotionEvent.obtain(now, now + after, action, at.x, at.y, 0).run { view.dispatchTouchEvent(this); recycle() }
        }

        fun touch(what: String, last: Boolean = false) = touch(spot(what, last), what)

        fun scroll(by: Float, steps: Int, each: (Int) -> Unit = {}) {
            val list = nodes().filter { SemanticsActions.ScrollBy in it.config }.maxBy { it.size.width * it.size.height }
            roll(steps) { i -> each(i); val part = ease((i + 1f) / steps) - ease(i / steps.toFloat()); list.config[SemanticsActions.ScrollBy].action!!(0f, by * part) }
        }

        fun cut() {
            File(into, "touches.json").writeText(touches.toString())
            println("filmed $name: $n")
            screen.pause().stop().destroy()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofSeconds(1))
        }
    }

    /** The part of the screen that a shot shows, [zoom] times as big, from [x], [y] on. */
    internal class Cut(val suffix: String, val zoom: Float, val x: Float, val y: Float)

    internal fun film(name: String, look: String, night: Boolean, cut: Cut = WHOLE, books: Boolean = false, from: Int = 0, before: () -> Unit = {}, script: Shot.() -> Unit) {
        if (folder == null) return
        begin(look, night)
        if (books) library = Library()
        before()
        try { Shot(name + cut.suffix, cut.zoom, cut.x, cut.y, from).run { try { script() } finally { cut() } } } finally { if (books) library.close() }
    }

    internal fun ease(t: Float) = t.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }

    // ---------------------------------------------------------------- the library, the real one

    /** Darb's own library at work, with a sound server that says nothing and takes its time over it. */
    internal inner class Library : AutoCloseable {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        private val quiet = Quiet(1_900)
        private val component = ComponentName(context, DarbLibraryService::class.java)
        private val app = MediaApp(context.packageName, component, "دروب", null)

        init {
            Web.open = { url -> if ("mzstatic" in url.host) Cover(url) else throw IOException("no web here") }
            for (scheme in listOf("http", "https")) { System.setProperty("$scheme.proxyHost", "127.0.0.1"); System.setProperty("$scheme.proxyPort", "9") }
            System.setProperty("http.nonProxyHosts", "127.0.0.1")
            File(context.filesDir, "darb").mkdirs()
            val now = System.currentTimeMillis()
            File(context.filesDir, "darb/places").writeText(listOf(
                "quran/s/54/2\t1200000\t7200000\t${now - 60_000}\t0", "quran/s/102/18\t432000\t1900000\t$now\t0").joinToString("\n"))
            val reciters = context.assets.open("darb/reciters.json").bufferedReader().readText()
            File(context.filesDir, "darb/reciters.json").writeText(Regex("\"server\":\\s*\"https://[^/\"]+/").replace(reciters) { "\"server\":\"${quiet.url}" })
        }

        private val service = Robolectric.buildService(DarbLibraryService::class.java).create()
        private val hub: DefaultMediaHub

        init {
            shadowOf(RuntimeEnvironment.getApplication()).setComponentNameAndServiceForBindService(component, service.get().onBind(Intent(MediaLibraryService.SERVICE_INTERFACE).setComponent(component)))
            hub = DefaultMediaHub(context, scope)
            CarPlayerAudio.mediaFormat = PcmFormat(48_000, 2)
            CarPlayerAudio.listener = {}
            hub.select(app)
        }

        val ui: MediaUi get() = hub.uiFor(hub.connection.value!!)
        val ready: Boolean get() = ui.root != null && ui.tabs != null
        val listed: Boolean get() = ui.level?.loader?.let { it.items.isNotEmpty() && !it.loading } == true

        fun open(section: Section) = ui.showTab(section.ordinal, false)

        @Composable fun Page(modifier: Modifier) = hub.Screen(app, driving = false, modifier = modifier, onShowVideo = null)

        override fun close() {
            CarPlayerAudio.listener = null
            CarPlayerAudio.mediaFormat = null
            hub.release()
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(200))
            service.destroy()
            scope.cancel()
            quiet.close()
            AudioCache.of(context).release()
            AudioCache::class.java.getDeclaredField("cache").apply { isAccessible = true }.set(null, null)
        }
    }

    /** Instead of a show's own cover, which is its maker's: one of the app's photographs. */
    private inner class Cover(url: URL) : HttpURLConnection(url) {
        override fun getResponseCode() = 200
        override fun getInputStream(): InputStream {
            val all = listOf(Section.PODCAST, Section.ADAB).flatMap { Finish.CITY.photos(it) }
            val b = BitmapFactory.decodeResource(context.resources, all[(url.path.hashCode() and 0xffff) % all.size].square)
            return ByteArrayInputStream(ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, 95, it) }.toByteArray())
        }
        override fun connect() = Unit
        override fun disconnect() = Unit
        override fun usingProxy() = false
    }

    /** Sounds [seconds] long with nothing to hear in them. */
    private class Quiet(private val seconds: Int) : AutoCloseable {
        private val pool = Executors.newCachedThreadPool()
        private val server = com.sun.net.httpserver.HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
            executor = pool
            createContext("/") { call ->
                val head = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).put("RIFF".toByteArray()).putInt(36 + seconds * RATE * 2).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
                    .putInt(RATE).putInt(RATE * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(seconds * RATE * 2).array()
                val size = 44L + seconds * RATE * 2
                val from = call.requestHeaders.getFirst("Range")?.substringAfter("bytes=")?.substringBefore('-')?.toLongOrNull() ?: 0
                call.responseHeaders.add("Accept-Ranges", "bytes")
                call.responseHeaders.add("Content-Type", "audio/mpeg")
                if (from > 0) call.responseHeaders.add("Content-Range", "bytes $from-${size - 1}/$size")
                runCatching {
                    call.sendResponseHeaders(if (from > 0) 206 else 200, size - from)
                    call.responseBody.use { body ->
                        if (from < 44) body.write(head, from.toInt(), 44 - from.toInt())
                        val none = ByteArray(65_536)
                        var left = size - maxOf(from, 44)
                        while (left > 0) { val some = minOf(left, none.size.toLong()).toInt(); body.write(none, 0, some); left -= some }
                    }
                }
                call.close()
            }
            start()
        }
        val url = "http://127.0.0.1:${server.address.port}/"
        override fun close() { server.stop(0); pool.shutdownNow() }
        private companion object { const val RATE = 8_000 }
    }

    internal companion object {
        val WHOLE = Cut("", 1f, 0f, 0f)
        /** Close to the gauge, and to the prayer's card. */
        val GAUGE = Cut("_gauge", 2f, 60f, 40f)
        val PRAYER = Cut("_prayer", 3f, 650f, 80f)
        const val W = 1536
        const val H = 598
        const val TOP = 34
        const val RIGHT = 88
        const val CITY = "darb_city"
        const val TITANIUM = "darb_titanium"
        /** 2027-01-05, 6:12 in the evening in Riyadh. */
        const val EVENING = 1_799_161_920_000
        val GO_ON = listOf(
            HomeItem("adab/1/12", Section.ADAB, "قول على قول", "حسن الكرمي · الحلقة 12", null, heard = .62f, leftMs = 1_060_000),
            HomeItem("podcast/2/108", Section.PODCAST, "بودكاست أسمار", "الحلقة 108", null, heard = .28f, leftMs = 2_465_000),
        )
        val KEPT = listOf(
            HomeItem("quran/1/18", Section.QURAN, "سورة الكهف", null, Photos.of(Section.QURAN, 18)),
            HomeItem("radio/1", Section.RADIO, "إذاعة القرآن", null, Photos.of(Section.RADIO, 0)),
            HomeItem("podcast/2", Section.PODCAST, "بودكاست أسمار", null, Photos.of(Section.PODCAST, 0)),
        )
    }
}

/** The screen lights up and the car sets off: the whole of it, and the gauge from close by. */
abstract class FilmStart internal constructor(private val cut: Film.Cut) : Film() {
    @Test fun start() = film("start", CITY, night = true, cut = cut, before = { speed = 0 }) {
        warm()
        var on = 0f
        roll(340) { i ->
            val kmh = 96 * ease((i - 90) / 130f)
            // As a car tells it, some times a second: the gauge's light glides from one to the next.
            if (i % 9 == 0) speed = kmh.roundToInt()
            on += kmh / 72
            guide(on.roundToInt())
        }
    }
}
class FilmStartWhole : FilmStart(WHOLE)
class FilmStartGauge : FilmStart(GAUGE)

/** From page to page by the rail. */
class FilmRail : Film() {
    @Test fun rail() = film("rail", CITY, night = true, books = true, before = { LibraryNow.show(Section.QURAN) }) {
        ready(Section.QURAN, Section.PODCAST)
        fun on(count: Int) = roll(count) { guide(town + 1) }
        on(20)
        touch("القرآن"); answer(); on(28)
        touch("المكتبة"); answer(); on(28)
        touch("الخرائط"); on(28)
        touch("التطبيقات"); on(28)
        touch("الرئيسة"); on(40)
    }
}

/** The map from its card to the whole screen, a turn, and a call over it. */
class FilmMap : Film() {
    @Test fun map() = film("map", CITY, night = true, before = { speed = 72; guide(40) }) {
        warm(8, ms = 400)
        fun on(count: Int) = roll(count) { guide(town + 1, fast = true) }
        on(40)
        touch(point(1248f, 380f), "map"); on(320)
        state.call = CarCall(ringing = true, name = "المنزل", sinceMs = 0)
        on(66)
        touch("رد")
        // The call's seconds go by as the film's do, not as the drawing of its pictures does.
        roll(130) { i -> guide(town + 1, fast = true); state.call = state.call?.copy(sinceMs = System.currentTimeMillis() - i * 1_000L / 30 - 150) }
    }
}

/** The gauge's next page is the trip. */
abstract class FilmTrip internal constructor(private val cut: Film.Cut) : Film() {
    @Test fun trip() = film("trip", CITY, night = true, cut = cut, before = { guide(60) }) {
        warm(8, ms = 400)
        fun on(count: Int) = roll(count) { guide(town + 1) }
        on(30)
        drag(point(330f, 250f), point(560f, 250f), 12) { guide(town + 1) }
        on(150)
    }
}
class FilmTripWhole : FilmTrip(WHOLE)
class FilmTripGauge : FilmTrip(GAUGE)

/** The day goes by on the prayer's card, from before noon to the evening: by day and by night, to be joined at sunset. */
abstract class FilmDay internal constructor(private val night: Boolean, private val cut: Film.Cut) : Film() {
    private fun at(i: Int) { clock = EVENING - 24_720_000 + (26_760_000 * ease(i / 239f).toDouble()).toLong() }
    @Test fun day() {
        val from = if (night) 130 else 0
        film(if (night) "dusk" else "day", CITY, night, cut, from = from, before = { at(from) }) {
            warm(8, ms = 400)
            roll(if (night) 110 else 200) { at(from + it); guide(it / 2) }
        }
    }
}
class FilmDayWhole : FilmDay(false, WHOLE)
class FilmDayPrayer : FilmDay(false, PRAYER)
class FilmDuskWhole : FilmDay(true, WHOLE)
class FilmDuskPrayer : FilmDay(true, PRAYER)

/** The recitations: the list, and on from where it stopped. */
class FilmQuran : Film() {
    @Test fun quran() = film("quran", CITY, night = true, books = true) {
        ready(Section.QURAN)
        roll(16)
        touch("القرآن"); answer(); roll(56)
        drag(point(700f, 470f), point(700f, 170f), 16); roll(50)
        drag(point(700f, 200f), point(700f, 560f), 14); roll(44)
        println("on the page: " + nodes().mapNotNull { it.words ?: it.called }.joinToString(" | "))
        touch(point(1000f, 250f), "go on"); answer { library.ui.view.name != "BROWSE" }; roll(130)
        println("in the player: " + nodes().mapNotNull { it.words ?: it.called }.joinToString(" | "))
    }
}

/** The library's other parts. */
class FilmLibrary : Film() {
    @Test fun library() = film("library", CITY, night = true, books = true) {
        ready(Section.RADIO, Section.ADAB, Section.PODCAST)
        roll(14)
        touch("المكتبة"); answer(); warm(6); roll(50)
        println("in the library: " + nodes().mapNotNull { it.words ?: it.called }.joinToString(" | "))
        touch("أدب", last = true); answer(); roll(50)
        touch("الراديو", last = true); answer(); roll(60)
    }
}

/** What's heard now stays at hand. */
class FilmHeart : Film() {
    @Test fun heart() = film("heart", CITY, night = true, before = {
        LibraryNow.set(Section.ADAB, SignProvider.uri(Photos.of(Section.ADAB, 12)))
        state.nowPlaying = playing("قول على قول", "حسن الكرمي · الحلقة 12", 1_720_000, 2_780_000)
        state.shelf = HomeShelf(goOn = GO_ON.drop(1) + HomeItem("quran/1/18", Section.QURAN, "سورة الكهف", "ماهر المعيقلي", null, heard = .24f, leftMs = 1_460_000), begun = true, atHand = KEPT, chosen = true, canKeep = "adab/1/12")
    }) {
        warm(8, ms = 400)
        fun on(count: Int) = roll(count) { guide(town + 1) }
        on(40)
        println("at home: " + nodes().mapNotNull { it.words ?: it.called }.joinToString(" | "))
        touch(point(1010f, 296f), "keep"); on(130)
    }
}

/** The other look, at night and then by day. */
abstract class FilmTitanium internal constructor(private val cut: Film.Cut) : Film() {
    @Test fun titanium() = film("titanium", TITANIUM, night = true, cut = cut, before = { speed = 40; guide(20) }) {
        warm(8, ms = 400)
        fun on(count: Int) = roll(count) { i -> guide(town + 1); if (town % 9 == 0) speed = (40 + 78 * ease((town - 30) / 90f)).roundToInt() }
        on(130)
        touch(point(277f, 65f), "day"); on(110)
    }
}
class FilmTitaniumWhole : FilmTitanium(WHOLE)
class FilmTitaniumGauge : FilmTitanium(GAUGE)

/** The phone's own first page: down to the cars' certificate, and what it asks of a car it doesn't know. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ar-ldrtl-w411dp-h860dp-night-420dpi", application = Application::class)
class FilmPhone {
    private val folder = System.getenv("DARB_FILM")?.let(::File)

    private fun shoot(name: String, before: () -> Unit = {}, script: PhoneShot.() -> Unit) {
        if (folder == null) return
        // The phone's clock says what the car's does in the film: twelve past six in the evening.
        TimeZone.setDefault(SimpleTimeZone(((18 * 60 + 12) * 60_000L - System.currentTimeMillis() % 86_400_000L).toInt().let { if (it < -43_200_000) it + 86_400_000 else it }, "film"))
        Locale.setDefault(Locale("ar", "SA"))
        ShadowBuild.setModel("Phone")
        before()
        PhoneShot(File(folder, "ui/$name")).run { try { script() } finally { cut() } }
    }

    @Test fun first() = shoot("phone") {
        until("the certificate's step") { nodes().any { it.words == context.getString(R.string.darb_cert_step_title) } }
        roll(50)
        drag(Offset(560f, 1900f), Offset(560f, 1050f), 16)
        roll(22)
        val step = nodes().first { it.words == context.getString(R.string.darb_cert_step_title) }.boundsInRoot
        touch(Offset(nodes().filter { it.words == context.getString(R.string.setup_action_set_up) }.minBy { kotlin.math.abs(it.boundsInRoot.center.y - step.center.y) }.boundsInRoot.center.x, step.center.y + 20))
        roll(34)
        // Only shown: the certificate itself isn't fetched for a film.
        mark(nodes().first { it.words == context.getString(R.string.cert_action_download) }.boundsInRoot.center)
        roll(40)
    }

    @Test fun trust() = shoot("trust", before = {
        @Suppress("UNCHECKED_CAST")
        val now = ProjectionService::class.java.getDeclaredField("_state").apply { isAccessible = true }.get(null) as MutableStateFlow<ProjectionService.State>
        now.value = now.value.copy(lastError = context.getString(R.string.notif_cert_untrusted_message), pendingTrust = PinRefusal("car", "6f1d20c97be84a35", changed = false))
    }) {
        until("the question") { nodes().any { "SHA-256" in it.words.orEmpty() } }
        roll(60)
        touch(nodes().first { "SHA-256" in it.words.orEmpty() }.boundsInRoot.center)
        roll(50)
    }

    private val context get() = RuntimeEnvironment.getApplication()

    private class PhoneShot(private val into: File) {
        private val w = 1079
        private val h = 2258
        private val screen = Robolectric.buildActivity(MainActivity::class.java).setup()
        private val drawn = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        private val touches = JSONArray()
        private var n = 0
        private val window get() = screen.get().window.decorView
        init { into.deleteRecursively(); into.mkdirs(); ShadowChoreographer.setPaused(true); ShadowChoreographer.setFrameDelay(Duration.ofMillis(11)) }

        private fun root(view: View): ViewRootForTest? = view as? ViewRootForTest ?: (view as? ViewGroup)?.let { group -> (0 until group.childCount).firstNotNullOfOrNull { root(group.getChildAt(it)) } }
        private fun all(node: SemanticsNode): List<SemanticsNode> = listOf(node) + node.children.flatMap(::all)
        fun nodes() = all(root(window)!!.semanticsOwner.unmergedRootSemanticsNode)
        private fun lay() { window.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY)); window.layout(0, 0, w, h) }
        private fun pass(ms: Long) { var left = ms; while (left > 0) { val by = minOf(8L, left); shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(by)); left -= by } }
        fun until(what: String, done: () -> Boolean) {
            val end = System.nanoTime() + 25_000_000_000L
            do { lay(); window.draw(Canvas(drawn)); pass(60); Thread.sleep(20); if (System.nanoTime() > end) throw AssertionError("still not: $what") } while (!done())
            repeat(6) { lay(); window.draw(Canvas(drawn)); pass(200); Thread.sleep(60) }
        }
        fun roll(count: Int) = repeat(count) {
            pass(if (n % 3 == 0) 34 else 33); lay(); drawn.eraseColor(0); window.draw(Canvas(drawn))
            File(into, "%04d.jpg".format(Locale.ROOT, n++)).outputStream().buffered(1 shl 18).use { drawn.compress(Bitmap.CompressFormat.JPEG, 97, it) }
        }
        private fun send(action: Int, at: Offset, down: Long, time: Long) = MotionEvent.obtain(down, time, action, at.x, at.y, 0).run { (root(window) as View).dispatchTouchEvent(this); recycle() }
        fun touch(at: Offset) {
            touches.put(JSONObject().put("frame", n).put("x", at.x.toDouble()).put("y", at.y.toDouble()).put("what", "tap"))
            val now = SystemClock.uptimeMillis(); send(MotionEvent.ACTION_DOWN, at, now, now); roll(3); send(MotionEvent.ACTION_UP, at, now, SystemClock.uptimeMillis())
        }
        /** A touch that's only drawn into the film. */
        fun mark(at: Offset) { touches.put(JSONObject().put("frame", n).put("x", at.x.toDouble()).put("y", at.y.toDouble()).put("what", "mark")) }
        fun drag(from: Offset, to: Offset, count: Int) {
            touches.put(JSONObject().put("frame", n).put("x", from.x.toDouble()).put("y", from.y.toDouble()).put("tox", to.x.toDouble()).put("toy", to.y.toDouble()).put("long", count).put("what", "drag"))
            val down = SystemClock.uptimeMillis(); send(MotionEvent.ACTION_DOWN, from, down, down)
            repeat(count) { i -> val t = ((i + 1f) / count).let { it * it * (3 - 2 * it) }; send(MotionEvent.ACTION_MOVE, Offset(from.x + (to.x - from.x) * t, from.y + (to.y - from.y) * t), down, SystemClock.uptimeMillis()); roll(1) }
            send(MotionEvent.ACTION_UP, to, down, SystemClock.uptimeMillis())
        }
        fun cut() { File(into, "touches.json").writeText(touches.toString()); println("filmed ${into.name}: $n"); screen.pause().stop().destroy() }
    }
}

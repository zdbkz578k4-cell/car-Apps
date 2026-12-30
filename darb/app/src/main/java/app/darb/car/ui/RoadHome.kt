package app.darb.car.ui

import android.text.format.DateFormat
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import app.darb.car.drive.LocalSpeedSource
import app.darb.car.drive.ShownSpeed
import app.darb.car.library.LibraryNow
import app.darb.car.library.Section
import app.darb.car.prayer.NextPrayer
import app.darb.car.prayer.Prayer
import app.darb.car.prayer.PrayerClock
import app.darb.car.prayer.rememberNextPrayer
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.delay
import net.prototux.aare.R
import net.prototux.aare.host.templates.CarFormat
import net.prototux.aare.host.templates.maneuverVector
import net.prototux.aare.ui.car.AppIcon
import net.prototux.aare.ui.car.CarActions
import net.prototux.aare.ui.car.CarAppEntry
import net.prototux.aare.ui.car.CarAppKind
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.LocalDashCardHooks
import net.prototux.aare.ui.car.NowPlaying
import net.prototux.aare.ui.car.guiding
import net.prototux.aare.ui.car.placeNow
import net.prototux.aare.ui.car.rotaryArea

/**
 * The home screen: a road, with everything on its signs. From the gantry above hang what's playing,
 * on the driver's side, and the time with the next prayer; the speed is painted on the asphalt, or
 * a guide sign stands there while a navigation app guides; and along the bottom, a sign for each
 * place to go.
 *
 * Drawn for a screen of 800 x 480 points and scaled to the real one, so a sign takes the same share
 * of any screen; an upright screen hangs the signs one under the other.
 */
@Composable
internal fun RoadHome(state: CarUiState, actions: CarActions, modifier: Modifier) {
    // A knob's starting point, as on every other screen (see ContentArea); harmless on touch screens.
    val entry = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val inputMode = LocalInputModeManager.current.inputMode
    LaunchedEffect(Unit) { runCatching { entry.requestFocus() } }
    LaunchedEffect(inputMode) { if (!focused) runCatching { entry.requestFocus() } }

    BoxWithConstraints(modifier.onFocusChanged { focused = it.hasFocus }) {
        val width = maxWidth
        val upright = maxHeight > width
        val scale = roadScale(width, maxHeight)
        val now = rememberMinute()
        CompositionLocalProvider(LocalSignScale provides scale) {
            val colors = RoadColors.of(state.night)
            if (upright) {
                val signs = pt(16 + 124 + 10 + 200)
                RoadScene(colors, horizon = signs + pt(60), unit = pt(1), margin = pt(12), gantry = true, Modifier.fillMaxSize())
                Column(Modifier.fillMaxSize().padding(horizontal = pt(28)), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(pt(16)))
                    TimeSign(state, actions, now, Modifier.fillMaxWidth().height(pt(124)))
                    Spacer(Modifier.height(pt(10)))
                    PlayerSign(state, actions, Modifier.fillMaxWidth().height(pt(200)))
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) { OnTheRoad(state, actions, stacked = true) }
                    PlaceSigns(state, actions, rows = 2, Modifier.fillMaxWidth().focusRequester(entry))
                }
            } else {
                val signsBottom = pt(16 + 196)
                RoadScene(colors, horizon = signsBottom + pt(42), unit = pt(1), margin = pt(20), gantry = true, Modifier.fillMaxSize())
                Column(Modifier.fillMaxSize()) {
                    // The driver's side by the car, not by the language: placed left to right, each sign written its own way.
                    val direction = LocalLayoutDirection.current
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Row(Modifier.fillMaxWidth().padding(start = pt(42), end = pt(42), top = pt(16)).height(pt(196)), horizontalArrangement = Arrangement.SpaceBetween) {
                            val player: @Composable () -> Unit = {
                                PlayerSign(state, actions, Modifier.width(signWidth(width, 0.62f, 470, 640)).fillMaxHeight())
                            }
                            val time: @Composable () -> Unit = {
                                TimeSign(state, actions, now, Modifier.width(signWidth(width, 0.3f, 232, 320)).fillMaxHeight())
                            }
                            CompositionLocalProvider(LocalLayoutDirection provides direction) {
                                if (state.driverOnRight) { time(); player() } else { player(); time() }
                            }
                        }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.BottomCenter) { OnTheRoad(state, actions, stacked = false) }
                    PlaceSigns(state, actions, rows = 1, Modifier.fillMaxWidth().padding(horizontal = pt(16)).focusRequester(entry))
                }
            }
        }
    }
}

/** How big a point of the design is on a screen this size, in dp: the tighter side decides. */
internal fun roadScale(width: Dp, height: Dp): Float {
    val upright = height > width
    val (w, h) = if (upright) 480f to 800f else 800f to 480f
    return minOf(width.value / w, height.value / h).coerceIn(0.6f, 2.4f)
}

/** A hanging sign's width: this [share] of what's between the posts, from [min] to [max] points. */
@Composable
private fun signWidth(screen: Dp, share: Float, min: Int, max: Int): Dp = ((screen - pt(84)) * share).coerceIn(pt(min), pt(max))

/** The time on the signs: the phone's; a drawn picture of the screen gives its own. */
internal val LocalWallClock = staticCompositionLocalOf<() -> Long> { System::currentTimeMillis }

/** The wall clock's time, updated as each minute starts. */
@Composable
internal fun rememberMinute(): Long {
    val clock = LocalWallClock.current
    var now by remember { mutableLongStateOf(clock()) }
    LaunchedEffect(clock) {
        while (true) {
            now = clock()
            // Never long asleep: the phone's clock or time zone may be set meanwhile.
            delay((60_000 - now % 60_000 + 20).coerceAtMost(15_000))
        }
    }
    return now
}

// ---------------------------------------------------------------- what's playing

/**
 * How a sign shows what plays: its colour, what it is ([short] on a small sign), and an app's icon
 * if it isn't Darb's own. [live]: a broadcast, with no place in it to be at.
 */
internal class Playing(val paint: SignPaint, val kind: String, val app: CarAppEntry?, val icon: ImageVector?, val short: String = kind, val live: Boolean = false)

/** The sign for [np]: a section's own colour for Darb's library, a grey one with its name for another app. */
@Composable
internal fun playingOn(state: CarUiState, np: NowPlaying?): Playing {
    val section by LibraryNow.section.collectAsState()
    val app = state.app(np?.appId ?: state.activeMediaAppId)
    val ours = np?.appId == LibraryNow.APP_ID
    return when {
        np == null -> Playing(SignPaint.Blue, stringResource(R.string.darb_kind_player), app, null)
        ours && section == Section.QURAN -> Playing(SignPaint.Green, stringResource(R.string.darb_kind_quran), app, RoadIcons.Quran, stringResource(R.string.darb_sign_quran))
        ours && section == Section.PODCAST -> Playing(SignPaint.Blue, stringResource(R.string.darb_kind_podcast), app, RoadIcons.Podcast)
        ours && section == Section.ADAB -> Playing(SignPaint.Brown, stringResource(R.string.darb_kind_adab), app, RoadIcons.Adab, stringResource(R.string.darb_sign_adab))
        ours && section == Section.RADIO -> Playing(SignPaint.Orange, stringResource(R.string.darb_kind_radio), app, RoadIcons.Radio, live = np.durationMs <= 0)
        else -> Playing(SignPaint.Grey, app?.label ?: stringResource(R.string.darb_kind_player), app, null)
    }
}

/** What plays, how far it is, and the buttons for it. The sign opens the player. */
@Composable
private fun PlayerSign(state: CarUiState, actions: CarActions, modifier: Modifier) {
    val np = state.nowPlaying
    val on = playingOn(state, np)
    val late = isLate(np)
    RoadSign(on.paint, modifier.rotaryArea(), contentAlignment = Alignment.TopStart,
        onClick = on.app?.let { app -> { actions.openApp(app) } }) {
        Column(Modifier.fillMaxSize().padding(start = pt(22), end = pt(22), top = pt(16), bottom = pt(16)), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (np != null && on.icon != null) {
                            Icon(on.icon, null, Modifier.size(pt(22)))
                            Spacer(Modifier.width(pt(8)))
                        } else if (np != null && on.app?.icon != null) {
                            AppIcon(on.app, pt(24).value.toInt())
                            Spacer(Modifier.width(pt(8)))
                        }
                        Text(on.kind, style = signText(17), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    TitleSign(np?.title?.ifBlank { on.kind } ?: stringResource(R.string.darb_nothing_title))
                    val sub = if (np == null) stringResource(R.string.darb_nothing_text) else if (late) stringResource(R.string.common_loading) else np.subtitle
                    if (sub.isNotBlank()) SubtitleSign(sub)
                }
                Spacer(Modifier.width(pt(14)))
                // Previous on the left and next on the right in every language, like the keys on the wheel.
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(horizontalArrangement = Arrangement.spacedBy(pt(8)), verticalAlignment = Alignment.CenterVertically) {
                        if (np != null) SignButton(RoadIcons.Previous, stringResource(R.string.media_action_previous), on.paint, pt(58), pt(26)) { actions.mediaPrevious() }
                        val pauses = np?.playWanted == true
                        if (np != null || on.app != null) SignButton(if (pauses) RoadIcons.Pause else RoadIcons.Play,
                            stringResource(if (pauses) R.string.media_action_pause else R.string.media_action_play), on.paint, pt(76), pt(36), filled = true) { actions.mediaPlayPause() }
                        if (np != null) SignButton(RoadIcons.Next, stringResource(R.string.media_action_next), on.paint, pt(58), pt(26)) { actions.mediaNext() }
                    }
                }
            }
            if (np != null) PlayerProgress(np, on.live)
        }
    }
}

/** Play was asked for a while ago and nothing is heard yet: the sign then says that it's coming. */
@Composable
internal fun isLate(np: NowPlaying?): Boolean {
    val waits = np != null && np.playWanted && !np.playing
    var late by remember(waits, np?.title) { mutableStateOf(false) }
    LaunchedEffect(waits, np?.title) {
        if (!waits) return@LaunchedEffect
        delay(LATE_MS)
        late = true
    }
    return late
}

/** How long a sound may take to come before the sign says that it's loading. */
private const val LATE_MS = 4_000L

/**
 * The time played, a bar, and the length, once it's known; for a broadcast ([live]), a full bar and
 * "Live". Left to right in every language.
 */
@Composable
private fun PlayerProgress(np: NowPlaying, live: Boolean) {
    val length = np.durationMs.takeIf { it > 0 }
    val played = rememberPlayed(np)
    val done = if (live) 1f else if (length != null) played.toFloat() / length else 0f
    val ink = androidx.compose.material3.LocalContentColor.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(pt(12))) {
            if (!live) Text(clockTime(played), style = signDigits(17, FontWeight.Bold), maxLines = 1)
            val stroke = pt(2)
            Spacer(Modifier.weight(1f).height(pt(8)).drawBehind {
                val s = stroke.toPx()
                val r = CornerRadius(size.height / 2)
                drawRoundRect(ink, Offset(s / 2, s / 2), Size(size.width - s, size.height - s), r, style = Stroke(s))
                if (done > 0f) drawRoundRect(ink, size = Size((size.width * done).coerceAtLeast(size.height), size.height), cornerRadius = r)
            })
            if (live) Text(stringResource(R.string.darb_live), style = signText(15), maxLines = 1)
            else if (length != null) Text(clockTime(length), style = signDigits(17, FontWeight.Bold), maxLines = 1)
        }
    }
}

/** How far into [np] the listener is, a second at a time while it plays. */
@Composable
internal fun rememberPlayed(np: NowPlaying): Long {
    var now by remember { mutableLongStateOf(android.os.SystemClock.elapsedRealtime()) }
    LaunchedEffect(np.playing, np.updatedAtMs) {
        now = android.os.SystemClock.elapsedRealtime()
        while (np.playing) { delay(1_000); now = android.os.SystemClock.elapsedRealtime() }
    }
    return placeNow(np.positionMs, np.playing, np.updatedAtMs, now, np.speed).coerceIn(0, np.durationMs.takeIf { it > 0 } ?: Long.MAX_VALUE)
}

/** "7:12", or "1:07:12" from an hour on: Latin digits, as everywhere on the signs. */
internal fun clockTime(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return if (s >= 3600) String.format(Locale.ROOT, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60)
    else String.format(Locale.ROOT, "%d:%02d", s / 60, s % 60)
}

/** Who is heard, and what else is known with a " · " before it: as many of them as fit whole. */
@Composable
private fun SubtitleSign(text: String) = BoxWithConstraints {
    val measurer = rememberTextMeasurer()
    val style = signText(17)
    val room = constraints.maxWidth
    val shown = remember(text, room, style) {
        val parts = text.split(" · ")
        (parts.size downTo 1).map { parts.take(it).joinToString(" · ") }
            .firstOrNull { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width <= room } ?: parts.first()
    }
    Text(shown, style = style, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** What plays: on one line while it's big enough to read at a glance, a longer title on two. */
@Composable
private fun TitleSign(text: String) = BoxWithConstraints {
    val measurer = rememberTextMeasurer()
    val biggest = signText(34, FontWeight.ExtraBold)
    val room = constraints.maxWidth
    val size = remember(text, room, biggest) {
        (34 downTo 26 step 2).firstOrNull { size ->
            measurer.measure(text, biggest.copy(fontSize = biggest.fontSize * (size / 34f)), softWrap = false, maxLines = 1).size.width <= room
        }
    }
    if (size != null) Text(text, style = signText(size, FontWeight.ExtraBold), softWrap = false, maxLines = 1)
    else FitSign(text, max = 26, min = 21, lines = 2)
}

/** A sign's main words, from [max] points down to [min] until they fit in [lines] lines. */
@Composable
internal fun FitSign(text: String, max: Int, min: Int, lines: Int = 1, modifier: Modifier = Modifier, align: TextAlign? = null) {
    val density = LocalDensity.current
    val (small, big) = with(density) { pt(min).toSp() to pt(max).toSp() }
    // The line's height follows the size found: in em, not in points.
    val style = signText(max, FontWeight.ExtraBold).copy(lineHeight = TextUnit(1.36f, androidx.compose.ui.unit.TextUnitType.Em))
    Text(text, modifier, style = style, maxLines = lines, overflow = TextOverflow.Ellipsis, textAlign = align,
        autoSize = TextAutoSize.StepBased(minFontSize = small, maxFontSize = big, stepSize = with(density) { 1.dp.toSp() }))
}

// ---------------------------------------------------------------- the time

/** The time, the next prayer and the temperature. The sign opens the notifications; its button changes day and night. */
@Composable
private fun TimeSign(state: CarUiState, actions: CarActions, nowMs: Long, modifier: Modifier) {
    val paint = SignPaint.White
    val notifications = state.apps.firstOrNull { it.kind == CarAppKind.NOTIFICATIONS }
    Box(modifier.rotaryArea()) {
        RoadSign(paint, Modifier.fillMaxSize(), contentAlignment = Alignment.TopStart, onClick = notifications?.let { n -> { actions.openApp(n) } }) {
            BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = pt(20), vertical = pt(16))) {
                // An upright screen's sign is wide and low: the prayer goes beside the clock instead of under it.
                val wide = maxWidth > maxHeight * 2.4f
                val time = signClock(nowMs)
                // Beside its button with a little air between them, whatever the hour.
                val size = if (wide) 54 else digitsThatFit(time, 60, maxWidth - pt(48 + 10))
                val clock: @Composable () -> Unit = { Text(time, style = signDigits(size), maxLines = 1, softWrap = false) }
                val button: @Composable () -> Unit = {
                    SignButton(if (state.night) RoadIcons.Sun else RoadIcons.Moon,
                        stringResource(if (state.night) R.string.darb_day_colors else R.string.darb_night_colors), paint, pt(48), pt(24)) { actions.switchDayNight() }
                }
                if (wide) Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(pt(12))) {
                    clock()
                    Spacer(Modifier.width(pt(3)).fillMaxHeight().background(paint.ink))
                    Box(Modifier.weight(1f)) { PrayerLines(state, nowMs) }
                    Temperature(state)
                    button()
                } else Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        clock()
                        button()
                    }
                    Spacer(Modifier.fillMaxWidth().height(pt(3)).background(paint.ink))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(pt(8))) {
                        Box(Modifier.weight(1f)) { PrayerLines(state, nowMs) }
                        Temperature(state)
                    }
                }
            }
        }
        if (state.unseen > 0) UnseenBadge(state.unseen, Modifier.align(Alignment.TopEnd).offset(x = pt(8), y = -pt(8)))
    }
}

/**
 * The points, [max] at most, that write [text] in [width] with the font's widest digit in every place:
 * the size mustn't change from one minute to the next, and a "1" is much narrower than a "0".
 */
@Composable
private fun digitsThatFit(text: String, max: Int, width: Dp): Int {
    val measurer = rememberTextMeasurer(cacheSize = 1)
    val style = signDigits(max)
    val needs = measurer.measure(text.map { if (it.isDigit()) '0' else it }.joinToString(""), style, softWrap = false, maxLines = 1).size.width
    val has = with(LocalDensity.current) { width.toPx() }
    return if (needs <= has) max else (max * has / needs).toInt()
}

@Composable
private fun Temperature(state: CarUiState) {
    val w = state.weather ?: return
    // "31°" reads left to right, the degree sign after the number, in every language.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Text(String.format(Locale.ROOT, "%d°", w.temperature), style = signDigits(36), maxLines = 1, softWrap = false)
    }
}

/** The next prayer and how long until it; the date where the place isn't known. */
@Composable
private fun PrayerLines(state: CarUiState, nowMs: Long) {
    val prayer = rememberNextPrayer(state.place, state.prayerRules, nowMs)
    Column {
        if (prayer == null) {
            val weekday = DateFormat.format("EEEE", nowMs).toString()
            Text(weekday, style = signText(18, FontWeight.ExtraBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            PrayerClock.hijriDate(nowMs)?.let { Text(it, style = signText(16), maxLines = 1, overflow = TextOverflow.Ellipsis) }
        } else {
            Text(stringResource(prayerName(prayer.prayer, prayer.atMs)), style = signText(20, FontWeight.ExtraBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(prayerWait(prayer, nowMs), style = signText(16), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** On a Friday, noon is the congregation's prayer. */
internal fun prayerName(prayer: Prayer, atMs: Long): Int = when (prayer) {
    Prayer.FAJR -> R.string.darb_prayer_fajr
    Prayer.DHUHR -> if (Calendar.getInstance().apply { timeInMillis = atMs }.get(Calendar.DAY_OF_WEEK) == Calendar.FRIDAY) R.string.darb_prayer_jumuah
        else R.string.darb_prayer_dhuhr
    Prayer.ASR -> R.string.darb_prayer_asr
    Prayer.MAGHRIB -> R.string.darb_prayer_maghrib
    Prayer.ISHA -> R.string.darb_prayer_isha
}

@Composable
internal fun prayerWait(p: NextPrayer, nowMs: Long): String {
    if (p.now) return stringResource(R.string.darb_prayer_now)
    val minutes = p.minutesLeft(nowMs)
    return if (minutes < 60) pluralStringResource(R.plurals.darb_prayer_minutes, minutes, minutes.toString())
    else stringResource(R.string.darb_prayer_hours, "${minutes / 60}", "${minutes % 60}")
}

/** The time as the phone writes it, 12 or 24 hours, in Latin digits and without "AM" or "PM". */
@Composable
internal fun signClock(nowMs: Long): String {
    val h24 = DateFormat.is24HourFormat(LocalContext.current)
    val c = Calendar.getInstance().apply { timeInMillis = nowMs }
    val hour = if (h24) c.get(Calendar.HOUR_OF_DAY) else c.get(Calendar.HOUR).let { if (it == 0) 12 else it }
    return String.format(Locale.ROOT, "%d:%02d", hour, c.get(Calendar.MINUTE))
}

/** How many notifications nobody looked at yet, in a red circle at a sign's corner. */
@Composable
internal fun UnseenBadge(count: Int, modifier: Modifier, size: Int = 30) {
    val paint = SignPaint.Red
    Box(modifier.size(pt(size)).clip(CircleShape).background(paint.face).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        Text(if (count > 9) "9+" else "$count", style = signDigits(size / 2 + 1, FontWeight.Bold), color = paint.ink, maxLines = 1)
    }
}

// ---------------------------------------------------------------- on the road

/** The middle of the road: the speed, or the next turn with the speed beside it while something guides. */
@Composable
private fun OnTheRoad(state: CarUiState, actions: CarActions, stacked: Boolean) {
    val speed = LocalSpeedSource.current()
    val colors = RoadColors.of(state.night)
    if (!state.guiding()) {
        if (speed != null) Speed(speed, colors.line, digits = 96, Modifier.padding(bottom = pt(10)))
        return
    }
    if (stacked) Column(Modifier.padding(bottom = pt(14)), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(pt(10))) {
        TurnSign(state, actions, Modifier.fillMaxWidth().height(pt(118)))
        if (speed != null) Speed(speed, colors.line, digits = 60)
    } else Row(horizontalArrangement = Arrangement.spacedBy(pt(14))) {
        // Both stand on posts over the road, which is too narrow here to write the speed on.
        OnPosts(colors.steel, inset = 70) { TurnSign(state, actions, Modifier.width(pt(470)).height(pt(124))) }
        if (speed != null) OnPosts(colors.steel, inset = 22) {
            RoadSign(SignPaint.Asphalt, Modifier.width(pt(124)).height(pt(124))) { Speed(speed, SignPaint.Asphalt.ink, digits = 58) }
        }
    }
}

/** A sign standing on two posts, each [inset] points from its side. */
@Composable
private fun OnPosts(steel: Color, inset: Int, sign: @Composable () -> Unit) {
    Column(Modifier.width(IntrinsicSize.Min)) {
        sign()
        Row(Modifier.fillMaxWidth().padding(horizontal = pt(inset)), horizontalArrangement = Arrangement.SpaceBetween) {
            repeat(2) { Spacer(Modifier.width(pt(7)).height(pt(14)).background(steel)) }
        }
    }
}

/** The speed, as painted on the asphalt. */
@Composable
private fun Speed(speed: ShownSpeed, color: Color, digits: Int, modifier: Modifier = Modifier) {
    val unit = stringResource(if (speed.miles) R.string.darb_mph else R.string.darb_kmh)
    val spoken = "${speed.number} $unit"
    Column(modifier.clearAndSetSemantics { contentDescription = spoken }, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("${speed.number}", style = signDigits(digits), color = color, maxLines = 1, softWrap = false)
        Text(unit, style = signText(if (digits > 80) 17 else 15), color = color, maxLines = 1)
    }
}

/**
 * A green guide sign with the next turn: its arrow, how far it is and the road to take. From the
 * navigation app on the car screen, or from Google Maps or Waze guiding on the phone.
 */
@Composable
private fun TurnSign(state: CarUiState, actions: CarActions, modifier: Modifier) {
    val turn = turnOf(state)
    val nav = state.app(state.activeNavAppId)
    RoadSign(SignPaint.Green, modifier.rotaryArea(), onClick = nav?.let { { actions.openApp(it) } }) {
        Row(Modifier.fillMaxSize().padding(horizontal = pt(20), vertical = pt(12)), verticalAlignment = Alignment.CenterVertically) {
            TurnArrow(state, pt(72))
            Spacer(Modifier.width(pt(16)))
            Column(Modifier.weight(1f)) {
                if (turn.distance != null) FitSign(turn.distance, max = 34, min = 20)
                if (turn.road != null) FitSign(turn.road, max = if (turn.distance != null) 21 else 26, min = 15, lines = if (turn.distance != null) 1 else 2)
            }
        }
    }
}

/** The next turn in words: how far ("300 م") and the road or the instruction. */
internal class Turn(val distance: String?, val road: String?)

@Composable
internal fun turnOf(state: CarUiState): Turn {
    val trip = state.trip
    val step = trip?.steps?.firstOrNull()
    if (step != null) {
        val distance = trip.stepTravelEstimates.firstOrNull()?.remainingDistance?.let { roadDistance(it.displayDistance, it.displayUnit) }
        return Turn(distance, (step.road ?: step.cue ?: trip.currentRoad)?.toString()?.takeIf { it.isNotBlank() })
    }
    val g = state.phoneGuidance ?: return Turn(null, null)
    return Turn(g.primary.takeIf { it.isNotBlank() }, g.secondary.takeIf { it.isNotBlank() })
}

/** A distance as a sign writes it: "300 م", "2.5 كم", in the language's own units and Latin digits. */
@Composable
internal fun roadDistance(value: Double, unit: Int): String {
    // "300 m": the number from AARE's rules for each unit, then the unit's name in the language.
    val (number, name) = CarFormat.distance(value, unit, Locale.ROOT).split(' ', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
    val translated = when (name) {
        "m" -> stringResource(R.string.darb_unit_m)
        "km" -> stringResource(R.string.darb_unit_km)
        "mi" -> stringResource(R.string.darb_unit_mi)
        "ft" -> stringResource(R.string.darb_unit_ft)
        "yd" -> stringResource(R.string.darb_unit_yd)
        else -> name
    }
    return "$number $translated"
}

/** The navigation app's own arrow, or one for the kind of turn; pointing the way it's drawn, never mirrored. */
@Composable
internal fun TurnArrow(state: CarUiState, size: Dp) {
    val ink = androidx.compose.material3.LocalContentColor.current
    val step = state.trip?.steps?.firstOrNull()
    val icon = step?.maneuver?.icon?.let { LocalDashCardHooks.current.icon(it, size.value.toInt() * 2, state.tripPackage) }
    val vector = step?.maneuver?.type?.let { maneuverVector(it) }
    val arrow = state.phoneGuidance?.arrow
    val m = Modifier.size(size)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        when {
            icon != null -> Image(icon, null, m)
            step == null && arrow != null -> Image(arrow.asImageBitmap(), null, m, colorFilter = ColorFilter.tint(ink, BlendMode.SrcIn))
            vector != null -> Icon(vector, null, m, tint = ink)
            else -> Icon(Icons.Rounded.Navigation, null, m, tint = ink)
        }
    }
}

// ---------------------------------------------------------------- where to go

/** One of the signs along the bottom, or in the rail beside an app. */
internal class PlaceSign(val icon: ImageVector, val label: String, val paint: SignPaint, val selected: Boolean = false, val go: () -> Unit)

/** The home screen's signs: Darb's four sections, then the maps, the phone, every app and the assistant. */
@Composable
internal fun placeSigns(state: CarUiState, actions: CarActions): List<PlaceSign> {
    val section by LibraryNow.section.collectAsState()
    val playing = section.takeIf { state.nowPlaying?.appId == LibraryNow.APP_ID }
    @Composable
    fun of(s: Section, icon: ImageVector, label: Int, paint: SignPaint) =
        PlaceSign(icon, stringResource(label), paint, selected = playing == s) { actions.openSection(s) }
    return listOf(
        of(Section.QURAN, RoadIcons.Quran, R.string.darb_sign_quran, SignPaint.Green),
        of(Section.PODCAST, RoadIcons.Podcast, R.string.darb_sign_podcast, SignPaint.Blue),
        of(Section.ADAB, RoadIcons.Adab, R.string.darb_sign_adab, SignPaint.Brown),
        of(Section.RADIO, RoadIcons.Radio, R.string.darb_sign_radio, SignPaint.Orange),
        PlaceSign(RoadIcons.Maps, stringResource(R.string.darb_sign_maps), SignPaint.White) { actions.openMaps() },
        PlaceSign(RoadIcons.Call, stringResource(R.string.darb_sign_call), SignPaint.White) {
            state.apps.firstOrNull { it.kind == CarAppKind.PHONE }?.let(actions::openApp)
        },
        PlaceSign(RoadIcons.Apps, stringResource(R.string.darb_sign_apps), SignPaint.White) { actions.openLauncher() },
        voiceSign(state, actions),
    )
}

/** The assistant's sign: red with a stop while a press would stop it, framed while it listens. */
@Composable
internal fun voiceSign(state: CarUiState, actions: CarActions): PlaceSign =
    if (state.voiceButtonIsStop) PlaceSign(RoadIcons.Stop, stringResource(R.string.darb_sign_voice), SignPaint.Red) { actions.assistant() }
    else PlaceSign(RoadIcons.Voice, stringResource(R.string.darb_sign_voice), SignPaint.White, selected = state.listening) { actions.assistant() }

/** The signs along the road's end, each on its post, in one or two [rows]. */
@Composable
private fun PlaceSigns(state: CarUiState, actions: CarActions, rows: Int, modifier: Modifier) {
    val signs = placeSigns(state, actions)
    val steel = RoadColors.of(state.night).steel
    Column(modifier.rotaryArea(), verticalArrangement = Arrangement.spacedBy(pt(4))) {
        signs.chunked((signs.size + rows - 1) / rows).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(pt(8))) {
                row.forEach { sign ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        TileSign(sign, Modifier.fillMaxWidth().height(pt(82)))
                        Spacer(Modifier.width(pt(7)).height(pt(12)).background(steel))
                    }
                }
            }
        }
    }
}

/** A small sign: a symbol over a word. */
@Composable
internal fun TileSign(sign: PlaceSign, modifier: Modifier, icon: Dp = pt(32), text: Int = 15) {
    RoadSign(sign.paint, modifier, corner = pt(12), edge = pt(3), line = pt(2), selected = sign.selected, onClick = sign.go) {
        Column(Modifier.padding(horizontal = pt(6)), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(pt(1))) {
            Icon(sign.icon, null, Modifier.size(icon))
            FitSign(sign.label, max = text, min = 11, align = TextAlign.Center)
        }
    }
}

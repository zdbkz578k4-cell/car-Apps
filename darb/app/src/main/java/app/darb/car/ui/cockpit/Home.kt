package app.darb.car.ui.cockpit

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import app.darb.car.drive.LocalSpeedSource
import app.darb.car.drive.LocalTripSource
import app.darb.car.drive.RoadSpeed
import app.darb.car.drive.ShownSpeed
import app.darb.car.drive.Trip
import app.darb.car.milesHere
import app.darb.car.prayer.PrayerClock
import app.darb.car.ui.rememberMinute
import app.darb.car.ui.signClock
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import net.prototux.aare.R
import net.prototux.aare.car.Weather
import net.prototux.aare.ui.car.CarActions
import net.prototux.aare.ui.car.CarAppEntry
import net.prototux.aare.ui.car.CarAppKind
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.carClickable
import net.prototux.aare.ui.car.rotaryArea

/**
 * The home screen: the time above, the gauge in the middle over what to go on with and the player,
 * the places to go at the driver's side, and the cards: the prayers, what's kept at hand, the map.
 * [page]: what the gauge shows, kept while the driver is in an app.
 */
@Composable
internal fun Home(plan: Plan, state: CarUiState, actions: CarActions, navMap: @Composable (CarAppEntry, Modifier) -> Unit, page: MutableState<GaugePage>, gaugeOpening: () -> Float) {
    // A knob's starting point, as on every other screen (see ContentArea); harmless on touch screens.
    val entry = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val inputMode = LocalInputModeManager.current.inputMode
    LaunchedEffect(Unit) { runCatching { entry.requestFocus() } }
    LaunchedEffect(inputMode) { if (!focused) runCatching { entry.requestFocus() } }

    val now = rememberMinute()
    Box(Modifier.fillMaxSize().onFocusChanged { focused = it.hasFocus }) {
        GaugePages(plan, now, page, gaugeOpening)
        TopLine(plan, state, actions, now)
        Greeting(plan, state, actions, now)
        GoOn(plan, state, actions)
        PlayerCard(plan, state, actions)
        PrayerCard(plan, state, now)
        KeptCard(plan, state, actions)
        MapCard(plan, state, actions, navMap)
        Rail(plan, state, actions, beside = false, Modifier.focusRequester(entry))
    }
}

/** Words as big as there's room for, from [max] units down to [min]. */
@Composable
internal fun Fit(
    text: String, max: Number, min: Number, modifier: Modifier = Modifier, weight: FontWeight = FontWeight.Medium, color: Color = LocalContentColor.current,
    align: TextAlign? = null, lines: Int = 1, line: Float = 1.35f,
) {
    val k = LocalLetters.current
    val (small, big) = with(LocalDensity.current) { (u(min) * k).toSp() to (u(max) * k).toSp() }
    Text(text, modifier, style = letters(max, weight, line), color = color, maxLines = lines, softWrap = lines > 1, overflow = TextOverflow.Ellipsis, textAlign = align,
        autoSize = TextAutoSize.StepBased(minFontSize = small, maxFontSize = big, stepSize = .5.sp))
}

/** What's laid out from the driver's side outwards, whatever the language; its words are [written] their own way. */
@Composable
private fun FromTheDriver(plan: Plan, content: @Composable (written: @Composable (@Composable () -> Unit) -> Unit) -> Unit) {
    val language = LocalWritten.current
    CompositionLocalProvider(LocalLayoutDirection provides if (plan.mirrored) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        content { part -> CompositionLocalProvider(LocalLayoutDirection provides language, content = part) }
    }
}

// ---------------------------------------------------------------- above

/** The time, the date by both calendars' days, and the sky; a touch on the sun or the moon changes day and night. */
@Composable
private fun TopLine(plan: Plan, state: CarUiState, actions: CarActions, nowMs: Long) = Part(plan, plan.clock, Modifier.comesIn(0).rotaryArea()) {
    val look = LocalLook.current
    FromTheDriver(plan) { written ->
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            // Only where the car doesn't write the time itself.
            if (state.chrome.clock) {
                Text(signClock(nowMs), style = numbers(47, FontWeight.Medium, spacing = -.02f), maxLines = 1, softWrap = false)
                Line()
            }
            written {
                Column {
                    Text(DateFormat.format("EEEE", nowMs).toString(), style = letters(17, FontWeight.SemiBold), maxLines = 1)
                    PrayerClock.hijriDate(nowMs, year = true)?.let { Text(it, style = letters(16, FontWeight.Normal), color = look.dim, maxLines = 1) }
                }
            }
            Line(before = 18, after = 9)
            val label = stringResource(if (state.night) R.string.darb_day_colors else R.string.darb_night_colors)
            Box(Modifier.size(u(plan.finger(52))).clip(CircleShape).carClickable(CircleShape) { actions.switchDayNight() }, contentAlignment = Alignment.Center) {
                Icon(if (state.night) Icons.Moon else Icons.Sun, label, Modifier.size(u(if (state.night) 34 else 36)), tint = look.ink)
            }
            state.weather?.let { w ->
                // The gap is on the words' side, whichever way the line runs.
                Box(Modifier.padding(start = u(2), end = u(12))) {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) { Text(degrees(w.temperature), style = numbers(27, FontWeight.Medium), maxLines = 1, softWrap = false) }
                }
                Column {
                    written { Text(stringResource(skyWord(w)), style = letters(16, FontWeight.Normal), color = look.dim, maxLines = 1) }
                    if (w.high != null && w.low != null) CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Text("${degrees(w.high)} / ${degrees(w.low)}", style = numbers(15, FontWeight.Normal, line = 1.35f), color = look.dim, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

@Composable
private fun Line(before: Int = 18, after: Int = 18) = Spacer(Modifier.padding(start = u(before), end = u(after)).width(u(1)).height(u(34)).background(LocalLook.current.line))

/** "19°": Latin digits, the sign after the number in every language. */
private fun degrees(t: Int) = String.format(Locale.ROOT, "%d°", t)

/** What the sky does, by the weather services' own numbers (WMO 4677, the groups Open-Meteo gives). */
internal fun skyWord(w: Weather): Int = when (w.code) {
    0 -> R.string.darb_sky_clear
    1 -> R.string.darb_sky_mostly_clear
    2 -> R.string.darb_sky_partly_cloudy
    45, 48 -> R.string.darb_sky_fog
    in 51..57 -> R.string.darb_sky_drizzle
    in 61..67 -> R.string.darb_sky_rain
    in 71..77, 85, 86 -> R.string.darb_sky_snow
    in 80..82 -> R.string.darb_sky_showers
    in 95..99 -> R.string.darb_sky_storm
    else -> R.string.darb_sky_cloudy
}

/** A greeting by the hour and the bell of the notifications. */
@Composable
private fun Greeting(plan: Plan, state: CarUiState, actions: CarActions, nowMs: Long) = Part(plan, plan.greeting, Modifier.comesIn(1).rotaryArea()) {
    val look = LocalLook.current
    val hour = Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.HOUR_OF_DAY)
    val round = plan.finger(52)
    val notifications = state.apps.firstOrNull { it.kind == CarAppKind.NOTIFICATIONS }
    FromTheDriver(plan) { written ->
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                written { Fit(stringResource(if (hour in 4..11) R.string.darb_good_morning else R.string.darb_good_evening), 17, 12, weight = FontWeight.Normal, color = look.dim) }
            }
            if (notifications != null) Box(Modifier.size(u(round)).clip(CircleShape).carClickable(CircleShape) { actions.openApp(notifications) }, contentAlignment = Alignment.Center) {
                Icon(Icons.Bell, notifications.label, Modifier.size(u(27)), tint = look.ink)
                if (state.unseen > 0) Unseen(state.unseen, Modifier.align(Alignment.TopEnd).offset(x = -u(3), y = u(4)))
            }
        }
    }
}

// ---------------------------------------------------------------- the gauge

/** What the gauge can show, in the order its arrows go through. */
internal enum class GaugePage { SPEED, TRIP, CLOCK }

@Composable
private fun GaugePages(plan: Plan, nowMs: Long, page: MutableState<GaugePage>, opening: () -> Float) {
    val speed = LocalSpeedSource.current()
    val trip = LocalTripSource.current()
    val context = LocalContext.current
    val miles = speed?.miles ?: remember { milesHere(context) }
    // What neither the car nor the phone knows has no page.
    val pages = GaugePage.entries.filter { (it != GaugePage.SPEED || speed != null) && (it != GaugePage.TRIP || trip != null) }
    val shown = page.value.takeIf { it in pages } ?: GaugePage.CLOCK
    Gauge(plan, when {
        shown == GaugePage.SPEED && speed != null -> speedReading(speed)
        shown == GaugePage.TRIP && trip != null -> tripReading(trip, miles)
        else -> clockReading(nowMs)
    }, opening)
    if (pages.size < 2) return
    val turn = rememberUpdatedState { by: Int -> page.value = pages[(pages.indexOf(shown) + by).mod(pages.size)] }
    // The next page is where the next word is: on the left in Arabic.
    val right = if (LocalWritten.current == LayoutDirection.Rtl) -1 else 1
    val g = plan.gauge
    val swipe = with(LocalDensity.current) { (plan.unit * 40).toPx() }
    Box(Modifier.absoluteOffset(plan.unit * (g.x - g.r), plan.unit * (g.y - g.r)).size(plan.unit * (g.r * 2)).pointerInput(page, right) {
        var moved = 0f
        // Pushed to the left, it makes way for the one on its right.
        detectHorizontalDragGestures(onDragStart = { moved = 0f }, onDragEnd = { if (abs(moved) > swipe) turn.value(if (moved < 0) right else -right) }) { _, by -> moved += by }
    })
    for ((i, icon) in listOf(Icons.Left, Icons.Right).withIndex()) {
        val by = if (i == 1) right else -right
        Arrow(plan, plan.arrows.minMaxBy(i), icon, stringResource(if (by > 0) R.string.darb_gauge_next else R.string.darb_gauge_previous)) { turn.value(by) }
    }
}

/** The left arrow of the two (0) or the right one (1), wherever the driver sits. */
private fun List<androidx.compose.ui.geometry.Offset>.minMaxBy(i: Int) = sortedBy { it.x }[i]

@Composable
private fun Arrow(plan: Plan, at: androidx.compose.ui.geometry.Offset, icon: ImageVector, label: String, onClick: () -> Unit) {
    val half = plan.unit * if (plan.kind == Plan.Kind.SMALL) 24 else 28
    CompositionLocalProvider(LocalUnit provides plan.unit) {
        Box(Modifier.absoluteOffset(plan.unit * at.x - half, plan.unit * at.y - half).size(half * 2).comesIn(1).clip(CircleShape).carClickable(CircleShape, onClick = onClick), contentAlignment = Alignment.Center) {
            Icon(icon, label, Modifier.size(plan.unit * 24), tint = LocalLook.current.dim)
        }
    }
}

/** The speed on a scale to 220 km/h or 110 mph, a mark for each 10 or 5. */
@Composable
internal fun speedReading(speed: ShownSpeed): Reading {
    val unit = stringResource(if (speed.miles) R.string.darb_mph else R.string.darb_kmh)
    val step = if (speed.miles) 10 else 20
    return Reading(speed.number / (step * 11f), "${speed.number}", unit, List(12) { "${it * step}" }, "${speed.number} $unit", high = 9)
}

/**
 * How far this trip went, in how long and how fast. The light goes round with the time since the last
 * rest, a mark for each quarter of an hour, and is in the high ones when the next is due.
 */
@Composable
internal fun tripReading(trip: Trip, miles: Boolean): Reading {
    val far = trip.metres / if (miles) 1_609.344 else 1_000.0
    val distance = if (far < 99.95) String.format(Locale.ROOT, "%.1f", far) else "${far.roundToInt()}"
    val minutes = (trip.roadMs / 60_000).toInt()
    val time = if (minutes < 60) stringResource(R.string.darb_minutes_short, "$minutes") else String.format(Locale.ROOT, "%d:%02d", minutes / 60, minutes % 60)
    val unit = stringResource(if (miles) R.string.darb_unit_mi else R.string.darb_unit_km)
    val small = stringResource(R.string.darb_trip_in, unit, time)
    val average = trip.average?.let { stringResource(R.string.darb_trip_average, "${RoadSpeed.shown(it.toFloat(), miles)}") }
    val left = ((Trip.REST_DUE_MS - trip.legMs + 59_999) / 60_000).toInt()
    val above = when {
        left <= 0 -> stringResource(R.string.darb_trip_rest)
        left <= 60 -> stringResource(R.string.darb_trip_rest_in, "$left")
        else -> stringResource(R.string.darb_trip)
    }
    return Reading(trip.legMs / (QUARTER_MS * 11f), distance, small, List(12) { if (it == 0) "0" else String.format(Locale.ROOT, "%d:%02d", it / 4, it % 4 * 15) },
        listOfNotNull(above, "$distance $small", average).joinToString("، "), high = (Trip.REST_DUE_MS / QUARTER_MS).toInt(), size = .62f, more = average, above = above, urgent = left <= 0)
}

private const val QUARTER_MS = 15 * 60_000L

/** The time, the light going round with the minutes. */
@Composable
internal fun clockReading(nowMs: Long): Reading {
    val c = Calendar.getInstance().apply { timeInMillis = nowMs }
    val time = signClock(nowMs)
    val under = if (DateFormat.is24HourFormat(LocalContext.current)) DateFormat.format("EEEE", nowMs).toString()
        else stringResource(if (c.get(Calendar.AM_PM) == Calendar.AM) R.string.darb_before_noon else R.string.darb_after_noon)
    return Reading(c.get(Calendar.MINUTE) / 55f, time, under, List(12) { "${it * 5}" }, time, size = if (time.length > 4) .56f else .68f)
}

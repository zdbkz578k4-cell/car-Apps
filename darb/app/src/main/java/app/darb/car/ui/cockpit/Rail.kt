package app.darb.car.ui.cockpit

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import app.darb.car.library.LibraryNow
import app.darb.car.library.Section
import app.darb.car.ui.rememberMinute
import app.darb.car.ui.signClock
import kotlin.math.min
import net.prototux.aare.R
import net.prototux.aare.host.templates.WholeMap
import net.prototux.aare.host.templates.covers
import net.prototux.aare.ui.car.CarActions
import net.prototux.aare.ui.car.CarAppKind
import net.prototux.aare.ui.car.CarScreen
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.carClickable
import net.prototux.aare.ui.car.rotaryArea

/** The places the rail leads to: few enough for each to be found and hit without looking twice. */
internal enum class Place { HOME, QURAN, LIBRARY, MAPS, PHONE, APPS, VOICE }

/** The place the screen shows: the one that's lit. [section]: the part of the library that's open. */
internal fun placeOf(state: CarUiState, section: Section?): Place = when (val screen = state.screen) {
    CarScreen.Dashboard -> Place.HOME
    CarScreen.Launcher -> Place.APPS
    is CarScreen.App -> state.app(screen.appId).let { app ->
        when {
            app?.id == LibraryNow.APP_ID -> if (section == Section.QURAN) Place.QURAN else Place.LIBRARY
            app?.isNavigation == true -> Place.MAPS
            app?.kind == CarAppKind.PHONE -> Place.PHONE
            // Any other was opened from the list of them all.
            else -> Place.APPS
        }
    }
}

/** One of the rail's places as it's shown. */
internal class Goal(val icon: ImageVector, val label: String, val lit: Boolean, val unseen: Int = 0, val go: () -> Unit)

/**
 * The rail's places, the same on every page. The Quran has one of its own; the podcasts, the readings
 * and the radio are the library's, whose page has a tab for each. [timed]: the way home is named by the time.
 */
@Composable
internal fun goals(state: CarUiState, actions: CarActions, timed: Boolean): List<Goal> {
    val shown by LibraryNow.shown.collectAsState()
    // The assistant is at work over whatever page there is, so it's the one that's lit then.
    val assistant = state.listening || state.voiceButtonIsStop
    val at = if (assistant) Place.VOICE else placeOf(state, shown)
    return buildList {
        fun add(place: Place, icon: ImageVector, label: String, unseen: Int = 0, go: () -> Unit) = add(Goal(icon, label, place == at, unseen, go))
        val home = state.screen == CarScreen.Dashboard
        add(Place.HOME, Icons.Home, if (timed) signClock(rememberMinute()) else stringResource(R.string.darb_sign_home), unseen = if (home) 0 else state.unseen) { actions.goHome() }
        add(Place.QURAN, Icons.Quran, stringResource(R.string.darb_sign_quran)) { actions.openSection(Section.QURAN, browse = true) }
        add(Place.LIBRARY, Icons.Library, stringResource(R.string.darb_sign_library)) { actions.openSection(LibraryNow.beside, browse = true) }
        add(Place.MAPS, Icons.Maps, stringResource(R.string.darb_sign_maps)) { actions.openMaps() }
        state.apps.firstOrNull { it.kind == CarAppKind.PHONE }?.let { phone -> add(Place.PHONE, Icons.Call, stringResource(R.string.darb_sign_phone)) { actions.openApp(phone) } }
        add(Place.APPS, Icons.Apps, stringResource(R.string.darb_sign_apps)) { actions.openLauncher() }
        add(Place.VOICE, if (state.voiceButtonIsStop) Icons.Stop else Icons.Voice, stringResource(R.string.darb_sign_voice)) { actions.assistant() }
    }
}

/**
 * The strip of places on the driver's side, or along the bottom of an upright screen, in the same
 * spots on every page; beside an app the time stands over it, where the home screen has it too.
 * Not [placed]: wherever its parent puts it.
 */
@Composable
internal fun Rail(plan: Plan, state: CarUiState, actions: CarActions, beside: Boolean, modifier: Modifier = Modifier, placed: Boolean = true, map: WholeMap? = null) {
    val spot = plan.rail
    val look = LocalLook.current
    val across = plan.railAcross
    val time = plan.time.takeIf { beside && placed }
    if (time != null && state.chrome.clock) Part(plan, time, Modifier.onPage(plan, time, time.height / 2, map), Alignment.Center) {
        Text(signClock(rememberMinute()), style = numbers(TIME, FontWeight.SemiBold), maxLines = 1, softWrap = false)
    }
    val goals = goals(state, actions, timed = beside && time == null)
    Part(plan, spot, modifier.comesIn(0).onPage(plan, spot, look.railRadius, map).rotaryArea(), placed = placed) {
        if (across) Row(Modifier.fillMaxSize().padding(horizontal = u(PAD + 4), vertical = u(PAD)), verticalAlignment = Alignment.CenterVertically) {
            goals.forEach { GoalCell(it, spot.height - 2 * PAD, Modifier.weight(1f).fillMaxHeight()) }
        } else {
            val each = (spot.height - 2 * PAD) / goals.size
            Column(Modifier.fillMaxSize().padding(horizontal = u(PAD - 1), vertical = u(PAD)), horizontalAlignment = Alignment.CenterHorizontally) {
                goals.forEach { goal -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { GoalCell(goal, min(each - 2, TALLEST), Modifier.fillMaxWidth()) } }
            }
        }
    }
}

/** The look's surface for what stands beside a page, or on its [map]. */
@Composable
private fun Modifier.onPage(plan: Plan, spot: Spot, radius: Float, map: WholeMap?): Modifier {
    val shape = RoundedCornerShape(plan.unit * spot.k * radius)
    return if (map == null) cardSurface(shape, plan.unit * spot.at.left, plan.unit * spot.at.top) else covers(map).mapSurface(shape)
}

/** The rail's rim round its places, the tallest one of them gets, and the time's digits, in units. */
private const val PAD = 6f
private const val TALLEST = 104f
private const val TIME = 26f

/** One place, [high] units: its symbol over its name, on a lamp of its own while it's the one shown. */
@Composable
private fun GoalCell(goal: Goal, high: Float, modifier: Modifier) {
    val look = LocalLook.current
    val shape = RoundedCornerShape(u(min(look.litRadius, high / 2)))
    val ink = if (goal.lit) look.litInk else look.ink
    // A press shows as a circle round the symbol: clipped to the shape, a long word would lose its ends.
    CompositionLocalProvider(LocalIndication provides ripple(bounded = false, radius = u(36))) { Box(modifier.height(u(high)).semantics { selected = goal.lit }.carClickable(shape, onClick = goal.go), contentAlignment = Alignment.Center) {
        if (goal.lit) Spacer(Modifier.matchParentSize().dropShadow(shape, Shadow(radius = u(15), color = look.litGlow, offset = DpOffset(0.dp, u(3)))).clip(shape).background(look.lit))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(u(4))) {
            Box {
                Icon(goal.icon, null, Modifier.size(u((high * .41f).coerceIn(29f, 40f))), tint = ink)
                if (goal.unseen > 0) Unseen(goal.unseen, Modifier.align(Alignment.TopEnd).offset(x = u(11), y = -u(5)))
            }
            // Its ends stay on the lamp, whose corners are round.
            Fit(goal.label, max = 17, min = 11, Modifier.padding(horizontal = u(4)), weight = if (goal.lit) FontWeight.Bold else FontWeight.Medium, color = if (goal.lit) ink else ink.copy(alpha = .88f), align = TextAlign.Center, line = 1.25f)
        }
    } }
}

/** How many notifications nobody looked at yet. */
@Composable
internal fun Unseen(count: Int, modifier: Modifier) {
    Box(modifier.size(u(21)).clip(CircleShape).background(Color(0xFFD62A36)).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
        Text(if (count > 9) "9+" else "$count", style = numbers(if (count > 9) 10.5 else 12.5, FontWeight.Bold), color = Color.White, maxLines = 1, softWrap = false)
    }
}

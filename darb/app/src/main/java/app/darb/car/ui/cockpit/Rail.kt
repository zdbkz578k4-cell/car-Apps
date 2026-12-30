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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import app.darb.car.library.LibraryNow
import app.darb.car.library.Section
import app.darb.car.ui.signClock
import app.darb.car.ui.rememberMinute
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

/** One of the rail's places. [need]: on a short rail the ones with the least go first. */
internal class Goal(val icon: ImageVector, val label: String, val need: Int, val selected: Boolean = false, val unseen: Int = 0, val go: () -> Unit)

/** Where the rail goes: Darb's four sections, the maps, the phone and every app; [beside] an app, also home, what plays and the assistant. */
@Composable
internal fun goals(state: CarUiState, actions: CarActions, beside: Boolean): List<Goal> {
    val section by LibraryNow.section.collectAsState()
    val np = state.nowPlaying
    val open = state.app((state.screen as? CarScreen.App)?.appId)
    // At home, what plays is lit; in an app, where one is.
    val playing = section.takeIf { np?.appId == LibraryNow.APP_ID && (!beside || open?.id == LibraryNow.APP_ID) }
    @Composable
    fun of(s: Section, icon: ImageVector, label: Int, need: Int) = Goal(icon, stringResource(label), need, selected = playing == s) { actions.openSection(s) }
    return buildList {
        if (beside) add(Goal(Icons.Home, signClock(rememberMinute()), 10, unseen = state.unseen) { actions.goHome() })
        add(of(Section.QURAN, Icons.Quran, R.string.darb_sign_quran, 6))
        add(of(Section.PODCAST, Icons.Podcast, R.string.darb_sign_podcast, 3))
        add(of(Section.ADAB, Icons.Adab, R.string.darb_sign_adab, 2))
        add(of(Section.RADIO, Icons.Radio, R.string.darb_sign_radio, 4))
        add(Goal(Icons.Maps, stringResource(R.string.darb_sign_maps), 9, selected = beside && open?.isNavigation == true) { actions.openMaps() })
        add(Goal(Icons.Call, stringResource(R.string.darb_sign_phone), 5, selected = beside && open?.kind == CarAppKind.PHONE) {
            state.apps.firstOrNull { it.kind == CarAppKind.PHONE }?.let(actions::openApp)
        })
        add(Goal(Icons.Apps, stringResource(R.string.darb_sign_apps), 8, selected = beside && state.screen == CarScreen.Launcher) { actions.openLauncher() })
        if (beside) {
            if (np != null) add(Goal(if (np.playWanted) Icons.Pause else Icons.Play, stringResource(if (np.playWanted) R.string.darb_sign_pause else R.string.media_action_play), 9) { actions.mediaPlayPause() })
            add(Goal(if (state.voiceButtonIsStop) Icons.Stop else Icons.Voice, stringResource(R.string.darb_sign_voice), 7, selected = state.listening) { actions.assistant() })
        }
    }
}

/** The strip of places on the driver's side, or along the bottom of an upright screen; not [placed]: wherever its parent puts it. */
@Composable
internal fun Rail(plan: Plan, state: CarUiState, actions: CarActions, beside: Boolean, modifier: Modifier = Modifier, placed: Boolean = true, map: WholeMap? = null) {
    val spot = if (beside) plan.railBeside else plan.rail
    val look = LocalLook.current
    val all = goals(state, actions, beside)
    val across = plan.railAcross
    // As many as there's room for at a size a thumb can hit.
    val fits = (((if (across) spot.width else spot.height) - 2 * PAD) / SMALLEST).toInt().coerceIn(3, all.size)
    val shown = if (fits >= all.size) all else all.sortedByDescending { it.need }.take(fits).toSet().let { keep -> all.filter { it in keep } }
    val shape = RoundedCornerShape(plan.unit * spot.k * look.railRadius)
    val surface = if (map == null) Modifier.cardSurface(shape, plan.unit * spot.at.left, plan.unit * spot.at.top) else Modifier.covers(map).mapSurface(shape)
    // A place's own corners, rounder the more room it has.
    val round = min(look.selectedRadius, if (across) 82 * ROUND else ((spot.height - 2 * PAD) / shown.size - 4) * ROUND)
    Part(plan, spot, modifier.comesIn(0).then(surface).rotaryArea(), placed = placed) {
        if (across) Row(Modifier.fillMaxSize().padding(horizontal = u(PAD + 4)), verticalAlignment = Alignment.CenterVertically) {
            shown.forEach { Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) { GoalCell(it, round, Modifier.fillMaxWidth().height(u(82))) } }
        } else Column(Modifier.fillMaxSize().padding(vertical = u(PAD)), horizontalAlignment = Alignment.CenterHorizontally) {
            shown.forEach { Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = u(6), vertical = u(2)), contentAlignment = Alignment.Center) { GoalCell(it, round, Modifier.fillMaxSize()) } }
        }
    }
}

/** The rail's space above its first place and under its last, and the least a place gets, in units. */
private const val PAD = 9f
private const val SMALLEST = 62f

/** A place's corners to its height. */
private const val ROUND = .36f

@Composable
private fun GoalCell(goal: Goal, round: Float, modifier: Modifier) {
    val look = LocalLook.current
    val shape = RoundedCornerShape(u(round))
    val line = u(3)
    // A press shows as a circle round the symbol: clipped to the shape, a long word would lose its ends.
    CompositionLocalProvider(LocalIndication provides ripple(bounded = false, radius = u(36))) { Box(modifier.carClickable(shape, onClick = goal.go), contentAlignment = Alignment.Center) {
        if (goal.selected) Spacer(Modifier.matchParentSize().clip(shape).background(look.selected).drawBehind {
            if (look.selectedLine != Color.Transparent) drawRect(look.selectedLine, Offset(0f, size.height - line.toPx()), Size(size.width, line.toPx()))
        })
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(u(3))) {
            Box {
                Icon(goal.icon, null, Modifier.size(u(30)), tint = look.ink)
                if (goal.unseen > 0) Unseen(goal.unseen, Modifier.align(Alignment.TopEnd).offset(x = u(10), y = -u(6)))
            }
            Fit(goal.label, max = 15.5f, min = 10f, weight = if (goal.selected) FontWeight.SemiBold else FontWeight.Medium,
                color = if (goal.selected) look.ink else look.dim, align = TextAlign.Center, line = 1.3f)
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

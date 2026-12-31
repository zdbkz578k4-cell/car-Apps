package app.darb.car.ui.cockpit

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import app.darb.car.ui.LocalEdges
import app.darb.car.ui.toTheEdge
import java.util.WeakHashMap
import net.prototux.aare.host.LocalMapCurtain
import net.prototux.aare.host.templates.LocalWholeMap
import net.prototux.aare.host.templates.WholeMap
import net.prototux.aare.host.templates.panelWidth
import net.prototux.aare.ui.car.CallOverlay
import net.prototux.aare.ui.car.CarActions
import net.prototux.aare.ui.car.CarAppEntry
import net.prototux.aare.ui.car.CarAppKind
import net.prototux.aare.ui.car.CarScreen
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.ContentArea
import net.prototux.aare.ui.car.HiddenBar
import net.prototux.aare.ui.car.NoticeOverlay
import net.prototux.aare.ui.car.barButtonDefaultX
import net.prototux.aare.ui.car.barHideable
import net.prototux.aare.ui.theme.LocalCarDimens
import net.prototux.aare.ui.theme.OverMap

/**
 * Darb's cockpit, on StradaOS's structure (see [Plan]) in a look of Darb's own ([Look]): the home
 * screen ([Home]) over the look's plate, and the apps beside the same rail over the plate seen softly.
 */
@Composable
internal fun Cockpit(
    state: CarUiState,
    actions: CarActions,
    appContent: @Composable (CarAppEntry, Modifier) -> Unit,
    navMap: @Composable (CarAppEntry, Modifier) -> Unit,
    overlay: @Composable (Modifier) -> Unit,
    /** Insets the UI into the head unit's visible area (the codec frame minus its margins). */
    modifier: Modifier = Modifier,
) {
    val look = Look.of(state.theme, state.night)
    val written = LocalLayoutDirection.current
    Surface(color = look.base, contentColor = MaterialTheme.colorScheme.onSurface, modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize().then(modifier)) {
            val (w, h) = maxWidth to maxHeight
            val plan = remember(w, h, look.gauge.whole, state.controlScale, state.railOnRight) { Plan.of(w, h, look.gauge.whole, state.controlScale, state.railOnRight) }
            val edges = LocalEdges.current
            val behind = rememberBehind(plan, look, edges)
            val opening = rememberOpening(state)
            val first = LocalFirstPage.current
            val page = remember { mutableStateOf(first) }
            val home = state.screen == CarScreen.Dashboard
            CompositionLocalProvider(LocalLook provides look, LocalFinish provides look.finish, LocalWritten provides written, LocalBehind provides behind, LocalOpening provides opening, LocalUnit provides plan.unit) {
                PlateBehind(plan, look, behind, sharp = home, Modifier.fillMaxSize().toTheEdge(edges))
                // One page for everything but the home screen, which keeps what it shows while it fades out.
                AnimatedContent(state.screen, Modifier.fillMaxSize(), transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(120)) }, contentKey = { it == CarScreen.Dashboard }, label = "cockpit") { screen ->
                    if (screen == CarScreen.Dashboard) FromTheLeft { Home(plan, state, actions, navMap, page, opening) }
                    // The page's own backdrop stays until a map on it is drawn, which goes as far.
                    else CompositionLocalProvider(LocalMapCurtain provides { PlateBehind(plan, look, behind, sharp = false, Modifier.fillMaxSize()) }) { Beside(plan, state, screen, actions, appContent, navMap, DpSize(w, h)) }
                }
            }
            overlay(Modifier.align(Alignment.BottomCenter))
            OverMap { NoticeOverlay(state, actions, Modifier.align(Alignment.TopCenter)) }
            CallOverlay(state, actions, Modifier.align(Alignment.TopCenter))
        }
    }
}

/**
 * An app or the list of them, with the rail at the driver's side, or hidden behind its button if the
 * driver set that. A navigation app's map fills the screen to its very edge, with the rail and the small gauge ([Hud]) on it.
 */
@Composable
private fun Beside(
    plan: Plan, state: CarUiState, screen: CarScreen, actions: CarActions, appContent: @Composable (CarAppEntry, Modifier) -> Unit, navMap: @Composable (CarAppEntry, Modifier) -> Unit, area: DpSize,
) {
    val written = LocalWritten.current
    val edges = LocalEdges.current
    val beyond = remember(edges) { Modifier.toTheEdge(edges) }
    if (state.barHideable) {
        val gutter = LocalCarDimens.current.gutter
        val map = remember(edges, gutter, beyond) { if (edges.none) null else WholeMap(room = PaddingValues(gutter), apart = Modifier, beyond = beyond) }
        FromTheLeft {
            Box(Modifier.fillMaxSize()) {
                CompositionLocalProvider(LocalLayoutDirection provides written, LocalWholeMap provides map) { ContentArea(state, actions, appContent, navMap, Modifier.fillMaxSize(), shown = screen) }
                val side = when { plan.railAcross -> Alignment.BottomCenter; plan.mirrored -> AbsoluteAlignment.CenterRight; else -> AbsoluteAlignment.CenterLeft }
                HiddenBar(state, actions, area, barButtonDefaultX(plan.railAcross, plan.mirrored), side) { Rail(plan, state, actions, beside = true, placed = false) }
            }
        }
        return
    }
    val fromLeft = written == LayoutDirection.Ltr
    val buttons = LocalCarDimens.current.touchTarget
    val hud = remember(plan, fromLeft, buttons) { plan.hud(panelWidth(plan.unit * plan.app.width) / plan.unit, buttons / plan.unit, fromLeft) }
    val round = plan.unit * LocalLook.current.radius * if (plan.kind == Plan.Kind.SMALL) .7f else 1f
    val map = remember(plan, hud, round, beyond) {
        fun around(at: Rect, bottom: Float) = PaddingValues.Absolute(plan.unit * at.left, plan.unit * at.top, plan.unit * (plan.width - at.right), plan.unit * (plan.height - bottom))
        WholeMap(room = around(plan.app, plan.lowest(hud)), apart = Modifier.padding(around(plan.app, plan.app.bottom)).clip(RoundedCornerShape(round)), beyond = beyond)
    }
    FromTheLeft {
        Box(Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalLayoutDirection provides written, LocalWholeMap provides map) {
                ContentArea(state, actions, appContent, navMap, Modifier.fillMaxSize(), apart = map.apart, fills = { it.drawsItsMap }, shown = screen)
            }
            if (map.shown) Hud(plan, hud, state, actions, map)
            Rail(plan, state, actions, beside = true, map = map.takeIf { it.shown })
        }
    }
}

/** A navigation app whose own map is on the car's screen, not one that runs as a window of the phone. */
internal val CarAppEntry.drawsItsMap: Boolean get() = isNavigation && kind != CarAppKind.STANDALONE

/** Places are reckoned from the left in every language; words go their own way (see [LocalWritten]). */
@Composable
private fun FromTheLeft(content: @Composable () -> Unit) = CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr, content = content)

/** What the gauge shows first; a drawn picture of the screen may want another page. */
internal val LocalFirstPage = staticCompositionLocalOf { GaugePage.SPEED }

/** The car screens whose cockpit has lit up already: once at the start of a drive, not each time the way leads home. */
private val opened = WeakHashMap<CarUiState, Boolean>()

/** From 0 to 1 as the drive starts: the gauge's lamps go round first, then the cards come in. */
@Composable
private fun rememberOpening(state: CarUiState): () -> Float {
    val still = LocalPicturesNow.current
    val shown = remember(state) { Animatable(if (still || opened[state] == true) 1f else 0f) }
    LaunchedEffect(state) {
        opened[state] = true
        if (shown.value < 1f) shown.animateTo(1f, tween(OPENING_MS, easing = LinearEasing))
    }
    return remember(shown) { { shown.value } }
}

private const val OPENING_MS = 2_200

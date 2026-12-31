package app.darb.car.ui.cockpit

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import app.darb.car.ui.TurnArrow
import app.darb.car.ui.roadDistance
import app.darb.car.ui.signClock
import app.darb.car.ui.turnOf
import net.prototux.aare.R
import net.prototux.aare.host.LocalMapCurtain
import net.prototux.aare.host.templates.LocalBareMap
import net.prototux.aare.ui.car.AppIcon
import net.prototux.aare.ui.car.CarActions
import net.prototux.aare.ui.car.CarAppEntry
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.LocalCardOutline
import net.prototux.aare.ui.car.carClickable
import net.prototux.aare.ui.car.guiding
import net.prototux.aare.ui.car.rotaryArea

/**
 * The map's card. A navigation app that draws on the car's screen has its live map here, and the
 * card's touch opens it; the others leave the look's own town, with the next turn over it if they
 * are guiding on the phone, or else with where to go.
 */
@Composable
internal fun MapCard(plan: Plan, state: CarUiState, actions: CarActions, navMap: @Composable (CarAppEntry, Modifier) -> Unit) {
    val spot = plan.map ?: return
    val look = LocalLook.current
    val nav = state.app(state.activeNavAppId)
    val live = nav?.drawsItsMap == true && state.phoneGuidance == null
    val guiding = state.guiding()
    // A map is a window of its own: it can't fade in with the cards, so it comes once they're there.
    val opening = LocalOpening.current
    val settled by remember(opening) { derivedStateOf { opening() >= 1f } }
    val shape = RoundedCornerShape(plan.unit * spot.k * look.radius)
    Card(plan, spot, 5, onClick = if (live && settled) null else ({ actions.openMaps() })) {
        val town = rememberPicture(look.town)
        PicturesAhead(listOf(look.other.town))
        val picture = remember(town) { town?.asImageBitmap() }
        val townView: @Composable () -> Unit = { if (picture != null) Image(picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        townView()
        // Under the turn's card, as much of the map as it covers is told to the navigation app. The town stays until the map is drawn.
        val covered = u(TURN_TOP + TURN_HIGH + 6)
        if (live && settled) CompositionLocalProvider(LocalCardOutline provides shape, LocalBareMap provides covered.takeIf { guiding }, LocalMapCurtain provides townView) { navMap(nav!!, Modifier.fillMaxSize()) }
        when {
            guiding -> { NextTurn(state); Trip(state) }
            !live -> WhereTo(state, actions)
        }
        // The card's touch gives the map the whole screen; this says so. The lower left corner is where the map apps
        // write their own speed, whatever the language, and while guiding the turn is above.
        if (live && !guiding) Box(Modifier.align(AbsoluteAlignment.TopLeft).padding(u(14)).size(u(42)).clip(CircleShape).background(look.eta), contentAlignment = Alignment.Center) {
            Icon(Icons.Open, stringResource(R.string.darb_map_open), Modifier.size(u(22)), tint = look.etaInk)
        }
    }
}

private const val TURN_TOP = 12
private const val TURN_HIGH = 78

/** The next turn: its arrow, how far it is and the road it takes. */
@Composable
private fun BoxScope.NextTurn(state: CarUiState) {
    val look = LocalLook.current
    val turn = turnOf(state)
    val shape = RoundedCornerShape(u(minOf(22f, look.radius - 4)))
    Row(Modifier.align(Alignment.TopCenter).padding(start = u(14), end = u(14), top = u(TURN_TOP)).fillMaxWidth().height(u(TURN_HIGH)).clip(shape).background(look.turn).padding(horizontal = u(16)),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(u(14))) {
        CompositionLocalProvider(LocalContentColor provides look.turnInk) {
            TurnArrow(state, u(44))
            Column(Modifier.weight(1f)) {
                turn.distance?.let { Fit(it, 26, 17, weight = FontWeight.Bold, color = look.turnInk, line = 1.3f) }
                turn.road?.let {
                    Fit(it, if (turn.distance == null) 22 else 17, 13, weight = if (turn.distance == null) FontWeight.SemiBold else FontWeight.Medium,
                        color = look.turnInk.copy(alpha = .9f), lines = if (turn.distance == null) 2 else 1, line = 1.32f)
                }
            }
        }
    }
}

/** When it arrives and how far that is; guided on the phone, what it says there. */
@Composable
private fun BoxScope.Trip(state: CarUiState) {
    val look = LocalLook.current
    val end = state.trip?.takeIf { it.steps.isNotEmpty() }?.destinationTravelEstimates?.firstOrNull()
    val parts = if (end != null) listOfNotNull(
        end.arrivalTimeAtDestination?.let { signClock(it.timeSinceEpochMillis) },
        end.remainingDistance?.let { roadDistance(it.displayDistance, it.displayUnit) },
    ) else listOfNotNull(state.phoneGuidance?.detail?.takeIf { it.isNotBlank() })
    if (parts.isEmpty()) return
    Row(Modifier.align(AbsoluteAlignment.BottomRight).padding(u(14)).height(u(38)).clip(CircleShape).background(look.eta).padding(horizontal = u(16)),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(u(7))) {
        parts.forEachIndexed { i, part ->
            if (i > 0) Text("·", style = letters(17, FontWeight.SemiBold), color = look.etaInk.copy(alpha = .5f))
            Text(part, style = numbers(17, FontWeight.SemiBold, line = 1.35f), color = look.etaInk, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** No trip yet: the apps to choose a place in, or how to get one. */
@Composable
private fun BoxScope.WhereTo(state: CarUiState, actions: CarActions) {
    val look = LocalLook.current
    val apps = state.apps.filter { it.isNavigation }
    Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(u(14)).clip(RoundedCornerShape(u(minOf(22f, look.radius - 4)))).background(look.eta).padding(horizontal = u(16), vertical = u(12)),
        verticalArrangement = Arrangement.spacedBy(u(9))) {
        CompositionLocalProvider(LocalContentColor provides look.etaInk) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(u(12))) {
                Icon(Icons.Maps, null, Modifier.size(u(30)), tint = look.accent)
                Column(Modifier.weight(1f)) {
                    Fit(stringResource(if (apps.isEmpty()) R.string.nav_dashboard_no_app_title else R.string.nav_dashboard_where_to), 23, 16, weight = FontWeight.Bold, color = look.etaInk, line = 1.3f)
                    Text(stringResource(if (apps.isEmpty()) R.string.darb_no_maps_text else R.string.nav_dashboard_choose_app), style = letters(16, FontWeight.Normal, 1.4f),
                        color = look.etaInk.copy(alpha = .8f), maxLines = 3, overflow = TextOverflow.Ellipsis)
                }
            }
            if (apps.isNotEmpty()) Row(Modifier.rotaryArea(), horizontalArrangement = Arrangement.spacedBy(u(10))) {
                val shown = apps.take(3)
                shown.forEach { app ->
                    Row(Modifier.weight(1f, fill = shown.size > 1).height(u(56)).clip(CircleShape).background(look.chip).carClickable(CircleShape) { actions.openApp(app) }.padding(start = u(8), end = u(16)),
                        verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(app, with(LocalDensity.current) { u(40).value.toInt() })
                        Spacer(Modifier.width(u(9)))
                        Fit(app.label, 17, 12, Modifier.weight(1f, fill = false), color = look.ink)
                    }
                }
            }
        }
    }
}

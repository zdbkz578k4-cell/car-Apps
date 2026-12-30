package app.darb.car.ui.cockpit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.absolutePadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import app.darb.car.drive.LocalSpeedSource
import app.darb.car.ui.LeftToRight
import app.darb.car.ui.isLate
import app.darb.car.ui.playingOn
import net.prototux.aare.R
import net.prototux.aare.host.templates.WholeMap
import net.prototux.aare.host.templates.covers
import net.prototux.aare.ui.car.CarActions
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.carClickable
import net.prototux.aare.ui.car.rotaryArea

/**
 * What the driver keeps of the home screen on a map that fills it: the speed on a small gauge at the
 * driver's side, and out of it what plays, with its cover and buttons. A part that has nothing to
 * say isn't there, so the map shows instead.
 */
@Composable
internal fun Hud(plan: Plan, spot: Spot, state: CarUiState, actions: CarActions, map: WholeMap) {
    val speed = LocalSpeedSource.current()
    val plays = state.nowPlaying != null
    Part(plan, spot) {
        val side = if (plan.mirrored) AbsoluteAlignment.CenterRight else AbsoluteAlignment.CenterLeft
        if (plays) PlayingNow(state, actions, plan.mirrored, besideGauge = speed != null, roomy = spot.width >= 480,
            Modifier.align(if (plan.mirrored) AbsoluteAlignment.CenterLeft else AbsoluteAlignment.CenterRight)
                .width(u(spot.width - if (speed != null) Plan.HUD_HIGH / 2 else 0f)).covers(map))
        if (speed != null) Box(Modifier.align(side).size(u(Plan.HUD_HIGH)).covers(map).mapSurface(CircleShape), contentAlignment = Alignment.Center) { SmallGauge(speedReading(speed), Plan.HUD_HIGH / 2) }
    }
}

@Composable
private fun PlayingNow(state: CarUiState, actions: CarActions, gaugeOnRight: Boolean, besideGauge: Boolean, roomy: Boolean, modifier: Modifier) {
    val np = state.nowPlaying ?: return
    val on = playingOn(state, np)
    val look = LocalLook.current
    val shape = RoundedCornerShape(u(minOf(44f, look.railRadius)))
    // Beside the gauge the card begins under it.
    val clear = u(if (besideGauge) Plan.HUD_HIGH / 2 + 10 else 14f)
    Box(modifier.height(u(90)).mapSurface(shape).carClickable(shape, card = true, onClick = on.app?.let { app -> { actions.openApp(app) } })) {
        Row(Modifier.fillMaxSize().then(if (gaugeOnRight) Modifier.absolutePadding(left = u(14), right = clear) else Modifier.absolutePadding(left = clear, right = u(14))),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(u(12))) {
            Cover(rememberCoverOf(np, u(60)), Modifier.size(u(60)), RoundedCornerShape(u(look.tileRadius)))
            Column(Modifier.weight(1f)) {
                Fit(np.title.ifBlank { on.kind }, 20, 14, weight = FontWeight.SemiBold, line = 1.36f)
                val under = if (isLate(np)) stringResource(R.string.common_loading) else np.subtitle.ifBlank { on.kind }
                Fit(under, 15.5, 13, weight = FontWeight.Normal, color = look.dim, line = 1.36f)
            }
            LeftToRight {
                Row(Modifier.fillMaxHeight().rotaryArea(), horizontalArrangement = Arrangement.spacedBy(u(8)), verticalAlignment = Alignment.CenterVertically) {
                    RoundButton(if (np.playWanted) Icons.Pause else Icons.Play, stringResource(if (np.playWanted) R.string.media_action_pause else R.string.media_action_play), 62, 29, look.play, look.playInk) { actions.mediaPlayPause() }
                    // On a small screen what plays needs the room more; the wheel has its own key for this.
                    if (roomy) RoundButton(Icons.Next, stringResource(R.string.media_action_next), 54, 25, look.chip, look.ink) { actions.mediaNext() }
                }
            }
        }
    }
}

/** What lies on a live map: the look's surface, nearly solid, as a map can't be seen softly through glass. */
@Composable
internal fun Modifier.mapSurface(shape: Shape): Modifier {
    val look = LocalLook.current
    val unit = LocalUnit.current
    return dropShadow(shape, Shadow(radius = unit * look.shadow.soft * .7f, color = look.shadow.color, offset = DpOffset(0.dp, unit * look.shadow.below * .6f)))
        .clip(shape).background(look.overMap).border(unit * look.edgeWidth, look.edge, shape)
}

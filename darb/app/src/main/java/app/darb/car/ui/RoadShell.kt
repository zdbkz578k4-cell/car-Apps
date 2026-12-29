package app.darb.car.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import net.prototux.aare.R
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
import net.prototux.aare.ui.car.rotaryArea
import net.prototux.aare.ui.theme.OverMap
import net.prototux.aare.ui.theme.carBackdrop

/**
 * Darb's layout: a road with its signs as the home screen ([RoadHome]); in an app, the same signs
 * small on a strip of road beside it, on the driver's side (along the bottom of an upright screen).
 */
@Composable
internal fun RoadShell(
    state: CarUiState,
    actions: CarActions,
    appContent: @Composable (CarAppEntry, Modifier) -> Unit,
    navMap: @Composable (CarAppEntry, Modifier) -> Unit,
    overlay: @Composable (Modifier) -> Unit,
    /** Insets the UI into the head unit's visible area (the codec frame minus its margins). */
    modifier: Modifier = Modifier,
) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize().carBackdrop()) {
        BoxWithConstraints(Modifier.fillMaxSize().then(modifier)) {
            val area = DpSize(maxWidth, maxHeight)
            val bottom = maxHeight > maxWidth || state.railBottom
            val onRight = state.railOnRight
            if (state.screen == CarScreen.Dashboard) RoadHome(state, actions, Modifier.fillMaxSize())
            else CompositionLocalProvider(LocalSignScale provides railScale(area, state.controlScale)) {
                val content: @Composable (Modifier) -> Unit = { m -> ContentArea(state, actions, appContent, navMap, m) }
                when {
                    // The strip hidden behind its button (a setting): the content takes the whole screen.
                    state.barHideable -> {
                        content(Modifier.fillMaxSize())
                        val side = when { bottom -> Alignment.BottomCenter; onRight -> AbsoluteAlignment.CenterRight; else -> AbsoluteAlignment.CenterLeft }
                        HiddenBar(state, actions, area, barButtonDefaultX(bottom, onRight), side) { RoadRail(state, actions, bottom, area) }
                    }
                    bottom -> Column(Modifier.fillMaxSize()) {
                        content(Modifier.weight(1f))
                        RoadRail(state, actions, true, area)
                    }
                    else -> LeftToRightRow(Modifier.fillMaxSize()) { written ->
                        if (!onRight) written { RoadRail(state, actions, false, area) }
                        written { content(Modifier.weight(1f)) }
                        if (onRight) written { RoadRail(state, actions, false, area) }
                    }
                }
            }
            overlay(Modifier.align(Alignment.BottomCenter))
            OverMap { NoticeOverlay(state, actions, Modifier.align(Alignment.TopCenter)) }
            CallOverlay(state, actions, Modifier.align(Alignment.TopCenter))
        }
    }
}

/**
 * A row placed from left to right whatever the language: the strip of signs belongs on the driver's
 * side of the car, not at the start of a line. Its parts, through the function [content] is given,
 * are written the language's way.
 */
@Composable
private fun LeftToRightRow(modifier: Modifier, content: @Composable RowScope.(written: @Composable (@Composable () -> Unit) -> Unit) -> Unit) {
    val direction = LocalLayoutDirection.current
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(modifier) { content { part -> CompositionLocalProvider(LocalLayoutDirection provides direction, content = part) } }
    }
}

/** The strip's scale: as on the home screen, a little smaller, with the control-size setting on top. */
internal fun railScale(area: DpSize, controls: Float): Float = (roadScale(area.width, area.height) * controls).coerceIn(0.75f, 1.9f)

/**
 * The signs beside an app: the time, the way home, what plays, the maps, every app and the voice,
 * on a strip of asphalt with its white edge line towards the app.
 */
@Composable
private fun RoadRail(state: CarUiState, actions: CarActions, horizontal: Boolean, area: DpSize) {
    val colors = RoadColors.of(state.night)
    val signs = railSigns(state, actions)
    val clock = state.chrome.clock
    val tile = pt(80)
    // As many signs as there is room for at a size a thumb can hit; the last ones are the least used.
    val length = if (horizontal) area.width else area.height
    val gap = pt(8)
    val clockRoom = if (clock) pt(46) + gap else 0.dp
    val fits = (((length - gap - clockRoom) / (pt(MIN_TILE) + gap)).toInt()).coerceIn(3, signs.size)
    val shown = signs.take(fits)
    val lineAtStart = if (horizontal) true else state.railOnRight
    val strip = Modifier.background(colors.road).drawBehind {
        // The road's edge line, on the app's side.
        val w = EDGE_LINE.toPx()
        val at = w * 1.5f
        if (horizontal) drawRect(colors.line, Offset(0f, at), Size(size.width, w))
        else drawRect(colors.line, Offset(if (lineAtStart) at else size.width - at - w, 0f), Size(w, size.height))
    }
    if (horizontal) Row(
        Modifier.fillMaxWidth().then(strip).padding(start = gap, end = gap, top = gap + EDGE_LINE * 2, bottom = gap).rotaryArea(),
        horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (clock) RailClock(state, actions, Modifier.width(pt(84)).height(pt(56)))
        shown.forEach { TileSign(it, Modifier.weight(1f).height(pt(68)), icon = pt(28), text = 13) }
    } else Column(
        Modifier.fillMaxHeight().then(strip).padding(
            PaddingValues.Absolute(left = if (lineAtStart) gap + EDGE_LINE * 2 else gap, right = if (lineAtStart) gap else gap + EDGE_LINE * 2, top = gap, bottom = gap),
        ).width(tile).rotaryArea(),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        if (clock) RailClock(state, actions, Modifier.fillMaxWidth().height(pt(46)))
        shown.forEach { TileSign(it, Modifier.fillMaxWidth().weight(1f), icon = pt(30), text = 13) }
    }
}

/** The smallest a sign in the strip gets, in points: a touch target. */
private const val MIN_TILE = 58

private val EDGE_LINE = 3.dp

/** The strip's signs, the most used first. The app on screen has its sign framed. */
@Composable
private fun railSigns(state: CarUiState, actions: CarActions): List<PlaceSign> {
    val np = state.nowPlaying
    val on = playingOn(state, np)
    val open = state.app((state.screen as? CarScreen.App)?.appId)
    val pause = stringResource(R.string.media_action_play_pause)
    return buildList {
        add(PlaceSign(RoadIcons.Home, stringResource(R.string.darb_sign_home), SignPaint.Blue) { actions.goHome() })
        // What plays, in its own colour: the press pauses it, or opens the player when nothing plays yet.
        if (np != null) add(PlaceSign(if (np.playWanted) RoadIcons.Pause else RoadIcons.Play, on.short.ifBlank { pause }, on.paint) { actions.mediaPlayPause() })
        else on.app?.let { app -> add(PlaceSign(RoadIcons.Play, on.short, on.paint) { actions.openApp(app) }) }
        // Beside the map, the way back to the player; anywhere else, the way to the map.
        if (open?.isNavigation == true && on.app != null) {
            add(PlaceSign(on.icon ?: RoadIcons.Podcast, stringResource(R.string.darb_kind_player), SignPaint.White) { actions.openApp(on.app) })
        } else add(PlaceSign(RoadIcons.Maps, stringResource(R.string.darb_sign_maps), SignPaint.White) { actions.openMaps() })
        add(PlaceSign(RoadIcons.Apps, stringResource(R.string.darb_sign_apps), SignPaint.White, selected = state.screen == CarScreen.Launcher) { actions.openLauncher() })
        add(voiceSign(state, actions))
    }
}

/** The time on a small white sign, with the unseen notifications at its corner; it opens them. */
@Composable
private fun RailClock(state: CarUiState, actions: CarActions, modifier: Modifier) {
    val notifications = state.apps.firstOrNull { it.kind == CarAppKind.NOTIFICATIONS }
    Box(modifier) {
        RoadSign(SignPaint.White, Modifier.fillMaxSize(), corner = pt(10), edge = pt(3), line = pt(2),
            onClick = notifications?.let { n -> { actions.openApp(n) } }) {
            Text(signClock(rememberMinute()), style = signDigits(25), maxLines = 1, softWrap = false)
        }
        if (state.unseen > 0) UnseenBadge(state.unseen, Modifier.align(Alignment.TopEnd).offset(x = pt(7), y = -pt(7)), size = 24)
    }
}

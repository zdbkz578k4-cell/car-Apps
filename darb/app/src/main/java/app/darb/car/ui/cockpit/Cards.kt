package app.darb.car.ui.cockpit

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.darb.car.library.HomeItem
import app.darb.car.library.LibraryNow
import app.darb.car.library.Section
import app.darb.car.prayer.Prayer
import app.darb.car.prayer.PrayerClock
import app.darb.car.prayer.PrayerDay
import app.darb.car.prayer.rememberPrayerDay
import app.darb.car.ui.LeftToRight
import app.darb.car.ui.clockTime
import app.darb.car.ui.isLate
import app.darb.car.ui.playingOn
import app.darb.car.ui.prayerName
import app.darb.car.ui.prayerWait
import app.darb.car.ui.rememberPlayed
import app.darb.car.ui.signClock
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.sin
import net.prototux.aare.R
import net.prototux.aare.ui.car.CarActions
import net.prototux.aare.ui.car.CarUiState
import net.prototux.aare.ui.car.NowPlaying
import net.prototux.aare.ui.car.carClickable
import net.prototux.aare.ui.car.rotaryArea

internal fun Section.icon(): ImageVector = when (this) {
    Section.QURAN -> Icons.Quran
    Section.PODCAST -> Icons.Podcast
    Section.ADAB -> Icons.Adab
    Section.RADIO -> Icons.Radio
}

// ---------------------------------------------------------------- to go on with

/** What was left unfinished, or ideas for someone who has just come: a touch plays it. */
@Composable
internal fun GoOn(plan: Plan, state: CarUiState, actions: CarActions) {
    val shelf = state.shelf ?: return
    if (shelf.goOn.isEmpty()) return
    // The latest first, and what they are, where reading starts.
    val fromRight = LocalWritten.current == LayoutDirection.Rtl
    Part(plan, if (fromRight) plan.goOnLabels.maxBy { it.at.left } else plan.goOnLabels.minBy { it.at.left }, Modifier.comesIn(1).padding(horizontal = plan.unit * 12), align = Alignment.CenterStart) {
        Text(stringResource(if (shelf.begun) R.string.darb_go_on else R.string.darb_go_on_ideas), style = letters(16.5), color = LocalLook.current.dim, maxLines = 1)
    }
    val spots = if (fromRight) plan.goOn.sortedByDescending { it.at.left } else plan.goOn.sortedBy { it.at.left }
    shelf.goOn.zip(spots).forEachIndexed { i, (item, spot) -> GoOnCard(plan, spot, 2 + i, item) { actions.playFromLibrary(item.id) } }
}

@Composable
private fun GoOnCard(plan: Plan, spot: Spot, order: Int, item: HomeItem, onClick: () -> Unit) = Card(plan, spot, order, onClick = onClick) {
    val look = LocalLook.current
    val begun = item.heard != null
    Row(Modifier.fillMaxSize().padding(start = u(14), end = u(14), top = u(if (begun) 4 else 0), bottom = u(if (begun) 18 else 0)), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(u(44)).clip(RoundedCornerShape(u(look.tileRadius))).background(look.tile), contentAlignment = Alignment.Center) { Icon(item.section.icon(), null, Modifier.size(u(25)), tint = look.tileInk) }
        Spacer(Modifier.width(u(13)))
        Column(Modifier.weight(1f)) {
            Fit(item.title, 19.5, 15, weight = FontWeight.SemiBold, line = 1.32f)
            item.subtitle?.let { Text(it, style = letters(16, FontWeight.Normal, 1.38f), color = look.dim, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        Spacer(Modifier.width(u(8)))
        if (begun && item.leftMs != null) Text(clockTime(item.leftMs), style = numbers(16), color = look.dim, maxLines = 1, softWrap = false)
        else if (!begun) Icon(Icons.Play, null, Modifier.size(u(20)), tint = look.dim)
    }
    if (begun) Box(Modifier.align(Alignment.BottomCenter).padding(start = u(16), end = u(16), bottom = u(11)).fillMaxWidth().height(u(4)).clip(CircleShape).background(look.track)) {
        Spacer(Modifier.fillMaxHeight().fillMaxWidth(item.heard.coerceIn(.02f, 1f)).clip(CircleShape).background(slantedAt(90f, *look.fill.toTypedArray())))
    }
}

// ---------------------------------------------------------------- the player

/** What plays, with its cover, how far it is, and the buttons for it. The card opens the player. */
@Composable
internal fun PlayerCard(plan: Plan, state: CarUiState, actions: CarActions) {
    val np = state.nowPlaying
    val on = playingOn(state, np)
    val look = LocalLook.current
    Card(plan, plan.player, 4, onClick = on.app?.let { app -> { actions.openApp(app) } }) {
        // The cover fills the card's height less its margins; its corners follow the card's.
        val cover = plan.player.height - 32
        val picture = rememberCoverOf(np, u(cover))
        val middle = u(16 + cover / 2)
        Spacer(Modifier.matchParentSize().lit(picture, if (LocalLayoutDirection.current == LayoutDirection.Rtl) u(plan.player.width) - middle else middle, middle, u(cover)).beam(np?.title, u(look.radius)))
        Cover(picture, Modifier.align(Alignment.CenterStart).padding(start = u(16)).size(u(cover)), RoundedCornerShape(u(look.coverRadius)))
        Row(Modifier.fillMaxWidth().padding(start = u(16 + cover + 20), end = u(22), top = u(14)), verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f)) {
                Text(on.kind, style = letters(16.5, FontWeight.SemiBold, 1.3f), color = look.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                // A long title gets two smaller lines in the height of one: that's more of it than a cut one.
                Fit(np?.title?.ifBlank { on.kind } ?: stringResource(R.string.darb_nothing_here), 31, 15, Modifier.heightIn(max = u(45) * LocalLetters.current), weight = FontWeight.Bold, lines = 2, line = 1.4f)
                val under = if (np == null) stringResource(R.string.darb_nothing_text) else if (isLate(np)) stringResource(R.string.common_loading) else np.subtitle
                if (under.isNotBlank()) Fit(under, 18, 14, weight = FontWeight.Normal, color = look.dim, line = 1.45f)
            }
            Spacer(Modifier.width(u(14)))
            // Previous on the left and next on the right in every language, like the keys on the wheel.
            LeftToRight {
                val side = plan.finger(56)
                Row(Modifier.padding(top = u(4)).rotaryArea(), horizontalArrangement = Arrangement.spacedBy(u(if (side > 56) 9 else 14)), verticalAlignment = Alignment.CenterVertically) {
                    if (np != null) RoundButton(Icons.Previous, stringResource(R.string.media_action_previous), side, 27, look.chip, look.ink) { actions.mediaPrevious() }
                    val pauses = np?.playWanted == true
                    if (np != null || on.app != null) RoundButton(if (pauses) Icons.Pause else Icons.Play, stringResource(if (pauses) R.string.media_action_pause else R.string.media_action_play),
                        76, 35, look.play, look.playInk, glow = look.playGlow) { actions.mediaPlayPause() }
                    if (np != null) RoundButton(Icons.Next, stringResource(R.string.media_action_next), side, 27, look.chip, look.ink) { actions.mediaNext() }
                }
            }
        }
        if (np != null) Box(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = u(16 + cover + 20), end = u(22), bottom = u(12)).height(u(32)), contentAlignment = Alignment.Center) { Progress(np, on.live) }
    }
}

/** A cover with the look's corners and a shadow of its own. */
@Composable
internal fun Cover(picture: ImageBitmap?, modifier: Modifier, shape: Shape) {
    Box(modifier.dropShadow(shape, Shadow(radius = u(24), color = Color.Black.copy(alpha = .38f), offset = DpOffset(0.dp, u(9)))).clip(shape).background(LocalLook.current.tile)) {
        if (picture != null) Image(remember(picture) { BitmapPainter(picture, filterQuality = FilterQuality.Medium) }, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        // A dark picture keeps its shape on a dark card.
        Spacer(Modifier.matchParentSize().border(u(1), RIM, shape))
    }
}

/** The time played, a bar with its knob, and the length; for a broadcast, a full bar and "Live". */
@Composable
private fun Progress(np: NowPlaying, live: Boolean) = LeftToRight {
    val look = LocalLook.current
    val played = rememberPlayed(np)
    val length = np.durationMs.takeIf { it > 0 }
    val done = if (live) 1f else if (length != null) (played.toFloat() / length).coerceIn(0f, 1f) else 0f
    val fill = remember(look) { slantedAt(90f, *look.fill.toTypedArray()) }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(u(14))) {
        if (!live) Text(clockTime(played), style = numbers(16), maxLines = 1, softWrap = false)
        val (bar, knob) = u(6) to u(18)
        Box(Modifier.weight(1f).height(knob), contentAlignment = Alignment.CenterStart) {
            Spacer(Modifier.fillMaxWidth().height(bar).clip(CircleShape).background(look.track))
            if (done > 0f) Spacer(Modifier.fillMaxWidth(done.coerceAtLeast(.01f)).height(bar).dropShadow(CircleShape, Shadow(radius = u(12), color = look.glow)).clip(CircleShape).background(fill))
            if (!live && length != null) Box(Modifier.fillMaxWidth(done).height(knob), contentAlignment = Alignment.CenterEnd) {
                Spacer(Modifier.offset(x = knob / 2).size(knob).dropShadow(CircleShape, Shadow(radius = u(8), color = Color.Black.copy(alpha = .4f), offset = DpOffset(0.dp, u(2)))).clip(CircleShape).background(look.knob))
            }
        }
        if (live) Text(stringResource(R.string.darb_live), style = letters(16), color = look.accent, maxLines = 1)
        else if (length != null) Text(clockTime(length), style = numbers(16), color = look.dim, maxLines = 1, softWrap = false)
    }
}

// ---------------------------------------------------------------- the prayers

/** The next prayer, how long until it, and the day's five on a line; the date while the place isn't known. */
@Composable
internal fun PrayerCard(plan: Plan, state: CarUiState, nowMs: Long) = Card(plan, plan.prayer, 3) {
    val look = LocalLook.current
    val day = rememberPrayerDay(state.place, state.prayerRules, nowMs)
    if (day == null) {
        Column(Modifier.fillMaxSize().padding(horizontal = u(22)), verticalArrangement = Arrangement.Center) {
            Text(stringResource(R.string.darb_prayer_times), style = letters(16.5), color = look.dim, maxLines = 1)
            Fit(PrayerClock.hijriDate(nowMs) ?: "", 35, 22, weight = FontWeight.Bold)
            Spacer(Modifier.height(u(6)))
            Text(stringResource(R.string.darb_prayer_where), style = letters(16, FontWeight.Normal, 1.45f), color = look.dim, maxLines = 3, overflow = TextOverflow.Ellipsis)
        }
        return@Card
    }
    val small = plan.kind == Plan.Kind.SMALL
    Row(Modifier.fillMaxWidth().padding(start = u(22), end = u(24), top = u(if (small) 9 else 16))) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.darb_prayer_next), style = letters(16.5, line = 1.3f), color = look.dim, maxLines = 1)
            Fit(stringResource(prayerName(day.next.prayer, day.next.atMs)), 35, 22, weight = FontWeight.Bold)
            Fit(prayerWait(day.next, nowMs), 18.5, 14, weight = FontWeight.SemiBold, color = look.accent)
        }
        LeftToRight { Text(signClock(day.next.atMs), Modifier.padding(top = u(10)), style = numbers(62, FontWeight.Light, spacing = -.03f, line = 1.1f), maxLines = 1, softWrap = false) }
    }
    DayLine(day, if (small) 17 else 15.5, Modifier.align(Alignment.BottomCenter).padding(horizontal = u(if (small) 8 else 14)).padding(bottom = u(if (small) 6 else 12)).fillMaxWidth())
}

/** The day from Fajr to Isha as the sun goes, lit as far as now, with the times under it. */
@Composable
private fun DayLine(day: PrayerDay, size: Number, modifier: Modifier) {
    val look = LocalLook.current
    val next = day.next.prayer.ordinal
    val lit = ((next - 1 + day.part) / 4f).coerceIn(0f, 1f)
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    val one = u(1)
    Box(modifier.drawWithCache {
        val k = one.toPx()
        val cell = this.size.width / 5
        // The middle of the i-th time, from the side reading starts at.
        fun x(t: Float) = (t + .5f) * cell
        fun y(t: Float) = (31 - 26 * sin(PI * t / 4).toFloat()) * k
        // The way of the sun as far as the [until]-th time.
        fun way(until: Float) = Path().apply { moveTo(x(0f), y(0f)); for (i in 1..ceil(until * 15).toInt()) min(i / 15f, until).let { lineTo(x(it), y(it)) } }
        val (whole, part) = way(4f) to way(lit * 4)
        val line = Stroke(3 * k, cap = StrokeCap.Round)
        onDrawBehind {
            scale(if (mirrored) -1f else 1f, 1f) {
                drawPath(whole, look.track, style = line)
                if (lit > 0f) drawPath(part, look.accent, style = line)
                for (i in 0..4) {
                    val at = Offset(x(i.toFloat()), y(i.toFloat()))
                    if (i == next) { drawCircle(look.accent.copy(alpha = .25f), 13 * k, at); drawCircle(look.accent, 7 * k, at) }
                    else if (i < next) drawCircle(look.accent, 5 * k, at)
                    else drawCircle(look.ink.copy(alpha = .55f), 4.5f * k, at)
                }
            }
        }
    }) {
        Row(Modifier.fillMaxWidth().padding(top = u(45))) {
            Prayer.entries.forEachIndexed { i, prayer ->
                val now = i == next
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    val color = if (now) look.ink else look.dim
                    Fit(stringResource(prayerName(prayer, day.times[i])), size, 11, weight = if (now) FontWeight.Bold else FontWeight.Medium, color = color, align = TextAlign.Center, line = 1.28f)
                    Text(signClock(day.times[i]), style = numbers(size, if (now) FontWeight.Bold else FontWeight.Medium, line = 1.28f), color = color, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

// ---------------------------------------------------------------- kept at hand

/**
 * What the listener keeps at hand, each on its picture with its name: a touch plays it. While
 * something plays that isn't kept yet, a tile of its own offers to keep it.
 */
@Composable
internal fun KeptCard(plan: Plan, state: CarUiState, actions: CarActions) {
    val shelf = state.shelf
    val spot = plan.kept
    val keep = shelf?.canKeep
    val items = shelf?.atHand.orEmpty()
    // Words stand among the tiles while there are fewer than three of these, or something to offer.
    val words = keep != null || items.size < 3
    Card(plan, spot, 4) {
        val gap = u(TILE_GAP)
        if (spot.height > 150) Column(Modifier.fillMaxSize().padding(gap), verticalArrangement = Arrangement.spacedBy(gap)) {
            // A tall card has rows of two, and an odd one on top across both.
            val shown = items.take(if (spot.height > 300) 6 else 4 - if (words) 1 else 0)
            val rows = if (shown.size % 2 == 1) listOf(shown.take(1)) + shown.drop(1).chunked(2) else shown.chunked(2)
            if (words) KeptWords(state, actions, across = true, short = false, Modifier.fillMaxWidth().height(u(50)))
            rows.forEach { row -> Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) { row.forEach { Kept(it, actions, Modifier.weight(1f).fillMaxHeight()) } } }
        } else Row(Modifier.fillMaxSize().padding(gap), horizontalArrangement = Arrangement.spacedBy(gap)) {
            if (words) KeptWords(state, actions, across = false, short = plan.kind == Plan.Kind.SMALL, Modifier.weight(1f).fillMaxHeight())
            items.take(if (words) 2 else 3).forEach { Kept(it, actions, Modifier.weight(1f).fillMaxHeight()) }
        }
    }
}

/** The corners of a tile [TILE_GAP] inside a card, parallel to the card's. */
@Composable
private fun tileShape() = RoundedCornerShape(u(LocalLook.current.radius - TILE_GAP))

/** What the tiles are, or the offer to put what plays among them. */
@Composable
private fun KeptWords(state: CarUiState, actions: CarActions, across: Boolean, short: Boolean, modifier: Modifier) {
    val look = LocalLook.current
    val keep = state.shelf?.canKeep
    val shape = tileShape()
    val color = if (keep != null) look.accent else look.dim
    val heart: @Composable () -> Unit = { Icon(Icons.Heart, null, Modifier.size(u(if (across) 22 else 24)), tint = color) }
    val text = stringResource(if (keep != null) (if (short) R.string.darb_kept_add_short else R.string.darb_kept_add) else if (state.shelf?.chosen == true) R.string.darb_kept else R.string.darb_kept_ideas)
    val lit = if (keep != null) Modifier.clip(shape).background(look.tile).carClickable(shape) { actions.keepAtHand(keep) } else Modifier
    if (across) Row(modifier.then(lit).padding(horizontal = u(12)), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(u(9))) {
        heart()
        Fit(text, 18, 13, weight = FontWeight.SemiBold, color = color)
    } else Column(modifier.then(lit).padding(horizontal = u(8)), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        heart()
        Spacer(Modifier.height(u(3)))
        Fit(text, 16, 13, weight = FontWeight.SemiBold, color = color, align = TextAlign.Center)
    }
}

@Composable
private fun Kept(item: HomeItem, actions: CarActions, modifier: Modifier) {
    val shape = tileShape()
    val ground = LocalLook.current.tile
    val picture = item.art?.let { rememberCover(it, u(200), wide = true) }
    Box(modifier.clip(shape).background(ground).carClickable(shape) { actions.playFromLibrary(item.id) }.semantics { contentDescription = item.title }, contentAlignment = Alignment.BottomStart) {
        if (picture != null) Image(remember(picture) { BitmapPainter(picture, filterQuality = FilterQuality.Medium) }, null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
        Spacer(Modifier.matchParentSize().background(DARKENS).border(u(1), RIM, shape))
        // The picture is darkest behind the name, whatever is on it there and however many lines that has.
        TileName(item.short, Modifier.fillMaxWidth().background(UNDER_NAME).padding(start = u(10), end = u(8), top = u(9), bottom = u(5)))
    }
}

/**
 * A tile's name, as big as there's room for. Its words stay whole: no line ends inside one, and of a
 * name that's too long even so the last words are left out, as half an Arabic word reads as another.
 */
@Composable
private fun TileName(name: String, modifier: Modifier) = BoxWithConstraints(modifier) {
    val measurer = rememberTextMeasurer()
    val room = Constraints(maxWidth = constraints.maxWidth, maxHeight = constraints.maxHeight)
    // Two lines at every size before three.
    val ways = (2..3).flatMap { lines -> NAME_SIZES.map { letters(it, FontWeight.SemiBold, 1.3f) to lines } }
    val (words, style, lines) = remember(name, room, ways) {
        fun fits(text: String, style: TextStyle, lines: Int) = measurer.measure(text, style, maxLines = lines, constraints = room).run {
            !hasVisualOverflow && (0 until lineCount - 1).none { val end = getLineEnd(it); text[end - 1].isLetter() && text[end].isLetter() }
        }
        ways.firstOrNull { (style, lines) -> fits(name, style, lines) }?.let { (style, lines) -> Triple(name, style, lines) } ?: run {
            val (style, lines) = ways.last()
            val shorter = generateSequence(name) { it.substringBeforeLast(' ', "").trimEnd { c -> !c.isLetterOrDigit() }.ifEmpty { null } }.drop(1).map { "$it…" }
            Triple(shorter.firstOrNull { fits(it, style, lines) } ?: name, style, lines)
        }
    }
    Text(words, style = style, color = Color.White, maxLines = lines, overflow = TextOverflow.Ellipsis)
}

/** From the biggest a name on a tile is written to the smallest that's read at a glance, in units. */
private val NAME_SIZES = generateSequence(17f) { it - .5f }.takeWhile { it >= 13.5f }.toList()

/** Between a card's edge and its tiles, and between them, in units. */
private const val TILE_GAP = 8
private val RIM = Color.White.copy(alpha = .16f)
private val DARKENS = Brush.verticalGradient(0f to Color.Black.copy(alpha = .04f), 1f to Color.Black.copy(alpha = .2f))
private val UNDER_NAME = Brush.verticalGradient(0f to Color.Transparent, .3f to Color.Black.copy(alpha = .46f), 1f to Color.Black.copy(alpha = .74f))

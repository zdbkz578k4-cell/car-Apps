package app.darb.car.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.darb.car.ui.LocalSignScale
import app.darb.car.ui.RoadColors
import app.darb.car.ui.RoadScene
import app.darb.car.ui.RoadSign
import app.darb.car.ui.SignPaint
import app.darb.car.ui.cockpit.Behind
import app.darb.car.ui.cockpit.Dial
import app.darb.car.ui.cockpit.LocalLetters
import app.darb.car.ui.cockpit.LocalLook
import app.darb.car.ui.cockpit.LocalUnit
import app.darb.car.ui.cockpit.Look
import app.darb.car.ui.cockpit.Plate
import app.darb.car.ui.cockpit.SmallGauge
import app.darb.car.ui.cockpit.clockReading
import app.darb.car.ui.cockpit.letters
import app.darb.car.ui.cockpit.rememberPicture
import app.darb.car.ui.rememberMinute
import app.darb.car.ui.signText
import net.prototux.aare.R
import net.prototux.aare.ui.theme.CarThemeSpec

/** The top of the phone app: Darb's name in the look that was chosen for the car's screen. */
@Composable
internal fun PhoneHeader(theme: CarThemeSpec, night: Boolean, modifier: Modifier = Modifier) {
    val shape = modifier.fillMaxWidth().height(HIGH.dp).clip(RoundedCornerShape(24.dp))
    if (theme.id == "darb") RoadHeader(night, shape) else CockpitHeader(Look.of(theme, night), shape)
}

/** The road, with the name on its sign. */
@Composable
private fun RoadHeader(night: Boolean, modifier: Modifier) = CompositionLocalProvider(LocalSignScale provides 1f) {
    Box(modifier, contentAlignment = Alignment.TopCenter) {
        RoadScene(RoadColors.of(night), horizon = 164.dp, unit = 0.8.dp, margin = 18.dp, gantry = true, Modifier.fillMaxSize())
        RoadSign(SignPaint.Blue, Modifier.padding(top = 14.dp, start = 40.dp, end = 40.dp).widthIn(max = 420.dp).fillMaxWidth().height(118.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(stringResource(R.string.app_name), style = signText(44, FontWeight.ExtraBold), maxLines = 1)
                val line = signText(16)
                Text(stringResource(R.string.setup_tagline), Modifier.padding(horizontal = 12.dp), style = line, maxLines = 1, autoSize = upTo(line.fontSize, 9.sp))
            }
        }
    }
}

/** The cockpit's plate with its gauge, which tells the time here, and the name beside it. */
@Composable
private fun CockpitHeader(look: Look, modifier: Modifier) = CompositionLocalProvider(LocalLook provides look, LocalUnit provides 1.dp, LocalLetters provides 1f, LocalContentColor provides look.ink) {
    val plate = rememberPicture(look.plate.wide, sample = 2)
    val picture = remember(plate) { plate?.asImageBitmap() }
    val fromLeft = LocalLayoutDirection.current == LayoutDirection.Ltr
    BoxWithConstraints(modifier.background(look.base).drawBehind {
        if (picture == null) return@drawBehind
        // The plate's road ends at the gauge's middle, as on the car's screen; the name stands on its long side.
        val gauge = gaugeIn(size.width.toDp())
        val k = gauge.toPx() / PLATE_GAUGE
        val (left, right, up, down) = Plate.WIDE
        val x = (gauge + EDGE.dp).toPx().let { if (fromLeft) size.width - it else it }
        Behind(picture, x - (if (fromLeft) right else left) * k, size.height / 2 - up * k, (left + right) * k, (up + down) * k, mirrored = fromLeft).draw(this, picture)
    }) {
        val gauge = gaugeIn(maxWidth)
        Box(Modifier.align(Alignment.CenterEnd).offset(x = -EDGE.dp).size(gauge * 2), contentAlignment = Alignment.Center) { SmallGauge(clockReading(rememberMinute()), gauge.value) }
        // A little of the speed's own shadow: the town's lights run behind the letters.
        val shadow = with(LocalDensity.current) { Shadow(look.speedShadow, Offset(0f, 1.dp.toPx()), 9.dp.toPx()) }
        Column(Modifier.align(Alignment.CenterStart).padding(start = 22.dp).widthIn(max = maxWidth - gauge * 2 - (EDGE + 22 + 10).dp)) {
            val name = letters(50, FontWeight.Bold).copy(shadow = shadow)
            Text(stringResource(R.string.app_name), style = name, maxLines = 1, autoSize = upTo(name.fontSize, 20.sp))
            Spacer(Modifier.height(2.dp))
            val line = letters(16, FontWeight.Medium, 1.5f).copy(shadow = shadow, lineBreak = LineBreak.Heading)
            Text(stringResource(R.string.setup_tagline), style = line, color = look.ink.copy(alpha = .9f), maxLines = 3, autoSize = upTo(line.fontSize, 11.sp))
        }
    }
}

/** As large as [size], and smaller where that wouldn't be written whole. */
private fun upTo(size: TextUnit, least: TextUnit) = TextAutoSize.StepBased(minFontSize = least, maxFontSize = size, stepSize = .5.sp)

/** The gauge's radius in a header this [wide]: a narrow phone's is smaller, so that the name keeps its place beside it. */
private fun gaugeIn(wide: Dp): Dp = (wide * .22f).coerceIn(60.dp, 84.dp)

private const val HIGH = 206
/** From the gauge to the header's end. */
private const val EDGE = 20
/** The gauge's radius on the plates (see design/plates.sh). */
private const val PLATE_GAUGE = 172f

package app.darb.car.phone

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.darb.car.ui.LocalSignScale
import app.darb.car.ui.RoadColors
import app.darb.car.ui.RoadScene
import app.darb.car.ui.RoadSign
import app.darb.car.ui.SignPaint
import app.darb.car.ui.signText
import net.prototux.aare.R

/** The top of the phone app: the car screen's road, with Darb's name on its sign. */
@Composable
internal fun PhoneHeader(night: Boolean, modifier: Modifier = Modifier) {
    CompositionLocalProvider(LocalSignScale provides 1f) {
        Box(modifier.fillMaxWidth().height(206.dp).clip(RoundedCornerShape(24.dp)), contentAlignment = Alignment.TopCenter) {
            RoadScene(RoadColors.of(night), horizon = 164.dp, unit = 0.8.dp, margin = 18.dp, gantry = true, Modifier.fillMaxSize())
            RoadSign(SignPaint.Blue, Modifier.padding(top = 14.dp, start = 40.dp, end = 40.dp).widthIn(max = 420.dp).fillMaxWidth().height(118.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stringResource(R.string.app_name), style = signText(44, FontWeight.ExtraBold), maxLines = 1)
                    Text(stringResource(R.string.setup_tagline), style = signText(16), maxLines = 1)
                }
            }
        }
    }
}

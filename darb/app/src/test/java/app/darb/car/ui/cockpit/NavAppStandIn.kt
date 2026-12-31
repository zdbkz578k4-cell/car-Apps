package app.darb.car.ui.cockpit

import androidx.car.app.OnDoneCallback
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.CarIcon
import androidx.car.app.model.DateTimeWithZone
import androidx.car.app.model.Distance
import androidx.car.app.navigation.model.Maneuver
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.navigation.model.RoutingInfo
import androidx.car.app.navigation.model.Step
import androidx.car.app.navigation.model.TravelEstimate
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import java.util.TimeZone
import net.prototux.aare.host.templates.TemplateHost

/** A navigation app under way, as one sends its screen to the car: the turn and the one after it, the arrival and its buttons. */
internal fun routeTemplate(nowMs: Long): NavigationTemplate {
    val turn = Step.Builder("طريق البحر").setManeuver(Maneuver.Builder(Maneuver.TYPE_TURN_NORMAL_RIGHT).build()).build()
    val then = Step.Builder("شارع النخيل").setManeuver(Maneuver.Builder(Maneuver.TYPE_TURN_NORMAL_LEFT).build()).build()
    return NavigationTemplate.Builder()
        .setNavigationInfo(RoutingInfo.Builder().setCurrentStep(turn, Distance.create(300.0, Distance.UNIT_METERS)).setNextStep(then).build())
        .setDestinationTravelEstimate(TravelEstimate.Builder(Distance.create(14.2, Distance.UNIT_KILOMETERS), DateTimeWithZone.create(nowMs + 1_320_000, TimeZone.getDefault())).setRemainingTimeSeconds(1_320).build())
        .setActionStrip(ActionStrip.Builder().addAction(Action.Builder().setTitle("إنهاء").setOnClickListener { }.build()).build())
        .setMapActionStrip(ActionStrip.Builder().addAction(Action.PAN).addAction(symbol()).addAction(symbol()).build())
        .build()
}

private fun symbol() = Action.Builder().setIcon(CarIcon.APP_ICON).setOnClickListener { }.build()

/** Stands in for the host of such an app; [visible]: what it was last told of its map that can be seen. */
internal class NavHostStandIn(override val night: Boolean, private val icon: ImageBitmap? = null) : TemplateHost {
    var visible: Rect? = null
    var clicks = 0
    var clicked: Offset? = null
    override val driving = true
    override val appLabel = "الخرائط"
    override fun contentLimit(type: Int) = 6
    override val done = object : OnDoneCallback {}
    override fun back() = Unit
    override fun loadIcon(icon: CarIcon, sizePx: Int): ImageBitmap? = this.icon
    override fun showParkedOnlyMessage() = Unit
    @Composable override fun MapSurface(modifier: Modifier) = Unit
    override fun setVisibleArea(left: Int, top: Int, right: Int, bottom: Int) { visible = Rect(left.toFloat(), top.toFloat(), right.toFloat(), bottom.toFloat()) }
    override fun setStableArea(left: Int, top: Int, right: Int, bottom: Int) = Unit
    override fun mapScroll(dx: Float, dy: Float) = Unit
    override fun mapFling(vx: Float, vy: Float) = Unit
    override fun mapScale(focusX: Float, focusY: Float, factor: Float) = Unit
    override fun mapClick(x: Float, y: Float) { clicks++; clicked = Offset(x, y) }
}

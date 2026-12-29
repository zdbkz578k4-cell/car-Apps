package app.darb.car.drive

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Looper
import android.telephony.TelephonyManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.core.location.LocationListenerCompat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import net.prototux.aare.car.CarData
import net.prototux.aare.ui.car.usesMiles

/** The speed to write on the road: from the wheels when the car says, else from the phone's GPS. */
object RoadSpeed {
    /** A reading older than this says nothing about now. */
    const val FRESH_MS = 5_000L

    /** Below this (m/s), a GPS that stands still still drifts: it's written as 0. */
    private const val GPS_STILL = 0.7f

    /** The speed in m/s from the best reading that's recent, or null: the car's own, then the phone's. */
    fun best(car: Reading?, gps: Reading?, nowMs: Long): Float? {
        car?.takeIf { it.fresh(nowMs) }?.let { return abs(it.metresPerSecond) }
        val g = gps?.takeIf { it.fresh(nowMs) } ?: return null
        return if (g.metresPerSecond < GPS_STILL) 0f else g.metresPerSecond
    }

    /** [metresPerSecond] as the dashboard would show it, in km/h or [miles] an hour. */
    fun shown(metresPerSecond: Float, miles: Boolean): Int =
        (metresPerSecond * if (miles) 2.236936f else 3.6f).roundToInt()

    /** A speed and when it was read (the wall clock, as [CarData] keeps it). */
    data class Reading(val metresPerSecond: Float, val atMs: Long) {
        fun fresh(nowMs: Long) = metresPerSecond.isFinite() && nowMs - atMs in 0..FRESH_MS
    }
}

/** The number to write on the road, in miles or kilometres an hour. */
internal data class ShownSpeed(val number: Int, val miles: Boolean)

/** Where the home screen's speed comes from: the car or the phone; a drawn picture of the screen gives its own. */
internal val LocalSpeedSource = staticCompositionLocalOf<@Composable () -> ShownSpeed?> { { rememberRoadSpeed() } }

/**
 * The speed now, or null while neither the car nor the phone tells it. The phone's GPS only runs
 * while this is on screen and the car gives no speed of its own.
 */
@Composable
internal fun rememberRoadSpeed(): ShownSpeed? {
    val context = LocalContext.current
    val miles = remember { milesHere(context) }
    val car by CarData.state.collectAsState()
    var gps by remember { mutableStateOf<RoadSpeed.Reading?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) { now = System.currentTimeMillis(); delay(1_000) }
    }
    val wheels = car.speed?.let { RoadSpeed.Reading(it.value.metersPerSecond, it.atMillis) }
    val at = maxOf(now, wheels?.atMs ?: 0, gps?.atMs ?: 0)
    val carTells = wheels?.fresh(at) == true
    DisposableEffect(carTells) {
        val stop = if (carTells) null else phoneSpeed(context) { gps = it }
        onDispose { stop?.invoke() }
    }
    return RoadSpeed.best(wheels, gps, at)?.let { ShownSpeed(RoadSpeed.shown(it, miles), miles) }
}

/**
 * Whether the roads here count in miles: by the country of the mobile network, then of the SIM. A
 * phone set to American English in Riyadh drives on kilometres. Only without either, by the language.
 */
internal fun milesHere(context: Context): Boolean {
    val phone = context.getSystemService(TelephonyManager::class.java)
    val country = listOf(phone?.networkCountryIso, phone?.simCountryIso).firstOrNull { !it.isNullOrBlank() }
    return if (country != null) usesMiles(Locale("", country)) else usesMiles()
}

/** Follows the phone's GPS speed until the returned function is called; null without the permission or a GPS. */
@SuppressLint("MissingPermission") // checked
private fun phoneSpeed(context: Context, onSpeed: (RoadSpeed.Reading) -> Unit): (() -> Unit)? {
    if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return null
    val lm = context.getSystemService(LocationManager::class.java) ?: return null
    val listener = LocationListenerCompat { l -> if (l.hasSpeed()) onSpeed(RoadSpeed.Reading(l.speed, System.currentTimeMillis())) }
    // Throws on a phone without a GPS.
    return runCatching { lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1_000L, 0f, listener, Looper.getMainLooper()) }
        .map { { runCatching { lm.removeUpdates(listener) }; Unit } }.getOrNull()
}

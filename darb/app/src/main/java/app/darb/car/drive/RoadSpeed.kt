package app.darb.car.drive

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.Looper
import android.os.SystemClock
import androidx.compose.runtime.Composable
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
import app.darb.car.milesHere
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import net.prototux.aare.car.CarData

/** The speed to write on the road: from the wheels when the car says, else from the phone's GPS. */
object RoadSpeed {
    /** A reading older than this says nothing about now. */
    const val FRESH_MS = 5_000L

    /** Below this (m/s), a GPS that stands still still drifts: it's written as 0. */
    private const val GPS_STILL = 0.7f

    /** A GPS that itself says its speed may be wrong by more than this (m/s, 9 km/h) isn't believed. */
    private const val GPS_SURE = 2.5f

    /** The speed in m/s from the best reading that's recent, or null: the car's own, then the phone's. */
    fun best(car: Reading?, gps: Reading?, nowMs: Long): Float? = reading(car, gps, nowMs)?.metresPerSecond

    /** The same with when it was read. */
    fun reading(car: Reading?, gps: Reading?, nowMs: Long): Reading? {
        car?.takeIf { it.fresh(nowMs) }?.let { return it.copy(metresPerSecond = abs(it.metresPerSecond)) }
        val g = gps?.takeIf { it.fresh(nowMs) } ?: return null
        return if (g.metresPerSecond < GPS_STILL) g.copy(metresPerSecond = 0f) else g
    }

    /** [metresPerSecond] as the dashboard would show it, in km/h or [miles] an hour. */
    fun shown(metresPerSecond: Float, miles: Boolean): Int =
        (metresPerSecond * if (miles) 2.236936f else 3.6f).roundToInt()

    /**
     * The phone's speed as a reading, or null when it has none it's sure of. [offBy]: how far wrong
     * it may be, in m/s, by its own word (null: it doesn't say); [ageMs]: how long ago it was measured,
     * which can be a while before it's told.
     */
    fun ofPhone(metresPerSecond: Float?, offBy: Float?, ageMs: Long, nowMs: Long): Reading? =
        if (metresPerSecond == null || (offBy != null && offBy > GPS_SURE)) null else Reading(metresPerSecond, nowMs - ageMs.coerceAtLeast(0))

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
    // Asking the phone can take long on a busy one, so the screen doesn't wait for it.
    if (!carTells) LaunchedEffect(Unit) {
        withContext(Dispatchers.Default) {
            val stop = phoneSpeed(context) { gps = it } ?: return@withContext
            try { awaitCancellation() } finally { stop() }
        }
    }
    return RoadSpeed.best(wheels, gps, at)?.let { ShownSpeed(RoadSpeed.shown(it, miles), miles) }
}

/** Follows the phone's GPS speed until the returned function is called; null without the permission or a GPS. */
@SuppressLint("MissingPermission") // checked
internal fun phoneSpeed(context: Context, onSpeed: (RoadSpeed.Reading) -> Unit): (() -> Unit)? {
    if (context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return null
    val lm = context.getSystemService(LocationManager::class.java) ?: return null
    val listener = LocationListenerCompat { l ->
        val offBy = if (Build.VERSION.SDK_INT >= 26 && l.hasSpeedAccuracy()) l.speedAccuracyMetersPerSecond else null
        val ageMs = (SystemClock.elapsedRealtimeNanos() - l.elapsedRealtimeNanos) / 1_000_000
        RoadSpeed.ofPhone(l.speed.takeIf { l.hasSpeed() }, offBy, ageMs, System.currentTimeMillis())?.let(onSpeed)
    }
    // Throws on a phone without a GPS.
    return runCatching { lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1_000L, 0f, listener, Looper.getMainLooper()) }
        .map { { runCatching { lm.removeUpdates(listener) }; Unit } }.getOrNull()
}

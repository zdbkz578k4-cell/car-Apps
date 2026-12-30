package app.darb.car.drive

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.staticCompositionLocalOf
import app.darb.car.DarbPrefs
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import net.prototux.aare.car.CarData

/** How far the car went on this trip and how long it was on the road; a short stop, at a light or for fuel, is part of it. */
data class Trip(
    val metres: Double = 0.0,
    /** On the road, short stops and all. */
    val roadMs: Long = 0,
    /** The same since the last rest. */
    val legMs: Long = 0,
    /** When it last moved (the wall clock); 0: not yet. */
    val movedAtMs: Long = 0,
) {
    /** Metres a second over the whole trip, or null while it's too short to say. */
    val average: Double? get() = if (roadMs >= MINUTE) metres / (roadMs / 1_000.0) else null

    /** The hours without a rest that were completed since [before], from two on: time for a word about it. */
    fun restDueSince(before: Trip): Int? = (legMs / HOUR).toInt().takeIf { legMs >= REST_DUE_MS && it > before.legMs / HOUR }

    /** As it's kept from one connection to the next. */
    fun kept(): String = String.format(Locale.ROOT, "%.0f,%d,%d,%d", metres, roadMs, legMs, movedAtMs)

    companion object {
        /** Standing longer than this is a stop: it isn't time on the road. */
        const val STOP_MS = 5 * 60_000L

        /** A stop of a quarter of an hour is a rest, which one should take after every two hours (the Highway Code's rule 91, for one). */
        const val REST_MS = 15 * 60_000L
        const val REST_DUE_MS = 2 * 3_600_000L

        /** After two hours of standing the next drive is another trip, as cars' own trip computers have it. */
        const val OVER_MS = 2 * 3_600_000L
        private const val MINUTE = 60_000L
        private const val HOUR = 3_600_000L

        fun of(kept: String?): Trip? = kept?.split(',')?.takeIf { it.size == 4 }?.let { (m, road, leg, at) ->
            Trip(m.toDoubleOrNull() ?: return null, road.toLongOrNull() ?: return null, leg.toLongOrNull() ?: return null, at.toLongOrNull() ?: return null)
        }
    }
}

/** Adds up the car's speed, reading by reading, to a [Trip]. */
internal class TripCounter(trip: Trip? = null) {
    var trip: Trip = trip ?: Trip()
        private set
    private var last: RoadSpeed.Reading? = null
    /** How far it crept since it last really moved: a jam isn't a stop. */
    private var crept = 0.0

    /** A new [reading] of the speed. True when the trip changed. */
    fun add(reading: RoadSpeed.Reading): Boolean {
        val before = last
        if (before != null && reading.atMs == before.atMs) return false
        last = reading
        val now = reading.atMs
        // Between two readings the speed went evenly from the one to the other, in a tunnel too.
        val way = if (before != null && now - before.atMs in 1..Trip.STOP_MS) (before.metresPerSecond + reading.metresPerSecond) / 2.0 * (now - before.atMs) / 1_000 else 0.0
        crept += way
        if (reading.metresPerSecond < MOVING) {
            if (way > 0 && trip.movedAtMs != 0L) trip = trip.copy(metres = trip.metres + way)
            return way > 0
        }
        val stood = if (trip.movedAtMs == 0L) 0 else (now - trip.movedAtMs).coerceAtLeast(0)
        val stopped = stood >= Trip.STOP_MS && crept < JAM
        trip = when {
            trip.movedAtMs == 0L || (stopped && stood >= Trip.OVER_MS) -> Trip(metres = way, movedAtMs = now)
            stopped -> trip.copy(metres = trip.metres + way, legMs = if (stood >= Trip.REST_MS) 0 else trip.legMs, movedAtMs = now)
            else -> Trip(trip.metres + way, trip.roadMs + stood, trip.legMs + stood, now)
        }
        crept = 0.0
        return true
    }

    private companion object {
        /** From here on (m/s, 9 km/h) the car really moves; a phone lying still may tell of a step or two. */
        const val MOVING = 2.5f
        /** Creeping this far (metres) without once getting faster is a jam. */
        const val JAM = 300.0
    }
}

/** Where the home screen's trip comes from; a drawn picture of the screen gives its own. */
internal val LocalTripSource = staticCompositionLocalOf<@Composable () -> Trip?> { { TripNow.trip.collectAsState().value } }

/** The trip under way, for the car's screen. Only how far and how long: where it went isn't kept. */
object TripNow {
    private val current = MutableStateFlow<Trip?>(null)

    /** Null until the car first moves. */
    val trip: StateFlow<Trip?> = current

    /**
     * Counts while the phone is connected, whatever the screen shows: by the car's own speed, or the
     * phone's when the car tells none. [onRestDue]: so many hours went by without a rest, two and each one after.
     */
    suspend fun count(context: Context, onRestDue: (hours: Int) -> Unit) = coroutineScope {
        val prefs = DarbPrefs.of(context)
        val counter = TripCounter(Trip.of(prefs.trip)?.takeIf { System.currentTimeMillis() - it.movedAtMs in 0..Trip.OVER_MS })
        current.value = counter.trip.takeIf { it.movedAtMs != 0L }
        var gps: RoadSpeed.Reading? = null
        var asking: Job? = null
        var askedMs = 0L
        var keptMs = System.currentTimeMillis()
        try {
            while (true) {
                val now = System.currentTimeMillis()
                val wheels = CarData.state.value.speed?.let { RoadSpeed.Reading(it.value.metersPerSecond, it.atMillis) }
                if (wheels?.fresh(now) == true) { asking?.cancel(); asking = null; askedMs = 0 }
                // Asked again now and then: the phone may not have been allowed to tell yet.
                else if (asking?.isActive != true && now - askedMs !in 0..60_000L) {
                    askedMs = now
                    asking = launch(Dispatchers.Default) {
                        val stop = phoneSpeed(context) { gps = it } ?: return@launch
                        try { awaitCancellation() } finally { stop() }
                    }
                }
                val before = counter.trip
                if (RoadSpeed.reading(wheels, gps, now)?.let(counter::add) == true) {
                    val trip = counter.trip
                    current.value = trip.takeIf { it.movedAtMs != 0L }
                    trip.restDueSince(before)?.let(onRestDue)
                    if (now - keptMs !in 0..60_000L) { keptMs = now; prefs.trip = trip.kept() }
                }
                delay(1_000)
            }
        } finally {
            if (counter.trip.movedAtMs != 0L) prefs.trip = counter.trip.kept()
        }
    }
}

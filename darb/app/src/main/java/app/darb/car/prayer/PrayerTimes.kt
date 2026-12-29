package app.darb.car.prayer

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.tan

/** The five daily prayers, in the order of the day. */
enum class Prayer { FAJR, DHUHR, ASR, MAGHRIB, ISHA }

/** A place on the map, in degrees. */
data class Place(val latitude: Double, val longitude: Double)

/**
 * A day's prayer times for a place, by the rules of the Umm al-Qura calendar, used in Saudi Arabia:
 * Fajr when the sun is 18.5° below the horizon, Asr when a shadow is its object's length plus its
 * length at noon, Isha 90 minutes after sunset (120 in Ramadan). Worked out on the phone from the
 * sun's position, to the minute: a printed calendar or a mosque can differ by a minute or two.
 *
 * All times are milliseconds since 1970. Pure Kotlin, no Android.
 */
class PrayerTimes private constructor(private val at: LongArray, val sunrise: Long) {
    operator fun get(prayer: Prayer): Long = at[prayer.ordinal]

    companion object {
        private const val FAJR_ANGLE = -18.5
        /** The sun's upper edge on the horizon: its radius, and the air's refraction. */
        private const val HORIZON = -0.833
        private const val ISHA_MINUTES = 90
        private const val ISHA_MINUTES_RAMADAN = 120
        private const val MINUTE = 60_000.0
        const val DAY_MS = 86_400_000L

        /**
         * The times of the day whose midnight, as if in UTC, is [utcMidnight] (the calendar date of
         * the place, whatever its time zone). Null where the sun doesn't rise or set that day.
         */
        fun of(place: Place, utcMidnight: Long, ramadan: Boolean): PrayerTimes? {
            val lat = Math.toRadians(place.latitude)
            // Noon by the sun, in minutes from midnight UTC; the sun's own time moves by seconds within a day, so look twice.
            fun noon(near: Double) = 720 - 4 * place.longitude - Sun.at(utcMidnight + (near * MINUTE).toLong()).equationOfTime
            val noon = noon(noon(720 - 4 * place.longitude))

            // When the sun is at [height] before (-1) or after (+1) noon; null if it never is.
            fun crossing(side: Int, height: (declination: Double) -> Double): Double? {
                var t = noon
                repeat(3) {
                    val sun = Sun.at(utcMidnight + (t * MINUTE).toLong())
                    val h = height(sun.declination)
                    val c = (sin(h) - sin(lat) * sin(sun.declination)) / (cos(lat) * cos(sun.declination))
                    if (c < -1 || c > 1) return null
                    t = 720 - 4 * place.longitude - sun.equationOfTime + side * 4 * Math.toDegrees(acos(c))
                }
                return t
            }
            val horizon = Math.toRadians(HORIZON)
            val rise = crossing(-1) { horizon } ?: return null
            val set = crossing(1) { horizon } ?: return null
            val asr = crossing(1) { d -> atan(1 / (1 + tan(abs(lat - d)))) } ?: return null
            // Far north or south in summer, the night never gets that dark: the middle of the night then.
            val fajr = crossing(-1) { Math.toRadians(FAJR_ANGLE) } ?: (rise - (1440 - (set - rise)) / 2)
            val isha = set + if (ramadan) ISHA_MINUTES_RAMADAN else ISHA_MINUTES
            fun time(minutes: Double) = utcMidnight + (minutes.roundToLong() * 60_000L)
            return PrayerTimes(longArrayOf(time(fajr), time(noon), time(asr), time(set), time(isha)), time(rise))
        }
    }
}

/** Where the sun is, after Meeus's "Astronomical Algorithms" (the low-precision series: good to a second or two of time). */
private class Sun(/** Radians. */ val declination: Double, /** The sundial minus the clock, in minutes. */ val equationOfTime: Double) {
    companion object {
        fun at(ms: Long): Sun {
            // Centuries since noon of 1 January 2000.
            val t = (ms / 86_400_000.0 + 2440587.5 - 2451545.0) / 36525.0
            val meanLongitude = turn(280.46646 + t * (36000.76983 + t * 0.0003032))
            val meanAnomaly = 357.52911 + t * (35999.05029 - 0.0001537 * t)
            val eccentricity = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
            val m = Math.toRadians(meanAnomaly)
            val centre = sin(m) * (1.914602 - t * (0.004817 + 0.000014 * t)) + sin(2 * m) * (0.019993 - 0.000101 * t) + sin(3 * m) * 0.000289
            val node = Math.toRadians(125.04 - 1934.136 * t)
            val longitude = Math.toRadians(meanLongitude + centre - 0.00569 - 0.00478 * sin(node))
            val tilt = Math.toRadians(23 + (26 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60) / 60 + 0.00256 * cos(node))
            val declination = asin(sin(tilt) * sin(longitude))
            val y = tan(tilt / 2).let { it * it }
            val l = Math.toRadians(meanLongitude)
            val eq = y * sin(2 * l) - 2 * eccentricity * sin(m) + 4 * eccentricity * y * sin(m) * cos(2 * l) -
                0.5 * y * y * sin(4 * l) - 1.25 * eccentricity * eccentricity * sin(2 * m)
            return Sun(declination, 4 * Math.toDegrees(eq))
        }

        private fun turn(degrees: Double) = degrees - 360 * floor(degrees / 360)
    }
}

/** The prayer to show now: the next one, or one whose time came a few minutes ago ([now]). */
data class NextPrayer(val prayer: Prayer, val atMs: Long, /** Its time has just come. */ val now: Boolean) {
    /** Whole minutes left, a started one counting: a minute before its time is "in 1 minute", never "in 0". */
    fun minutesLeft(nowMs: Long): Int = ((atMs - nowMs + 59_999) / 60_000).toInt().coerceAtLeast(0)

    companion object {
        /** How long a prayer whose time came is still the one shown. */
        const val JUST_CAME_MS = 10 * 60_000L

        /**
         * The prayer to show at [nowMs] in [place]. [utcMidnight] is the midnight of the date there now
         * as if in UTC (see [PrayerTimes.of]); [ramadan] tells whether such a day is in Ramadan.
         */
        fun at(place: Place, nowMs: Long, utcMidnight: Long, ramadan: (Long) -> Boolean): NextPrayer? {
            // Yesterday's too: near midnight, Isha can still have just come (Ramadan in the west of a time zone).
            for (day in -1..2) {
                val midnight = utcMidnight + day * PrayerTimes.DAY_MS
                val times = PrayerTimes.of(place, midnight, ramadan(midnight)) ?: continue
                for (p in Prayer.entries) {
                    val at = times[p]
                    if (nowMs in at until at + JUST_CAME_MS) return NextPrayer(p, at, now = true)
                    if (at > nowMs) return NextPrayer(p, at, now = false)
                }
            }
            return null
        }
    }
}

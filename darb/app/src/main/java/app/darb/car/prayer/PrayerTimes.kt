package app.darb.car.prayer

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

/** The five daily prayers, in the order of the day. */
enum class Prayer { FAJR, DHUHR, ASR, MAGHRIB, ISHA }

/** A place on the map, in degrees. */
data class Place(val latitude: Double, val longitude: Double)

/**
 * A day's prayer times for a place, by its country's [PrayerRules]. Worked out on the phone from the
 * sun's position, to the minute: a printed calendar or a mosque can differ by a minute or two.
 *
 * All times are milliseconds since 1970. Pure Kotlin, no Android.
 */
class PrayerTimes private constructor(private val at: LongArray, val sunrise: Long) {
    operator fun get(prayer: Prayer): Long = at[prayer.ordinal]

    companion object {
        /** The sun's upper edge on the horizon: its radius, and the air's refraction. */
        private const val HORIZON = -0.833
        /** North of this (or as far south), a summer's night hardly gets dark. */
        private const val SHORT_NIGHTS = 48
        private const val MINUTE = 60_000.0
        const val DAY_MS = 86_400_000L

        /**
         * The times of the day whose midnight, as if in UTC, is [utcMidnight] (the calendar date of
         * the place, whatever its time zone). Null where the sun doesn't rise or set that day.
         */
        fun of(place: Place, utcMidnight: Long, ramadan: Boolean, rules: PrayerRules = PrayerRules.UMM_AL_QURA): PrayerTimes? {
            val lat = Math.toRadians(place.latitude)
            // Noon by the sun, in minutes from midnight UTC; the sun's own time moves by seconds within a day, so look twice.
            fun noon(near: Double) = 720 - 4 * place.longitude - Sun.at(utcMidnight + (near * MINUTE).toLong()).equationOfTime
            val noon = noon(noon(720 - 4 * place.longitude))

            // How long before or after noon the sun is at [height], in minutes; null if it never is.
            fun hourAngle(declination: Double, height: Double): Double? {
                val c = (sin(height) - sin(lat) * sin(declination)) / (cos(lat) * cos(declination))
                return if (c < -1 || c > 1) null else 4 * Math.toDegrees(acos(c))
            }

            // When the sun is at [height] before (-1) or after (+1) noon; null if it never is.
            fun crossing(side: Int, height: Double): Double? {
                var t = noon
                repeat(3) {
                    val sun = Sun.at(utcMidnight + (t * MINUTE).toLong())
                    t = 720 - 4 * place.longitude - sun.equationOfTime + side * (hourAngle(sun.declination, height) ?: return null)
                }
                return t
            }

            // The Umm al-Qura calendar counts Fajr and Asr from noon, with the sun as it stands at the date's end in Riyadh.
            val kept = rules.sunAt?.let { hour -> Sun.at(utcMidnight + hour * 3_600_000L).declination }
            fun reaching(side: Int, height: Double): Double? =
                if (kept == null) crossing(side, height) else hourAngle(kept, height)?.let { noon + side * it }
            val rise = crossing(-1, Math.toRadians(HORIZON)) ?: return null
            val down = crossing(1, Math.toRadians(HORIZON)) ?: return null
            val set = if (rules.dip > 0) crossing(1, Math.toRadians(HORIZON - rules.dip)) ?: down else down
            // The shadow grows by its object's length on top of what it was at noon.
            val atNoon = tan(abs(lat - (kept ?: Sun.at(utcMidnight + (noon * MINUTE).toLong()).declination)))
            val asr = reaching(1, atan(1 / (rules.shadow + atNoon))) ?: return null
            // Where the night doesn't get that dark, or hardly: Fajr no earlier than its middle, or than its last seventh
            // further from the equator, and Isha no later than as much after sunset.
            val dark = (1440 - (down - rise)) * if (abs(place.latitude) > SHORT_NIGHTS) 1 / 7.0 else .5
            val fajr = maxOf(reaching(-1, Math.toRadians(-rules.fajr)) ?: -Double.MAX_VALUE, rise - dark)
            fun minute(t: Double) = (if (rules.up) ceil(t) else floor(t + .5)).toLong()
            val maghrib = minute(set + rules.maghribBy)
            val isha = if (rules.ishaMinutes > 0) maghrib + if (ramadan) rules.ishaMinutesRamadan else rules.ishaMinutes
                else minute(minOf(crossing(1, Math.toRadians(-rules.isha)) ?: Double.MAX_VALUE, down + dark) + rules.ishaBy)
            fun time(minutes: Long) = utcMidnight + minutes * 60_000L
            return PrayerTimes(longArrayOf(time(minute(fajr + rules.fajrBy)), time(minute(noon + rules.dhuhrBy)), time(minute(asr + rules.asrBy)), time(maghrib), time(isha)),
                time(floor(rise + if (rules.up) .0 else .5).toLong()))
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
        fun at(place: Place, nowMs: Long, utcMidnight: Long, rules: PrayerRules = PrayerRules.UMM_AL_QURA, ramadan: (Long) -> Boolean): NextPrayer? {
            // Yesterday's too: near midnight, Isha can still have just come (Ramadan in the west of a time zone).
            for (day in -1..2) {
                val midnight = utcMidnight + day * PrayerTimes.DAY_MS
                val times = PrayerTimes.of(place, midnight, ramadan(midnight), rules) ?: continue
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

/** The five prayers of the day the [next] one is in: a line through the day, with how far along it is now. */
data class PrayerDay(val times: List<Long>, val next: NextPrayer, /** From the prayer before to the next one, 0 to 1. */ val part: Float) {
    companion object {
        /** As [NextPrayer.at]: after Isha, it's tomorrow's day. */
        fun at(place: Place, nowMs: Long, utcMidnight: Long, rules: PrayerRules = PrayerRules.UMM_AL_QURA, ramadan: (Long) -> Boolean): PrayerDay? {
            val next = NextPrayer.at(place, nowMs, utcMidnight, rules, ramadan) ?: return null
            for (day in -1..2) {
                val midnight = utcMidnight + day * PrayerTimes.DAY_MS
                val times = PrayerTimes.of(place, midnight, ramadan(midnight), rules) ?: continue
                if (times[next.prayer] != next.atMs) continue
                val before = Prayer.entries.getOrNull(next.prayer.ordinal - 1)?.let { times[it] }
                val part = if (next.now) 1f else if (before == null) 0f else ((nowMs - before).toFloat() / (next.atMs - before)).coerceIn(0f, 1f)
                return PrayerDay(Prayer.entries.map { times[it] }, next, part)
            }
            return null
        }
    }
}

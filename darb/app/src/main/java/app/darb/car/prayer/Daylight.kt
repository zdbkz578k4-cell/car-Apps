package app.darb.car.prayer

import java.util.Calendar
import java.util.GregorianCalendar
import java.util.TimeZone

/** Day or night by the sun itself, for a car that doesn't say which it is. */
internal object Daylight {
    /** Whether the sun is down in [place] at [nowMs]. Without a place, or where it doesn't set that day, the clock decides. */
    fun isNight(place: Place?, nowMs: Long, zone: TimeZone = TimeZone.getDefault()): Boolean {
        val today = place?.let { PrayerTimes.of(it, PrayerClock.utcMidnight(nowMs, zone), ramadan = false) }
        if (today != null) return nowMs < today.sunrise || nowMs >= today[Prayer.MAGHRIB]
        return GregorianCalendar(zone).apply { timeInMillis = nowMs }.get(Calendar.HOUR_OF_DAY) !in 6..17
    }
}

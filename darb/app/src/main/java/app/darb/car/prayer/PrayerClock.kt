package app.darb.car.prayer

import android.icu.text.SimpleDateFormat
import android.icu.util.IslamicCalendar
import android.icu.util.ULocale
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import java.util.Date
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone

/** The dates the prayer times need, from the phone's calendar and time zone. */
internal object PrayerClock {
    /** The midnight, as if in UTC, of the date it is at [nowMs] in [zone]. */
    fun utcMidnight(nowMs: Long, zone: TimeZone = TimeZone.getDefault()): Long {
        val local = GregorianCalendar(zone).apply { timeInMillis = nowMs }
        return GregorianCalendar(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(local.get(java.util.Calendar.YEAR), local.get(java.util.Calendar.MONTH), local.get(java.util.Calendar.DAY_OF_MONTH))
        }.timeInMillis
    }

    /** Whether the day at [utcMidnight] is in Ramadan, by the Umm al-Qura calendar. */
    fun isRamadan(utcMidnight: Long): Boolean = runCatching {
        ummAlQura().apply { timeInMillis = utcMidnight + 12 * 3_600_000L }.get(android.icu.util.Calendar.MONTH) == IslamicCalendar.RAMADAN
    }.getOrDefault(false)

    /** Today's date in the Umm al-Qura calendar, "9 رجب", or with its [year] "9 رجب 1448": Latin digits, as on the other signs. */
    fun hijriDate(nowMs: Long, locale: Locale = Locale.getDefault(), year: Boolean = false): String? = runCatching {
        val language = if (locale.language == "ar") "ar" else "en"
        SimpleDateFormat(if (year) "d MMMM y" else "d MMMM", ULocale("$language@calendar=islamic-umalqura;numbers=latn")).format(Date(nowMs))
    }.getOrNull()

    private fun ummAlQura() = IslamicCalendar(android.icu.util.TimeZone.getTimeZone("UTC"), ULocale("en@calendar=islamic-umalqura"))
        .apply { calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA }
}

/** The prayer to show in [place] at [nowMs] (a time that moves on every minute or so); null without a place. */
@Composable
internal fun rememberNextPrayer(place: Place?, rules: PrayerRules, nowMs: Long): NextPrayer? = remember(place, rules, nowMs) {
    place?.let { p -> NextPrayer.at(p, nowMs, PrayerClock.utcMidnight(nowMs), rules, PrayerClock::isRamadan) }
}

/** All five prayers of that day (see [PrayerDay]); null without a place. */
@Composable
internal fun rememberPrayerDay(place: Place?, rules: PrayerRules, nowMs: Long): PrayerDay? = remember(place, rules, nowMs) {
    place?.let { p -> PrayerDay.at(p, nowMs, PrayerClock.utcMidnight(nowMs), rules, PrayerClock::isRamadan) }
}

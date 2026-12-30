package app.darb.car.prayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.chrono.HijrahDate
import java.time.temporal.ChronoField
import java.util.Locale
import java.util.TimeZone

/** The dates the prayer times need, from Android's own calendar. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [26, 36], application = android.app.Application::class)
class PrayerClockTest {
    private fun midnight(date: String) = LocalDate.parse(date).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    private fun riyadh(time: String) = LocalDateTime.parse(time).atZone(ZoneId.of("Asia/Riyadh")).toInstant().toEpochMilli()

    @Test fun `Ramadan is the Umm al-Qura calendar's`() {
        // From the calendar's own tables, by another program (hijridate 2.7.0, MIT).
        for ((first, after) in listOf("2027-02-08" to "2027-03-09", "2028-01-28" to "2028-02-26", "2029-01-16" to "2029-02-14", "2030-01-05" to "2030-02-04")) {
            assertFalse(first, PrayerClock.isRamadan(midnight(first) - PrayerTimes.DAY_MS))
            assertTrue(first, PrayerClock.isRamadan(midnight(first)))
            assertTrue(after, PrayerClock.isRamadan(midnight(after) - PrayerTimes.DAY_MS))
            assertFalse(after, PrayerClock.isRamadan(midnight(after)))
        }
    }

    @Test fun `the date is the Umm al-Qura calendar's, in the road's digits`() {
        val before = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Riyadh"))
        try {
            assertEquals("1 رمضان", PrayerClock.hijriDate(riyadh("2027-02-08T12:00:00"), Locale("ar", "SA")))
            assertEquals("27 رجب", PrayerClock.hijriDate(riyadh("2027-01-05T17:08:00"), Locale("ar", "SA")))
            assertEquals("30 شعبان", PrayerClock.hijriDate(riyadh("2027-02-07T23:59:00"), Locale("ar", "EG")))
            assertTrue(PrayerClock.hijriDate(riyadh("2027-02-08T12:00:00"), Locale.UK)!!.startsWith("1 Ram"))
        } finally {
            TimeZone.setDefault(before)
        }
    }

    /** Against Java's own Umm al-Qura tables, another set than Android's: every day until the end of 1499 (November 2076). */
    @Test fun `the date is right on every day of the coming fifty years`() {
        val months = listOf("محرم", "صفر", "ربيع الأول", "ربيع الآخر", "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان", "رمضان", "شوال", "ذو القعدة", "ذو الحجة")
        val before = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        try {
            var day = LocalDate.of(2026, 6, 16)
            var days = 0
            val wrong = ArrayList<String>()
            while (true) {
                val hijri = HijrahDate.from(day)
                val (y, m, d) = listOf(ChronoField.YEAR, ChronoField.MONTH_OF_YEAR, ChronoField.DAY_OF_MONTH).map(hijri::get)
                if (y == 1500) break
                val noon = day.atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
                val said = PrayerClock.hijriDate(noon, Locale("ar"), year = true)
                if (said != "$d ${months[m - 1]} $y") wrong += "$day: $said, not $d ${months[m - 1]} $y"
                if (PrayerClock.isRamadan(midnight("$day")) != (m == 9)) wrong += "$day: Ramadan or not?"
                day = day.plusDays(1)
                days++
            }
            assertEquals("${wrong.size} of $days days: ${wrong.take(5)}", 0, wrong.size)
            assertEquals(18_428, days)
        } finally {
            TimeZone.setDefault(before)
        }
    }

    @Test fun `the day is the one it is where the phone is`() {
        val zone = TimeZone.getTimeZone("Asia/Riyadh")
        assertEquals(midnight("2027-01-05"), PrayerClock.utcMidnight(riyadh("2027-01-05T00:00:00"), zone))
        assertEquals(midnight("2027-01-05"), PrayerClock.utcMidnight(riyadh("2027-01-05T23:59:59"), zone))
        // Half past one in the night there is still the day before in UTC.
        assertEquals(midnight("2027-01-05"), PrayerClock.utcMidnight(riyadh("2027-01-05T01:30:00"), zone))
    }
}

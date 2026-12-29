package app.darb.car.prayer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone

/** The screen's colours in a car that sends no day or night signal. */
class DaylightTest {
    private val riyadh = Place(24.71, 46.68)
    private val zone = TimeZone.getTimeZone("Asia/Riyadh")
    private fun at(time: String, z: TimeZone = zone) = LocalDateTime.parse(time).atZone(ZoneId.of(z.id)).toInstant().toEpochMilli()

    @Test fun byTheSunInRiyadh() {
        // 29 December: sunrise at 6:35, sunset at 17:15, to a few minutes.
        for (t in listOf("00:05", "04:00", "06:25", "17:25", "20:00", "23:55")) assertTrue(t, Daylight.isNight(riyadh, at("2026-12-29T$t"), zone))
        for (t in listOf("06:45", "12:12", "17:05")) assertFalse(t, Daylight.isNight(riyadh, at("2026-12-29T$t"), zone))
        // The longest day: from 5:04 to 18:44.
        assertFalse(Daylight.isNight(riyadh, at("2026-06-21T05:15"), zone))
        assertFalse(Daylight.isNight(riyadh, at("2026-06-21T18:35"), zone))
        assertTrue(Daylight.isNight(riyadh, at("2026-06-21T18:55"), zone))
    }

    @Test fun byTheClockWithoutAPlace() {
        assertTrue(Daylight.isNight(null, at("2026-12-29T05:59"), zone))
        assertFalse(Daylight.isNight(null, at("2026-12-29T06:00"), zone))
        assertFalse(Daylight.isNight(null, at("2026-12-29T17:59"), zone))
        assertTrue(Daylight.isNight(null, at("2026-12-29T18:00"), zone))
    }

    @Test fun whereTheSunNeverSets() {
        // Tromsø at midsummer: no sunset to go by, so the clock.
        val oslo = TimeZone.getTimeZone("Europe/Oslo")
        assertFalse(Daylight.isNight(Place(69.65, 18.96), at("2026-06-21T12:00", oslo), oslo))
        assertTrue(Daylight.isNight(Place(69.65, 18.96), at("2026-06-21T23:30", oslo), oslo))
    }
}

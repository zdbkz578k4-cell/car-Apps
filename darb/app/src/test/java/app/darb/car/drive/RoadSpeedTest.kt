package app.darb.car.drive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Which speed the home screen writes, and what it makes of it. */
class RoadSpeedTest {
    private val now = 1_800_000_000_000
    private fun read(kmh: Float, agoMs: Long = 0) = RoadSpeed.Reading(kmh / 3.6f, now - agoMs)
    private fun written(car: RoadSpeed.Reading?, gps: RoadSpeed.Reading?, miles: Boolean = false) = RoadSpeed.best(car, gps, now)?.let { RoadSpeed.shown(it, miles) }

    @Test fun `the car's own speed goes before the phone's`() {
        assertEquals(100, written(read(100f), read(97f)))
        assertEquals("one the car told long ago says nothing about now", 97, written(read(100f, agoMs = 5_001), read(97f)))
        assertEquals("backwards is no less than nothing", 7, written(RoadSpeed.Reading(-7 / 3.6f, now), null))
    }

    @Test fun `every speed is written as it is, to the nearest whole one`() {
        for (kmh in 0..260) assertEquals(kmh, written(read(kmh.toFloat()), null))
        assertEquals(88, written(read(87.6f), null))
        assertEquals("the same road in miles", 62, written(read(100f), null, miles = true))
    }

    @Test fun `without a fresh reading there's no number, not an old one or a 0`() {
        assertNull(written(null, null))
        assertNull(written(read(100f, agoMs = 5_001), read(97f, agoMs = 60_000)))
        assertNull(written(RoadSpeed.Reading(Float.NaN, now), null))
    }

    @Test fun `a phone that stands still doesn't creep`() {
        assertEquals(0, written(null, RoadSpeed.Reading(0.6f, now)))
        assertEquals(3, written(null, RoadSpeed.Reading(0.8f, now)))
    }

    @Test fun `a phone that isn't sure of its speed isn't believed`() {
        assertEquals(27.8f, RoadSpeed.ofPhone(27.8f, 0.4f, 0, now)!!.metresPerSecond)
        assertEquals("it doesn't say", 27.8f, RoadSpeed.ofPhone(27.8f, null, 0, now)!!.metresPerSecond)
        assertNull(RoadSpeed.ofPhone(27.8f, 6f, 0, now))
        assertNull(RoadSpeed.ofPhone(null, null, 0, now))
    }

    @Test fun `a speed told late is as old as when it was measured`() {
        assertNull(written(null, RoadSpeed.ofPhone(27.8f, null, 9_000, now)))
        assertEquals(100, written(null, RoadSpeed.ofPhone(27.8f, null, 900, now)))
    }
}

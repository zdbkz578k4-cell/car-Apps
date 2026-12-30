package app.darb.car.drive

import kotlin.math.abs
import kotlin.math.min
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** How far and how long, added up from the speed. */
class TripTest {
    private val start = 1_800_000_000_000
    private class Drive(var now: Long, trip: Trip? = null) {
        val counter = TripCounter(trip)
        val told = mutableListOf<Int>()

        /** [kmh] for [seconds], told once a second. */
        fun at(kmh: Number, seconds: Int): Drive = also {
            repeat(seconds) {
                now += 1_000
                val before = counter.trip
                counter.add(RoadSpeed.Reading(kmh.toFloat() / 3.6f, now))
                counter.trip.restDueSince(before)?.let(told::add)
            }
        }

        /** Nothing told: a tunnel, or the phone isn't connected. */
        fun silent(seconds: Int): Drive = also { now += seconds * 1_000L }
        val km get() = counter.trip.metres / 1_000
        val minutes get() = counter.trip.roadMs / 60_000.0
        val leg get() = counter.trip.legMs / 60_000.0
    }

    @Test fun `half an hour at 100 is fifty kilometres`() {
        val d = Drive(start).at(100, 1_801)
        assertEquals(50.0, d.km, .01); assertEquals(30.0, d.minutes, .02)
        assertEquals(100, RoadSpeed.shown(d.counter.trip.average!!.toFloat(), miles = false))
    }

    @Test fun `every steady speed gives its own distance and average`() {
        for (kmh in 10..220 step 3) {
            val d = Drive(start).at(kmh, 3_601)
            assertEquals("$kmh km/h", kmh.toDouble(), d.km, kmh * .0005)
            assertEquals(kmh, RoadSpeed.shown(d.counter.trip.average!!.toFloat(), miles = false))
        }
    }

    @Test fun `a drive through a town, told unevenly and to the nearest kilometre an hour, is measured to half a hundredth`() {
        var worst = 0.0
        for (seed in 1..200) {
            val r = Random(seed)
            val counter = TripCounter()
            var speed = 0.0; var way = 0.0; var ms = start; var tell = ms
            counter.add(RoadSpeed.Reading(0f, ms))
            // Up to some speed, on at it, and down to a light, forty times over; the truth is reckoned every 20 ms.
            repeat(40) {
                val top = r.nextDouble(6.0, 33.0); val up = r.nextDouble(.8, 2.8); val down = r.nextDouble(1.0, 4.0)
                var on = r.nextDouble(5.0, 90.0); var wait = r.nextDouble(2.0, 70.0); var rising = true
                while (wait > 0) {
                    val before = speed
                    if (rising) { speed = min(top, speed + up * .02); if (speed >= top) rising = false } else if (on > 0) on -= .02 else if (speed > 0) speed = (speed - down * .02).coerceAtLeast(0.0) else wait -= .02
                    way += (before + speed) / 2 * .02; ms += 20
                    if (ms >= tell) { counter.add(RoadSpeed.Reading(RoadSpeed.shown(speed.toFloat(), false) / 3.6f, ms)); tell = ms + r.nextLong(700, 1_500) }
                }
            }
            // Up to the first metres before it really moves, which aren't part of it yet.
            worst = maxOf(worst, abs(counter.trip.metres - way) / way)
        }
        println("trip: the worst of 200 drives is off by ${"%.3f".format(worst * 100)} %")
        assertTrue("off by $worst", worst < .005)
    }

    @Test fun `waiting at a light is part of the drive, stopping isn't`() {
        val light = Drive(start).at(60, 601).at(0, 90).at(60, 600)
        assertEquals(21.5, light.minutes, .05); assertEquals(20.0, light.km, .05)
        val fuel = Drive(start).at(60, 601).at(0, 8 * 60).at(60, 600)
        assertEquals("eight minutes for fuel", 20.0, fuel.minutes, .05); assertEquals("and no rest either", 20.0, fuel.leg, .05); assertEquals(20.0, fuel.km, .05)
    }

    @Test fun `a quarter of an hour is a rest, two hours end the trip`() {
        val rest = Drive(start).at(100, 3_601).at(0, 16 * 60).at(100, 601)
        assertEquals(70.0, rest.minutes, .1); assertEquals("since the rest", 10.0, rest.leg, .1); assertEquals(116.7, rest.km, .1)
        val unplugged = Drive(start).at(100, 3_601).silent(40 * 60).at(100, 601)
        assertEquals("with the phone out of the car", 10.0, unplugged.leg, .1); assertEquals(116.7, unplugged.km, .1)
        val next = Drive(start).at(100, 3_601).silent(3 * 3_600).at(50, 1_201)
        assertEquals("another trip", 16.7, next.km, .1); assertEquals(20.0, next.minutes, .1)
    }

    @Test fun `a jam is no rest`() {
        val d = Drive(start).at(100, 3_601).at(5, 20 * 60).at(100, 601)
        assertEquals(90.0, d.leg, .1); assertEquals(90.0, d.minutes, .1); assertEquals(100 + 1.67 + 16.67, d.km, .1)
    }

    @Test fun `a phone that lies still for a rest may creep a little`() {
        val d = Drive(start).at(100, 3_601)
        repeat(20) { d.at(0, 55).at(3, 5) }
        d.at(100, 61)
        assertEquals(1.0, d.leg, .05)
    }

    @Test fun `a tunnel is filled in`() {
        val d = Drive(start).at(90, 601).silent(120).at(90, 600)
        assertEquals(33.0, d.km, .1); assertEquals(22.0, d.minutes, .1)
        assertEquals("much longer than one, it isn't", 30.0, Drive(start).at(90, 601).silent(600).at(90, 600).km, .1)
    }

    @Test fun `a clock set back takes nothing away`() {
        val d = Drive(start).at(100, 1_801)
        val before = d.counter.trip
        d.now -= 3_600_000; d.at(100, 601)
        assertTrue(d.counter.trip.metres >= before.metres && d.counter.trip.roadMs >= before.roadMs)
        assertEquals(66.7, d.km, .1)
    }

    @Test fun `the same reading told twice counts once`() {
        val c = TripCounter()
        val r = RoadSpeed.Reading(20f, start)
        assertTrue(c.add(r)); assertTrue(!c.add(r)); assertTrue(c.add(r.copy(atMs = start + 1_000)))
        assertEquals(20.0, c.trip.metres, .001)
    }

    @Test fun `a word about a rest after two hours and each one more, and none after a rest`() {
        val d = Drive(start).at(100, 2 * 3_600 - 5); assertEquals(emptyList<Int>(), d.told)
        d.at(100, 10); assertEquals(listOf(2), d.told)
        d.at(100, 3_600); assertEquals(listOf(2, 3), d.told)
        d.at(0, 20 * 60).at(100, 3_600); assertEquals(listOf(2, 3), d.told)
        d.at(100, 3_700); assertEquals(listOf(2, 3, 2), d.told)
    }

    @Test fun `it goes on after the phone was out for a moment`() {
        val first = Drive(start).at(100, 1_801)
        val kept = Trip.of(first.counter.trip.kept())!!
        assertEquals(first.counter.trip.copy(metres = kept.metres), kept); assertEquals(first.counter.trip.metres, kept.metres, .5)
        val on = Drive(first.now + 60_000, kept).at(100, 1_801)
        assertEquals(100.0, on.km, .1); assertEquals("the minute between them too", 61.0, on.minutes, .1)
        for (bad in listOf(null, "", "1,2,3", "a,b,c,d", "1,2,3,4,5")) assertNull(Trip.of(bad))
    }

    @Test fun `no trip before the car moves, and no average before a minute`() {
        val d = Drive(start).at(0, 600)
        assertEquals(Trip(), d.counter.trip)
        assertNull(d.at(50, 30).counter.trip.average)
        assertTrue(d.at(50, 60).counter.trip.average != null)
    }
}

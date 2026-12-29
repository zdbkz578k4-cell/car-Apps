package app.darb.car.library.sound

import net.prototux.aare.aap.pcm.PcmFormat
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** From the recording's sound to the car's: the same voice, at another rate, with nothing added. */
class PcmConverterTest {
    private fun pcm(samples: ShortArray): ByteArray =
        ByteArray(samples.size * 2).also { ByteBuffer.wrap(it).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(samples) }

    private fun samples(pcm: ByteArray): ShortArray =
        ShortArray(pcm.size / 2).also { ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(it) }

    private fun tone(hz: Double, rate: Int, frames: Int, level: Double = 20_000.0) =
        ShortArray(frames) { (level * sin(2 * PI * hz * it / rate)).roundToInt().toShort() }

    private fun convert(converter: PcmConverter, sound: ByteArray, sizes: () -> Int = { sound.size }): ByteArray {
        val all = java.io.ByteArrayOutputStream()
        var at = 0
        while (at < sound.size) {
            val n = minOf(sizes(), sound.size - at)
            val part = ByteBuffer.wrap(sound, at, n)
            all.write(converter.convert(part))
            assertEquals("the whole part was taken", 0, part.remaining())
            at += n
        }
        all.write(converter.end())
        return all.toByteArray()
    }

    /** How far below the tone everything else in [sound] is, in dB, away from its two ends. */
    private fun clean(sound: ShortArray, hz: Double, rate: Int, level: Double = 20_000.0): Double {
        var noise = 0.0
        var tone = 0.0
        for (i in 200 until sound.size - 200) {
            val ideal = level * sin(2 * PI * hz * i / rate)
            noise += (sound[i] - ideal) * (sound[i] - ideal)
            tone += ideal * ideal
        }
        return 10 * log10(tone / noise)
    }

    @Test fun aRecordingInTheCarsOwnFormatIsLeftAlone() {
        val sound = pcm(ShortArray(2_000) { Random(it).nextInt(-32768, 32768).toShort() })
        assertArrayEquals(sound, convert(PcmConverter(48_000, 2, PcmFormat(48_000, 2)), sound) { 480 })
    }

    @Test fun oneChannelFillsBothOfTheCars() {
        val sound = convert(PcmConverter(48_000, 1, PcmFormat(48_000, 2)), pcm(shortArrayOf(1, -2, 32767, -32768)))
        assertArrayEquals(shortArrayOf(1, 1, -2, -2, 32767, 32767, -32768, -32768), samples(sound))
    }

    @Test fun twoChannelsMeetInOne() {
        val sound = convert(PcmConverter(16_000, 2, PcmFormat(16_000, 1)), pcm(shortArrayOf(100, 200, -400, -600)))
        assertArrayEquals(shortArrayOf(150, -500), samples(sound))
    }

    @Test fun aToneFrom44100To48000StaysThatTone() {
        // The usual pair: an MP3 on a car's 48 kHz channel. At voice frequencies and high ones.
        for (hz in listOf(200.0, 1_000.0, 5_000.0, 12_000.0)) {
            val sound = samples(convert(PcmConverter(44_100, 1, PcmFormat(48_000, 1)), pcm(tone(hz, 44_100, 44_100))))
            assertEquals("a second stays a second", 48_000.0, sound.size.toDouble(), 1.0)
            val dB = clean(sound, hz, 48_000)
            assertTrue("$hz Hz: only $dB dB clean", dB > 75)
        }
    }

    @Test fun eachOfTwoChannelsKeepsItsOwnTone() {
        val left = tone(440.0, 44_100, 44_100)
        val right = tone(3_000.0, 44_100, 44_100, 12_000.0)
        val both = samples(convert(PcmConverter(44_100, 2, PcmFormat(48_000, 2)), pcm(ShortArray(2 * left.size) { if (it % 2 == 0) left[it / 2] else right[it / 2] })))
        fun channel(c: Int) = ShortArray(both.size / 2) { both[2 * it + c] }
        val l = clean(channel(0), 440.0, 48_000)
        val r = clean(channel(1), 3_000.0, 48_000, 12_000.0)
        assertTrue("$l and $r dB clean", l > 75 && r > 75)
        // One channel at a time, as on a car's single one, comes to the same.
        assertArrayEquals(samples(convert(PcmConverter(44_100, 1, PcmFormat(48_000, 1)), pcm(left))), channel(0))
        assertArrayEquals(samples(convert(PcmConverter(44_100, 1, PcmFormat(48_000, 1)), pcm(right))), channel(1))
    }

    @Test fun lowRatesOfOldRecordingsAndRadiosAreRaisedCleanly() {
        for (rate in listOf(8_000, 11_025, 16_000, 22_050, 24_000, 32_000)) for (car in listOf(44_100, 48_000)) {
            val sound = samples(convert(PcmConverter(rate, 1, PcmFormat(car, 1)), pcm(tone(1_000.0, rate, rate))))
            assertEquals(car.toDouble(), sound.size.toDouble(), 1.0)
            val dB = clean(sound, 1_000.0, car)
            assertTrue("$rate to $car: only $dB dB clean", dB > 75)
        }
    }

    @Test fun whatTheCarsRateCannotCarryIsLeftOutNotFoldedBack() {
        // 10 kHz on a 16 kHz channel would come back as a 6 kHz whistle.
        val sound = samples(convert(PcmConverter(48_000, 1, PcmFormat(16_000, 1)), pcm(tone(10_000.0, 48_000, 48_000))))
        assertEquals(16_000.0, sound.size.toDouble(), 1.0)
        val loudest = sound.drop(100).dropLast(100).maxOf { abs(it.toInt()) }
        assertTrue("still $loudest of 20000", loudest < 10)
        // And the voice below it is kept.
        val voice = samples(convert(PcmConverter(48_000, 1, PcmFormat(16_000, 1)), pcm(tone(1_000.0, 48_000, 48_000))))
        assertTrue(clean(voice, 1_000.0, 16_000) > 75)
    }

    @Test fun theSizeOfThePartsMakesNoDifference() {
        val sound = pcm(ShortArray(30_000) { (8_000 * sin(it / 7.0) + Random(it).nextInt(-3_000, 3_000)).roundToInt().toShort() })
        for ((from, to) in listOf(44_100 to 48_000, 48_000 to 44_100, 22_050 to 48_000, 48_000 to 16_000)) {
            val whole = convert(PcmConverter(from, 2, PcmFormat(to, 2)), sound)
            val random = Random(from + to)
            assertArrayEquals("$from to $to", whole, convert(PcmConverter(from, 2, PcmFormat(to, 2)), sound) { 4 * random.nextInt(1, 900) })
        }
    }

    @Test fun aSteadyLevelStaysAndTheLoudestSoundIsCutNotWrapped() {
        val steady = samples(convert(PcmConverter(44_100, 1, PcmFormat(48_000, 1)), pcm(ShortArray(5_000) { 12_345 })))
        assertTrue(steady.drop(100).dropLast(100).all { abs(it - 12_345) <= 1 })
        // A square wave at full level swings past it between the samples: cut at the limit.
        val square = samples(convert(PcmConverter(44_100, 1, PcmFormat(48_000, 1)), pcm(ShortArray(5_000) { if (it / 40 % 2 == 0) 32767 else -32768 })))
        for (i in 200 until square.size - 200) {
            val near = (-2..2).map { square[i + it].toInt() }
            assertFalseJump(near)
        }
    }

    private fun assertFalseJump(near: List<Int>) {
        // Wrapped sound would jump from one limit to the other and back within a sample or two.
        val (a, _, b, _, c) = near
        assertTrue("jumps at $near", !(a > 30_000 && b < -30_000 && c > 30_000) && !(a < -30_000 && b > 30_000 && c < -30_000))
    }

    @Test fun fiveChannelsAndABassAreMixedForTwoWithoutClipping() {
        val frame = shortArrayOf(32767, 32767, 32767, 32767, 32767, 32767)
        val sound = samples(convert(PcmConverter(48_000, 6, PcmFormat(48_000, 2)), pcm(ShortArray(6 * 100) { frame[it % 6] })))
        assertEquals(200, sound.size)
        assertTrue(sound.all { it > 32_000 })
    }
}

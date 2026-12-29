package app.darb.car.library.sound

import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.audio.AudioOutput
import androidx.media3.exoplayer.audio.AudioOutputProvider.OutputConfig
import net.prototux.aare.aap.pcm.PcmFormat
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** The car as the player's sound output: the player waits for it, and no word is lost between them. */
class CarSoundTest {
    private val car = PcmFormat(48_000, 2)
    private fun config(rate: Int = 48_000, mask: Int = 0b11) = OutputConfig.Builder()
        .setEncoding(C.ENCODING_PCM_16BIT).setSampleRate(rate).setChannelMask(mask)
        .setAudioAttributes(AudioAttributes.DEFAULT).setBufferSize(1).build()

    /** [ms] of 48 kHz stereo, each sample saying which one it is (never 0). */
    private var made = 0
    private fun sound(ms: Int): ByteBuffer {
        val buffer = ByteBuffer.allocate(48 * ms * 4).order(ByteOrder.LITTLE_ENDIAN)
        while (buffer.hasRemaining()) buffer.putShort((made++ % 30_000 + 1).toShort())
        buffer.flip()
        return buffer
    }

    private var now = 1_000_000_000L
    private fun source(format: PcmFormat = car) = CarSound.Source(format, { now }, { now += it }).also { assertTrue(it.start()) }
    private fun PcmFormat.ms(ms: Int) = ByteArray(bytesFor(ms))
    private fun samples(pcm: ByteArray, count: Int = 3): List<Int> =
        ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().let { b -> List(count) { b.get(it).toInt() } }

    /** Writes parts of [ms] until one is refused, which is offered again next time, as the player does. */
    private var refused: ByteBuffer? = null
    private fun CarAudioOutput.fill(ms: Int) {
        do {
            val part = refused ?: sound(ms)
            val taken = write(part, 1, 0)
            refused = part.takeIf { !taken }
        } while (taken)
    }

    private var output: CarAudioOutput? = null
    private fun output(config: OutputConfig = config()) = CarAudioOutput(config, car).also { output = it }
    @After fun close() { output?.release() }

    @Test fun thePlayerWaitsWhileTheCarTakesNothing() {
        val out = output()
        out.play()
        var written = 0
        val part = sound(100)
        while (out.write(part.duplicate(), 1, 0)) written += 100
        assertEquals("a second ahead of the car, no more", 1_000, written)
        val refused = part.duplicate()
        assertFalse(out.write(refused, 1, 0))
        assertEquals("a refused part stays whole", part.remaining(), refused.remaining())
        assertEquals("nothing heard yet", 0, out.positionUs)
        assertFalse("waiting for the car isn't a fault", out.isStalled)
    }

    @Test fun thePlayersClockIsWhatTheCarHasTaken() {
        val out = output()
        val source = source()
        repeat(5) { out.write(sound(100), 1, 0) }
        out.play()
        val buf = car.ms(40)
        repeat(3) { assertEquals(buf.size, source.read(buf, 0, buf.size)) }
        assertEquals(120_000, out.positionUs)
        assertTrue("room again", out.write(sound(100), 1, 0))
        assertEquals("what's written isn't heard yet", 120_000, out.positionUs)
        out.stop()
        repeat(30) { source.read(buf, 0, buf.size) }
        assertEquals("to the very end", 600_000, out.positionUs)
    }

    @Test fun theSoundIsWholeAndInOrder() {
        val out = output()
        val source = source()
        out.play()
        val heard = ArrayList<Int>()
        val buf = car.ms(10)
        repeat(100) {
            out.fill(26)
            source.read(buf, 0, buf.size)
            heard += samples(buf, buf.size / 2)
        }
        assertEquals(List(heard.size) { it % 30_000 + 1 }, heard)
    }

    @Test fun aStartWaitsForEnoughToGoOnWith() {
        val out = output()
        val source = source()
        out.play()
        val buf = car.ms(40)
        repeat(4) { part ->
            out.write(sound(100), 1, 0)
            source.read(buf, 0, buf.size)
            assertTrue("${(part + 1) * 100} ms aren't enough", buf.all { it == 0.toByte() })
        }
        assertEquals("nor is any of it gone", 0, out.positionUs)
        out.write(sound(100), 1, 0)
        source.read(buf, 0, buf.size)
        assertEquals(listOf(1, 2, 3), samples(buf))
        assertEquals(40_000, out.positionUs)
    }

    @Test fun soundThatRanOutGoesOnWholeOnceThereIsEnoughAgain() {
        val out = output()
        val source = source()
        out.play()
        val buf = car.ms(100)
        repeat(5) { out.write(sound(100), 1, 0) }
        repeat(5) { source.read(buf, 0, buf.size) }
        assertEquals(500_000, out.positionUs)
        // From here on the phone is slow: a part comes in after each one the car would have taken.
        val heard = ArrayList<Int>()
        repeat(8) {
            source.read(buf, 0, buf.size)
            heard += samples(buf, buf.size / 2).filter { it != 0 }
            out.write(sound(26), 1, 0)
        }
        assertTrue("not a word of it in pieces", heard.isEmpty())
        repeat(12) { out.write(sound(26), 1, 0) }
        repeat(6) { source.read(buf, 0, buf.size); heard += samples(buf, buf.size / 2).filter { it != 0 } }
        val from = 500 * 48 * 2
        assertEquals(List(20 * 26 * 48 * 2) { (from + it) % 30_000 + 1 }, heard)
    }

    @Test fun whatIsShorterThanThatIsStillSaid() {
        val out = output()
        val source = source()
        out.write(sound(100), 1, 0)
        out.play()
        out.stop()
        val buf = car.ms(40)
        source.read(buf, 0, buf.size)
        assertEquals("its end is there: nothing to wait for", listOf(1, 2, 3), samples(buf))
    }

    @Test fun moreThatDoesNotComeIsNotWaitedForHere() {
        val out = output()
        val source = source()
        out.write(sound(100), 1, 0)
        out.play()
        val buf = car.ms(40)
        var silent = 0
        while (true) {
            source.read(buf, 0, buf.size)
            if (buf.any { it != 0.toByte() }) break
            silent += 40
            assertTrue("a second at most, was $silent ms", silent <= 1_000)
        }
        repeat(2) { source.read(buf, 0, buf.size) }
        // The player has nothing pending any more: it says that it's loading.
        assertEquals(100_000, out.positionUs)
    }

    @Test fun howeverLongNothingCameTheFirstWordIsNotSaidAlone() {
        val source = source()
        val buf = car.ms(40)
        for (reads in 1..60) {
            val out = output()
            out.play()
            repeat(reads) { source.read(buf, 0, buf.size) }
            made = 0
            out.write(sound(26), 1, 0)
            repeat(5) { source.read(buf, 0, buf.size); assertTrue("after ${reads * 40} ms it waits for the rest", buf.all { it == 0.toByte() }) }
            repeat(20) { out.write(sound(26), 1, 0) }
            source.read(buf, 0, buf.size)
            assertEquals(listOf(1, 2, 3), samples(buf))
            out.release()
        }
    }

    @Test fun aPauseIsSilentAndPlayingOnSaysTheLastMomentAgain() {
        val out = output()
        var source = source()
        out.play()
        repeat(5) { out.write(sound(200), 1, 0) }
        out.write(sound(200), 1, 0)
        val buf = car.ms(100)
        source.read(buf, 0, buf.size)
        out.pause()
        source.read(buf, 0, buf.size)
        assertTrue("silence", buf.all { it == 0.toByte() })
        assertEquals("the clock stands", 100_000, out.positionUs)
        source.release()
        assertEquals("the car's thread ends", -1, source.read(buf, 0, buf.size))
        // The car had 100 ms, some of it perhaps not played when its stream closed.
        source = source()
        out.play()
        source.read(buf, 0, buf.size)
        assertEquals(listOf(1, 2, 3), samples(buf))
    }

    @Test fun aStreamClosedByThePromptGoesOnFromAMomentBack() {
        val out = output()
        val source = source()
        out.play()
        val buf = car.ms(100)
        var heard = 0
        repeat(20) { out.fill(50); source.read(buf, 0, buf.size); heard += 100 }
        source.replay()
        source.read(buf, 0, buf.size)
        assertEquals("${SoundQueue.REPLAY_MS} ms back", (heard - SoundQueue.REPLAY_MS) * 48 * 2 % 30_000 + 1, samples(buf)[0])
    }

    @Test fun withNoSoundTheCarGetsSilenceAtItsPace() {
        val source = source()
        val buf = car.ms(40).also { it.fill(1) }
        val started = now
        repeat(100) { assertEquals(buf.size, source.read(buf, 0, buf.size)) }
        assertTrue(buf.all { it == 0.toByte() })
        // Four seconds of sound take four seconds, less the little lead that keeps the car fed.
        assertEquals(4_000.0, (now - started) / 1e6, 85.0)
    }

    @Test fun aLateReaderStartsFromNowInsteadOfRushing() {
        val source = source()
        val buf = car.ms(40)
        repeat(5) { source.read(buf, 0, buf.size) }
        now += 3_000_000_000 // the car took its time to grant the focus
        val back = now
        repeat(25) { source.read(buf, 0, buf.size) }
        assertEquals(1_000.0, (now - back) / 1e6, 85.0)
    }

    @Test fun aRecordingAt44100ReachesTheCarAt48000() {
        val out = output(config(rate = 44_100, mask = 0b100))
        val source = source()
        out.play()
        val second = ByteBuffer.allocate(44_100 * 2).order(ByteOrder.LITTLE_ENDIAN)
        while (second.hasRemaining()) second.putShort(5_000)
        second.flip()
        assertTrue(out.write(second, 1, 0))
        out.stop()
        val buf = car.ms(100)
        repeat(5) { source.read(buf, 0, buf.size) }
        assertEquals(500_000.0, out.positionUs.toDouble(), 100.0)
        assertTrue(samples(buf, 100).all { it in 4_999..5_001 })
        repeat(6) { source.read(buf, 0, buf.size) }
        assertEquals(1_000_000, out.positionUs)
        assertTrue("nothing after the end", buf.all { it == 0.toByte() })
    }

    @Test fun thePlayersVolumeIsHeard() {
        val out = output()
        val source = source()
        out.play()
        val part = ByteBuffer.allocate(4 * 48 * CarAudioOutput.START_MS).order(ByteOrder.LITTLE_ENDIAN)
        while (part.hasRemaining()) { part.putShort(20_000); part.putShort(-20_000) }
        part.flip()
        out.write(part, 1, 0)
        out.setVolume(0.25f)
        val buf = car.ms(10)
        source.read(buf, 0, buf.size)
        assertEquals(listOf(5_000, -5_000, 5_000), samples(buf))
    }

    @Test fun aSeekLeavesTheOldSoundBehind() {
        val old = output()
        val source = source()
        old.play()
        old.write(sound(600), 1, 0)
        var released = 0
        old.addListener(object : AudioOutput.Listener {
            override fun onReleased() { released++ }
            override fun onPositionAdvancing(playoutStartSystemTimeMs: Long) = Unit
            override fun onOffloadDataRequest() = Unit
            override fun onOffloadPresentationEnded() = Unit
            override fun onUnderrun() = Unit
        })
        old.release()
        assertEquals(1, released)
        val buf = car.ms(20)
        source.read(buf, 0, buf.size)
        assertTrue("the old place isn't heard any more", buf.all { it == 0.toByte() })
        val new = output()
        new.write(sound(600), 1, 0)
        new.play()
        source.read(buf, 0, buf.size)
        assertEquals(600 * 48 * 2 % 30_000 + 1, samples(buf)[0])
        // Letting go of the old one late doesn't silence the new one.
        old.release()
        source.read(buf, 0, buf.size)
        assertTrue(buf.any { it != 0.toByte() })
    }

    @Test fun aCarSessionWithAnotherFormatIsNotGivenNoise() {
        val out = output()
        val source = source(PcmFormat(16_000, 1))
        out.play()
        out.write(sound(400), 1, 0)
        val buf = ByteArray(640)
        source.read(buf, 0, buf.size)
        assertTrue(buf.all { it == 0.toByte() })
    }
}

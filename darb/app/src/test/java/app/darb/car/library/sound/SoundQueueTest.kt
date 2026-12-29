package app.darb.car.library.sound

import net.prototux.aare.aap.pcm.PcmFormat
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.random.Random

/** The sound between the player and the car. 1 kHz mono: a millisecond is one frame, two bytes. */
class SoundQueueTest {
    private val format = PcmFormat(1_000, 1)

    /** Each byte says which one it is, as far as a byte can. */
    private fun bytes(from: Int, count: Int) = ByteArray(count) { ((from + it) % 251).toByte() }
    private fun SoundQueue.take(count: Int): List<Byte> {
        val into = ByteArray(count + 3)
        val n = take(into, 3, count)
        return into.drop(3).take(n)
    }

    @Test fun theSoundComesOutInOrderAndThenThereIsNone() {
        val queue = SoundQueue(format, replayMs = 10)
        queue.put(bytes(0, 100))
        assertEquals(100, queue.pending)
        assertEquals(bytes(0, 60).toList(), queue.take(60))
        assertEquals(bytes(60, 40).toList(), queue.take(60))
        assertEquals(0, queue.pending)
        assertEquals(emptyList<Byte>(), queue.take(60))
    }

    @Test fun anotherStreamBeginsAMomentBack() {
        val queue = SoundQueue(format, replayMs = 10)
        queue.put(bytes(0, 200))
        queue.take(100)
        queue.rewind()
        assertEquals("ten frames again", 120, queue.pending)
        assertEquals(bytes(80, 120).toList(), queue.take(500))
    }

    @Test fun rewindingTwiceGoesBackOnlyOnce() {
        val queue = SoundQueue(format, replayMs = 10)
        queue.put(bytes(0, 200))
        queue.take(100)
        queue.rewind()
        queue.take(4)
        queue.rewind()
        queue.rewind()
        assertEquals(bytes(80, 20).toList(), queue.take(20))
        queue.take(20)
        // Past where the last stream had come, it's a moment back from there again.
        queue.rewind()
        assertEquals(bytes(100, 10).toList(), queue.take(10))
    }

    @Test fun thereIsNothingBeforeTheStart() {
        val queue = SoundQueue(format, replayMs = 10)
        queue.rewind()
        assertEquals(0, queue.pending)
        queue.put(bytes(0, 30))
        queue.take(6)
        queue.rewind()
        assertEquals(bytes(0, 30).toList(), queue.take(99))
    }

    @Test fun aLongPlayInSmallPartsLosesNothing() {
        val queue = SoundQueue(format, replayMs = 50)
        val random = Random(1)
        var put = 0
        var read = 0
        repeat(20_000) {
            if (queue.pending < 1_000) { val n = 2 * random.nextInt(1, 700); queue.put(bytes(put % 251, n)); put += n }
            if (random.nextInt(50) == 0) { queue.rewind(); read = put - queue.pending }
            val n = 2 * random.nextInt(1, 300)
            val got = queue.take(n)
            assertEquals(bytes(read % 251, got.size).toList(), got)
            read += got.size
        }
        assertEquals(put - read, queue.pending)
    }

    @Test fun aBigPartMakesRoomForItself() {
        val queue = SoundQueue(format, replayMs = 10)
        queue.put(bytes(0, 1_500)); queue.take(1_400)
        queue.put(bytes(1_500, 20_000))
        queue.rewind()
        assertEquals(bytes(1_380, 20_120).toList(), queue.take(50_000))
    }
}

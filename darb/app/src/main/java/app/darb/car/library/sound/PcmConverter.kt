package app.darb.car.library.sound

import net.prototux.aare.aap.pcm.PcmFormat
import net.prototux.aare.player.downmixCoefficients
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Turns the player's 16-bit sound into what the car's media channel takes: its channels first, then
 * its sample rate. Recordings are mostly 44.1 kHz and cars mostly 48 kHz, so nearly everything goes
 * through the second step: a windowed sinc filter, which keeps a reciter's voice clean where drawing
 * straight lines between the samples would add a hiss of its own.
 *
 * One instance is for one unbroken stretch of sound: the last samples of a call are needed for the
 * first ones of the next. Not thread-safe.
 */
internal class PcmConverter(inRate: Int, private val inChannels: Int, private val out: PcmFormat) {
    private val outChannels = out.channels
    private val mix: FloatArray? = if (inChannels == outChannels) null else downmixCoefficients(inChannels, outChannels)

    // One output sample every `down` steps of 1/`up` of an input sample.
    private val up = out.rate / gcd(inRate, out.rate)
    private val down = inRate / gcd(inRate, out.rate)
    private val resamples = up != down
    /** Input samples on each side of an output sample that count for it. */
    private val half = if (resamples) ceil(HALF_TAPS * maxOf(1.0, down.toDouble() / up)).toInt() else 0
    /** The filter, 2 x [half] weights for each of the [up] places an output sample can fall between two input ones. */
    private val weights = if (resamples) weights(up, half, cutoff = min(1.0, up.toDouble() / down) * PASS) else FloatArray(0)

    /** Input frames not done with yet, after the channel mix; starts with silence before the first one. */
    private var held = FloatArray((half + 4096) * outChannels)
    private var heldFrames = if (resamples) half - 1 else 0
    /** The next output sample falls [phase]/[up] after held frame [at]. */
    private var at = (half - 1).coerceAtLeast(0)
    private var phase = 0

    /** Converts all of [pcm] (whole 16-bit frames), moving its position to its end. */
    fun convert(pcm: ByteBuffer): ByteArray {
        val samples = pcm.duplicate().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
        pcm.position(pcm.limit())
        val frames = samples.remaining() / inChannels
        if (!resamples && mix == null) {
            val bytes = ByteArray(frames * out.bytesPerFrame)
            ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(samples)
            return bytes
        }
        hold(frames) { frame, channel ->
            if (mix == null) samples.get(frame * inChannels + channel).toFloat()
            else {
                var sum = 0f
                for (c in 0 until inChannels) sum += samples.get(frame * inChannels + c) * mix[c * outChannels + channel]
                sum
            }
        }
        return produce()
    }

    /** The sound ended: what the filter still holds of it. */
    fun end(): ByteArray {
        if (!resamples) return ByteArray(0)
        hold(half) { _, _ -> 0f }
        return produce()
    }

    private inline fun hold(frames: Int, sample: (frame: Int, channel: Int) -> Float) {
        val needed = (heldFrames + frames) * outChannels
        if (needed > held.size) held = held.copyOf(maxOf(needed, held.size * 2))
        var i = heldFrames * outChannels
        for (f in 0 until frames) for (c in 0 until outChannels) held[i++] = sample(f, c)
        heldFrames += frames
    }

    private fun produce(): ByteArray {
        if (!resamples) return ByteArray(heldFrames * out.bytesPerFrame).also { bytes ->
            for (i in 0 until heldFrames * outChannels) put(bytes, i, held[i])
            heldFrames = 0
        }
        // An output sample needs `half` input frames after the one it follows.
        val ready = heldFrames - half - at
        val count = if (ready <= 0) 0 else ((ready.toLong() * up - phase + down - 1) / down).toInt().coerceAtLeast(0)
        val bytes = ByteArray(count * out.bytesPerFrame)
        val taps = 2 * half
        var o = 0
        repeat(count) {
            val from = at - half + 1
            val row = phase * taps
            for (c in 0 until outChannels) {
                var sum = 0f
                var i = from * outChannels + c
                for (k in 0 until taps) { sum += held[i] * weights[row + k]; i += outChannels }
                put(bytes, o++, sum)
            }
            phase += down
            at += phase / up
            phase %= up
        }
        // Forget the frames no output sample needs any more.
        val drop = (at - half + 1).coerceIn(0, heldFrames)
        if (drop > 0) {
            held.copyInto(held, 0, drop * outChannels, heldFrames * outChannels)
            heldFrames -= drop
            at -= drop
        }
        return bytes
    }

    private fun put(bytes: ByteArray, sample: Int, value: Float) {
        val v = value.roundToInt().coerceIn(-32768, 32767)
        bytes[2 * sample] = v.toByte()
        bytes[2 * sample + 1] = (v shr 8).toByte()
    }

    private companion object {
        const val HALF_TAPS = 24
        /** Where the filter starts to fall, of the highest frequency both sides can carry. */
        const val PASS = 0.94
        /** Kaiser window: images of the voice stay about 80 dB below it. */
        const val BETA = 8.0

        fun gcd(a: Int, b: Int): Int = if (b == 0) a else gcd(b, a % b)

        /** The filters made so far: every recording needs its own from its first word, and most need the same. */
        private val made = ConcurrentHashMap<Triple<Int, Int, Double>, FloatArray>()

        fun weights(phases: Int, half: Int, cutoff: Double): FloatArray = made.getOrPut(Triple(phases, half, cutoff)) { make(phases, half, cutoff) }

        private fun make(phases: Int, half: Int, cutoff: Double): FloatArray {
            val taps = 2 * half
            val top = bessel(BETA)
            val all = FloatArray(phases * taps)
            val row = DoubleArray(taps)
            for (p in 0 until phases) {
                var sum = 0.0
                for (k in 0 until taps) {
                    val t = k - (half - 1) - p.toDouble() / phases
                    val x = PI * cutoff * t
                    val sinc = if (abs(x) < 1e-9) 1.0 else sin(x) / x
                    val r = t / half
                    val window = if (abs(r) >= 1) 0.0 else bessel(BETA * sqrt(1 - r * r)) / top
                    row[k] = sinc * window
                    sum += row[k]
                }
                // Each place passes a steady level unchanged.
                for (k in 0 until taps) all[p * taps + k] = (row[k] / sum).toFloat()
            }
            return all
        }

        /** The modified Bessel function I0, as far as its terms count. */
        fun bessel(x: Double): Double {
            var sum = 1.0
            var term = 1.0
            var n = 1
            while (term > sum * 1e-12) {
                term *= (x / 2 / n) * (x / 2 / n)
                sum += term
                n++
            }
            return sum
        }
    }
}

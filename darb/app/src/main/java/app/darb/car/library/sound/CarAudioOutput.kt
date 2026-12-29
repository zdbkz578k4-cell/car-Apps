package app.darb.car.library.sound

import android.media.AudioDeviceInfo
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.audio.AudioOutput
import androidx.media3.exoplayer.audio.AudioOutputProvider
import androidx.media3.exoplayer.audio.AudioOutputProvider.OutputConfig
import androidx.media3.exoplayer.audio.ForwardingAudioOutputProvider
import net.prototux.aare.aap.pcm.PcmFormat
import net.prototux.aare.player.CarPlayerAudio
import java.nio.ByteBuffer
import java.util.concurrent.CopyOnWriteArrayList

/** The car's media channel while a car session listens, the phone's own output otherwise. */
@OptIn(UnstableApi::class)
internal class CarOrPhoneOutput(phone: AudioOutputProvider) : ForwardingAudioOutputProvider(phone) {
    override fun getAudioOutput(config: OutputConfig): AudioOutput {
        val car = CarPlayerAudio.mediaFormat?.takeIf { CarPlayerAudio.toCar.value }
        return if (car != null && config.encoding == C.ENCODING_PCM_16BIT && !config.isOffload && !config.isTunneling) CarAudioOutput(config, car)
        else super.getAudioOutput(config)
    }
}

/**
 * media3's sound output, played by the car: what the player writes waits in a [SoundQueue] until the
 * car's audio thread takes it ([CarSound.Source]). The player's position is what the car has taken,
 * so the player itself waits when the car doesn't take anything.
 *
 * At the start, and whenever it ran out, the car gets silence until there's enough to go on with
 * ([START_MS]): the player plays as soon as it has written anything at all, and on a phone busy with
 * something else its first words would come in pieces.
 *
 * Called on the player's thread, but for [take] and [rewind], which are the car's.
 */
@OptIn(UnstableApi::class)
internal class CarAudioOutput(private val config: OutputConfig, val format: PcmFormat) : AudioOutput {
    private val bytesPerFrame = 2 * Integer.bitCount(config.channelMask)
    private val converter = PcmConverter(config.sampleRate, Integer.bitCount(config.channelMask), format)
    private val queue = SoundQueue(format)
    private val lead = format.bytesFor(LEAD_MS)
    private val enough = format.bytesFor(START_MS)
    private val longest = format.bytesFor(LONGEST_MS)
    private var writtenFrames = 0L
    @Volatile private var stopped = false
    @Volatile private var playing = false
    @Volatile private var volume = 1f
    private val listeners = CopyOnWriteArrayList<AudioOutput.Listener>()

    /** Waiting for enough to go on with, for [held] bytes of silence since there was any. The car's thread's. */
    private var gathering = true
    private var held = 0

    override fun play() {
        playing = true
        CarSound.opened(this)
    }

    override fun pause() { playing = false }

    override fun write(buffer: ByteBuffer, encodedAccessUnitCount: Int, presentationTimeUs: Long): Boolean {
        if (!buffer.hasRemaining()) return true
        if (queue.pending >= lead) return false
        writtenFrames += buffer.remaining() / bytesPerFrame
        queue.put(converter.convert(buffer))
        return true
    }

    override fun stop() {
        if (stopped) return
        queue.put(converter.end())
        stopped = true
    }

    /** What was written, less what the car has yet to take: exactly all of it once the queue is empty. */
    override fun getPositionUs(): Long {
        val written = Util.sampleCountToDurationUs(writtenFrames, config.sampleRate)
        return (written - format.nanosFor(queue.pending) / 1_000).coerceAtLeast(0)
    }

    // The player lets go of an output rather than flush it: a seek makes a new one.
    override fun flush() = Unit

    override fun release() {
        playing = false
        CarSound.closed(this)
        listeners.forEach { it.onReleased() }
        listeners.clear()
    }

    /** The car's audio thread takes up to [length] bytes; how many there were. */
    fun take(into: ByteArray, offset: Int, length: Int): Int {
        if (!playing) return 0
        if (gathering) {
            // Not for ever: sound that doesn't come is for the player to wait for, and to say so,
            // which it does as soon as nothing is left here.
            val ready = queue.pending
            if (!stopped && ready < enough && held < longest) { if (ready > 0) held += length; return 0 }
            gathering = false
            held = 0
        }
        val n = queue.take(into, offset, length)
        if (n < length) gathering = true
        val v = volume
        if (v < 1f) for (i in offset until offset + n - 1 step 2) {
            val s = (((into[i].toInt() and 0xff) or (into[i + 1].toInt() shl 8)) * v).toInt()
            into[i] = s.toByte()
            into[i + 1] = (s shr 8).toByte()
        }
        return n
    }

    fun rewind() = queue.rewind()

    override fun setVolume(volume: Float) { this.volume = volume }
    override fun getSampleRate(): Int = config.sampleRate
    override fun getBufferSizeInFrames(): Long = config.sampleRate * LEAD_MS / 1_000L
    override fun getAudioSessionId(): Int = config.audioSessionId
    override fun isOffloadedPlayback(): Boolean = false
    /** A car that takes nothing for a while isn't a fault here: it may be giving way to a prompt. */
    override fun isStalled(): Boolean = false
    override fun addListener(listener: AudioOutput.Listener) { listeners += listener }
    override fun removeListener(listener: AudioOutput.Listener) { listeners -= listener }

    // Speed is changed before the sound comes here (see LibraryPlayer), and the rest is the phone's.
    override fun getPlaybackParameters(): PlaybackParameters = PlaybackParameters.DEFAULT
    override fun setPlaybackParameters(playbackParams: PlaybackParameters) = Unit
    override fun setOffloadDelayPadding(delayInFrames: Int, paddingInFrames: Int) = Unit
    override fun setOffloadEndOfStream() = Unit
    override fun attachAuxEffect(effectId: Int) = Unit
    override fun setAuxEffectSendLevel(level: Float) = Unit
    override fun setPreferredDevice(preferredDevice: AudioDeviceInfo?) = Unit

    companion object {
        /** Sound the player keeps ready ahead of the car. */
        const val LEAD_MS = 1_000
        /** What has to be ready for the car to start, or to go on after it ran out. */
        const val START_MS = 500
        private const val LONGEST_MS = 1_000
    }
}

package com.adab.arabic.audio

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * طيف الصوت الذي يُشغَّل الآن، محسوبًا من الصوت نفسه بعد فك ترميزه
 * (لا يحتاج إذن الميكروفون). الواجهة ترسم منه الأعمدة وتوهّج الغلاف.
 */
object AudioSpectrum {
    const val BANDS = 32

    class Frame(val bands: FloatArray, val level: Float, val timeMs: Long)

    private val _frame = MutableStateFlow(Frame(FloatArray(BANDS), 0f, 0L))
    val frame: StateFlow<Frame> = _frame.asStateFlow()

    internal fun publish(bands: FloatArray, level: Float) {
        _frame.value = Frame(bands, level, SystemClock.elapsedRealtime())
    }

    internal fun silence() = publish(FloatArray(BANDS), 0f)
}

/** يستقبل نسخة من PCM الذي يذهب إلى السماعة ويحلّله بـ FFT. */
@OptIn(UnstableApi::class)
class SpectrumSink : TeeAudioProcessor.AudioBufferSink {
    private val n = 1024
    private val window = FloatArray(n) { (0.5 - 0.5 * cos(2 * PI * it / (n - 1))).toFloat() }
    private val samples = FloatArray(n)
    private var filled = 0
    private var sampleRate = 44100
    private var channels = 2
    private var pcm16 = true
    private val re = FloatArray(n)
    private val im = FloatArray(n)
    private val smooth = FloatArray(AudioSpectrum.BANDS)
    // حدود الأعمدة على مقياس لوغاريتمي من 60Hz إلى 8kHz (نطاق الكلام والإلقاء)
    private var edges = IntArray(AudioSpectrum.BANDS + 1)

    override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
        sampleRate = sampleRateHz
        channels = channelCount.coerceAtLeast(1)
        pcm16 = encoding == C.ENCODING_PCM_16BIT
        filled = 0
        val binHz = sampleRate.toDouble() / n
        edges = IntArray(AudioSpectrum.BANDS + 1) { i ->
            val f = 60.0 * (8000.0 / 60.0).pow(i.toDouble() / AudioSpectrum.BANDS)
            (f / binHz).toInt().coerceIn(1, n / 2 - 1)
        }
        for (i in 1 until edges.size) if (edges[i] <= edges[i - 1]) edges[i] = (edges[i - 1] + 1).coerceAtMost(n / 2)
    }

    override fun handleBuffer(buffer: ByteBuffer) {
        if (!pcm16) return
        val b = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        val frameBytes = 2 * channels
        while (b.remaining() >= frameBytes) {
            var sum = 0f
            for (ch in 0 until channels) sum += b.short / 32768f
            samples[filled++] = sum / channels
            if (filled == n) {
                // كل 1024 عيّنة (نحو 23 ملّي ثانية عند 44.1kHz) تُحلَّل مرة: قرابة 40 إطارًا في الثانية،
                // محسوبة من الصوت نفسه لا من ساعة النظام
                filled = 0
                analyze()
            }
        }
    }

    private fun analyze() {
        var rms = 0f
        for (i in 0 until n) {
            val s = samples[i]
            rms += s * s
            re[i] = s * window[i]
            im[i] = 0f
        }
        fft(re, im)
        val bands = FloatArray(AudioSpectrum.BANDS)
        for (bnd in 0 until AudioSpectrum.BANDS) {
            var peak = 0f
            for (k in edges[bnd] until edges[bnd + 1].coerceAtLeast(edges[bnd] + 1)) {
                val mag = sqrt(re[k] * re[k] + im[k] * im[k])
                if (mag > peak) peak = mag
            }
            // تحويل إلى ديسيبل ثم إلى 0..1
            val db = 20f * log10(peak / (n / 4f) + 1e-6f)
            val v = ((db + 60f) / 60f).coerceIn(0f, 1f)
            // صعود سريع وهبوط هادئ كي لا ترتجف الأعمدة
            smooth[bnd] = if (v > smooth[bnd]) v else smooth[bnd] * 0.82f + v * 0.18f
            bands[bnd] = smooth[bnd]
        }
        val level = (sqrt(rms / n) * 4f).coerceIn(0f, 1f)
        AudioSpectrum.publish(bands, level)
    }

    private fun fft(x: FloatArray, y: FloatArray) {
        val size = x.size
        var j = 0
        for (i in 1 until size) {
            var bit = size shr 1
            while (j and bit != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) {
                var t = x[i]; x[i] = x[j]; x[j] = t
                t = y[i]; y[i] = y[j]; y[j] = t
            }
        }
        var len = 2
        while (len <= size) {
            val ang = -2 * PI / len
            val wr = cos(ang).toFloat(); val wi = sin(ang).toFloat()
            var i = 0
            while (i < size) {
                var cr = 1f; var ci = 0f
                for (k in 0 until len / 2) {
                    val ur = x[i + k]; val ui = y[i + k]
                    val vr = x[i + k + len / 2] * cr - y[i + k + len / 2] * ci
                    val vi = x[i + k + len / 2] * ci + y[i + k + len / 2] * cr
                    x[i + k] = ur + vr; y[i + k] = ui + vi
                    x[i + k + len / 2] = ur - vr; y[i + k + len / 2] = ui - vi
                    val ncr = cr * wr - ci * wi
                    ci = cr * wi + ci * wr; cr = ncr
                }
                i += len
            }
            len = len shl 1
        }
    }

}

/** إعدادات المشغّل التي ليست ضمن واجهة Player القياسية (التطبيق والخدمة في عملية واحدة). */
object PlayerExtras {
    val skipSilence = MutableStateFlow(false)
    /** وقت الإيقاف بمؤقت النوم (elapsedRealtime)، أو 0 إن لم يُضبط. */
    val sleepAt = MutableStateFlow(0L)
}

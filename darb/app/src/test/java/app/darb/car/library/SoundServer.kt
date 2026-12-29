package app.darb.car.library

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.sin

/**
 * A reciters' site of its own for the tests: each surah is a plain tone, a little higher than the one
 * before it, so what the car hears tells which it is.
 */
class SoundServer(private val seconds: Int = 40) : AutoCloseable {
    /** What each address answers instead of its sound. */
    val answers = HashMap<Int, Int>()
    val asked = CopyOnWriteArrayList<String>()
    /** Answers nothing at all: a road without a network. */
    @Volatile var silent = false
    /** Gives this many seconds of a sound, and the rest only once this is null again. */
    @Volatile var holdAfter: Int? = null

    private val pool = Executors.newCachedThreadPool()
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
        executor = pool
        createContext("/") { answer(it) }
        start()
    }
    val url = "http://127.0.0.1:${server.address.port}/"

    private fun answer(call: HttpExchange) {
        val path = call.requestURI.path
        asked += path
        val surah = path.substringAfterLast('/').substringBefore('.').toIntOrNull() ?: 0
        if (silent) { call.close(); return }
        answers[surah]?.let { call.sendResponseHeaders(it, -1); call.close(); return }
        val sound = wav(tone(surah))
        val from = call.requestHeaders.getFirst("Range")?.substringAfter("bytes=")?.substringBefore('-')?.toIntOrNull() ?: 0
        call.responseHeaders.add("Accept-Ranges", "bytes")
        call.responseHeaders.add("Content-Type", "audio/mpeg")
        if (from > 0) call.responseHeaders.add("Content-Range", "bytes $from-${sound.size - 1}/${sound.size}")
        runCatching {
            call.sendResponseHeaders(if (from > 0) 206 else 200, (sound.size - from).toLong())
            call.responseBody.use { body ->
                val first = holdAfter?.let { minOf(it * RATE * 2, sound.size - from) } ?: (sound.size - from)
                body.write(sound, from, first)
                body.flush()
                while (holdAfter != null) Thread.sleep(20)
                body.write(sound, from + first, sound.size - from - first)
            }
        }
        call.close()
    }

    private fun wav(hz: Int): ByteArray {
        val frames = RATE * seconds
        val pcm = ByteBuffer.allocate(frames * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until frames) pcm.putShort((sin(2 * PI * hz * i / RATE) * 12_000).toInt().toShort())
        val out = ByteArrayOutputStream()
        val head = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        head.put("RIFF".toByteArray()).putInt(36 + frames * 2).put("WAVEfmt ".toByteArray()).putInt(16).putShort(1).putShort(1)
            .putInt(RATE).putInt(RATE * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(frames * 2)
        out.write(head.array())
        out.write(pcm.array())
        return out.toByteArray()
    }

    override fun close() {
        server.stop(0)
        pool.shutdownNow()
    }

    companion object {
        const val RATE = 22_050

        /** The tone that stands for [surah]. */
        fun tone(surah: Int) = 300 + surah * 20
    }
}

package app.darb.car.update

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import kotlin.random.Random

/** A place of its own for the tests where versions are published. */
internal class Shelf : AutoCloseable {
    val file = Random(7).nextBytes(400_000)
    /** What it says of the newest version; null: the page isn't there. */
    @Volatile var word: String? = null
    /** The line is cut after so many bytes of the file. */
    @Volatile var cutAfter: Int? = null
    /** Holds the rest of the file back once this many bytes are out, until it's more, or null. */
    @Volatile var holdAfter: Int? = null
    /** Whether it gives a part of a file. */
    @Volatile var parts = true
    /** Every request: its path, and the part that was wanted. */
    val asked = CopyOnWriteArrayList<String>()

    private val pool = Executors.newCachedThreadPool()
    private val server = HttpServer.create(InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0).apply {
        executor = pool
        createContext("/") { runCatching { answer(it) }; it.close() }
        start()
    }
    val url = "http://127.0.0.1:${server.address.port}"

    private fun answer(call: HttpExchange) {
        val range = call.requestHeaders.getFirst("Range")
        asked += listOfNotNull(call.requestURI.path, range).joinToString(" ")
        if (call.requestURI.path != "/darb.apk") {
            val said = word?.toByteArray() ?: return call.sendResponseHeaders(404, -1)
            call.sendResponseHeaders(200, said.size.toLong())
            call.responseBody.write(said)
            return
        }
        val from = range?.takeIf { parts }?.substringAfter("bytes=")?.substringBefore('-')?.toInt() ?: 0
        if (from >= file.size) return call.sendResponseHeaders(416, -1)
        call.sendResponseHeaders(if (from > 0) 206 else 200, (file.size - from).toLong())
        var out = 0
        while (from + out < file.size) {
            val upTo = minOf(cutAfter ?: holdAfter ?: file.size, file.size - from)
            if (upTo > out) { call.responseBody.write(file, from + out, upTo - out); call.responseBody.flush(); out = upTo }
            if (cutAfter != null) return
            Thread.sleep(5)
        }
        call.responseBody.close()
    }

    override fun close() {
        holdAfter = null
        server.stop(0)
        pool.shutdownNow()
    }
}

package app.darb.car.library

import android.util.Log
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL

/** Reads the library's lists from the web, and only when they've changed since. */
internal object Web {
    /** What this app calls itself to the sites it reads: nothing about the phone or who has it. */
    const val NAME = "Duroob/0.1 (Android)"
    private const val TAG = "DarbWeb"
    private const val CONNECT_MS = 15_000
    private const val READ_MS = 20_000
    private const val MOST_BYTES = 24L * 1024 * 1024

    /** Opens a connection to an address; the tests answer for the sites themselves. */
    @Volatile var open: (URL) -> HttpURLConnection = { it.openConnection() as HttpURLConnection }

    /** The marks a site puts on a version of a list: sent back, they ask for it only if it's another by now. */
    data class Version(val etag: String?, val modified: String?)

    sealed interface Answer<out T> {
        class New<T>(val value: T, val version: Version) : Answer<T>
        data object Unchanged : Answer<Nothing>
        data object Failed : Answer<Nothing>
    }

    /** Reads [url] (https only) with [read]; whatever goes wrong is [Answer.Failed]. Blocking. */
    fun <T : Any> get(url: String, since: Version? = null, read: (InputStream) -> T?): Answer<T> {
        if (!url.startsWith("https://")) return Answer.Failed
        var connection: HttpURLConnection? = null
        return try {
            connection = open(URL(url))
            connection.connectTimeout = CONNECT_MS
            connection.readTimeout = READ_MS
            connection.setRequestProperty("User-Agent", NAME)
            since?.etag?.let { connection.setRequestProperty("If-None-Match", it) }
            since?.modified?.let { connection.setRequestProperty("If-Modified-Since", it) }
            when (connection.responseCode) {
                HttpURLConnection.HTTP_OK -> {
                    val version = Version(connection.getHeaderField("ETag"), connection.getHeaderField("Last-Modified"))
                    connection.inputStream.use { read(Limited(it)) }?.let { Answer.New(it, version) } ?: Answer.Failed
                }
                HttpURLConnection.HTTP_NOT_MODIFIED -> Answer.Unchanged
                else -> Answer.Failed
            }
        } catch (e: Exception) {
            // No network, a site in trouble, or an answer that isn't what it should be: what's here stays.
            Log.i(TAG, "${URL(url).host}: ${e.javaClass.simpleName}")
            Answer.Failed
        } finally {
            connection?.disconnect()
        }
    }

    /** Stops an answer that never ends. */
    private class Limited(input: InputStream) : FilterInputStream(input) {
        private var left = MOST_BYTES
        private fun took(n: Int): Int { if (n > 0) left -= n; if (left < 0) throw IOException("too long"); return n }
        override fun read(): Int = super.read().also { if (it >= 0) took(1) }
        override fun read(b: ByteArray, off: Int, len: Int): Int = took(super.read(b, off, len))
    }
}

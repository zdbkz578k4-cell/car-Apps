package app.darb.car.library

import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/** [Places] in a file, written off the main thread: only the newest version, when several wait. */
internal class PlacesFile(private val file: File) : Places.Store {
    private val writer = Executors.newSingleThreadExecutor()
    private val latest = AtomicReference<String>()

    override fun read(): String? = runCatching { file.takeIf(File::exists)?.readText() }.getOrNull()

    override fun write(text: String) {
        if (latest.getAndSet(text) == null) runCatching {
            writer.execute { latest.getAndSet(null)?.let { newest -> runCatching { file.replaceWith(newest) }.getOrNull() } }
        }.getOrNull()
    }

    /** Waits for what was last written, a second at most: the app may be gone right after this. */
    fun flush() {
        runCatching { writer.submit { }.get(1, TimeUnit.SECONDS) }
    }

    /** As [flush], and no more is written. */
    fun close() {
        writer.shutdown()
        writer.awaitTermination(1, TimeUnit.SECONDS)
    }
}

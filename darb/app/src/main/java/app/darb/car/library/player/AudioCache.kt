package app.darb.car.library.player

import android.annotation.SuppressLint
import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

/** What was heard lately, kept in the app's cache: a surah heard again, or a place gone back to, needs no network. */
@OptIn(UnstableApi::class)
internal object AudioCache {
    /** As the phone counts them: "300 MB" is what its page says. */
    private const val MOST_BYTES = 300L * 1000 * 1000

    // The application's context, which lives as long as this does.
    @SuppressLint("StaticFieldLeak")
    @Volatile private var cache: SimpleCache? = null

    /** One for the app: its folder can't be opened twice. */
    fun of(context: Context): SimpleCache = cache ?: synchronized(this) {
        cache ?: context.applicationContext.let { app ->
            SimpleCache(File(app.cacheDir, "library"), LeastRecentlyUsedCacheEvictor(MOST_BYTES), StandaloneDatabaseProvider(app)).also { cache = it }
        }
    }

    /** Bytes kept now. Reads the disk the first time. */
    fun size(context: Context): Long = of(context).cacheSpace

    /** Forgets all of it but what is playing right now, which goes later. */
    fun clear(context: Context) {
        val cache = of(context)
        for (key in cache.keys.toList()) runCatching { cache.removeResource(key) }.getOrNull()
    }
}

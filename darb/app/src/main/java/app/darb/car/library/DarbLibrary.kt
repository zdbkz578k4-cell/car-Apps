package app.darb.car.library

import android.content.Context
import android.util.Log
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.withContext

/**
 * Darb's library, one for the whole app: the service that plays it and the car's home screen, which
 * is there whatever app plays, read the same lists, places and choices.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class DarbLibrary private constructor(private val app: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val placesFile = PlacesFile(File(app.filesDir, "darb/places"))
    private val keptFile = PlacesFile(File(app.filesDir, "darb/kept"))

    val places = Places(placesFile)
    val kept = Kept(keptFile)
    val content = Content(app, places, scope).apply { start() }

    /** The id of the track that plays or is paused; null until something of the library was chosen. */
    val playing = MutableStateFlow<String?>(null)

    /** Counts up when something was heard, or kept at hand. */
    private val touched = MutableStateFlow(0)
    private val hearts = MutableStateFlow(0)

    /** Counts up when what's kept at hand changed: the player's heart is drawn anew. */
    val keptChanges: StateFlow<Int> = hearts

    /** What the home screen shows; null until the lists are read. */
    val home: StateFlow<HomeShelf?> = combine(content.now.filterNotNull(), playing, touched) { library, playing, _ -> library to playing }
        .mapLatest { (library, playing) -> withContext(Dispatchers.Default) { runCatching { HomeShelf.of(library, places, kept, playing) }.onFailure { Log.w("DarbLibrary", "no home shelf", it) }.getOrNull() } }
        .stateIn(scope, SharingStarted.WhileSubscribed(5_000), null)

    /** Something was heard on, or to its end. */
    fun heard() { touched.value++ }

    /** The heart: keeps [id] at hand, or lets go of it (see [Kept.of] for a track's). */
    fun toggleKept(id: String) {
        kept.toggle(id)
        hearts.value++
        touched.value++
    }

    /** Writes what waits to be written: the app may be gone right after this. */
    fun flush() {
        placesFile.flush()
        keptFile.flush()
    }

    companion object {
        private var one: DarbLibrary? = null

        /** The app's one library. On the main thread. */
        fun of(context: Context): DarbLibrary {
            val app = context.applicationContext ?: context
            return one?.takeIf { it.app === app } ?: DarbLibrary(app).also { one = it }
        }
    }
}

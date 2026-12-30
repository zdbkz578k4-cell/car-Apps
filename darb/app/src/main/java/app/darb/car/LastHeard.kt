package app.darb.car

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import net.prototux.aare.DiagLog
import net.prototux.aare.media.MediaHub

/**
 * Going on with what was heard last. The player's sign and its button are on the home screen from the
 * start of a drive, before any media app is connected: a play pressed then would be lost.
 */
internal class LastHeard(private val media: MediaHub, private val scope: CoroutineScope, private val waitMs: Long = WAIT_MS) {
    private var job: Job? = null
    private var plays = false

    /** Connects the media app [pkg], so that the sign shows what was on in it; with [play], goes on with that. */
    fun takeUp(pkg: String, play: Boolean) = connect(pkg, if (play) ({ if (media.playback.value?.playWanted != true) media.playPause() }) else null)

    /** Plays [id] of the library of the media app [pkg], chosen on the home screen. */
    fun play(pkg: String, id: String) = connect(pkg) { media.play(id) }

    /** Connects the media app [pkg], and does [then] once its player is there. */
    private fun connect(pkg: String, then: (() -> Unit)?) {
        job?.cancel()
        plays = then != null
        job = scope.launch {
            // The phone's media apps are still being looked for when the car joins, however long that takes.
            val app = media.apps.first { it.isNotEmpty() }.firstOrNull { it.packageName == pkg } ?: return@launch
            media.select(app)
            if (then == null) return@launch
            if (!media.awaitConnection(waitMs)) {
                val line = "${app.label} wasn't ready, not playing (waited up to ${waitMs / 1_000} s)"
                Log.w("AareRuntime", line)
                DiagLog.add(line)
            } else then()
        }
    }

    /** The play button, on the screen or the wheel. With nothing on it yet, the app [pkg] goes on with what it was at. */
    fun playPause(pkg: String?) = when {
        media.playback.value != null || pkg == null -> media.playPause()
        // Pressed again while the first press is on its way.
        plays && job?.isActive == true -> Unit
        else -> takeUp(pkg, play = true)
    }

    private companion object { const val WAIT_MS = 30_000L }
}

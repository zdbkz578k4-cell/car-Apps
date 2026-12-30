package app.darb.car.library

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSession.ControllerInfo
import androidx.media3.session.MediaSession.MediaItemsWithStartPosition
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import app.darb.car.DarbPrefs
import app.darb.car.library.player.LibraryPlayer
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.google.common.util.concurrent.SettableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.prototux.aare.R
import net.prototux.aare.ui.MainActivity

/**
 * Darb's library as any car screen sees it: the Quran, podcasts, literature and the radio, four tabs
 * of one media app. Darb's own screen connects to it as it does to every other media app; the
 * phone's player and Android Auto can too.
 */
@OptIn(UnstableApi::class)
class DarbLibraryService : MediaLibraryService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var library: DarbLibrary
    private val places: Places get() = library.places
    private val content: Content get() = library.content
    private lateinit var items: MediaItems
    private lateinit var player: LibraryPlayer
    private lateinit var session: MediaLibrarySession

    override fun onCreate() {
        super.onCreate()
        library = DarbLibrary.of(this)
        items = MediaItems(this)
        player = LibraryPlayer(this, places, DarbPrefs.of(this), scope, said)
        session = MediaLibrarySession.Builder(this, player.player, callback)
            .setSessionActivity(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT))
            .build()
        setMediaNotificationProvider(DefaultMediaNotificationProvider(this).apply { setSmallIcon(R.drawable.ic_notification) })
        scope.launch { content.changes.collect(::changed) }
        // The heart shows what's kept, wherever it was kept from.
        scope.launch { library.keptChanges.drop(1).collect { session.setMediaButtonPreferences(buttons()) } }
        scope.launch { takeUp() }
    }

    override fun onGetSession(controllerInfo: ControllerInfo): MediaLibrarySession = session

    override fun onDestroy() {
        player.release()
        session.release()
        library.flush()
        scope.cancel()
        super.onDestroy()
    }

    /** What was on last is there again, paused, for "play" to go on with. */
    private suspend fun takeUp() {
        val library = content.library()
        val queue = places.last()?.let(library::queue) ?: return
        if (player.player.mediaItemCount > 0) return
        player.player.setMediaItems(queue.tracks.map(items::item), queue.at, places.start(queue.track.id))
    }

    /** The list [id] isn't what it was: whoever shows it reads it again. */
    private fun changed(id: String) = session.notifyChildrenChanged(id, Int.MAX_VALUE, null)

    /** The lists opened last, any of which may be on a screen now. */
    private val lists = object : LinkedHashMap<String, Unit>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Unit>?) = size > 8
    }

    private val said = object : LibraryPlayer.Events {
        override fun notice(message: String) = session.sendError(SessionError(SessionError.ERROR_IO, message))
        override fun buttonsChanged() {
            library.playing.value = player.id
            session.setMediaButtonPreferences(buttons())
        }
        override fun placeChanged(id: String) {
            library.heard()
            val section = Section.ofMediaId(id)
            lists.keys.filter { Section.ofMediaId(it) == section }.forEach(::changed)
        }
    }

    // ------------------------------------------------------------------ buttons

    /** What stands beside play and next: for a talk, a little back, a little on and its pace; for the Quran, saying a surah again; and the heart. */
    private fun buttons(): List<CommandButton> = sectionButtons() + listOfNotNull(player.id?.let(Kept::of)?.let { id ->
        val kept = id in library.kept
        CommandButton.Builder(if (kept) CommandButton.ICON_HEART_FILLED else CommandButton.ICON_HEART_UNFILLED).setSessionCommand(KEEP)
            .setDisplayName(getString(if (kept) R.string.darb_lib_let_go else R.string.darb_lib_keep)).setSlots(CommandButton.SLOT_OVERFLOW).build()
    })

    private fun sectionButtons(): List<CommandButton> = when (player.section) {
        Section.PODCAST, Section.ADAB -> listOf(
            CommandButton.Builder(CommandButton.ICON_SKIP_BACK_15).setPlayerCommand(Player.COMMAND_SEEK_BACK)
                .setDisplayName(getString(R.string.darb_lib_back)).setSlots(CommandButton.SLOT_BACK_SECONDARY, CommandButton.SLOT_OVERFLOW).build(),
            CommandButton.Builder(CommandButton.ICON_SKIP_FORWARD_30).setPlayerCommand(Player.COMMAND_SEEK_FORWARD)
                .setDisplayName(getString(R.string.darb_lib_forward)).setSlots(CommandButton.SLOT_FORWARD_SECONDARY, CommandButton.SLOT_OVERFLOW).build(),
            CommandButton.Builder(when (DarbPrefs.of(this).speed) {
                1.2f -> CommandButton.ICON_PLAYBACK_SPEED_1_2
                1.5f -> CommandButton.ICON_PLAYBACK_SPEED_1_5
                else -> CommandButton.ICON_PLAYBACK_SPEED_1_0
            }).setSessionCommand(SPEED).setDisplayName(getString(R.string.darb_lib_speed)).setSlots(CommandButton.SLOT_OVERFLOW).build(),
        )
        Section.QURAN -> listOf(
            CommandButton.Builder(if (player.repeats) CommandButton.ICON_REPEAT_ONE else CommandButton.ICON_REPEAT_OFF).setSessionCommand(REPEAT)
                .setDisplayName(getString(if (player.repeats) R.string.darb_lib_repeat_off else R.string.darb_lib_repeat)).setSlots(CommandButton.SLOT_OVERFLOW).build(),
        )
        else -> emptyList()
    }

    // ------------------------------------------------------------------ what the screens ask

    private val callback = object : MediaLibrarySession.Callback {
        /** The latest searches' results, for the screens that ask for them page by page. */
        private val found = object : LinkedHashMap<String, List<MediaItem>>(8, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<MediaItem>>?) = size > 4
        }

        override fun onConnect(session: MediaSession, controller: ControllerInfo): MediaSession.ConnectionResult =
            MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon().add(SPEED).add(REPEAT).add(KEEP).build())
                .setMediaButtonPreferences(buttons()).build()

        override fun onCustomCommand(session: MediaSession, controller: ControllerInfo, customCommand: SessionCommand, args: Bundle): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                SPEED.customAction -> player.nextSpeed()
                REPEAT.customAction -> player.repeat(!player.repeats)
                KEEP.customAction -> player.id?.let { library.toggleKept(Kept.of(it)) }
                else -> return Futures.immediateFuture(SessionResult(SessionError.ERROR_NOT_SUPPORTED))
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }

        override fun onGetLibraryRoot(session: MediaLibrarySession, browser: ControllerInfo, params: LibraryParams?): ListenableFuture<LibraryResult<MediaItem>> {
            val root = items.root()
            return Futures.immediateFuture(LibraryResult.ofItem(root, LibraryParams.Builder().setExtras(root.mediaMetadata.extras ?: Bundle()).build()))
        }

        override fun onGetItem(session: MediaLibrarySession, browser: ControllerInfo, mediaId: String): ListenableFuture<LibraryResult<MediaItem>> = answer {
            val item = if (mediaId == Library.ROOT) items.root() else content.library().let { library ->
                library.entry(mediaId)?.let { if (Section.byId(mediaId) != null) items.tab(it) else items.item(it) } ?: library.queue(mediaId)?.let { items.item(it.track) }
            }
            if (item == null) LibraryResult.ofError(SessionError.ERROR_BAD_VALUE) else LibraryResult.ofItem(item, null)
        }

        override fun onGetChildren(session: MediaLibrarySession, browser: ControllerInfo, parentId: String, page: Int, pageSize: Int,
            params: LibraryParams?): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = answer {
            val library = content.library()
            val list = if (parentId == Library.ROOT) library.tabs().map(items::tab) else withContext(Dispatchers.Default) { library.list(parentId)?.let { page(it, page, pageSize) }?.map(items::item) }
            if (page == 0) {
                lists[parentId] = Unit
                content.opened(parentId)
            }
            if (list == null) LibraryResult.ofError(SessionError.ERROR_BAD_VALUE) else LibraryResult.ofItemList(list, params)
        }

        override fun onSearch(session: MediaLibrarySession, browser: ControllerInfo, query: String, params: LibraryParams?): ListenableFuture<LibraryResult<Void>> = answer {
            val results = search(query)
            session.notifySearchResultChanged(browser, query, results.size, params)
            LibraryResult.ofVoid(params)
        }

        override fun onGetSearchResult(session: MediaLibrarySession, browser: ControllerInfo, query: String, page: Int, pageSize: Int,
            params: LibraryParams?): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = answer {
            LibraryResult.ofItemList(page(found[query] ?: search(query), page, pageSize), params)
        }

        private suspend fun search(query: String): List<MediaItem> {
            val library = content.library()
            return withContext(Dispatchers.Default) { library.search(query).map(items::item) }.also { found[query] = it }
        }

        /** Choosing one track plays its whole list from it; words said to an assistant play what they name. */
        override fun onSetMediaItems(mediaSession: MediaSession, controller: ControllerInfo, mediaItems: List<MediaItem>, startIndex: Int,
            startPositionMs: Long): ListenableFuture<MediaItemsWithStartPosition> = answer {
            val library = content.library()
            val chosen = mediaItems.getOrNull(startIndex.coerceAtLeast(0)) ?: throw UnsupportedOperationException("nothing chosen")
            val queue = withContext(Dispatchers.Default) { queue(library, chosen) }
            if (queue == null) {
                mediaSession.sendError(controller, SessionError(SessionError.ERROR_BAD_VALUE, getString(R.string.darb_lib_not_found)))
                throw UnsupportedOperationException("not in the library")
            }
            val start = startPositionMs.takeIf { it != C.TIME_UNSET && it > 0 } ?: places.start(queue.track.id)
            MediaItemsWithStartPosition(queue.tracks.map(items::item), queue.at, start)
        }

        private fun queue(library: Library, chosen: MediaItem): Queue? {
            library.queue(chosen.mediaId)?.let { return it }
            // A show goes on with the part that was left last, if one was.
            library.entry(chosen.mediaId)?.let { entry ->
                return places.recent(entry.id + "/").firstNotNullOfOrNull(library::queue) ?: library.plays(entry)?.let(library::queue)
            }
            val said = MediaItems.spoken(chosen) ?: return null
            val best = if (said.isBlank()) places.last() else library.search(said).firstNotNullOfOrNull(library::plays)
            return best?.let(library::queue)
        }

        override fun onAddMediaItems(mediaSession: MediaSession, controller: ControllerInfo, mediaItems: List<MediaItem>): ListenableFuture<List<MediaItem>> = answer {
            val library = content.library()
            mediaItems.mapNotNull { library.queue(it.mediaId)?.let { queue -> items.item(queue.track) } }
        }

        /** "Play" with nothing chosen: what was on last, or the Quran from its beginning. */
        override fun onPlaybackResumption(mediaSession: MediaSession, controller: ControllerInfo, isForPlayback: Boolean): ListenableFuture<MediaItemsWithStartPosition> = answer {
            val library = content.library()
            val queue = places.last()?.let(library::queue) ?: library.search(getString(R.string.darb_kind_quran)).firstNotNullOfOrNull(library::plays)?.let(library::queue)
                ?: throw UnsupportedOperationException("nothing to go on with")
            MediaItemsWithStartPosition(queue.tracks.map(items::item), queue.at, places.start(queue.track.id))
        }
    }

    private fun <T> answer(block: suspend () -> T): ListenableFuture<T> {
        val future = SettableFuture.create<T>()
        val job = scope.launch {
            try { future.set(block()) } catch (e: Exception) { future.setException(e) }
        }
        future.addListener({ if (future.isCancelled) job.cancel() }, MoreExecutors.directExecutor())
        return future
    }

    private companion object {
        val SPEED = SessionCommand("app.darb.car.SPEED", Bundle.EMPTY)
        val REPEAT = SessionCommand("app.darb.car.REPEAT", Bundle.EMPTY)
        val KEEP = SessionCommand("app.darb.car.KEEP", Bundle.EMPTY)

        fun <T> page(list: List<T>, page: Int, size: Int): List<T> {
            val from = page.toLong() * size
            return if (from >= list.size) emptyList() else list.subList(from.toInt(), minOf(list.size.toLong(), from + size).toInt())
        }
    }
}

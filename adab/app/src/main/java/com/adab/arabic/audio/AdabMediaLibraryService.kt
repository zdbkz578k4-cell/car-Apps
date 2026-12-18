package com.adab.arabic.audio

import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.annotation.DrawableRes
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionError
import androidx.media3.session.SessionResult
import com.adab.arabic.R
import com.adab.arabic.data.AudioItem
import com.adab.arabic.data.CatalogRepository
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.Executors

@OptIn(UnstableApi::class)
class AdabMediaLibraryService : MediaLibraryService() {

    private var mediaLibrarySession: MediaLibrarySession? = null
    private lateinit var player: ExoPlayer
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var periodicSaveJob: Job? = null

    private var activeTrackId: String? = null
    private var activeTrackPosMs: Long = 0L
    private var lastRestoredMediaId: String? = null
    private var sleepJob: Job? = null

    private fun setSleep(minutes: Int) {
        sleepJob?.cancel()
        sleepJob = null
        player.pauseAtEndOfMediaItems = minutes == 0
        if (minutes > 0) {
            sleepJob = serviceScope.launch {
                delay(minutes * 60_000L)
                player.pause()
            }
        }
    }

    /** طلبات Android Auto تُجهَّز في خيط خلفي حتى لا تتجمد الواجهة أو يتأخر الرد على السيارة. */
    private val libraryExecutor = Executors.newSingleThreadExecutor { r -> Thread(r, "adab-library").apply { isDaemon = true } }
    private val mainHandler = Handler(Looper.getMainLooper())

    companion object {
        const val ROOT_ID = "adab_root"
        const val TAB_PODCASTS = "tab_podcasts"
        const val TAB_HERITAGE = "tab_heritage"
        const val TAB_HISTORY = "tab_history"
        const val TAB_DOWNLOADED = "tab_downloaded"
        /** مؤقت النوم: arg "minutes" (> 0 دقائق، 0 = نهاية الحلقة الحالية، -1 = إلغاء). */
        const val CMD_SLEEP = "adab.sleep"
        const val ARG_MINUTES = "minutes"
        private const val CONTENT_STYLE_SUPPORTED = "android.media.browse.CONTENT_STYLE_SUPPORTED"
    }

    private fun saveTrackPosition(trackId: String?, posMs: Long, forceZero: Boolean = false) {
        if (trackId.isNullOrBlank()) return
        if (!forceZero && posMs < 2_000L) return
        CatalogRepository.savePosition(this, "audio_$trackId", posMs.coerceAtLeast(0L))
        CatalogRepository.saveLastAudioId(this, trackId)
    }

    private fun startPeriodicPositionSaver() {
        if (periodicSaveJob?.isActive == true) return
        periodicSaveJob = serviceScope.launch {
            while (isActive) {
                delay(5_000L)
                if (player.isPlaying) {
                    val id = player.currentMediaItem?.mediaId
                    val pos = player.currentPosition
                    if (!id.isNullOrBlank() && pos >= 2_000L) {
                        activeTrackId = id
                        activeTrackPosMs = pos
                        saveTrackPosition(id, pos)
                    }
                }
            }
        }
    }

    private fun stopPeriodicPositionSaver() {
        periodicSaveJob?.cancel()
        periodicSaveJob = null
    }

    override fun onCreate() {
        super.onCreate()
        player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()

        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val previousId = activeTrackId
                val previousPos = activeTrackPosMs
                if (previousId != null && previousId != mediaItem?.mediaId) {
                    if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                        // انتهت الحلقة السابقة حتى آخرها
                        CatalogRepository.markHeard(this@AdabMediaLibraryService, previousId)
                    } else if (previousPos >= 2_000L) {
                        saveTrackPosition(previousId, previousPos)
                    }
                }

                val newId = mediaItem?.mediaId
                activeTrackId = newId
                activeTrackPosMs = 0L
                if (newId.isNullOrBlank()) return

                CatalogRepository.saveLastAudioId(this@AdabMediaLibraryService, newId)
                if (newId != lastRestoredMediaId) {
                    val saved = CatalogRepository.getPosition(this@AdabMediaLibraryService, "audio_$newId")
                    if (saved > 3_000L && player.currentPosition < 2_000L) {
                        player.seekTo(saved)
                        activeTrackPosMs = saved
                    }
                    lastRestoredMediaId = newId
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    startPeriodicPositionSaver()
                } else {
                    stopPeriodicPositionSaver()
                    val id = player.currentMediaItem?.mediaId ?: activeTrackId
                    val pos = player.currentPosition
                    if (pos >= 2_000L) {
                        activeTrackPosMs = pos
                        saveTrackPosition(id, pos)
                    }
                }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
                    // توقف مؤقت النوم عند نهاية الحلقة: تُحسب مسموعة ويُستأنف من الحلقة التالية
                    player.pauseAtEndOfMediaItems = false
                    val id = player.currentMediaItem?.mediaId
                    if (!id.isNullOrBlank()) CatalogRepository.markHeard(this@AdabMediaLibraryService, id)
                    activeTrackPosMs = 0L
                    if (player.hasNextMediaItem()) player.seekToNextMediaItem()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                val id = player.currentMediaItem?.mediaId ?: activeTrackId
                when (playbackState) {
                    Player.STATE_ENDED -> {
                        stopPeriodicPositionSaver()
                        activeTrackPosMs = 0L
                        saveTrackPosition(id, 0L, forceZero = true)
                        if (!id.isNullOrBlank()) CatalogRepository.markHeard(this@AdabMediaLibraryService, id)
                    }
                    Player.STATE_READY -> {
                        if (!id.isNullOrBlank() && id != lastRestoredMediaId) {
                            val saved = CatalogRepository.getPosition(this@AdabMediaLibraryService, "audio_$id")
                            val dur = player.duration
                            if (saved > 3_000L && (dur <= 0L || saved < dur - 5_000L) && player.currentPosition < 2_000L) {
                                player.seekTo(saved)
                                activeTrackPosMs = saved
                            }
                            lastRestoredMediaId = id
                        }
                    }
                }
            }
        })

        mediaLibrarySession = MediaLibrarySession.Builder(this, player, LibraryCallback()).build()
        // تجهيز المكتبة مسبقًا حتى يكون أول تصفح في السيارة فوريًا
        libraryExecutor.execute { runCatching { CatalogRepository.loadIndexedCatalogSync(this) } }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        mediaLibrarySession

    override fun onDestroy() {
        stopPeriodicPositionSaver()
        sleepJob?.cancel()
        val id = player.currentMediaItem?.mediaId ?: activeTrackId
        val pos = player.currentPosition.coerceAtLeast(activeTrackPosMs)
        saveTrackPosition(id, pos)
        serviceScope.cancel()
        libraryExecutor.shutdown()
        mediaLibrarySession?.run {
            player.release()
            release()
            mediaLibrarySession = null
        }
        super.onDestroy()
    }

    private fun AudioItem.toMediaItem(downloaded: Set<String>? = null): MediaItem {
        val local: File? = if (downloaded == null || id in downloaded) {
            CatalogRepository.findExistingOfflineAudio(this@AdabMediaLibraryService, id)
        } else null
        val uri = if (local != null) Uri.fromFile(local) else Uri.parse(url)
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(author)
                    .setAlbumTitle(seriesTitle)
                    .setArtworkUri(AdabArtworkProvider.uriForSeries(seriesId))
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE)
                    .build()
            )
            .build()
    }

    private fun folderItem(
        id: String,
        title: String,
        subtitle: String,
        @DrawableRes artRes: Int,
        gridStyle: Boolean = true
    ): MediaItem {
        val extras = Bundle().apply {
            putInt(
                MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
                if (gridStyle) MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM
                else MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
            )
            putInt(
                MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
            )
        }
        return MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setSubtitle(subtitle)
                    .setArtworkUri(AdabArtworkProvider.uriForRes(artRes))
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                    .setExtras(extras)
                    .build()
            )
            .build()
    }

    private fun paginate(items: List<MediaItem>, page: Int, pageSize: Int): List<MediaItem> {
        if (pageSize <= 0 || pageSize == Int.MAX_VALUE) return items
        val from = (page * pageSize).coerceAtLeast(0)
        if (from >= items.size) return emptyList()
        val to = (from + pageSize).coerceAtMost(items.size)
        return items.subList(from, to)
    }

    private fun searchAudioItems(query: String): List<AudioItem> {
        val indexed = CatalogRepository.loadIndexedCatalogSync(this)
        val norm = CatalogRepository.normalizeArabic(query.trim())
        if (norm.isEmpty()) return indexed.adabAudios.take(25)
        val words = norm.split(' ').filter { it.isNotBlank() }
        return indexed.raw.audios.filter { a ->
            val key = indexed.audioSearchKey[a.id].orEmpty()
            words.all { key.contains(it) }
        }.take(50)
    }

    private fun searchAudios(query: String): List<MediaItem> {
        val downloaded = CatalogRepository.listOfflineAudioIds(this)
        return searchAudioItems(query).map { it.toMediaItem(downloaded) }
    }

    /** الحلقة المطلوبة وما بعدها من سلسلتها (حتى 50) للانتقال التلقائي. */
    private fun seriesQueueFrom(audio: AudioItem): MutableList<MediaItem> {
        val indexed = CatalogRepository.loadIndexedCatalogSync(this)
        val seriesList = indexed.adabAudioBySeries[audio.seriesId]
            ?: indexed.historyAudioBySeries[audio.seriesId]
            ?: listOf(audio)
        val downloaded = CatalogRepository.listOfflineAudioIds(this)
        val idx = seriesList.indexOfFirst { it.id == audio.id }.coerceAtLeast(0)
        return seriesList.subList(idx, minOf(idx + 50, seriesList.size)).map { it.toMediaItem(downloaded) }.toMutableList()
    }

    private fun <T> onLibraryThread(block: () -> T): ListenableFuture<T> =
        Futures.submit(java.util.concurrent.Callable { block() }, libraryExecutor)

    private inner class LibraryCallback : MediaLibrarySession.Callback {

        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val commands = MediaSession.ConnectionResult.DEFAULT_SESSION_AND_LIBRARY_COMMANDS.buildUpon()
                .add(SessionCommand(CMD_SLEEP, Bundle.EMPTY))
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands)
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction == CMD_SLEEP) {
                setSleep(args.getInt(ARG_MINUTES, -1))
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
            return Futures.immediateFuture(SessionResult(SessionError.ERROR_NOT_SUPPORTED))
        }

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val rootExtras = Bundle().apply {
                putBoolean(CONTENT_STYLE_SUPPORTED, true)
                putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_BROWSABLE,
                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_GRID_ITEM
                )
                putInt(
                    MediaConstants.EXTRAS_KEY_CONTENT_STYLE_PLAYABLE,
                    MediaConstants.EXTRAS_VALUE_CONTENT_STYLE_LIST_ITEM
                )
            }
            val rootParams = LibraryParams.Builder().setExtras(rootExtras).build()
            val root = folderItem(ROOT_ID, "أدب", "السلاسل والبودكاست الأدبية والتاريخية", R.drawable.art_adab_default)
            return Futures.immediateFuture(LibraryResult.ofItem(root, rootParams))
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            return onLibraryThread {
                val indexed = CatalogRepository.loadIndexedCatalogSync(this@AdabMediaLibraryService)
                val found = indexed.audioById[mediaId]?.toMediaItem()
                if (found != null) LibraryResult.ofItem(found, null)
                else LibraryResult.ofError<MediaItem>(SessionError.ERROR_BAD_VALUE)
            }
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = onLibraryThread {
            val indexed = CatalogRepository.loadIndexedCatalogSync(this@AdabMediaLibraryService)
            val downloaded = CatalogRepository.listOfflineAudioIds(this@AdabMediaLibraryService)
            val allItems: List<MediaItem> = when {
                parentId == ROOT_ID -> listOf(
                    folderItem(TAB_PODCASTS, "البودكاست الأدبي", "أسمار، أطلال، بيت القصيد، لسان عربي", R.drawable.art_asmar),
                    folderItem(TAB_HERITAGE, "التراث وقصص العرب", "قول على قول، مقامات الحريري، المعلقات، كليلة ودمنة", R.drawable.art_qawl),
                    folderItem(TAB_HISTORY, "التاريخ", "الأندلس، البداية والنهاية، بودكاست د. العويد", R.drawable.art_history_tab),
                    folderItem(TAB_DOWNLOADED, "المحمّلة", "للاستماع دون إنترنت", R.drawable.art_downloads, gridStyle = false)
                )
                parentId == TAB_PODCASTS -> indexed.podcastSeries.map { (sid, eps) ->
                    folderItem("series:$sid", eps.first().seriesTitle, "${eps.size} حلقة", com.adab.arabic.ui.SeriesArtwork.resForSeries(sid))
                }
                parentId == TAB_HERITAGE -> indexed.heritageSeries.map { (sid, eps) ->
                    folderItem("series:$sid", eps.first().seriesTitle, "${eps.size} حلقة", com.adab.arabic.ui.SeriesArtwork.resForSeries(sid))
                }
                parentId == TAB_HISTORY -> indexed.historySeries.map { (sid, eps) ->
                    folderItem("series:$sid", eps.first().seriesTitle, "${eps.size} حلقة", com.adab.arabic.ui.SeriesArtwork.resForSeries(sid))
                }
                parentId.startsWith("series:") -> {
                    val sid = parentId.removePrefix("series:")
                    val eps = indexed.adabAudioBySeries[sid] ?: indexed.historyAudioBySeries[sid].orEmpty()
                    eps.map { it.toMediaItem(downloaded) }
                }
                parentId == TAB_DOWNLOADED -> {
                    // بترتيب المكتبة نفسه، لا بترتيب أسماء الملفات العشوائي
                    indexed.raw.audios.filter { it.id in downloaded }.map { it.toMediaItem(downloaded) }
                }
                else -> emptyList()
            }
            val paged = paginate(allItems, page, pageSize)
            LibraryResult.ofItemList(ImmutableList.copyOf(paged), params)
        }

        override fun onSearch(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<Void>> {
            libraryExecutor.execute {
                val count = runCatching { searchAudioItems(query).size }.getOrDefault(0)
                mainHandler.post { session.notifySearchResultChanged(browser, query, count, params) }
            }
            return Futures.immediateFuture(LibraryResult.ofVoid())
        }

        override fun onGetSearchResult(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            query: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> = onLibraryThread {
            val paged = paginate(searchAudios(query), page, pageSize)
            LibraryResult.ofItemList(ImmutableList.copyOf(paged), params)
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> = onLibraryThread {
            val indexed = CatalogRepository.loadIndexedCatalogSync(this@AdabMediaLibraryService)
            if (mediaItems.size == 1) {
                val req = mediaItems[0]
                // طلب صوتي («شغّل بيت القصيد»): أول نتيجة بحث ثم بقية سلسلتها
                val voice = req.requestMetadata.searchQuery
                val audio = indexed.audioById[req.mediaId]
                    ?: if (!voice.isNullOrBlank()) searchAudioItems(voice).firstOrNull() else null
                // حلقة واحدة من السيارة: تُضاف بقية السلسلة للانتقال التلقائي
                if (audio != null) return@onLibraryThread seriesQueueFrom(audio)
            }
            val downloaded = CatalogRepository.listOfflineAudioIds(this@AdabMediaLibraryService)
            mediaItems.mapNotNull { req ->
                indexed.audioById[req.mediaId]?.toMediaItem(downloaded)
                    ?: req.takeIf { it.localConfiguration != null }
            }.toMutableList()
        }
    }
}

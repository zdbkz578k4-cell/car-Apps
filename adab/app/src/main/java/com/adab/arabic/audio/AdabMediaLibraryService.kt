package com.adab.arabic.audio

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import com.adab.arabic.data.Artwork
import com.adab.arabic.data.AudioItem
import com.adab.arabic.data.CatalogRepository
import com.adab.arabic.data.DownloadSettings
import com.adab.arabic.data.OfflineStore
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class AdabMediaLibraryService : MediaLibraryService() {

    private var mediaLibrarySession: MediaLibrarySession? = null
    private lateinit var player: ExoPlayer
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val main = Handler(Looper.getMainLooper())

    companion object {
        const val ROOT_ID = "adab_root"
        const val TAB_PODCASTS = "tab_podcasts"
        const val TAB_QAWL = "tab_qawl"
        const val TAB_ALL = "tab_all"
        const val TAB_DOWNLOADED = "tab_downloaded"
        private const val DL_SECTION = "dl_section:"
        private const val DL_SERIES = "dl_series:"

        // غير معرّف في Media3 1.4.1، فيُكتب المفتاح كما يقرؤه Android Auto
        const val EXTRAS_KEY_CONTENT_STYLE_SUPPORTED = "android.media.browse.CONTENT_STYLE_SUPPORTED"

        private const val POS_PREFIX = "aud_"
    }

    override fun onCreate() {
        super.onCreate()
        // الصوت يمر بمحلل الطيف قبل السماعة، فتتحرك أعمدة المشغّل مع الكلام نفسه
        val renderers = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(context: Context, enableFloatOutput: Boolean, enableAudioTrackPlaybackParams: Boolean): AudioSink =
                DefaultAudioSink.Builder(context)
                    .setAudioProcessors(arrayOf(TeeAudioProcessor(SpectrumSink())))
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .build()
        }
        player = ExoPlayer.Builder(this, renderers)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true // يتوقف عند المكالمة ويخفض صوته مع تنبيهات الملاحة
            )
            .setHandleAudioBecomingNoisy(true) // يتوقف عند فصل السماعة أو البلوتوث
            .setSeekBackIncrementMs(10_000)
            .setSeekForwardIncrementMs(30_000)
            .build()
        player.addListener(playerListener)

        mediaLibrarySession = MediaLibrarySession.Builder(this, player, LibraryCallback()).build()

        scope.launch(Dispatchers.IO) { OfflineStore.init(applicationContext) }
        scope.launch { PlayerExtras.skipSilence.collect { player.skipSilenceEnabled = it } }
        scope.launch {
            PlayerExtras.sleepAt.collect { at ->
                main.removeCallbacks(sleepRunnable)
                if (at > 0) main.postDelayed(sleepRunnable, (at - SystemClock.elapsedRealtime()).coerceAtLeast(0))
            }
        }
        // حفظ موضع الاستماع كل 10 ثوانٍ
        scope.launch {
            while (isActive) {
                delay(10_000)
                if (player.isPlaying) savePosition()
            }
        }
    }

    private val sleepRunnable = Runnable {
        player.pause()
        PlayerExtras.sleepAt.value = 0L
    }

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val id = mediaItem?.mediaId ?: return
            autoDownload(id)
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying) {
                savePosition()
                AudioSpectrum.silence()
            }
        }

        override fun onPlaybackStateChanged(state: Int) {
            // انتهت الحلقة: يُنسى موضعها حتى تبدأ من أولها لاحقًا
            if (state == Player.STATE_ENDED) player.currentMediaItem?.mediaId?.let {
                CatalogRepository.savePosition(this@AdabMediaLibraryService, POS_PREFIX + it, 0L)
            }
        }
    }

    private fun savePosition() {
        val id = player.currentMediaItem?.mediaId ?: return
        val pos = player.currentPosition
        val dur = player.duration
        // آخر 20 ثانية تُعد انتهاءً
        val keep = if (dur > 0 && pos > dur - 20_000) 0L else pos
        CatalogRepository.savePosition(this, POS_PREFIX + id, keep)
    }

    /** يحفظ الحلقة التي تُسمع، ويجهّز الحلقتين التاليتين في سلسلتها. */
    private fun autoDownload(id: String) {
        val ctx = applicationContext
        scope.launch(Dispatchers.IO) {
            OfflineStore.init(ctx)
            if (DownloadSettings.autoDownload.value) OfflineStore.enqueue(ctx, id)
            if (DownloadSettings.prefetchNext.value) {
                val catalog = CatalogRepository.loadCatalog(ctx)
                val sid = catalog.audios.firstOrNull { it.id == id }?.seriesId ?: return@launch
                val queue = CatalogRepository.playQueue(sid)
                val i = queue.indexOf(id)
                if (i >= 0) queue.drop(i + 1).take(2).forEach { OfflineStore.enqueue(ctx, it, showNotification = false) }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? =
        mediaLibrarySession

    override fun onDestroy() {
        savePosition()
        scope.cancel()
        main.removeCallbacks(sleepRunnable)
        mediaLibrarySession?.run {
            player.release()
            release()
            mediaLibrarySession = null
        }
        AudioSpectrum.silence()
        super.onDestroy()
    }

    private fun art(name: String): Uri = Artwork.uri(packageName, name)
    private fun artworkForSeries(seriesId: String): Uri = art(Artwork.nameFor(seriesId))

    private fun AudioItem.toMediaItem(): MediaItem {
        // المحفوظة على الجهاز تُشغَّل منه دون إنترنت
        val uri = OfflineStore.localUri(this@AdabMediaLibraryService, id) ?: Uri.parse(url)
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist(author)
                    .setAlbumTitle(seriesTitle)
                    .setArtworkUri(artworkForSeries(seriesId))
                    .setIsBrowsable(false)
                    .setIsPlayable(true)
                    .setMediaType(MediaMetadata.MEDIA_TYPE_PODCAST_EPISODE)
                    .build()
            )
            .build()
    }

    private fun episodesLabel(n: Int): String = when {
        n == 1 -> "حلقة واحدة"
        n == 2 -> "حلقتان"
        n in 3..10 -> "$n حلقات"
        else -> "$n حلقة"
    }

    private fun searchAudios(all: List<AudioItem>, query: String): List<AudioItem> {
        val words = query.split(' ').filter { it.length > 1 }
        val bySeries = all.filter { a -> a.seriesTitle.contains(query, true) || a.author.contains(query, true) }
        if (bySeries.isNotEmpty()) return bySeries.take(50)
        return all.filter { a -> words.all { w -> a.title.contains(w, true) || a.seriesTitle.contains(w, true) } }.take(50)
    }

    private fun folderItem(
        id: String,
        title: String,
        subtitle: String,
        artwork: Uri,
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
                    .setArtworkUri(artwork)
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

    private inner class LibraryCallback : MediaLibrarySession.Callback {

        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val rootExtras = Bundle().apply {
                putBoolean(EXTRAS_KEY_CONTENT_STYLE_SUPPORTED, true)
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
            val root = folderItem(ROOT_ID, "أدب", "السلاسل والبودكاست الأدبية", art("art_adab_default"))
            return Futures.immediateFuture(LibraryResult.ofItem(root, rootParams))
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val catalog = CatalogRepository.loadCatalog(this@AdabMediaLibraryService)
            val found = catalog.audios.firstOrNull { it.id == mediaId }?.toMediaItem()
            return if (found != null) {
                Futures.immediateFuture(LibraryResult.ofItem(found, null))
            } else {
                Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_BAD_VALUE))
            }
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val ctx = this@AdabMediaLibraryService
            val catalog = CatalogRepository.loadCatalog(ctx)
            val podcastIds = setOf(
                "podcast_asmar", "podcast_atlal", "podcast_alsahood",
                "podcast_rouh_alqaseed", "podcast_bayt_alqaseed", "podcast_isaloo_altarikh"
            )
            val downloadedAudios by lazy { catalog.audios.filter { OfflineStore.isDownloaded(ctx, it.id) } }
            fun seriesFolders(list: List<AudioItem>, prefix: String = "series:") = list
                .groupBy { it.seriesId }
                .map { (sid, eps) -> folderItem("$prefix$sid", eps.first().seriesTitle, episodesLabel(eps.size), artworkForSeries(sid)) }

            val allItems: List<MediaItem> = when {
                // 4 تبويبات (الحد الرسمي في Android Auto): الأدب + التراث + التاريخ + المحمّلة
                parentId == ROOT_ID -> listOf(
                    folderItem(TAB_PODCASTS, "البودكاست الأدبي", "أسمار، أطلال، بيت القصيد، اسألوا التاريخ", art("art_asmar")),
                    folderItem(TAB_QAWL, "التراث وقصص العرب", "قول على قول، مقامات الحريري، أيام العرب، المعلقات", art("art_qawl")),
                    folderItem(TAB_ALL, "التاريخ", "الأندلس، التاريخ الإسلامي، ابن خلدون، البداية والنهاية", art("art_history_tab")),
                    folderItem(TAB_DOWNLOADED, "المحمّلة", "للاستماع دون إنترنت", art("art_downloads"), gridStyle = false)
                )
                parentId == TAB_PODCASTS -> seriesFolders(catalog.audios.filter { it.category != "history" && it.seriesId in podcastIds })
                parentId == TAB_QAWL -> seriesFolders(catalog.audios.filter { it.category != "history" && it.seriesId !in podcastIds })
                parentId == TAB_ALL -> seriesFolders(catalog.audios.filter { it.category == "history" })
                parentId.startsWith("series:") -> {
                    val sid = parentId.removePrefix("series:")
                    catalog.audios.filter { it.seriesId == sid }.map { it.toMediaItem() }
                }
                // المحمّلة مرتبة في أقسامها ثم سلاسلها، كما على الجهاز
                parentId == TAB_DOWNLOADED -> {
                    val bySection = downloadedAudios.groupBy { if (it.category == "history") OfflineStore.SECTION_HISTORY_AUDIO else OfflineStore.SECTION_AUDIO }
                    bySection.map { (section, list) ->
                        folderItem("$DL_SECTION$section", section, episodesLabel(list.size),
                            art(if (section == OfflineStore.SECTION_AUDIO) "art_downloads" else "art_history_tab"), gridStyle = false)
                    }
                }
                parentId.startsWith(DL_SECTION) -> {
                    val section = parentId.removePrefix(DL_SECTION)
                    val hist = section == OfflineStore.SECTION_HISTORY_AUDIO
                    seriesFolders(downloadedAudios.filter { (it.category == "history") == hist }, DL_SERIES)
                }
                parentId.startsWith(DL_SERIES) -> {
                    val sid = parentId.removePrefix(DL_SERIES)
                    downloadedAudios.filter { it.seriesId == sid }.map { it.toMediaItem() }
                }
                else -> emptyList()
            }
            val paged = paginate(allItems, page, pageSize)
            return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(paged), params))
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            val catalog = CatalogRepository.loadCatalog(this@AdabMediaLibraryService)
            val byId = catalog.audios.associateBy { it.id }
            val resolved = mediaItems.flatMap { req ->
                byId[req.mediaId]?.let { return@flatMap listOf(it.toMediaItem()) }
                // البحث الصوتي في السيارة: «شغّل قول على قول في أدب»
                val query = req.requestMetadata.searchQuery?.trim().orEmpty()
                if (query.isNotEmpty()) searchAudios(catalog.audios, query).map { it.toMediaItem() }
                else emptyList()
            }.toMutableList()
            return Futures.immediateFuture(resolved)
        }

        /**
         * اختيار حلقة واحدة (من الجوال أو السيارة) يشغّل سلسلتها كلها بترتيب الاستماع،
         * ويبدأ من الموضع الذي توقف عنده المستمع.
         */
        override fun onSetMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>,
            startIndex: Int,
            startPositionMs: Long
        ): ListenableFuture<MediaSession.MediaItemsWithStartPosition> {
            val ctx = this@AdabMediaLibraryService
            val catalog = CatalogRepository.loadCatalog(ctx)
            val byId = catalog.audios.associateBy { it.id }
            val single = mediaItems.singleOrNull()?.mediaId?.let { byId[it] }
            if (single != null) {
                val queue = CatalogRepository.playQueue(single.seriesId).mapNotNull { byId[it] }.ifEmpty { listOf(single) }
                val index = queue.indexOfFirst { it.id == single.id }.coerceAtLeast(0)
                val saved = CatalogRepository.getPosition(ctx, POS_PREFIX + single.id)
                val start = if (startPositionMs != C.TIME_UNSET && startPositionMs > 0) startPositionMs else saved
                return Futures.immediateFuture(
                    MediaSession.MediaItemsWithStartPosition(queue.map { it.toMediaItem() }, index, start)
                )
            }
            val resolved = onAddMediaItems(mediaSession, controller, mediaItems).get()
            return Futures.immediateFuture(
                MediaSession.MediaItemsWithStartPosition(resolved, if (startIndex == C.INDEX_UNSET) 0 else startIndex, startPositionMs)
            )
        }
    }
}

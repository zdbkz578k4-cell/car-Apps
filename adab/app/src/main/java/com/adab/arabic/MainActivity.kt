package com.adab.arabic

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.adab.arabic.audio.AdabMediaLibraryService
import com.adab.arabic.audio.AudioSpectrum
import com.adab.arabic.audio.PlayerExtras
import com.adab.arabic.data.*
import com.adab.arabic.player.VideoPlayerActivity
import com.adab.arabic.reader.PdfReaderActivity
import com.adab.arabic.ui.*
import com.adab.arabic.update.AppUpdater
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private val controller = mutableStateOf<MediaController?>(null)
    private val nowPlaying = mutableStateOf<NowPlaying?>(null)
    private val playerState = mutableStateOf(emptyPlayerState())
    private val showPlayer = mutableStateOf(false)
    private val storage = mutableStateOf(0L to 0L)
    private lateinit var catalog: AdabCatalog
    private val audiosById by lazy { catalog.audios.associateBy { it.id } }

    private val speeds = listOf(0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)
    private val sleepSteps = listOf(0, 15, 30, 60)

    private fun emptyPlayerState() = PlayerUiState(
        isPlaying = false, isBuffering = false, positionMs = 0, durationMs = 0, speed = 1f,
        skipSilence = false, sleepRemainingMs = 0, isDownloaded = false, downloadProgress = null,
        playingOffline = false, hasPrevious = false, hasNext = false, queueLabel = ""
    )

    private val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = sync(player)
    }

    /** يقرأ حالة المشغّل (ولو بدأ التشغيل من Android Auto). */
    private fun sync(p: Player) {
        val id = p.currentMediaItem?.mediaId
        val item = id?.let { audiosById[it] }
        nowPlaying.value = item?.let { NowPlaying(it.id, it.title, it.seriesTitle, it.author, Artwork.resFor(it.seriesId)) }
        val progress = id?.let { OfflineStore.progress.value[it] }
        val count = p.mediaItemCount
        playerState.value = PlayerUiState(
            isPlaying = p.isPlaying,
            isBuffering = p.playbackState == Player.STATE_BUFFERING,
            positionMs = p.currentPosition,
            durationMs = p.duration.takeIf { it > 0 } ?: ((item?.durationSec ?: 0) * 1000L),
            speed = p.playbackParameters.speed,
            skipSilence = PlayerExtras.skipSilence.value,
            sleepRemainingMs = PlayerExtras.sleepAt.value.let { if (it > 0) (it - SystemClock.elapsedRealtime()).coerceAtLeast(0) else 0 },
            isDownloaded = id != null && id in OfflineStore.downloaded.value,
            downloadProgress = progress,
            playingOffline = p.currentMediaItem?.localConfiguration?.uri?.scheme == "file",
            hasPrevious = p.hasPreviousMediaItem(),
            hasNext = p.hasNextMediaItem(),
            queueLabel = if (count > 1) "الحلقة ${p.currentMediaItemIndex + 1} من $count في ترتيب الاستماع" else "",
            autoSave = DownloadSettings.autoDownload.value
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        catalog = CatalogRepository.loadCatalog(this)
        lifecycleScope.launch(Dispatchers.IO) { OfflineStore.init(applicationContext) }
        lifecycleScope.launch(Dispatchers.IO) { delay(3_000); AppUpdater.check(applicationContext) }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // تقدّم التحميلات
                launch {
                    while (true) {
                        if (OfflineStore.progress.value.isNotEmpty()) withContext(Dispatchers.IO) { OfflineStore.reconcile(applicationContext) }
                        delay(1000)
                    }
                }
                // موضع التشغيل
                launch {
                    while (true) {
                        controller.value?.let { sync(it) }
                        delay(500)
                    }
                }
                // حجم المحفوظات عند كل تغيير
                launch {
                    OfflineStore.downloaded.collect {
                        storage.value = withContext(Dispatchers.IO) {
                            OfflineStore.usageBytes(applicationContext) to OfflineStore.freeBytes(applicationContext)
                        }
                    }
                }
            }
        }

        enableEdgeToEdge()
        setContent {
            val downloaded by OfflineStore.downloaded.collectAsState()
            val progress by OfflineStore.progress.collectAsState()
            val auto by DownloadSettings.autoDownload.collectAsState()
            val prefetch by DownloadSettings.prefetchNext.collectAsState()
            val wifi by DownloadSettings.wifiOnly.collectAsState()
            val frame by AudioSpectrum.frame.collectAsState()

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                AdabTheme {
                    Box(Modifier.fillMaxSize()) {
                        AdabHomeScreen(
                            catalog = catalog,
                            nowPlaying = nowPlaying.value,
                            isPlaying = playerState.value.isPlaying,
                            downloaded = downloaded,
                            progress = progress,
                            actions = HomeActions(
                                onPlayAudio = ::playAudio,
                                onTogglePlay = ::togglePlay,
                                onOpenPlayer = { showPlayer.value = true },
                                onDownload = ::toggleDownload,
                                onOpenBook = { openBook(it.id, it.title, it.url) },
                                onOpenVideo = { openVideo(it.id, it.title, it.url) },
                                onOpenLink = { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) },
                                onDownloadAll = ::downloadAll,
                                onRemoveAll = { ids -> lifecycleScope.launch(Dispatchers.IO) { ids.forEach { OfflineStore.delete(applicationContext, it) } } }
                            ),
                            downloadsTab = {
                                val refs = remember { OfflineStore.refs(applicationContext) }
                                val saved = remember(downloaded) {
                                    OfflineStore.entries(applicationContext, downloaded)
                                        .map { e -> DownloadRow(e.ref.id, e.ref.title, e.ref.seriesTitle, e.ref.section, e.ref.kind, e.size) }
                                }
                                val pending = progress.mapNotNull { (id, p) ->
                                    refs[id]?.let { DownloadRow(it.id, it.title, it.seriesTitle, it.section, it.kind, it.sizeBytes, p) }
                                }
                                DownloadsScreen(
                                    saved = saved,
                                    inProgress = pending,
                                    settings = DownloadSettingsUi(auto, prefetch, wifi, storage.value.first, storage.value.second),
                                    onAutoDownload = { DownloadSettings.setAutoDownload(this@MainActivity, it) },
                                    onPrefetch = { DownloadSettings.setPrefetchNext(this@MainActivity, it) },
                                    onWifiOnly = { DownloadSettings.setWifiOnly(this@MainActivity, it) },
                                    onOpen = ::openRow,
                                    onDelete = { OfflineStore.delete(this@MainActivity, it.id) },
                                    onDeleteAll = { OfflineStore.deleteAll(this@MainActivity) }
                                )
                            }
                        )

                        val np = nowPlaying.value
                        AnimatedVisibility(
                            visible = showPlayer.value && np != null,
                            enter = slideInVertically { it },
                            exit = slideOutVertically { it }
                        ) {
                            if (np != null) {
                                BackHandler { showPlayer.value = false }
                                AudioPlayerScreen(
                                    np = np,
                                    state = playerState.value,
                                    bands = frame.bands,
                                    level = frame.level,
                                    actions = playerActions()
                                )
                            }
                        }

                        val update by AppUpdater.state.collectAsState()
                        UpdateDialog(
                            state = update,
                            onUpdate = {
                                val info = (update as? com.adab.arabic.update.UpdateState.Available)?.info
                                    ?: (update as? com.adab.arabic.update.UpdateState.Failed)?.info
                                if (info != null && !AppUpdater.needsInstallPermission(this@MainActivity)) {
                                    lifecycleScope.launch(Dispatchers.IO) { AppUpdater.downloadAndInstall(applicationContext, info) }
                                }
                            },
                            onLater = { AppUpdater.later(applicationContext) }
                        )
                    }
                }
            }
        }
    }

    private fun playerActions() = PlayerActions(
        onClose = { showPlayer.value = false },
        onPlayPause = ::togglePlay,
        onSeek = { ms -> controller.value?.seekTo(ms) },
        onRewind = { controller.value?.seekBack() },
        onForward = { controller.value?.seekForward() },
        onPrevious = { controller.value?.seekToPreviousMediaItem() },
        onNext = { controller.value?.seekToNextMediaItem() },
        onSpeed = {
            controller.value?.let { c ->
                val i = speeds.indexOf(c.playbackParameters.speed)
                c.setPlaybackSpeed(speeds[(i + 1) % speeds.size])
            }
        },
        onSkipSilence = { PlayerExtras.skipSilence.value = !PlayerExtras.skipSilence.value },
        onSleep = {
            val remaining = playerState.value.sleepRemainingMs
            val current = sleepSteps.indexOfFirst { it * 60_000L >= remaining }.coerceAtLeast(0)
            val next = sleepSteps[(if (remaining > 0) current + 1 else 1) % sleepSteps.size]
            PlayerExtras.sleepAt.value = if (next == 0) 0L else SystemClock.elapsedRealtime() + next * 60_000L
            Toast.makeText(this, if (next == 0) "أُلغي مؤقت النوم" else "يتوقف التشغيل بعد $next دقيقة", Toast.LENGTH_SHORT).show()
        },
        onDownload = { nowPlaying.value?.id?.let(::toggleDownload) }
    )

    override fun onStart() {
        super.onStart()
        val token = SessionToken(this, ComponentName(this, AdabMediaLibraryService::class.java))
        val future = MediaController.Builder(this, token).buildAsync()
        controllerFuture = future
        future.addListener({
            val mc = runCatching { future.get() }.getOrNull() ?: return@addListener
            mc.addListener(playerListener)
            controller.value = mc
            sync(mc)
        }, ContextCompat.getMainExecutor(this))
    }

    override fun onStop() {
        controller.value?.removeListener(playerListener)
        controller.value = null
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        super.onStop()
    }

    private fun togglePlay() {
        controller.value?.let { if (it.isPlaying) it.pause() else it.play() }
    }

    private fun playAudio(item: AudioItem) {
        val mc = controller.value
        if (mc == null) {
            Toast.makeText(this, "المشغّل يتهيأ… حاول بعد لحظة", Toast.LENGTH_SHORT).show()
            return
        }
        if (mc.currentMediaItem?.mediaId != item.id) {
            // الخدمة تكمل الطابور بسلسلة الحلقة، وتبدأ من حيث توقف المستمع
            mc.setMediaItem(MediaItem.Builder().setMediaId(item.id).build())
            mc.prepare()
        }
        mc.play()
        showPlayer.value = true
    }

    /** «تحميل الكل»: يضيف حلقات السلسلة إلى قائمة الحفظ في الخلفية (إشعار واحد بدل إشعار لكل حلقة). */
    private fun downloadAll(ids: List<String>) {
        lifecycleScope.launch(Dispatchers.IO) {
            val added = ids.count { OfflineStore.enqueue(applicationContext, it, showNotification = false) }
            withContext(Dispatchers.Main) {
                val msg = when {
                    added == 0 -> "لا جديد للحفظ"
                    DownloadSettings.wifiOnly.value -> "أُضيف $added إلى قائمة الحفظ، ويبدأ التحميل عند الاتصال بـ Wi-Fi"
                    else -> "أُضيف $added إلى قائمة الحفظ"
                }
                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun toggleDownload(id: String) {
        val ref = OfflineStore.refs(this)[id] ?: return
        when {
            id in OfflineStore.progress.value -> {
                OfflineStore.delete(this, id)
                Toast.makeText(this, "أُلغي الحفظ", Toast.LENGTH_SHORT).show()
            }
            id in OfflineStore.downloaded.value -> {
                OfflineStore.delete(this, id)
                Toast.makeText(this, "حُذفت من المحمّلة", Toast.LENGTH_SHORT).show()
            }
            OfflineStore.enqueue(this, id) -> {
                val wifi = DownloadSettings.wifiOnly.value || ref.kind == MediaKind.VIDEO
                Toast.makeText(
                    this,
                    "تُحفظ في المحمّلة ‹ ${ref.section}" + if (wifi) " (عند الاتصال بـ Wi-Fi)" else "",
                    Toast.LENGTH_SHORT
                ).show()
            }
            else -> Toast.makeText(this, "تعذّر بدء الحفظ", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openRow(row: DownloadRow) {
        when (row.kind) {
            MediaKind.AUDIO -> audiosById[row.id]?.let(::playAudio)
            MediaKind.BOOK -> catalog.books.firstOrNull { it.id == row.id }?.let { openBook(it.id, it.title, it.url) }
            MediaKind.VIDEO -> catalog.videos.firstOrNull { it.id == row.id }?.let { openVideo(it.id, it.title, it.url) }
        }
    }

    private fun openBook(id: String, title: String, url: String) =
        startActivity(Intent(this, PdfReaderActivity::class.java).putExtra("id", id).putExtra("title", title).putExtra("url", url))

    private fun openVideo(id: String, title: String, url: String) =
        startActivity(Intent(this, VideoPlayerActivity::class.java).putExtra("id", id).putExtra("title", title).putExtra("url", url))
}

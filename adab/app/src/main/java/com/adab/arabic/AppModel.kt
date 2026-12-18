package com.adab.arabic

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import com.adab.arabic.audio.AdabMediaLibraryService
import com.adab.arabic.data.AudioItem
import com.adab.arabic.data.BookItem
import com.adab.arabic.data.CatalogRepository
import com.adab.arabic.data.IndexedCatalog
import com.adab.arabic.reader.PdfReaderActivity
import com.adab.arabic.ui.ar
import com.adab.arabic.ui.arabicDigits
import com.adab.arabic.ui.countAr
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** صفحات التطبيق؛ المفتاح يحفظ موضع التمرير عند الرجوع. */
sealed class Route(val key: String) {
    data object Home : Route("home")
    /** 0 البودكاست الأدبي، 1 التراث وقصص العرب، 2 التاريخ المسموع */
    data class Section(val kind: Int) : Route("section_$kind")
    data class Series(val seriesId: String) : Route("series_$seriesId")
    data object Library : Route("library")
    data class Shelf(val seriesId: String) : Route("shelf_$seriesId")
    data object Search : Route("search")
    data object Saved : Route("saved")
}

/** اسم السلسلة للعرض: بلا اسم المؤلف ولا ما بين القوسين ولا كلمة «بودكاست». */
fun shortSeries(title: String): String {
    var t = title.substringBefore(" – ").substringBefore(" - ").trim()
    if (t.endsWith(")") && t.contains(" (")) t = t.substringBeforeLast(" (").trim()
    t = t.removePrefix("بودكاست ").trim()
    return t.ifBlank { title }
}

/** عنوان الحلقة دون تكرار اسم السلسلة في أوله، وبالأرقام الهندية. */
fun episodeTitle(a: AudioItem): String {
    val series = shortSeries(a.seriesTitle)
    val seriesKey = CatalogRepository.normalizeArabic(series)
    var t = a.title.trim()
    if (series.isNotEmpty() && t.startsWith(series)) {
        t = t.removePrefix(series).trimStart(' ', '–', '-', ':', '|', '،').trim()
    }
    if (t.contains(" | ")) {
        val parts = t.split(" | ").map { it.trim() }.filter { it.isNotEmpty() }
        val kept = parts.filterNot { seriesKey.isNotEmpty() && CatalogRepository.normalizeArabic(it).contains(seriesKey) }
        if (kept.isNotEmpty()) t = kept.joinToString(" | ")
    }
    if (t.isNotEmpty() && t.all { it.isDigit() }) t = "الحلقة $t"
    return t.ifBlank { a.title }.arabicDigits()
}

@Stable
class AppModel(
    val context: Context,
    val catalog: IndexedCatalog,
    private val scope: CoroutineScope
) {
    var controller by mutableStateOf<MediaController?>(null)

    var activeId by mutableStateOf<String?>(null)
    var isPlaying by mutableStateOf(false)
    var positionMs by mutableLongStateOf(0L)
    var durationMs by mutableLongStateOf(0L)
    var speed by mutableFloatStateOf(1f)
    var lastId by mutableStateOf(CatalogRepository.getLastAudioId(context))

    var downloaded by mutableStateOf(CatalogRepository.listOfflineAudioIds(context))
    var savedBooks by mutableStateOf(CatalogRepository.listOfflineBookIds(context))
    var heard by mutableStateOf(CatalogRepository.getHeardIds(context))
    val progress = mutableStateMapOf<String, Float>()

    var bulkSeries by mutableStateOf<String?>(null)
    var bulkDone by mutableIntStateOf(0)
    var bulkTotal by mutableIntStateOf(0)
    private var bulkJob: Job? = null

    /** 0 = نهاية الحلقة، > 0 = وقت الإيقاف بالمللي ثانية، null = بلا مؤقت */
    var sleepAt by mutableStateOf<Long?>(null)

    val snackbar = SnackbarHostState()
    val stack = mutableStateListOf<Route>(Route.Home)
    var playerOpen by mutableStateOf(false)

    val activeAudio: AudioItem? get() = activeId?.let { catalog.audioById[it] }
    val lastAudio: AudioItem? get() = lastId?.let { catalog.audioById[it] }

    // ---------- التنقل ----------
    fun navigate(route: Route) {
        playerOpen = false
        if (stack.lastOrNull() != route) stack.add(route)
    }

    fun back() {
        when {
            playerOpen -> playerOpen = false
            stack.size > 1 -> stack.removeAt(stack.lastIndex)
        }
    }

    fun snack(msg: String) {
        scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar(msg) }
    }

    // ---------- المشغّل ----------
    fun syncFromPlayer() {
        val mc = controller ?: return
        val id = mc.currentMediaItem?.mediaId
        activeId = id
        if (id != null) lastId = id
        isPlaying = mc.isPlaying
        positionMs = mc.currentPosition.coerceAtLeast(0L)
        durationMs = mc.duration.coerceAtLeast(0L)
        speed = mc.playbackParameters.speed
    }

    val playerListener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = syncFromPlayer()
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            heard = CatalogRepository.getHeardIds(context)
        }
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
                sleepAt = null
                heard = CatalogRepository.getHeardIds(context)
            }
        }
    }

    fun seriesOf(a: AudioItem): List<AudioItem> =
        catalog.adabAudioBySeries[a.seriesId] ?: catalog.historyAudioBySeries[a.seriesId] ?: listOf(a)

    fun positionOf(id: String): Long = CatalogRepository.getPosition(context, "audio_$id")

    fun isHeard(a: AudioItem): Boolean =
        a.id in heard || (a.durationSec > 0 && positionOf(a.id) >= a.durationSec * 950L)

    fun play(item: AudioItem, queue: List<AudioItem> = seriesOf(item)) {
        val mc = controller ?: return
        if (mc.currentMediaItem?.mediaId == item.id) {
            if (mc.isPlaying) mc.pause() else mc.play()
            return
        }
        val idx = queue.indexOfFirst { it.id == item.id }
        val slice: List<AudioItem>
        val start: Int
        if (idx < 0) {
            slice = listOf(item); start = 0
        } else {
            val from = (idx - 25).coerceAtLeast(0)
            val to = (idx + 50).coerceAtMost(queue.size)
            slice = queue.subList(from, to); start = idx - from
        }
        activeId = item.id
        lastId = item.id
        val saved = positionOf(item.id)
        val startPos = if (saved > 3_000L && !(item.id in heard)) saved else 0L
        mc.setMediaItems(slice.map { MediaItem.Builder().setMediaId(it.id).build() }, start, startPos)
        mc.setPlaybackSpeed(speed)
        mc.prepare()
        mc.play()
    }

    /** زر التشغيل في الشريط السفلي: يكمل الحالي أو يستأنف آخر ما سُمع. */
    fun togglePlay() {
        val mc = controller ?: return
        if (mc.currentMediaItem != null) {
            if (mc.isPlaying) mc.pause() else mc.play()
        } else {
            lastAudio?.let { play(it) }
        }
    }

    fun seekTo(ms: Long) {
        val mc = controller ?: return
        val target = if (durationMs > 0) ms.coerceIn(0L, durationMs) else ms.coerceAtLeast(0L)
        mc.seekTo(target)
        positionMs = target
    }

    fun seekBy(deltaMs: Long) = controller?.let { seekTo(it.currentPosition + deltaMs) }

    fun next() = controller?.takeIf { it.hasNextMediaItem() }?.seekToNextMediaItem()

    fun previous() {
        val mc = controller ?: return
        if (mc.currentPosition > 5_000L || !mc.hasPreviousMediaItem()) mc.seekTo(0L) else mc.seekToPreviousMediaItem()
    }

    fun cycleSpeed() {
        val speeds = listOf(0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)
        val next = speeds[(speeds.indexOfFirst { it >= speed - 0.01f }.coerceAtLeast(0) + 1) % speeds.size]
        speed = next
        controller?.setPlaybackSpeed(next)
    }

    /** minutes: -1 إلغاء، 0 نهاية الحلقة، أو عدد الدقائق. */
    fun setSleep(minutes: Int) {
        val mc = controller ?: return
        mc.sendCustomCommand(
            SessionCommand(AdabMediaLibraryService.CMD_SLEEP, Bundle.EMPTY),
            Bundle().apply { putInt(AdabMediaLibraryService.ARG_MINUTES, minutes) }
        )
        sleepAt = when {
            minutes < 0 -> null
            minutes == 0 -> 0L
            else -> System.currentTimeMillis() + minutes * 60_000L
        }
    }

    // ---------- الحفظ دون إنترنت ----------
    private suspend fun downloadOne(item: AudioItem): Boolean {
        progress[item.id] = 0f
        val ok = runCatching {
            val target = CatalogRepository.offlineAudioFile(context, item)
            CatalogRepository.downloadFileAtomically(item.url, target, CatalogRepository.DownloadKind.AUDIO) { dl, total ->
                if (total > 0L) progress[item.id] = (dl.toFloat() / total.toFloat()).coerceIn(0f, 1f)
            }
        }.onFailure { if (it is CancellationException) { progress.remove(item.id); throw it } }.isSuccess
        progress.remove(item.id)
        downloaded = withContext(Dispatchers.IO) { CatalogRepository.listOfflineAudioIds(context) }
        return ok
    }

    fun toggleDownload(item: AudioItem) {
        if (progress.containsKey(item.id)) return
        if (item.id in downloaded) {
            CatalogRepository.deleteOfflineAudio(context, item.id)
            downloaded = CatalogRepository.listOfflineAudioIds(context)
            snack("حُذفت النسخة المحفوظة: ${episodeTitle(item)}")
            return
        }
        scope.launch {
            if (downloadOne(item)) snack("حُفظت — تُسمع دون إنترنت وفي السيارة")
            else snack("تعذّر الحفظ، تحقّق من الاتصال")
        }
    }

    fun isBulkRunning(seriesId: String) = bulkSeries == seriesId && bulkJob?.isActive == true

    fun downloadAll(seriesId: String, episodes: List<AudioItem>) {
        if (bulkJob?.isActive == true) {
            val wasThis = bulkSeries == seriesId
            bulkJob?.cancel()
            if (wasThis) { snack("أُوقف الحفظ"); return }
        }
        val todo = episodes.filter { it.id !in downloaded }
        if (todo.isEmpty()) { snack("كل حلقات السلسلة محفوظة"); return }
        bulkSeries = seriesId
        bulkTotal = todo.size
        bulkDone = 0
        bulkJob = scope.launch {
            var failed = 0
            try {
                for (item in todo) {
                    if (item.id !in downloaded && !downloadOne(item)) failed++
                    bulkDone++
                }
                val saved = todo.size - failed
                snack(
                    if (failed == 0) "حُفظت ${countAr(saved, "حلقة واحدة", "حلقتان", "حلقات", "حلقة")} — تُسمع دون إنترنت"
                    else "حُفظ ${saved.ar()} وتعذّر ${failed.ar()}، أعد المحاولة لاحقًا"
                )
            } finally {
                if (bulkSeries == seriesId) bulkSeries = null
            }
        }
    }

    // ---------- الكتب ----------
    fun openBook(b: BookItem) {
        context.startActivity(Intent(context, PdfReaderActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK.takeIf { context !is android.app.Activity } ?: 0)
            putExtra("id", b.id)
            putExtra("title", b.title)
            putExtra("url", b.url)
        })
    }

    fun deleteBook(b: BookItem) {
        CatalogRepository.deleteOfflineBook(context, b.id)
        savedBooks = CatalogRepository.listOfflineBookIds(context)
        snack("حُذفت نسخة الكتاب المحفوظة")
    }

    fun refreshOffline() {
        scope.launch {
            val (a, b, h) = withContext(Dispatchers.IO) {
                Triple(
                    CatalogRepository.listOfflineAudioIds(context),
                    CatalogRepository.listOfflineBookIds(context),
                    CatalogRepository.getHeardIds(context)
                )
            }
            downloaded = a; savedBooks = b; heard = h
        }
    }

    /** أول حلقة عن شاعر «بيت اليوم»: ما يحمل اسمه في عنوانه أولًا. */
    fun findAudioAbout(poet: String): AudioItem? {
        val key = CatalogRepository.normalizeArabic(poet)
        return catalog.raw.audios.firstOrNull { CatalogRepository.normalizeArabic(it.title).contains(key) }
            ?: catalog.raw.audios.firstOrNull { catalog.audioSearchKey[it.id].orEmpty().contains(key) }
    }
}

package com.adab.arabic.data

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.File

enum class MediaKind { AUDIO, BOOK, VIDEO }

/** وصف موحّد لأي مادة قابلة للحفظ. */
data class ItemRef(
    val id: String,
    val kind: MediaKind,
    val title: String,
    val seriesId: String,
    val seriesTitle: String,
    val category: String,
    val url: String,
    val ext: String,
    val sizeBytes: Long
) {
    /** القسم الذي تُحفظ فيه المادة (اسم المجلد). */
    val section: String
        get() = when {
            kind == MediaKind.VIDEO -> OfflineStore.SECTION_VIDEOS
            category == "history" && kind == MediaKind.AUDIO -> OfflineStore.SECTION_HISTORY_AUDIO
            category == "history" -> OfflineStore.SECTION_HISTORY_BOOKS
            kind == MediaKind.AUDIO -> OfflineStore.SECTION_AUDIO
            else -> OfflineStore.SECTION_BOOKS
        }
}

data class OfflineEntry(val ref: ItemRef, val file: File) {
    val size: Long get() = file.length()
}

/** إعدادات التحميل التلقائي. */
object DownloadSettings {
    private const val PREFS = "adab_settings"
    private val _autoDownload = MutableStateFlow(false)
    private val _prefetchNext = MutableStateFlow(false)
    private val _wifiOnly = MutableStateFlow(true)
    val autoDownload: StateFlow<Boolean> = _autoDownload.asStateFlow()
    val prefetchNext: StateFlow<Boolean> = _prefetchNext.asStateFlow()
    val wifiOnly: StateFlow<Boolean> = _wifiOnly.asStateFlow()
    @Volatile private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        _autoDownload.value = p.getBoolean("auto_download", false)
        _prefetchNext.value = p.getBoolean("prefetch_next", false)
        _wifiOnly.value = p.getBoolean("wifi_only", true)
        loaded = true
    }

    private fun save(context: Context, key: String, v: Boolean) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(key, v).apply()

    fun setAutoDownload(c: Context, v: Boolean) { _autoDownload.value = v; save(c, "auto_download", v) }
    fun setPrefetchNext(c: Context, v: Boolean) { _prefetchNext.value = v; save(c, "prefetch_next", v) }
    fun setWifiOnly(c: Context, v: Boolean) { _wifiOnly.value = v; save(c, "wifi_only", v) }
}

/**
 * المكتبة المحفوظة على الجهاز.
 * كل مادة تُحفظ في مجلد قسمها ثم سلسلتها:
 *   Android/data/com.adab.arabic/files/أدب/الصوتيات/قول على قول – حسن سعيد الكرمي/قول على قول – الحلقة 78.mp3
 * التحميل عبر DownloadManager: يستكمل بعد الانقطاع، ويحترم «Wi-Fi فقط»، ويعمل والتطبيق مغلق.
 */
object OfflineStore {
    const val ROOT = "أدب"
    const val SECTION_AUDIO = "الصوتيات"
    const val SECTION_BOOKS = "الكتب"
    const val SECTION_VIDEOS = "المرئيات"
    const val SECTION_HISTORY_AUDIO = "التاريخ - مسموعة"
    const val SECTION_HISTORY_BOOKS = "التاريخ - كتب"
    val SECTIONS = listOf(SECTION_AUDIO, SECTION_BOOKS, SECTION_VIDEOS, SECTION_HISTORY_AUDIO, SECTION_HISTORY_BOOKS)

    private const val PENDING = "adab_downloads"

    private val _downloaded = MutableStateFlow<Set<String>>(emptySet())
    private val _progress = MutableStateFlow<Map<String, Float>>(emptyMap())
    /** المواد المحفوظة كاملة. */
    val downloaded: StateFlow<Set<String>> = _downloaded.asStateFlow()
    /** المواد الجاري تحميلها ونسبة كل منها (0..1، وسالب = بانتظار الشبكة). */
    val progress: StateFlow<Map<String, Float>> = _progress.asStateFlow()

    @Volatile private var refs: Map<String, ItemRef>? = null
    @Volatile private var fileNames: Map<String, String>? = null
    @Volatile private var initialized = false

    fun refs(context: Context): Map<String, ItemRef> {
        refs?.let { return it }
        synchronized(this) {
            refs?.let { return it }
            val c = CatalogRepository.loadCatalog(context)
            val m = LinkedHashMap<String, ItemRef>()
            c.audios.forEach { m[it.id] = ItemRef(it.id, MediaKind.AUDIO, it.title, it.seriesId, it.seriesTitle, it.category, it.url, "mp3", it.sizeBytes) }
            c.books.forEach { m[it.id] = ItemRef(it.id, MediaKind.BOOK, it.title, it.seriesId, it.seriesTitle, it.category, it.url, "pdf", it.sizeBytes) }
            c.videos.forEach {
                val ext = it.format.lowercase().ifBlank { "mp4" }
                m[it.id] = ItemRef(it.id, MediaKind.VIDEO, it.title, it.seriesId, it.seriesTitle, "adab", it.url, ext, it.sizeBytes)
            }
            // اسم الملف = عنوان المادة، ويُضاف المعرّف فقط إذا تكرر العنوان داخل السلسلة
            val counts = m.values.groupingBy { it.seriesId to safe(it.title) }.eachCount()
            fileNames = m.mapValues { (_, r) ->
                val base = safe(r.title)
                if ((counts[r.seriesId to base] ?: 0) > 1) "$base (${r.id})" else base
            }
            refs = m
            return m
        }
    }

    private fun safe(s: String): String =
        s.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ").replace(Regex("\\s+"), " ").trim().take(90).ifBlank { "مادة" }

    private fun relativePath(context: Context, ref: ItemRef): String {
        refs(context)
        val name = fileNames?.get(ref.id) ?: safe(ref.title)
        return "$ROOT/${ref.section}/${safe(ref.seriesTitle)}/$name.${ref.ext}"
    }

    private fun baseDir(context: Context): File = context.getExternalFilesDir(null) ?: context.filesDir
    fun rootDir(context: Context): File = File(baseDir(context), ROOT)

    fun fileFor(context: Context, ref: ItemRef): File = File(baseDir(context), relativePath(context, ref))
    fun fileFor(context: Context, id: String): File? = refs(context)[id]?.let { fileFor(context, it) }

    private fun pendingPrefs(context: Context) = context.getSharedPreferences(PENDING, Context.MODE_PRIVATE)
    private fun isPending(context: Context, id: String) = pendingPrefs(context).contains(id)

    /** فحص مباشر من القرص، يصلح للخدمة والتطبيق مغلق. */
    fun isDownloaded(context: Context, id: String): Boolean {
        if (isPending(context, id)) return false
        val f = fileFor(context, id) ?: return false
        return f.exists() && f.length() > 0L
    }

    fun localUri(context: Context, id: String): Uri? =
        if (isDownloaded(context, id)) Uri.fromFile(fileFor(context, id)) else null

    /** يُستدعى مرة عند بدء التطبيق أو الخدمة (خارج الخيط الرئيسي). */
    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            DownloadSettings.load(context)
            migrateOldFiles(context)
            migrateMergedSeries(context)
            _downloaded.value = refs(context).keys.filter { isDownloaded(context, it) }.toSet()
            initialized = true
        }
        reconcile(context)
    }

    /** ينقل ما حُفظ من سلاسل «قول على قول» المدموجة إلى مجلد القائمة الواحدة. */
    private fun migrateMergedSeries(context: Context) {
        val audios = File(rootDir(context), SECTION_AUDIO)
        val byName = refs(context).values.filter { it.seriesId == CatalogRepository.QAWL_SERIES_ID }
            .associateBy { fileFor(context, it).name }
        CatalogRepository.QAWL_OLD_FOLDERS.forEach { title ->
            val dir = File(audios, safe(title))
            if (!dir.isDirectory) return@forEach
            dir.listFiles()?.forEach { old ->
                val ref = byName[old.name]
                if (ref != null && !old.name.endsWith(".part")) {
                    val target = fileFor(context, ref)
                    target.parentFile?.mkdirs()
                    if (!target.exists() && !old.renameTo(target)) runCatching { old.copyTo(target); old.delete() }
                }
            }
            if (dir.listFiles().isNullOrEmpty()) dir.delete()
        }
    }

    /** ينقل ملفات الإصدارات السابقة (offline_audio, offline_books) إلى أقسامها. */
    private fun migrateOldFiles(context: Context) {
        listOf("offline_audio", "offline_books").forEach { dirName ->
            val dir = File(context.filesDir, dirName)
            dir.listFiles()?.forEach { old ->
                val id = old.nameWithoutExtension
                val target = fileFor(context, id)
                if (target != null && old.length() > 0 && !old.name.endsWith(".part")) {
                    target.parentFile?.mkdirs()
                    if (!target.exists()) runCatching { old.copyTo(target, overwrite = true) }
                }
                old.delete()
            }
            dir.delete()
        }
    }

    /**
     * يطلب تحميل مادة. يعيد false إذا كانت محفوظة أو قيد التحميل.
     * المرئيات تُحمَّل على Wi-Fi فقط دائمًا لكبر حجمها.
     */
    fun enqueue(context: Context, id: String, showNotification: Boolean = true): Boolean {
        if (isDownloaded(context, id) || isPending(context, id)) return false
        val ref = refs(context)[id] ?: return false
        if (context.getExternalFilesDir(null) == null) return false
        val target = fileFor(context, ref)
        target.parentFile?.mkdirs()
        if (target.exists()) target.delete() // بقايا تحميل سابق لم يكتمل
        val wifiOnly = DownloadSettings.wifiOnly.value || ref.kind == MediaKind.VIDEO
        val req = DownloadManager.Request(Uri.parse(ref.url))
            .setTitle(ref.title)
            .setDescription("أدب • ${ref.section} • ${ref.seriesTitle}")
            .setDestinationInExternalFilesDir(context, null, relativePath(context, ref))
            .setAllowedOverMetered(!wifiOnly)
            .setAllowedOverRoaming(false)
            .setMimeType(when (ref.kind) { MediaKind.AUDIO -> "audio/mpeg"; MediaKind.BOOK -> "application/pdf"; MediaKind.VIDEO -> "video/*" })
            .setNotificationVisibility(
                if (showNotification) DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
                else DownloadManager.Request.VISIBILITY_HIDDEN
            )
            .addRequestHeader("User-Agent", "Adab-Android")
        val dm = context.getSystemService(DownloadManager::class.java) ?: return false
        val dmId = runCatching { dm.enqueue(req) }.getOrNull() ?: return false
        pendingPrefs(context).edit().putLong(id, dmId).apply()
        _progress.update { it + (id to -1f) }
        return true
    }

    /** يحدّث حالة التحميلات من DownloadManager. آمن للاستدعاء من أي خيط. */
    fun reconcile(context: Context) {
        val prefs = pendingPrefs(context)
        val pending = prefs.all.mapNotNull { (k, v) -> (v as? Long)?.let { k to it } }.toMap()
        if (pending.isEmpty()) { _progress.value = emptyMap(); return }
        val dm = context.getSystemService(DownloadManager::class.java) ?: return
        val byDmId = pending.entries.associate { (k, v) -> v to k }
        val seen = HashSet<String>()
        val newProgress = HashMap<String, Float>()
        val done = HashSet<String>()
        val failed = HashSet<String>()
        runCatching {
            dm.query(DownloadManager.Query().setFilterById(*pending.values.toLongArray()))?.use { c ->
                val iId = c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID)
                val iStatus = c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)
                val iDone = c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                val iTotal = c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                while (c.moveToNext()) {
                    val id = byDmId[c.getLong(iId)] ?: continue
                    seen += id
                    when (c.getInt(iStatus)) {
                        DownloadManager.STATUS_SUCCESSFUL -> done += id
                        DownloadManager.STATUS_FAILED -> failed += id
                        DownloadManager.STATUS_RUNNING -> {
                            val total = c.getLong(iTotal)
                            newProgress[id] = if (total > 0) (c.getLong(iDone).toFloat() / total).coerceIn(0f, 1f) else 0f
                        }
                        else -> newProgress[id] = -1f // بانتظار الشبكة أو Wi-Fi
                    }
                }
            }
        }
        // ما ألغاه المستخدم من الإشعار يختفي من DownloadManager
        failed += pending.keys - seen
        if (done.isNotEmpty() || failed.isNotEmpty()) {
            prefs.edit().apply { (done + failed).forEach { remove(it) } }.apply()
            failed.forEach { id -> fileFor(context, id)?.delete() }
        }
        _progress.value = newProgress
        if (done.isNotEmpty() || failed.isNotEmpty()) {
            _downloaded.update { (it + done.filter { id -> isDownloaded(context, id) }) - failed }
        }
    }

    /** للكتب التي يحفظها عارض PDF بنفسه. */
    fun markDownloaded(id: String) { _downloaded.update { it + id } }

    fun delete(context: Context, id: String) {
        val prefs = pendingPrefs(context)
        if (prefs.contains(id)) {
            val dmId = prefs.getLong(id, -1L)
            context.getSystemService(DownloadManager::class.java)?.let { runCatching { it.remove(dmId) } }
            prefs.edit().remove(id).apply()
        }
        fileFor(context, id)?.let { f ->
            f.delete()
            pruneEmptyDirs(f.parentFile, rootDir(context))
        }
        _downloaded.update { it - id }
        _progress.update { it - id }
    }

    fun deleteAll(context: Context) {
        val prefs = pendingPrefs(context)
        val dm = context.getSystemService(DownloadManager::class.java)
        prefs.all.values.forEach { v -> (v as? Long)?.let { id -> runCatching { dm?.remove(id) } } }
        prefs.edit().clear().apply()
        rootDir(context).deleteRecursively()
        _downloaded.value = emptySet()
        _progress.value = emptyMap()
    }

    private fun pruneEmptyDirs(dir: File?, stopAt: File) {
        var d = dir
        while (d != null && d != stopAt && d.isDirectory && (d.list()?.isEmpty() == true)) {
            d.delete(); d = d.parentFile
        }
    }

    fun entries(context: Context, ids: Set<String>): List<OfflineEntry> {
        val r = refs(context)
        return ids.mapNotNull { id -> r[id]?.let { OfflineEntry(it, fileFor(context, it)) } }
            .filter { it.file.exists() }
    }

    fun usageBytes(context: Context): Long =
        rootDir(context).walkTopDown().filter { it.isFile }.sumOf { it.length() }

    /** المساحة المتاحة في وحدة التخزين التي تُحفظ فيها المواد. */
    fun freeBytes(context: Context): Long = baseDir(context).usableSpace
}

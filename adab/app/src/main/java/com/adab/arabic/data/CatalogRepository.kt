package com.adab.arabic.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object CatalogRepository {
    private val json = Json { ignoreUnknownKeys = true }
    private val ARABIC_DIACRITICS = Regex("[\u064B-\u065F\u0670\u0640]")

    private val PODCAST_SERIES_IDS = setOf(
        "podcast_asmar", "podcast_atlal", "podcast_alsahood",
        "podcast_rouh_alqaseed", "podcast_bayt_alqaseed", "podcast_isaloo_altarikh",
        "podcast_taraneem", "podcast_adab_pod", "podcast_jawalan",
        "podcast_riwaq", "podcast_1001_sowt", "podcast_alf_qissa",
        "podcast_lisan_arabi", "podcast_mimma_qarat"
    )

    enum class DownloadKind { AUDIO, PDF, APK }

    @Volatile
    private var cachedIndexed: IndexedCatalog? = null

    fun normalizeArabic(input: String): String {
        if (input.isEmpty()) return ""
        val noDiacritics = ARABIC_DIACRITICS.replace(input, "")
        val sb = StringBuilder(noDiacritics.length)
        for (ch in noDiacritics) {
            sb.append(
                when (ch) {
                    'أ', 'إ', 'آ', 'ٱ' -> 'ا'
                    'ة' -> 'ه'
                    'ى' -> 'ي'
                    'ؤ' -> 'و'
                    'ئ' -> 'ي'
                    else -> ch.lowercaseChar()
                }
            )
        }
        return sb.toString()
    }

    suspend fun loadIndexedCatalog(context: Context): IndexedCatalog =
        cachedIndexed ?: withContext(Dispatchers.IO) {
            loadIndexedCatalogSync(context)
        }

    fun loadIndexedCatalogSync(context: Context): IndexedCatalog {
        cachedIndexed?.let { return it }
        synchronized(this) {
            cachedIndexed?.let { return it }
            val text = context.applicationContext.assets
                .open("catalog.json")
                .bufferedReader(Charsets.UTF_8)
                .use { it.readText() }
            val raw = json.decodeFromString<AdabCatalog>(text)
            val built = buildIndex(raw)
            cachedIndexed = built
            return built
        }
    }

    private fun buildIndex(raw: AdabCatalog): IndexedCatalog {
        val audioById = raw.audios.associateBy { it.id }
        val adabAudios = raw.audios.filter { it.category != "history" }
        val historyAudios = raw.audios.filter { it.category == "history" }
        val adabAudioBySeries = adabAudios.groupBy { it.seriesId }
        val historyAudioBySeries = historyAudios.groupBy { it.seriesId }

        val podcastSeries = adabAudioBySeries
            .filterKeys { it in PODCAST_SERIES_IDS }
            .entries.map { it.key to it.value }
        val heritageSeries = adabAudioBySeries
            .filterKeys { it !in PODCAST_SERIES_IDS }
            .entries.map { it.key to it.value }
        val historySeries = historyAudioBySeries
            .entries.map { it.key to it.value }

        val adabBooks = raw.books.filter { it.category != "history" }
        val historyBooks = raw.books.filter { it.category == "history" }
        val adabBookBySeries = adabBooks.groupBy { it.seriesId }
        val historyBookBySeries = historyBooks.groupBy { it.seriesId }

        val audioSearchKey = HashMap<String, String>(raw.audios.size * 2)
        raw.audios.forEach { a -> audioSearchKey[a.id] = normalizeArabic("${a.title} ${a.seriesTitle} ${a.author}") }
        val bookSearchKey = HashMap<String, String>(raw.books.size * 2)
        raw.books.forEach { b -> bookSearchKey[b.id] = normalizeArabic("${b.title} ${b.seriesTitle} ${b.author}") }

        return IndexedCatalog(
            raw = raw,
            audioById = audioById,
            adabAudios = adabAudios,
            historyAudios = historyAudios,
            adabAudioBySeries = adabAudioBySeries,
            historyAudioBySeries = historyAudioBySeries,
            podcastSeries = podcastSeries,
            heritageSeries = heritageSeries,
            historySeries = historySeries,
            adabBooks = adabBooks,
            historyBooks = historyBooks,
            adabBookBySeries = adabBookBySeries,
            historyBookBySeries = historyBookBySeries,
            audioSearchKey = audioSearchKey,
            bookSearchKey = bookSearchKey
        )
    }

    private fun extensionForAudio(item: AudioItem): String {
        val cleanUrl = item.url.lowercase().substringBefore("?")
        return when {
            cleanUrl.endsWith(".m4a") || item.format.equals("m4a", ignoreCase = true) -> "m4a"
            cleanUrl.endsWith(".ogg") || item.format.equals("ogg", ignoreCase = true) -> "ogg"
            else -> "mp3"
        }
    }

    fun offlineAudioFile(context: Context, item: AudioItem): File {
        val dir = File(context.applicationContext.filesDir, "offline_audio").apply { mkdirs() }
        return File(dir, "${item.id}.${extensionForAudio(item)}")
    }

    fun findExistingOfflineAudio(context: Context, id: String): File? {
        val dir = File(context.applicationContext.filesDir, "offline_audio")
        if (!dir.exists()) return null
        for (ext in listOf("m4a", "mp3", "ogg")) {
            val f = File(dir, "$id.$ext")
            if (f.exists() && f.length() > 0L) return f
        }
        return null
    }

    fun listOfflineAudioIds(context: Context): Set<String> {
        val dir = File(context.applicationContext.filesDir, "offline_audio")
        if (!dir.exists()) return emptySet()
        return dir.listFiles()
            ?.filter { it.isFile && it.length() > 0L && !it.name.endsWith(".tmp") }
            ?.map { it.name.substringBeforeLast(".") }
            ?.toSet()
            ?: emptySet()
    }

    fun deleteOfflineAudio(context: Context, id: String): Boolean {
        val dir = File(context.applicationContext.filesDir, "offline_audio")
        var ok = true
        for (ext in listOf("m4a", "mp3", "ogg")) {
            val f = File(dir, "$id.$ext")
            if (f.exists() && !f.delete()) ok = false
        }
        return ok
    }

    fun offlineBookFile(context: Context, id: String): File {
        val dir = File(context.applicationContext.filesDir, "offline_books").apply { mkdirs() }
        return File(dir, "$id.pdf")
    }

    fun listOfflineBookIds(context: Context): Set<String> {
        val dir = File(context.applicationContext.filesDir, "offline_books")
        if (!dir.exists()) return emptySet()
        return dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".pdf") && it.length() > 0L }
            ?.map { it.name.removeSuffix(".pdf") }
            ?.toSet()
            ?: emptySet()
    }

    fun deleteOfflineBook(context: Context, id: String): Boolean {
        val f = offlineBookFile(context, id)
        return !f.exists() || f.delete()
    }

    suspend fun downloadFileAtomically(
        urlStr: String,
        targetFile: File,
        expectedKind: DownloadKind,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _ -> }
    ) = withContext(Dispatchers.IO) {
        val tmpFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        if (tmpFile.exists()) tmpFile.delete()

        var currentUrl = urlStr
        var connection: HttpURLConnection? = null
        try {
            var redirects = 0
            while (true) {
                currentCoroutineContext().ensureActive()
                val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 20_000
                    readTimeout = 60_000
                    setRequestProperty("User-Agent", "AdabAndroid")
                }
                val code = conn.responseCode
                if (code in listOf(301, 302, 303, 307, 308)) {
                    val location = conn.getHeaderField("Location")
                        ?: throw IOException("تحويل HTTP دون رابط وجهة ($code)")
                    conn.disconnect()
                    if (++redirects > 6) throw IOException("تجاوز عدد التحويلات المسموح")
                    currentUrl = URL(URL(currentUrl), location).toString()
                    continue
                }
                if (code !in 200..299) {
                    conn.disconnect()
                    throw IOException("فشل التحميل برمز خادم: HTTP $code")
                }
                val contentType = (conn.contentType ?: "").lowercase()
                if (contentType.contains("text/html") ||
                    contentType.contains("text/plain") ||
                    contentType.contains("application/json") ||
                    contentType.contains("application/xml")
                ) {
                    conn.disconnect()
                    throw IOException("أعاد الخادم صفحة غير صالحة ($contentType)")
                }
                connection = conn
                break
            }

            val total = connection!!.contentLengthLong
            var downloaded = 0L
            var lastReportedPct = -1
            var headerValidated = false

            connection.inputStream.use { input ->
                tmpFile.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read == -1) break
                        if (!headerValidated && read >= 5) {
                            headerValidated = true
                            val head = String(buffer, 0, minOf(read, 64), Charsets.US_ASCII).trimStart().lowercase()
                            if (expectedKind == DownloadKind.PDF && !head.startsWith("%pdf-")) {
                                throw IOException("الملف المستلم ليس كتاب PDF صالحاً")
                            }
                            if (expectedKind == DownloadKind.APK && !head.startsWith("pk")) {
                                throw IOException("الملف المستلم ليس حزمة تطبيق صالحة")
                            }
                            if (expectedKind == DownloadKind.AUDIO &&
                                (head.startsWith("<html") || head.startsWith("<!doc") || head.startsWith("<?xml"))
                            ) {
                                throw IOException("الملف المستلم ليس ملفاً صوتياً صالحاً")
                            }
                        }
                        output.write(buffer, 0, read)
                        downloaded += read
                        if (total > 0L) {
                            val pct = ((downloaded * 100L) / total).toInt()
                            if (pct != lastReportedPct) {
                                lastReportedPct = pct
                                onProgress(downloaded, total)
                            }
                        }
                    }
                    output.flush()
                }
            }
            if (downloaded == 0L) {
                throw IOException("تم استلام ملف فارغ من الخادم")
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tmpFile.renameTo(targetFile)) {
                tmpFile.copyTo(targetFile, overwrite = true)
                tmpFile.delete()
            }
        } catch (e: Exception) {
            if (tmpFile.exists()) tmpFile.delete()
            throw e
        } finally {
            connection?.disconnect()
        }
    }

    fun savePosition(context: Context, key: String, value: Long) {
        context.applicationContext
            .getSharedPreferences("adab_progress", Context.MODE_PRIVATE)
            .edit()
            .putLong(key, value)
            .apply()
    }

    fun getPosition(context: Context, key: String): Long =
        context.applicationContext
            .getSharedPreferences("adab_progress", Context.MODE_PRIVATE)
            .getLong(key, 0L)

    private const val KEY_HEARD = "heard_ids"

    /** الحلقات التي سُمعت حتى آخرها (تظهر باهتة بعلامة ✓ في فهرس السلسلة). */
    fun getHeardIds(context: Context): Set<String> =
        context.applicationContext
            .getSharedPreferences("adab_progress", Context.MODE_PRIVATE)
            .getStringSet(KEY_HEARD, emptySet())?.toSet() ?: emptySet()

    @Synchronized
    fun markHeard(context: Context, id: String) {
        val prefs = context.applicationContext.getSharedPreferences("adab_progress", Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_HEARD, emptySet()) ?: emptySet()
        if (id in current) return
        prefs.edit().putStringSet(KEY_HEARD, current + id).putLong("audio_$id", 0L).apply()
    }

    fun saveLastAudioId(context: Context, id: String) {
        context.applicationContext
            .getSharedPreferences("adab_progress", Context.MODE_PRIVATE)
            .edit()
            .putString("last_audio_id", id)
            .apply()
    }

    fun getLastAudioId(context: Context): String? =
        context.applicationContext
            .getSharedPreferences("adab_progress", Context.MODE_PRIVATE)
            .getString("last_audio_id", null)

    /**
     * ينقل ما حمّله المستخدم في إصدارات 1.x (مجلد «أدب» بأقسامه) إلى تخزين هذا الإصدار،
     * ويحذف المرئيات المحمّلة لأن قسم المرئيات أُزيل. يُستدعى مرة واحدة من خيط خلفي.
     */
    fun migrateLegacyDownloads(context: Context) {
        val app = context.applicationContext
        val prefs = app.getSharedPreferences("adab_progress", Context.MODE_PRIVATE)
        if (prefs.getBoolean("legacy_migrated_v2", false)) return
        runCatching {
            val bases = listOfNotNull(app.getExternalFilesDir(null), app.filesDir)
            val roots = bases.map { File(it, "أدب") }.filter { it.isDirectory }
            if (roots.isNotEmpty()) {
                val catalog = loadIndexedCatalogSync(app)
                fun safe(s: String) = s.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ")
                    .replace(Regex("\\s+"), " ").trim().take(90)
                val audioByName = HashMap<String, AudioItem>()
                catalog.raw.audios.forEach { a ->
                    audioByName.putIfAbsent(safe(a.title), a)
                    audioByName["${safe(a.title)} (${a.id})"] = a
                }
                val bookByName = HashMap<String, BookItem>()
                catalog.raw.books.forEach { b ->
                    bookByName.putIfAbsent(safe(b.title), b)
                    bookByName["${safe(b.title)} (${b.id})"] = b
                }
                roots.forEach { root ->
                    root.walkTopDown().filter { it.isFile && it.length() > 0L && !it.name.endsWith(".part") }.forEach { f ->
                        val name = f.nameWithoutExtension
                        val ext = f.extension.lowercase()
                        when {
                            ext == "pdf" -> bookByName[name]?.let { b ->
                                val target = offlineBookFile(app, b.id)
                                if (!target.exists() && !f.renameTo(target)) runCatching { f.copyTo(target) }
                            }
                            ext in setOf("mp3", "m4a", "ogg") -> audioByName[name]?.let { a ->
                                val target = File(File(app.filesDir, "offline_audio").apply { mkdirs() }, "${a.id}.$ext")
                                if (findExistingOfflineAudio(app, a.id) == null && !f.renameTo(target)) runCatching { f.copyTo(target) }
                            }
                        }
                    }
                    root.deleteRecursively()
                }
            }
            app.getSharedPreferences("adab_downloads", Context.MODE_PRIVATE).edit().clear().apply()
        }
        prefs.edit().putBoolean("legacy_migrated_v2", true).apply()
    }
}

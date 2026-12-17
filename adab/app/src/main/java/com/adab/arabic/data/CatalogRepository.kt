package com.adab.arabic.data

import android.content.Context
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

object CatalogRepository {
    private val json = Json { ignoreUnknownKeys = true }
    @Volatile
    private var cached: AdabCatalog? = null

    fun loadCatalog(context: Context): AdabCatalog {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val text = context.assets.open("catalog.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            return normalize(json.decodeFromString<AdabCatalog>(text)).also { cached = it }
        }
    }

    /** «قول على قول»: البرنامج والمختارات الإذاعية و«متعة الحديث» في قائمة واحدة. */
    const val QAWL_SERIES_ID = "qawl_ala_qawl"
    private const val QAWL_SERIES_TITLE = "قول على قول – حسن سعيد الكرمي"
    private val QAWL_MERGED = setOf("qawl_ala_qawl", "qawl_ala_qawl_extra", "qawl_mutaat_alhadith")

    /** عناوين المجلدات القديمة للسلاسل المدموجة، لنقل ما حُفظ منها سابقًا. */
    val QAWL_OLD_FOLDERS = listOf("متعة الحديث – قول على قول", "قول على قول – مختارات إذاعية")

    private val firstNumber = Regex("\\d+")
    private val episodeNumber = Regex("الحلقة\\s*\\(?\\s*(\\d+)")

    /** ترتيب الاستماع لكل سلسلة صوتية (للتشغيل المتتابع وتحميل الحلقات التالية). */
    @Volatile
    private var playQueues: Map<String, List<String>> = emptyMap()

    fun playQueue(seriesId: String): List<String> = playQueues[seriesId].orEmpty()

    /** سلاسل مخزّنة في الفهرس من الأحدث إلى الأقدم (خلاصات البودكاست وما شابهها). */
    private val NEWEST_FIRST = setOf("hist_bidayah_nihayah", "hist_abdulaziz_owaid")

    private fun <T> isDescending(list: List<T>, titleOf: (T) -> String): Boolean {
        val nums = list.mapNotNull { firstNumber.find(titleOf(it))?.value?.toIntOrNull() }
        val up = nums.zipWithNext().count { (a, b) -> b > a }
        val down = nums.zipWithNext().count { (a, b) -> b < a }
        return nums.size >= 2 && nums.size * 10 >= list.size * 6 && down > up * 2
    }

    /**
     * كل سلسلة تُعرض وتُشغَّل من الأول إلى الآخر (الحلقة 1 أولًا).
     * البودكاست والسلاسل المخزّنة من الأحدث تُقلب، والباقي يبقى بترتيب الفهرس (وهو تصاعدي أصلًا).
     */
    private fun <T> firstToLast(items: List<T>, seriesOf: (T) -> String, titleOf: (T) -> String): List<T> {
        val groups = LinkedHashMap<String, MutableList<T>>()
        items.forEach { groups.getOrPut(seriesOf(it)) { mutableListOf() }.add(it) }
        return groups.flatMap { (sid, list) ->
            val reverse = sid.startsWith("podcast_") || sid in NEWEST_FIRST || isDescending(list, titleOf)
            val ordered = if (reverse) list.asReversed() else list
            // إذا حمل كل عنوان رقم «الحلقة N» تُرتب بالرقم نفسه، فلا تبقى حلقة في غير موضعها في الفهرس
            val eps = ordered.map { episodeNumber.find(titleOf(it))?.groupValues?.get(1)?.toIntOrNull() }
            if (ordered.size > 1 && eps.all { it != null }) ordered.indices.sortedBy { eps[it] }.map { ordered[it] } else ordered
        }
    }

    internal fun normalize(c: AdabCatalog): AdabCatalog {
        // 1) كل سلسلة من الأول إلى الآخر
        // 2) سلاسل «قول على قول» الثلاث في قائمة واحدة: البرنامج، ثم المختارات الإذاعية، ثم متعة الحديث
        val ordered = firstToLast(c.audios, { it.seriesId }, { it.title }).map {
            if (it.seriesId in QAWL_MERGED) it.copy(seriesId = QAWL_SERIES_ID, seriesTitle = QAWL_SERIES_TITLE) else it
        }
        val qawl = ordered.filter { it.seriesId == QAWL_SERIES_ID }
        val firstQawl = ordered.indexOfFirst { it.seriesId == QAWL_SERIES_ID }
        val audios = if (firstQawl < 0) ordered else ordered.filterNot { it.seriesId == QAWL_SERIES_ID }.toMutableList().apply {
            addAll(firstQawl.coerceAtMost(size), qawl)
        }
        // ترتيب الاستماع = ترتيب العرض، فالحلقة التالية هي التالية في القائمة
        val queues = LinkedHashMap<String, MutableList<String>>()
        audios.forEach { a -> queues.getOrPut(a.seriesId) { mutableListOf() }.add(a.id) }
        playQueues = queues
        return c.copy(
            audios = audios,
            videos = firstToLast(c.videos, { it.seriesId }, { it.title })
        )
    }

    /**
     * يحمّل الملف إلى ملف مؤقت ثم يعيد تسميته، فلا يبقى ملف ناقص إذا انقطع التحميل.
     * (كان الملف الناقص يُعامل كملف مكتمل في المرة التالية فيتعطل عارض PDF.)
     * يُستدعى خارج الخيط الرئيسي.
     */
    @Throws(IOException::class)
    fun download(url: String, target: File, onProgress: (Float) -> Unit = {}) {
        val tmp = File(target.parentFile, target.name + ".part")
        var conn: HttpURLConnection? = null
        try {
            var current = URL(url)
            var redirects = 0
            while (true) {
                conn = (current.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000
                    readTimeout = 30_000
                    instanceFollowRedirects = false
                    setRequestProperty("User-Agent", "Adab-Android")
                }
                val code = conn.responseCode
                if (code in 300..399 && redirects < 8) {
                    val loc = conn.getHeaderField("Location") ?: throw IOException("HTTP $code")
                    current = URL(current, loc)
                    conn.disconnect()
                    redirects++
                    continue
                }
                if (code !in 200..299) throw IOException("HTTP $code")
                break
            }
            val total = conn!!.contentLengthLong
            conn.inputStream.use { input ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    var done = 0L
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        out.write(buf, 0, n)
                        done += n
                        if (total > 0) onProgress(done.toFloat() / total)
                    }
                }
            }
            if (total > 0 && tmp.length() != total) throw IOException("تحميل ناقص")
            if (!tmp.renameTo(target)) throw IOException("تعذّر حفظ الملف")
        } finally {
            conn?.disconnect()
            if (tmp.exists()) tmp.delete()
        }
    }

    fun savePosition(context: Context, key: String, value: Long) {
        context.getSharedPreferences("adab_progress", Context.MODE_PRIVATE)
            .edit().putLong(key, value).apply()
    }

    fun getPosition(context: Context, key: String): Long =
        context.getSharedPreferences("adab_progress", Context.MODE_PRIVATE).getLong(key, 0L)
}

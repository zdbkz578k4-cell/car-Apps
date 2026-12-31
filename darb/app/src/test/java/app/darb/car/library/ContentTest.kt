package app.darb.car.library

import android.content.Context
import android.graphics.Bitmap
import app.darb.car.library.signs.Covers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.CopyOnWriteArrayList

/** The lists follow their sites, and never lose what they have to a site that's gone, late or wrong. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ar-rKW", application = android.app.Application::class)
class ContentTest {
    private lateinit var context: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val changed = CopyOnWriteArrayList<String>()
    private var now = 1_800_000_000_000L

    /** What was asked for, with the mark of the version that was sent along. */
    private val asked = CopyOnWriteArrayList<Pair<String, String?>>()
    private var site: (String, String?) -> Reply = { _, _ -> throw IOException("no network") }

    private class Reply(val code: Int, val body: String = "", val etag: String? = null, val bytes: ByteArray = body.toByteArray())

    @Before fun open() {
        context = RuntimeEnvironment.getApplication()
        Web.open = { url -> Call(url) }
    }

    @After fun close() = scope.cancel()

    private inner class Call(url: URL) : HttpURLConnection(url) {
        private var mark: String? = null
        private var agent: String? = null
        private val reply by lazy {
            assertEquals("Duroob/0.1 (Android)", agent)
            asked += url.toString() to mark
            site(url.toString(), mark)
        }

        override fun setRequestProperty(key: String, value: String) { if (key == "If-None-Match") mark = value; if (key == "User-Agent") agent = value }
        override fun getResponseCode() = reply.code
        override fun getHeaderField(name: String): String? = if (name == "ETag") reply.etag else null
        override fun getInputStream(): InputStream = ByteArrayInputStream(reply.bytes)
        override fun connect() = Unit
        override fun disconnect() = Unit
        override fun usingProxy() = false
    }

    private fun content() = Content(context, Places(), scope) { now }.also { content ->
        scope.launch(Dispatchers.Unconfined) { content.changes.collect { changed += it } }
        content.start()
    }

    private fun Content.now(): Library = runBlocking { withTimeout(10_000) { library() } }

    private fun until(what: String, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 10_000
        while (!condition()) {
            if (System.currentTimeMillis() > end) throw AssertionError("still not: $what; asked $asked, changed $changed")
            Thread.sleep(5)
        }
    }

    private fun asset(name: String) = context.assets.open("darb/$name").bufferedReader().readText()
    private fun file(name: String) = File(context.filesDir, "darb/$name")

    @Test fun `without a network everything the app carries is there`() {
        val library = content().now()
        for (section in Section.entries) assertTrue(section.id, library.list(section.id)!!.isNotEmpty())
        until("asked the sites") { asked.any { "radio-browser" in it.first } }
        Thread.sleep(100)
        assertTrue(changed.isEmpty())
        assertFalse(file("reciters.json").exists())
        assertTrue("all of it over https", asked.all { it.first.startsWith("https://") })
    }

    @Test fun `a new list of reciters takes the place of the old one, for a week`() {
        val reciters = asset("reciters.json")
        site = { url, _ -> if ("/reciters" in url) Reply(200, reciters.replaceFirst(Regex("\"name\":\\s*\"[^\"]+\""), "\"name\":\"قارئ جديد\"")) else throw IOException() }
        val content = content()
        until("the new list") { changed.contains("quran") }
        assertTrue(content.now().search("قارئ جديد").isNotEmpty())
        assertTrue(file("reciters.json").exists())
        // Its age is told by the file's date.
        file("reciters.json").setLastModified(now)

        asked.clear()
        assertTrue("it's there at the next start", content().now().search("قارئ جديد").isNotEmpty())
        until("the others are asked for again") { asked.any { "/radios" in it.first } }
        assertTrue(asked.none { "/reciters" in it.first })
        now += 8 * 24 * 3_600_000L
        content()
        until("and it is after a week") { asked.any { "/reciters" in it.first } }
    }

    @Test fun `an answer that isn't a list changes nothing`() {
        site = { _, _ -> Reply(200, "<html>الموقع تحت الصيانة</html>") }
        val content = content()
        until("asked everyone") { asked.count { "radio-browser" in it.first } == 4 }
        Thread.sleep(200)
        assertTrue(changed.isEmpty())
        assertFalse(file("reciters.json").exists())
        assertTrue(content.now().list("quran")!!.isNotEmpty())
    }

    @Test fun `the country's stations come after the Quran's, and stay`() {
        val stations = """[{"stationuuid":"0a1b2c3d-0000-4000-8000-000000000001","name":"إذاعة الرياض","url_resolved":"https://example.org/riyadh","lastcheckok":1},
            {"stationuuid":"0a1b2c3d-0000-4000-8000-000000000002","name":"MBC FM","url_resolved":"https://example.org/mbc","lastcheckok":1}]"""
        site = { url, _ -> if ("//de1." in url) Reply(200, stations) else throw IOException() }
        val content = content()
        until("the stations") { changed.contains("radio") }
        val shown = content.now().list("radio")!!.filter { it.id.startsWith("radio/rb-") }
        assertEquals(listOf("إذاعة الرياض", "MBC FM"), shown.map { it.title })
        assertEquals(setOf("إذاعات من الكويت"), shown.map { it.heading }.toSet())
        assertTrue("those of the country the phone is in", asked.map { it.first }.filter { "radio-browser" in it }.all { "/bycountrycodeexact/KW?" in it })
        site = { _, _ -> throw IOException() }
        assertEquals(2, content().now().list("radio")!!.count { it.id.startsWith("radio/rb-") })
    }

    private fun feed(vararg titles: String) = titles.withIndex().joinToString("", "<rss xmlns:itunes=\"http://www.itunes.com/dtds/podcast-1.0.dtd\"><channel>", "</channel></rss>") { (i, title) ->
        "<item><title>$title</title><enclosure url=\"https://example.org/new-$title.mp3\" type=\"audio/mpeg\"/><itunes:duration>1200</itunes:duration>" +
            "<pubDate>Mon, 0${8 - i} Jan 2029 10:00:00 +0300</pubDate></item>"
    }

    @Test fun `opening a podcast looks for new episodes, once in a while`() {
        site = { url, mark ->
            when {
                "mp3quran" in url || "radio-browser" in url || "mzstatic" in url -> throw IOException()
                mark == "v1" -> Reply(304)
                else -> Reply(200, feed("الحلقة الثانية", "الحلقة الأولى"), etag = "v1")
            }
        }
        val content = content()
        val show = content.now().list("podcast")!!.first { !it.plays }.id
        val before = content.now().list(show)!!.map { it.title }
        content.opened(show)
        until("the new episodes") { changed.contains(show) }
        val after = content.now().list(show)!!.map { it.title }
        assertEquals(listOf("الحلقة الثانية", "الحلقة الأولى"), after.take(2))
        assertEquals("the older ones are still there", before, after.drop(2))

        fun feeds() = asked.filter { "mp3quran" !in it.first && "radio-browser" !in it.first && "mzstatic" !in it.first }
        assertEquals(1, feeds().size)
        content.opened(show)
        Thread.sleep(200)
        assertEquals("not again so soon", 1, feeds().size)
        now += 4 * 3_600_000L
        content.opened(show)
        until("asked again after a while") { feeds().size == 2 }
        assertEquals("v1", feeds().last().second)
        Thread.sleep(200)
        content.opened(show)
        Thread.sleep(200)
        assertEquals("unchanged counts as read", 2, feeds().size)

        site = { _, _ -> throw IOException() }
        assertEquals("kept for the next start", after, content().now().list(show)!!.map { it.title })
        assertNotNull(content.now().queue(content.now().list(show)!!.first().id))
    }

    private fun covers() = asked.map { it.first }.filter { "mzstatic" in it }

    @Test fun `the covers are read with the first network there is, once`() {
        val picture = ByteArrayOutputStream().also { Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
        val content = content()
        content.now()
        until("tried, and gave up") { covers().size == 2 }
        Thread.sleep(200)
        assertEquals("a road without a network isn't asked for all of them", 2, covers().size)
        assertTrue(content.now().list("podcast")!!.none { it.plays })

        site = { url, _ -> if ("mzstatic" in url) Reply(200, bytes = picture) else throw IOException() }
        asked.clear()
        content.opened("podcast")
        until("the podcasts have them") { changed.contains("podcast") }
        val all = covers()
        assertEquals("each once", all.toSet().size, all.size)
        assertTrue("${all.size}", all.size > 10)
        assertTrue(content.now().list("podcast")!!.mapNotNull { it.art as? Art.Web }.all { Covers.kept(context, it.url) })
        asked.clear()
        content.opened("podcast")
        Thread.sleep(200)
        assertTrue("and never again", covers().isEmpty())
    }

    @Test fun `a list that isn't a podcast's asks nobody`() {
        val content = content()
        content.now()
        until("the start is over") { asked.count { "radio-browser" in it.first } == 4 && covers().size == 2 }
        Thread.sleep(100)
        asked.clear()
        for (id in listOf("darb", "quran", "quran/all", "radio", "podcast/none", "")) content.opened(id)
        Thread.sleep(300)
        assertTrue(asked.toString(), asked.isEmpty())
    }
}

package app.darb.car.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import app.darb.car.library.signs.Covers
import app.darb.car.library.signs.Finish
import app.darb.car.library.signs.Photos
import app.darb.car.library.signs.SignFace
import app.darb.car.library.signs.SignPainter
import app.darb.car.library.signs.SignProvider
import net.prototux.aare.media.ArtLoader
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** The library's own pictures, its photographs and what stands before its rows, for whoever shows them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ar", application = android.app.Application::class)
class SignsTest {
    private val context: Context = RuntimeEnvironment.getApplication()

    private fun sign(path: String): Bitmap? =
        context.contentResolver.openInputStream(Uri.parse("content://${SignProvider.AUTHORITY}/$path"))?.use(BitmapFactory::decodeStream)

    private fun refused(path: String) = try { sign(path); false } catch (e: FileNotFoundException) { true }

    /** The brightest of [picture] within [part] of its middle, 0 to 255: what's written on a row's sign is the only white on it. */
    private fun brightest(picture: Bitmap, part: Float): Int {
        val from = (picture.width * (1 - part) / 2).toInt()
        val to = picture.width - from
        return (from until to).maxOf { x -> (from until to).maxOf { y -> picture.getPixel(x, y).let { minOf(Color.red(it), Color.green(it), Color.blue(it)) } } }
    }

    private fun sum(picture: Bitmap) = IntArray(picture.width * picture.height).also { picture.getPixels(it, 0, picture.width, 0, 0, picture.width, picture.height) }.contentHashCode()

    private val looks = listOf("", "?look=titanium")

    @Test fun `every photograph is handed out, in the light of either look`() {
        val seen = HashSet<Int>()
        for (look in looks) for (section in Section.entries) for (which in Finish.CITY.photos(section).indices) {
            val path = "photo/${section.id}/$which$look"
            val photo = sign(path)
            assertNotNull(path, photo)
            assertEquals(path, 560 to 560, photo!!.width to photo.height)
            assertTrue("$path is its own", seen.add(sum(photo)))
        }
        assertEquals("no such look: the first one", sum(sign("photo/quran/3")!!), sum(sign("photo/quran/3?look=nonsense")!!))
        for (section in Section.entries) assertEquals("as many in each look", Finish.CITY.photos(section).size, Finish.TITANIUM.photos(section).size)
    }

    @Test fun `a photograph is no bigger than asked for, square or wide`() {
        for (finish in Finish.entries) for (section in Section.entries) for (photo in Finish.CITY.photos(section).indices.map { Art.Photo(section, it) }) {
            for (size in listOf(60, 130, 300, 560)) SignPainter.photo(context, photo, finish, size).let { assertEquals("$photo", size to size, it.width to it.height) }
            for (size in listOf(120, 200, 400)) SignPainter.photo(context, photo, finish, size, wide = true).let {
                assertEquals("$photo", size, it.width)
                assertEquals("$photo", 400f / 250, it.width.toFloat() / it.height, .02f)
            }
        }
    }

    @Test fun `the same surah has the same photograph always, the next one another`() {
        assertEquals(Art.Photo(Section.QURAN, 3), Photos.of(Section.QURAN, 18))
        for (surah in 1..113) assertNotEquals(Photos.of(Section.QURAN, surah), Photos.of(Section.QURAN, surah + 1))
        for (section in Section.entries) for (key in listOf(-7, 0, 5, Int.MAX_VALUE)) assertTrue(Photos.of(section, key).which in Finish.CITY.photos(section).indices)
    }

    @Test fun `every kind of row has its sign, whole and with something written on it`() {
        val seen = HashSet<Int>()
        for (look in looks) for (face in listOf("quran/2", "quran/18", "quran/114", "quran/م", "quran/letters", "adab/ك", "radio/radio", "radio/reciters", "radio/languages", "radio/ع", "podcast/A")) {
            val drawn = sign(face + look)
            assertNotNull(face, drawn)
            assertEquals(face, 192 to 192, drawn!!.width to drawn.height)
            for ((x, y) in listOf(0 to 0, 191 to 0, 0 to 191, 191 to 191)) {
                assertEquals("$face, to its corners", 255, Color.alpha(drawn.getPixel(x, y)))
                assertTrue("$face: white is read on it", drawn.getPixel(x, y).let { maxOf(Color.red(it), Color.green(it), Color.blue(it)) } < 200)
            }
            assertTrue("$face$look: ${brightest(drawn, .5f)}", brightest(drawn, .5f) > 235)
            assertTrue("$face$look is its own", seen.add(sum(drawn)))
        }
    }

    @Test fun `nothing else can be read through it, and nothing written`() {
        for (path in listOf("", "quran", "quran/", "quran/0", "quran/1234", "quran/unknown", "other/2", "quran/qawl_ala_qawl", "quran/2/3", "quran/..", "quran/..%2F..%2Fdarb", "../files/darb/places", "quran/%2Fetc",
            "photo", "photo/quran", "photo/quran/", "photo/quran/5", "photo/quran/-1", "photo/quran/+1", "photo/quran/01", "photo/quran/٣", "photo/other/0", "photo/radio/1", "photo/quran/0/0", "photo/quran/..")) {
            assertTrue(path, refused(path))
        }
        assertNull(SignFace.of(listOf("quran", "..")))
        assertTrue(runCatching { context.contentResolver.openOutputStream(Uri.parse("content://${SignProvider.AUTHORITY}/quran/2")) }.isFailure)
        assertEquals(0, context.contentResolver.delete(Uri.parse("content://${SignProvider.AUTHORITY}/quran/2"), null, null))
    }

    @Test fun `a picture of ours is known by its address, and only ours`() {
        val address = SignProvider.uri(Art.Photo(Section.ADAB, 2))
        assertEquals(Art.Photo(Section.ADAB, 2), SignProvider.photo(address))
        assertEquals("in either light", Art.Photo(Section.ADAB, 2), SignProvider.photo(SignProvider.dressed(address, Finish.TITANIUM)))
        assertNull(SignProvider.photo(SignProvider.uri(Art.Plate(Section.QURAN, "2"))))
        assertNull(SignProvider.photo(Uri.parse("content://com.example.other/photo/adab/2")))
        assertEquals("others' pictures stay as they are", Uri.parse("https://example.org/a.png"), SignProvider.dressed(Uri.parse("https://example.org/a.png"), Finish.TITANIUM))
    }

    private fun picture(width: Int, height: Int): ByteArray = ByteArrayOutputStream().also { out ->
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.rgb(20, 90, 160)) }.compress(Bitmap.CompressFormat.PNG, 100, out)
    }.toByteArray()

    private class Answer(url: URL, val bytes: ByteArray?) : HttpURLConnection(url) {
        override fun getResponseCode() = if (bytes == null) 404 else 200
        override fun getInputStream() = ByteArrayInputStream(bytes!!)
        override fun connect() = Unit
        override fun disconnect() = Unit
        override fun usingProxy() = false
    }

    @Test fun `a show has a photograph until its cover is here, small, for good`() {
        val cover = Art.Web("https://example.org/covers/3000.png", Art.Photo(Section.PODCAST, 0))
        Web.open = { Answer(it, picture(3000, 2000)) }
        assertEquals(SignProvider.uri(cover.until), Covers.uri(context, cover))
        assertTrue(Covers.fetch(context, cover.url))
        Web.open = { throw IOException("no network") }
        val address = Covers.uri(context, cover)
        assertNotEquals("another address, so what was kept of the photograph isn't taken for it", SignProvider.uri(cover.until), address)
        val read = context.contentResolver.openInputStream(address)!!.use(BitmapFactory::decodeStream)
        assertEquals(512 to 341, read.width to read.height)
        assertEquals("image/jpeg", context.contentResolver.getType(address))
        assertTrue(ArtLoader.allowed(context, address, context.packageName))
        assertFalse(ArtLoader.allowed(context, address, "com.example.other"))
    }

    @Test fun `an answer that's no picture is no cover`() {
        val url = "https://example.org/covers/none.jpg"
        Web.open = { Answer(it, "<html>not here</html>".toByteArray()) }
        assertFalse(Covers.fetch(context, url))
        Web.open = { Answer(it, null) }
        assertFalse(Covers.fetch(context, url))
        assertFalse(Covers.kept(context, url))
        assertFalse("only over https", Covers.fetch(context, "http://example.org/a.png"))
        for (path in listOf("cover/", "cover/x", "cover/..", "cover/${"0".repeat(40)}", "cover/..%2Fplaces", "cover/${"0".repeat(40)}/x")) assertTrue(path, refused(path))
    }

    @Test fun `the car screen opens them for the library alone`() {
        val sign = SignProvider.uri(Art.Plate(Section.QURAN, "2"))
        assertTrue(ArtLoader.allowed(context, sign, context.packageName))
        assertFalse("another app can't point at our pictures", ArtLoader.allowed(context, sign, "com.example.other"))
        assertFalse("nor the library at our other providers", ArtLoader.allowed(context, Uri.parse("content://${context.packageName}.car/x"), context.packageName))
    }
}

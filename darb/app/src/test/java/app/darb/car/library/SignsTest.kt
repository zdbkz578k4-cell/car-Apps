package app.darb.car.library

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import app.darb.car.library.signs.Covers
import app.darb.car.library.signs.SignFace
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

/** The library's small signs, drawn on the phone for whoever shows its lists. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ar", application = android.app.Application::class)
class SignsTest {
    private val context: Context = RuntimeEnvironment.getApplication()

    private fun sign(path: String): Bitmap? =
        context.contentResolver.openInputStream(Uri.parse("content://${SignProvider.AUTHORITY}/$path"))?.use(BitmapFactory::decodeStream)

    private fun refused(path: String) = try { sign(path); false } catch (e: FileNotFoundException) { true }

    @Test fun `every kind of sign is drawn, in its section's paint`() {
        val faces = listOf("quran/2", "quran/18", "quran/114", "quran/م", "quran/letters", "podcast/ف", "adab/ك", "radio/radio", "radio/reciters", "radio/languages", "radio/ع", "podcast/A")
        val folder = System.getProperty("darb.signs")?.let(::File)?.also { it.mkdirs() }
        for (face in faces) {
            val drawn = sign(face)
            assertNotNull(face, drawn)
            assertEquals(face, 288, drawn!!.width)
            // The corners are outside the sign, its face between edge and lettering is painted.
            assertEquals(face, 0, Color.alpha(drawn.getPixel(0, 0)))
            assertEquals(face, 255, Color.alpha(drawn.getPixel(144, 30)))
            folder?.let { File(it, face.replace('/', '_') + ".png").outputStream().use { out -> drawn.compress(Bitmap.CompressFormat.PNG, 100, out) } }
        }
        assertNotEquals("green for the Quran, blue for podcasts", sign("quran/2")!!.getPixel(144, 30), sign("podcast/2")!!.getPixel(144, 30))
    }

    @Test fun `nothing else can be read through it, and nothing written`() {
        for (path in listOf("", "quran", "quran/", "quran/0", "quran/1234", "quran/unknown", "other/2", "quran/2/3", "quran/..", "quran/..%2F..%2Fdarb", "../files/darb/places", "quran/%2Fetc")) {
            assertTrue(path, refused(path))
        }
        assertNull(SignFace.of(listOf("quran", "..")))
        assertTrue(runCatching { context.contentResolver.openOutputStream(Uri.parse("content://${SignProvider.AUTHORITY}/quran/2")) }.isFailure)
        assertEquals(0, context.contentResolver.delete(Uri.parse("content://${SignProvider.AUTHORITY}/quran/2"), null, null))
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

    @Test fun `a show has its sign until its cover is here, small, for good`() {
        val cover = Art.Web("https://example.org/covers/3000.png", Art.Plate(Section.PODCAST, "ف"))
        Web.open = { Answer(it, picture(3000, 2000)) }
        assertEquals(SignProvider.uri(cover.until), Covers.uri(context, cover))
        assertTrue(Covers.fetch(context, cover.url))
        Web.open = { throw IOException("no network") }
        val address = Covers.uri(context, cover)
        assertNotEquals("another address, so what was kept of the sign isn't taken for it", SignProvider.uri(cover.until), address)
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

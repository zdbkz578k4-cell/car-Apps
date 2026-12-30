package app.darb.car.library.signs

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import app.darb.car.library.Art
import app.darb.car.library.Web
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The podcasts' covers: read from the web once, made small and kept, so they're there on a road
 * without a network. Until then a show has a photograph of ours. [SignProvider] hands them out.
 */
internal object Covers {
    const val PATH = "cover"
    private const val SIZE = 512
    private val NAME = Regex("[0-9a-f]{40}")

    private fun name(url: String) = MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
    private fun at(context: Context, name: String) = File(context.filesDir, "darb/covers/$name.jpg")

    private val count = MutableStateFlow(0)

    /** Counts up when a cover has come: whoever shows a photograph in its place looks again. */
    val come: StateFlow<Int> = count

    fun kept(context: Context, url: String): Boolean = at(context, name(url)).exists()

    /** The kept cover an address ends in, or null. */
    fun file(context: Context, name: String): File? = if (NAME.matches(name)) at(context, name).takeIf(File::exists) else null

    /** The address of [cover], or of the photograph that stands for it while it isn't here. */
    fun uri(context: Context, cover: Art.Web): Uri = if (!kept(context, cover.url)) SignProvider.uri(cover.until)
        else Uri.Builder().scheme(ContentResolver.SCHEME_CONTENT).authority(SignProvider.AUTHORITY).appendPath(PATH).appendPath(name(cover.url)).build()

    /** Reads the cover at [url] and keeps it. Blocking; false if that didn't work. */
    fun fetch(context: Context, url: String): Boolean {
        val cover = (Web.get(url) { small(it.readBytes()) } as? Web.Answer.New)?.value ?: return false
        return runCatching {
            val file = at(context, name(url))
            file.parentFile?.mkdirs()
            val part = File(file.path + ".part")
            part.outputStream().use { cover.compress(Bitmap.CompressFormat.JPEG, 88, it) } && part.renameTo(file)
        }.getOrDefault(false).also { cover.recycle(); if (it) count.update(Int::inc) }
    }

    /** As big as a car's screen shows it at the most; publishers' own are often of 3000 pixels. */
    private fun small(bytes: ByteArray): Bitmap? {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, size)
        val longest = max(size.outWidth, size.outHeight)
        if (longest <= 0) return null
        var sample = 1
        while (longest / (sample * 2) >= SIZE) sample *= 2
        val read = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val scale = SIZE.toFloat() / max(read.width, read.height)
        if (scale >= 1f) return read
        return Bitmap.createScaledBitmap(read, (read.width * scale).roundToInt().coerceAtLeast(1), (read.height * scale).roundToInt().coerceAtLeast(1), true)
    }
}

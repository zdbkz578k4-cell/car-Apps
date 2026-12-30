package app.darb.car.library.signs

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.graphics.Bitmap
import android.net.Uri
import android.os.ParcelFileDescriptor
import app.darb.car.library.Art
import net.prototux.aare.BuildConfig
import java.io.File
import java.io.FileNotFoundException

/**
 * The library's pictures, for whoever shows it: Darb's car screen, the phone's own player, or
 * Android Auto. The library's own are made when they're first asked for and kept in the cache (see
 * [SignPainter]); a show's own cover is one of those already here (see [Covers]). Read only.
 */
class SignProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw FileNotFoundException("read only")
        val context = context ?: throw FileNotFoundException("not ready")
        val file = cover(uri) ?: made(context, uri, Finish.of(uri.getQueryParameter(FINISH))) ?: throw FileNotFoundException("no such picture")
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    private fun cover(uri: Uri): File? {
        val parts = uri.pathSegments
        return if (parts.size == 2 && parts[0] == Covers.PATH) context?.let { Covers.file(it, parts[1]) } else null
    }

    /** The file of a photograph or of a row's sign, made now if it isn't there; null if there's no such picture. */
    private fun made(context: Context, uri: Uri, finish: Finish): File? {
        val photo = Photos.of(uri.pathSegments)
        val sign = if (photo == null) SignFace.of(uri.pathSegments) ?: return null else null
        val name = if (photo != null) "${Photos.PATH}-${photo.section.id}-${photo.which}" else sign!!.file
        val file = File(context.cacheDir, "$FOLDER/$LOOK-$name-${finish.name.lowercase()}.jpg")
        synchronized(this) {
            if (!file.exists()) {
                file.parentFile?.run { mkdirs(); listFiles { old -> !old.name.startsWith("$LOOK-") }?.forEach(File::delete) }
                val part = File(file.path + ".part")
                val bitmap = if (photo != null) SignPainter.photo(context, photo, finish) else SignPainter.row(context, sign!!, finish)
                part.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it) }
                bitmap.recycle()
                if (!part.renameTo(file)) throw FileNotFoundException("couldn't keep the picture")
            }
        }
        return file
    }

    private fun known(uri: Uri) = Photos.of(uri.pathSegments) != null || SignFace.of(uri.pathSegments) != null || cover(uri) != null

    override fun getType(uri: Uri): String? = if (known(uri)) "image/jpeg" else null
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        /** As the manifest has it. */
        const val AUTHORITY = BuildConfig.APPLICATION_ID + ".signs"
        const val FOLDER = "signs"

        /** Goes up when the pictures are made differently, so none is left as it was. */
        private const val LOOK = 4

        /** Whose light a picture is in, by its name (see [Finish]). */
        private const val FINISH = "look"

        private fun address() = Uri.Builder().scheme(ContentResolver.SCHEME_CONTENT).authority(AUTHORITY)
        fun uri(plate: Art.Plate): Uri = address().appendPath(plate.section.id).appendPath(plate.face).build()
        fun uri(photo: Art.Photo): Uri = address().appendPath(Photos.PATH).appendPath(photo.section.id).appendPath(photo.which.toString()).build()

        /** The photograph at [uri], if it's one of ours. */
        internal fun photo(uri: Uri): Art.Photo? = if (uri.authority == AUTHORITY) Photos.of(uri.pathSegments) else null

        /** [uri] as it is, but a picture of ours in the light of [finish]: for the car's screen, in the look it has. */
        internal fun dressed(uri: Uri, finish: Finish): Uri = if (uri.authority != AUTHORITY || uri.pathSegments.firstOrNull() == Covers.PATH) uri
            else uri.buildUpon().clearQuery().appendQueryParameter(FINISH, finish.name.lowercase()).build()
    }
}

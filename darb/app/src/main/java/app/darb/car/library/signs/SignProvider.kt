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
 * Android Auto. A sign is drawn when it's first asked for and kept in the cache; a cover is one of
 * those already here (see [Covers]). Read only.
 */
class SignProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        if (mode != "r") throw FileNotFoundException("read only")
        val context = context ?: throw FileNotFoundException("not ready")
        val file = cover(uri) ?: sign(context, SignFace.of(uri.pathSegments) ?: throw FileNotFoundException("no such sign"))
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    private fun cover(uri: Uri): File? {
        val parts = uri.pathSegments
        return if (parts.size == 2 && parts[0] == Covers.PATH) context?.let { Covers.file(it, parts[1]) } else null
    }

    private fun sign(context: Context, sign: SignFace): File {
        val file = File(context.cacheDir, "$FOLDER/${sign.file}")
        synchronized(this) {
            if (!file.exists()) {
                file.parentFile?.mkdirs()
                val part = File(file.path + ".part")
                val bitmap = SignPainter.paint(context, sign)
                part.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                bitmap.recycle()
                if (!part.renameTo(file)) throw FileNotFoundException("couldn't keep the sign")
            }
        }
        return file
    }

    override fun getType(uri: Uri): String? = if (SignFace.of(uri.pathSegments) != null) "image/png" else if (cover(uri) != null) "image/jpeg" else null
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0

    companion object {
        /** As the manifest has it. */
        const val AUTHORITY = BuildConfig.APPLICATION_ID + ".signs"
        const val FOLDER = "signs"

        fun uri(plate: Art.Plate): Uri = Uri.Builder().scheme(ContentResolver.SCHEME_CONTENT).authority(AUTHORITY)
            .appendPath(plate.section.id).appendPath(plate.face).build()
    }
}

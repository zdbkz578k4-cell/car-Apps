package com.adab.arabic.audio

import android.content.ContentProvider
import android.content.ContentValues
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.net.Uri
import com.adab.arabic.R
import com.adab.arabic.data.Artwork

/**
 * يقدّم صور السلاسل عبر content:// بدل تمرير بايتات الصورة داخل كل عنصر.
 * Android Auto يطلب صوره عبر content:// ، وتمرير البايتات مع سلسلة من 301 حلقة
 * كان يتجاوز حد Binder (1MB) فيُسقط التصفح في السيارة.
 */
class ArtworkProvider : ContentProvider() {

    companion object {
        fun uriFor(packageName: String, name: String): Uri = Artwork.uri(packageName, name)
    }

    override fun onCreate(): Boolean = true

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        val name = uri.lastPathSegment?.removeSuffix(".jpg") ?: return null
        val resId = Artwork.RES[name] ?: R.drawable.art_adab_default
        return context?.resources?.openRawResourceFd(resId)
    }

    override fun getType(uri: Uri): String = "image/jpeg"
    override fun query(uri: Uri, p: Array<out String>?, s: String?, a: Array<out String>?, o: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<out String>?): Int = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<out String>?): Int = 0
}

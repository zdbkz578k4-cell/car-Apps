package com.adab.arabic.audio

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.adab.arabic.R
import com.adab.arabic.ui.SeriesArtwork
import java.io.File
import java.io.FileNotFoundException

class AdabArtworkProvider : ContentProvider() {
    companion object {
        const val AUTHORITY = "com.adab.arabic.artwork"

        fun uriForSeries(seriesId: String): Uri =
            uriForRes(SeriesArtwork.resForSeries(seriesId))

        fun uriForRes(resId: Int): Uri =
            Uri.parse("content://$AUTHORITY/${nameForRes(resId)}")

        private fun nameForRes(resId: Int): String = when (resId) {
            R.drawable.art_asmar -> "art_asmar"
            R.drawable.art_atlal -> "art_atlal"
            R.drawable.art_sahood -> "art_sahood"
            R.drawable.art_rouh -> "art_rouh"
            R.drawable.art_maqamat -> "art_maqamat"
            R.drawable.art_bayt -> "art_bayt"
            R.drawable.art_history -> "art_history"
            R.drawable.art_taraneem -> "art_taraneem"
            R.drawable.art_adab_pod -> "art_adab_pod"
            R.drawable.art_jawalan -> "art_jawalan"
            R.drawable.art_riwaq -> "art_riwaq"
            R.drawable.art_1001_sowt -> "art_1001_sowt"
            R.drawable.art_alf_qissa -> "art_alf_qissa"
            R.drawable.art_lisan -> "art_lisan"
            R.drawable.art_mimma -> "art_mimma"
            R.drawable.art_bidayah -> "art_bidayah"
            R.drawable.art_owaid -> "art_owaid"
            R.drawable.art_history_tab -> "art_history_tab"
            R.drawable.art_qawl -> "art_qawl"
            R.drawable.art_downloads -> "art_downloads"
            R.drawable.art_s_amthal -> "art_s_amthal"
            R.drawable.art_s_andalus_sarjani -> "art_s_andalus_sarjani"
            R.drawable.art_s_andalus_suwaidan -> "art_s_andalus_suwaidan"
            R.drawable.art_s_atahiyah -> "art_s_atahiyah"
            R.drawable.art_s_ayyam -> "art_s_ayyam"
            R.drawable.art_s_bukhala -> "art_s_bukhala"
            R.drawable.art_s_islamic -> "art_s_islamic"
            R.drawable.art_s_kamali -> "art_s_kamali"
            R.drawable.art_s_kamil -> "art_s_kamil"
            R.drawable.art_s_khaldun -> "art_s_khaldun"
            R.drawable.art_s_muallaqat_faisal -> "art_s_muallaqat_faisal"
            R.drawable.art_s_muallaqat_shanqiti -> "art_s_muallaqat_shanqiti"
            R.drawable.art_s_sarjani -> "art_s_sarjani"
            R.drawable.art_s_zurraf -> "art_s_zurraf"
            else -> "art_adab_default"
        }

        private fun resForName(name: String): Int? = when (name) {
            "art_asmar" -> R.drawable.art_asmar
            "art_atlal" -> R.drawable.art_atlal
            "art_sahood" -> R.drawable.art_sahood
            "art_rouh" -> R.drawable.art_rouh
            "art_maqamat" -> R.drawable.art_maqamat
            "art_bayt" -> R.drawable.art_bayt
            "art_history" -> R.drawable.art_history
            "art_taraneem" -> R.drawable.art_taraneem
            "art_adab_pod" -> R.drawable.art_adab_pod
            "art_jawalan" -> R.drawable.art_jawalan
            "art_riwaq" -> R.drawable.art_riwaq
            "art_1001_sowt" -> R.drawable.art_1001_sowt
            "art_alf_qissa" -> R.drawable.art_alf_qissa
            "art_lisan" -> R.drawable.art_lisan
            "art_mimma" -> R.drawable.art_mimma
            "art_bidayah" -> R.drawable.art_bidayah
            "art_owaid" -> R.drawable.art_owaid
            "art_history_tab" -> R.drawable.art_history_tab
            "art_qawl" -> R.drawable.art_qawl
            "art_downloads" -> R.drawable.art_downloads
            "art_s_amthal" -> R.drawable.art_s_amthal
            "art_s_andalus_sarjani" -> R.drawable.art_s_andalus_sarjani
            "art_s_andalus_suwaidan" -> R.drawable.art_s_andalus_suwaidan
            "art_s_atahiyah" -> R.drawable.art_s_atahiyah
            "art_s_ayyam" -> R.drawable.art_s_ayyam
            "art_s_bukhala" -> R.drawable.art_s_bukhala
            "art_s_islamic" -> R.drawable.art_s_islamic
            "art_s_kamali" -> R.drawable.art_s_kamali
            "art_s_kamil" -> R.drawable.art_s_kamil
            "art_s_khaldun" -> R.drawable.art_s_khaldun
            "art_s_muallaqat_faisal" -> R.drawable.art_s_muallaqat_faisal
            "art_s_muallaqat_shanqiti" -> R.drawable.art_s_muallaqat_shanqiti
            "art_s_sarjani" -> R.drawable.art_s_sarjani
            "art_s_zurraf" -> R.drawable.art_s_zurraf
            "art_adab_default" -> R.drawable.art_adab_default
            else -> null
        }
    }

    override fun onCreate(): Boolean = true

    override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor {
        val ctx = context ?: throw FileNotFoundException("No context")
        if (mode.contains('w') || mode.contains('a')) throw SecurityException("read-only")
        // الاسم يُقبل فقط من القائمة المعروفة، فلا يمكن لمسار مصنوع أن يصل إلى ملفات أخرى
        val requested = uri.lastPathSegment
        val resId = requested?.let { resForName(it) } ?: R.drawable.art_adab_default
        val name = if (requested != null && resForName(requested) != null) requested else "art_adab_default"
        val cacheDir = File(ctx.cacheDir, "artwork").apply { mkdirs() }
        val file = File(cacheDir, "$name.jpg")
        if (!file.exists() || file.length() == 0L) {
            synchronized(AdabArtworkProvider::class.java) {
                if (!file.exists() || file.length() == 0L) {
                    val tmp = File(cacheDir, "$name.jpg.tmp")
                    ctx.resources.openRawResource(resId).use { input ->
                        tmp.outputStream().use { output -> input.copyTo(output) }
                    }
                    if (!tmp.renameTo(file)) { tmp.copyTo(file, overwrite = true); tmp.delete() }
                }
            }
        }
        return ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun getType(uri: Uri): String = "image/jpeg"
    override fun query(uri: Uri, p: Array<out String>?, s: String?, sa: Array<out String>?, so: String?): Cursor? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, sa: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, s: String?, sa: Array<out String>?): Int = 0
}

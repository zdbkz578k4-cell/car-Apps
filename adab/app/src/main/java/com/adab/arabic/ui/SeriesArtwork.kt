package com.adab.arabic.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.adab.arabic.R
import java.util.concurrent.ConcurrentHashMap

object SeriesArtwork {
    private val thumbCache = ConcurrentHashMap<Int, ImageBitmap>()
    private val largeCache = ConcurrentHashMap<Int, ImageBitmap>()

    @DrawableRes
    fun resForSeries(seriesId: String): Int = when {
        seriesId == "podcast_asmar" -> R.drawable.art_asmar
        seriesId == "podcast_atlal" -> R.drawable.art_atlal
        seriesId == "podcast_alsahood" -> R.drawable.art_sahood
        seriesId == "podcast_rouh_alqaseed" -> R.drawable.art_rouh
        seriesId == "podcast_maqamat_hariri" -> R.drawable.art_maqamat
        seriesId == "podcast_bayt_alqaseed" -> R.drawable.art_bayt
        seriesId == "podcast_isaloo_altarikh" -> R.drawable.art_history
        seriesId == "podcast_taraneem" -> R.drawable.art_taraneem
        seriesId == "podcast_adab_pod" -> R.drawable.art_adab_pod
        seriesId == "podcast_jawalan" -> R.drawable.art_jawalan
        seriesId == "podcast_riwaq" -> R.drawable.art_riwaq
        seriesId == "podcast_1001_sowt" -> R.drawable.art_1001_sowt
        seriesId == "podcast_alf_qissa" -> R.drawable.art_alf_qissa
        seriesId == "podcast_lisan_arabi" -> R.drawable.art_lisan
        seriesId == "podcast_mimma_qarat" -> R.drawable.art_mimma
        seriesId == "hist_bidayah_nihayah" -> R.drawable.art_bidayah
        seriesId == "hist_abdulaziz_owaid" -> R.drawable.art_owaid
        seriesId == "muallaqat_faisal" -> R.drawable.art_s_muallaqat_faisal
        seriesId == "alkamil_mubarrad" -> R.drawable.art_s_kamil
        seriesId == "abu_alatahiyah" -> R.drawable.art_s_atahiyah
        seriesId == "sharh_muallaqat_shanqiti" -> R.drawable.art_s_muallaqat_shanqiti
        seriesId == "ayyam_alarab_jahiliyyah" -> R.drawable.art_s_ayyam
        seriesId == "qisas_alamthal_alarab" -> R.drawable.art_s_amthal
        seriesId == "akhbar_alarab_kamali" -> R.drawable.art_s_kamali
        seriesId == "albukhala_jahiz" -> R.drawable.art_s_bukhala
        seriesId == "akhbar_alzurraf" -> R.drawable.art_s_zurraf
        seriesId == "hist_andalus_sarjani" -> R.drawable.art_s_andalus_sarjani
        seriesId == "hist_andalus_suwaidan" -> R.drawable.art_s_andalus_suwaidan
        seriesId == "hist_islamic_mahmoud" -> R.drawable.art_s_islamic
        seriesId == "hist_muqaddimah_khaldun" -> R.drawable.art_s_khaldun
        seriesId == "hist_sarjani_encyclopedia" -> R.drawable.art_s_sarjani
        seriesId.startsWith("hist_") -> R.drawable.art_history_tab
        seriesId in setOf("qawl_ala_qawl", "qawl_ala_qawl_extra", "qawl_mutaat_alhadith") -> R.drawable.art_qawl
        else -> R.drawable.art_adab_default
    }

    fun thumbnailFor(context: Context, @DrawableRes resId: Int): ImageBitmap =
        thumbCache.getOrPut(resId) {
            decodeScaled(context, resId, targetPx = 128).asImageBitmap()
        }

    fun largeFor(context: Context, @DrawableRes resId: Int): ImageBitmap =
        largeCache.getOrPut(resId) {
            decodeScaled(context, resId, targetPx = 512).asImageBitmap()
        }

    private fun decodeScaled(context: Context, @DrawableRes resId: Int, targetPx: Int): Bitmap {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.applicationContext.resources, resId, opts)
        var sample = 1
        while (opts.outWidth / (sample * 2) >= targetPx && opts.outHeight / (sample * 2) >= targetPx) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val bmp = BitmapFactory.decodeResource(context.applicationContext.resources, resId, decodeOpts)
        return if (bmp.width > targetPx || bmp.height > targetPx) {
            val scaled = Bitmap.createScaledBitmap(bmp, targetPx, targetPx, true)
            if (scaled !== bmp) bmp.recycle()
            scaled
        } else bmp
    }
}

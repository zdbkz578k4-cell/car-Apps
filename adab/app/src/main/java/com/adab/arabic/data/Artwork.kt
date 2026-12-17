package com.adab.arabic.data

import android.net.Uri
import androidx.annotation.DrawableRes
import com.adab.arabic.R

/** صورة كل سلسلة: مصدر واحد للتطبيق ولـ Android Auto. */
object Artwork {
    private val SERIES = mapOf(
        "podcast_asmar" to "art_asmar",
        "podcast_atlal" to "art_atlal",
        "podcast_alsahood" to "art_sahood",
        "podcast_rouh_alqaseed" to "art_rouh",
        "podcast_maqamat_hariri" to "art_maqamat",
        "podcast_bayt_alqaseed" to "art_bayt",
        "podcast_isaloo_altarikh" to "art_history",
        "hist_bidayah_nihayah" to "art_bidayah",
        "hist_abdulaziz_owaid" to "art_owaid",
        "qawl_ala_qawl" to "art_qawl",
        "qawl_ala_qawl_extra" to "art_qawl",
        "qawl_mutaat_alhadith" to "art_s_mutaat",
        "muallaqat_faisal" to "art_s_muallaqat_faisal",
        "alkamil_mubarrad" to "art_s_kamil",
        "abu_alatahiyah" to "art_s_atahiyah",
        "sharh_muallaqat_shanqiti" to "art_s_muallaqat_shanqiti",
        "ayyam_alarab_jahiliyyah" to "art_s_ayyam",
        "qisas_alamthal_alarab" to "art_s_amthal",
        "akhbar_alarab_kamali" to "art_s_kamali",
        "albukhala_jahiz" to "art_s_bukhala",
        "akhbar_alzurraf" to "art_s_zurraf",
        "hist_andalus_sarjani" to "art_s_andalus_sarjani",
        "hist_andalus_suwaidan" to "art_s_andalus_suwaidan",
        "hist_islamic_mahmoud" to "art_s_islamic",
        "hist_muqaddimah_khaldun" to "art_s_khaldun",
        "hist_sarjani_encyclopedia" to "art_s_sarjani"
    )

    val RES: Map<String, Int> = mapOf(
        "art_adab_default" to R.drawable.art_adab_default,
        "art_asmar" to R.drawable.art_asmar,
        "art_atlal" to R.drawable.art_atlal,
        "art_bayt" to R.drawable.art_bayt,
        "art_bidayah" to R.drawable.art_bidayah,
        "art_downloads" to R.drawable.art_downloads,
        "art_history" to R.drawable.art_history,
        "art_history_tab" to R.drawable.art_history_tab,
        "art_maqamat" to R.drawable.art_maqamat,
        "art_owaid" to R.drawable.art_owaid,
        "art_qawl" to R.drawable.art_qawl,
        "art_rouh" to R.drawable.art_rouh,
        "art_s_amthal" to R.drawable.art_s_amthal,
        "art_s_andalus_sarjani" to R.drawable.art_s_andalus_sarjani,
        "art_s_andalus_suwaidan" to R.drawable.art_s_andalus_suwaidan,
        "art_s_atahiyah" to R.drawable.art_s_atahiyah,
        "art_s_ayyam" to R.drawable.art_s_ayyam,
        "art_s_bukhala" to R.drawable.art_s_bukhala,
        "art_s_islamic" to R.drawable.art_s_islamic,
        "art_s_kamali" to R.drawable.art_s_kamali,
        "art_s_kamil" to R.drawable.art_s_kamil,
        "art_s_khaldun" to R.drawable.art_s_khaldun,
        "art_s_muallaqat_faisal" to R.drawable.art_s_muallaqat_faisal,
        "art_s_muallaqat_shanqiti" to R.drawable.art_s_muallaqat_shanqiti,
        "art_s_mutaat" to R.drawable.art_s_mutaat,
        "art_s_sarjani" to R.drawable.art_s_sarjani,
        "art_s_zurraf" to R.drawable.art_s_zurraf,
        "art_sahood" to R.drawable.art_sahood
    )

    fun nameFor(seriesId: String): String =
        SERIES[seriesId] ?: if (seriesId.startsWith("hist_")) "art_history_tab" else "art_adab_default"

    @DrawableRes
    fun resFor(seriesId: String): Int = RES[nameFor(seriesId)] ?: R.drawable.art_adab_default

    fun uri(packageName: String, name: String): Uri = Uri.parse("content://$packageName.artwork/$name.jpg")
}

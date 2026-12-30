package app.darb.car.library.signs

import androidx.annotation.DrawableRes
import app.darb.car.library.Section
import net.prototux.aare.R

/**
 * The library's photographs, one or more for each section, as they look in the light of each of the
 * cockpit's looks (see design/photos.py). They're the same by day as by night; outside the car's
 * screen they're the first look's.
 */
internal enum class Finish(private val quran: List<Photo>, private val podcast: List<Photo>, private val adab: List<Photo>, private val radio: List<Photo>) {
    CITY(
        quran = listOf(Photo(R.drawable.darb_photo_city_quran0, R.drawable.darb_photo_city_quran0_wide), Photo(R.drawable.darb_photo_city_quran1, R.drawable.darb_photo_city_quran1_wide),
            Photo(R.drawable.darb_photo_city_quran2, R.drawable.darb_photo_city_quran2_wide), Photo(R.drawable.darb_photo_city_quran3, R.drawable.darb_photo_city_quran3_wide),
            Photo(R.drawable.darb_photo_city_quran4, R.drawable.darb_photo_city_quran4_wide)),
        podcast = listOf(Photo(R.drawable.darb_photo_city_podcast0, R.drawable.darb_photo_city_podcast0_wide)),
        adab = listOf(Photo(R.drawable.darb_photo_city_adab0, R.drawable.darb_photo_city_adab0_wide), Photo(R.drawable.darb_photo_city_adab1, R.drawable.darb_photo_city_adab1_wide),
            Photo(R.drawable.darb_photo_city_adab2, R.drawable.darb_photo_city_adab2_wide), Photo(R.drawable.darb_photo_city_adab3, R.drawable.darb_photo_city_adab3_wide),
            Photo(R.drawable.darb_photo_city_adab4, R.drawable.darb_photo_city_adab4_wide)),
        radio = listOf(Photo(R.drawable.darb_photo_city_radio0, R.drawable.darb_photo_city_radio0_wide)),
    ),
    TITANIUM(
        quran = listOf(Photo(R.drawable.darb_photo_titan_quran0, R.drawable.darb_photo_titan_quran0_wide), Photo(R.drawable.darb_photo_titan_quran1, R.drawable.darb_photo_titan_quran1_wide),
            Photo(R.drawable.darb_photo_titan_quran2, R.drawable.darb_photo_titan_quran2_wide), Photo(R.drawable.darb_photo_titan_quran3, R.drawable.darb_photo_titan_quran3_wide),
            Photo(R.drawable.darb_photo_titan_quran4, R.drawable.darb_photo_titan_quran4_wide)),
        podcast = listOf(Photo(R.drawable.darb_photo_titan_podcast0, R.drawable.darb_photo_titan_podcast0_wide)),
        adab = listOf(Photo(R.drawable.darb_photo_titan_adab0, R.drawable.darb_photo_titan_adab0_wide), Photo(R.drawable.darb_photo_titan_adab1, R.drawable.darb_photo_titan_adab1_wide),
            Photo(R.drawable.darb_photo_titan_adab2, R.drawable.darb_photo_titan_adab2_wide), Photo(R.drawable.darb_photo_titan_adab3, R.drawable.darb_photo_titan_adab3_wide),
            Photo(R.drawable.darb_photo_titan_adab4, R.drawable.darb_photo_titan_adab4_wide)),
        radio = listOf(Photo(R.drawable.darb_photo_titan_radio0, R.drawable.darb_photo_titan_radio0_wide)),
    );

    /** One photograph, cut square for a cover and wide for a tile. */
    class Photo(@DrawableRes val square: Int, @DrawableRes val wide: Int)

    fun photos(section: Section): List<Photo> = when (section) {
        Section.QURAN -> quran
        Section.PODCAST -> podcast
        Section.ADAB -> adab
        Section.RADIO -> radio
    }

    companion object {
        /** By its name in an address; the first one for any other. */
        fun of(name: String?): Finish = entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: CITY
    }
}

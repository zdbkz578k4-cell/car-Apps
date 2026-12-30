package app.darb.car

import android.content.Context
import android.content.SharedPreferences
import android.location.Location
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import app.darb.car.prayer.Place
import app.darb.car.prayer.PrayerRules
import java.util.Locale

/**
 * Darb's own settings, kept apart from AARE's ([net.prototux.aare.Settings]) so both can move on
 * without touching each other. On this phone only.
 */
class DarbPrefs private constructor(val prefs: SharedPreferences) {

    /** The «أدب» sign opens the installed Adab app, with its downloads and places, instead of Darb's own section. */
    var adabApp: Boolean
        get() = prefs.getBoolean("adab_app", false)
        set(v) = prefs.edit { putBoolean("adab_app", v) }

    /** How fast the podcasts and the readings are played; the Quran and the radio always at their own pace. */
    var speed: Float
        get() = prefs.getFloat("speed", 1f)
        set(v) = prefs.edit { putFloat("speed", v) }

    /** The trip so far (see [app.darb.car.drive.Trip.kept]): it goes on after a short stop. Only how far and how long. */
    var trip: String?
        get() = prefs.getString("trip", null)
        set(v) = prefs.edit { putString("trip", v) }

    /** A word on the car's screen after two hours of driving without a rest, and each hour after. */
    var restReminder: Boolean
        get() = prefs.getBoolean("rest_reminder", true)
        set(v) = prefs.edit { putBoolean("rest_reminder", v) }

    /** The rules the prayer times are reckoned by, if they were chosen on the phone; null: the country's own. */
    var prayerRules: PrayerRules?
        get() = prefs.getString("prayer_rules", null)?.let { name -> PrayerRules.entries.firstOrNull { it.name == name } }
        set(v) {
            prefs.edit { if (v == null) remove("prayer_rules") else putString("prayer_rules", v.name) }
            rulesChosen++
        }

    /** The rules to reckon by where the phone is now. */
    fun rulesHere(context: Context): PrayerRules = prayerRules ?: PrayerRules.of(countryHere(context))

    /**
     * The place for the prayer times: [here], or the last one known while the phone has no fix yet.
     * Kept to about a kilometre, which is all the prayer times need.
     */
    fun placeOr(here: Location?): Place? {
        if (here == null) return lastPlace
        val place = Place(coarse(here.latitude), coarse(here.longitude))
        if (place != lastPlace) prefs.edit { putString("place", String.format(Locale.ROOT, "%.2f,%.2f", place.latitude, place.longitude)) }
        return place
    }

    private val lastPlace: Place?
        get() = prefs.getString("place", null)?.split(',')?.mapNotNull(String::toDoubleOrNull)
            ?.takeIf { it.size == 2 }?.let { Place(it[0], it[1]) }

    companion object {
        const val ADAB_PACKAGE = "com.adab.arabic"
        private const val FILE = "darb"

        /** Goes up each time the prayer rules are chosen: a screen that shows the times follows it. */
        var rulesChosen by mutableIntStateOf(0)
            private set

        fun of(context: Context) = DarbPrefs(context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE))

        /** Two decimals of a degree: within a kilometre. */
        internal fun coarse(degrees: Double): Double = Math.round(degrees * 100) / 100.0
    }
}

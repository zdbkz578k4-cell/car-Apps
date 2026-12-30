package app.darb.car.prayer

import java.util.Locale

/**
 * How a country's religious authority reckons its prayer times: [fajr] and [isha] are how many
 * degrees the sun is below the horizon then, or Isha is so many [ishaMinutes] after Maghrib (more in
 * Ramadan). Asr is when a shadow has grown by its object's own length, or by twice that ([shadow]).
 * Maghrib is at sunset, or when the sun is [dip] degrees lower still, for hills and towers. Some move
 * a time by a few minutes ([fajrBy]..[ishaBy]), and some [up] every one to its next whole minute.
 *
 * What stands here is what the authorities' own timetables come to, as the libraries mihrab-methods
 * 1.40.1 (MPL-2.0) and, for Iraq and Syria, muslim_data_flutter 1.5.0 (Apache-2.0) have them; only the
 * rules were read there, no code. Measured on 30 December 2026 on 7,076 days of the Umm al-Qura calendar
 * in 58 cities: the very minute for 96% of the times, never more than one off. Singapore's and North
 * America's rules are adhan-js 4.4.6's (MIT), Malaysia's its muftis' own since the end of 2019.
 */
enum class PrayerRules(
    val fajr: Double,
    val isha: Double,
    val ishaMinutes: Int = 0,
    val ishaMinutesRamadan: Int = ishaMinutes,
    val fajrBy: Double = .0,
    val dhuhrBy: Double = .0,
    val asrBy: Double = .0,
    val maghribBy: Double = .0,
    val ishaBy: Double = .0,
    val dip: Double = .0,
    val shadow: Int = 1,
    val up: Boolean = false,
    /** The hour of the day in UTC whose sun Fajr and Asr are reckoned with; null: the sun as it is at the time itself. */
    val sunAt: Int? = null,
    private val countries: String = "",
) {
    /** The Umm al-Qura calendar's; Bahrain and Yemen, whose own aren't known here, have their neighbour's. */
    UMM_AL_QURA(18.5, .0, ishaMinutes = 90, ishaMinutesRamadan = 120, up = true, sunAt = 21, countries = "SA BH YE"),
    KUWAIT(18.0, 17.5, countries = "KW"),
    QATAR(18.0, .0, ishaMinutes = 90, fajrBy = -1.0, dhuhrBy = 1.0, asrBy = 1.0, maghribBy = 2.0, countries = "QA"),
    EMIRATES(18.0, 18.0, fajrBy = -1.4, dhuhrBy = 2.0, asrBy = .3, dip = .55, countries = "AE"),
    OMAN(18.0, 18.0, dhuhrBy = 5.0, asrBy = 5.0, maghribBy = 5.0, countries = "OM"),
    IRAQ(18.0, 17.0, dhuhrBy = 5.0, asrBy = 3.0, maghribBy = 4.0, countries = "IQ"),
    JORDAN(18.0, 18.0, fajrBy = -.6, dip = 1.2, countries = "JO PS"),
    SYRIA(19.5, 17.5, dhuhrBy = 2.0, asrBy = 2.0, maghribBy = 2.0, countries = "SY"),
    /** Lebanon, Sudan and Libya, whose own aren't known here, have their neighbour's. */
    EGYPT(19.5, 17.5, countries = "EG LB SD LY"),
    TUNISIA(18.0, 18.0, dhuhrBy = 7.0, maghribBy = 2.0, dip = .12, countries = "TN"),
    ALGERIA(18.0, 17.0, maghribBy = 3.0, up = true, countries = "DZ"),
    MOROCCO(19.0, 17.0, fajrBy = -.5, dhuhrBy = 5.0, maghribBy = 1.8, dip = .55, countries = "MA EH"),
    TURKEY(18.0, 17.0, dhuhrBy = 5.0, asrBy = 4.0, maghribBy = 7.0, countries = "TR"),
    PAKISTAN(18.0, 18.0, shadow = 2, countries = "PK IN BD AF"),
    INDONESIA(20.0, 18.0, fajrBy = 2.0, dhuhrBy = 3.0, asrBy = 2.0, maghribBy = 2.0, ishaBy = 2.0, dip = .167, up = true, countries = "ID"),
    SINGAPORE(20.0, 18.0, dhuhrBy = 1.0, countries = "SG BN"),
    MALAYSIA(18.0, 18.0, dhuhrBy = 1.0, countries = "MY"),
    NORTH_AMERICA(15.0, 15.0, dhuhrBy = 1.0, countries = "US CA"),

    /** The Muslim World League's: wherever the country has no rules of its own here. */
    WORLD(18.0, 17.0, dhuhrBy = 1.0);

    /** The country they're of, two letters; empty for [WORLD]. */
    val country: String get() = countries.substringBefore(' ')

    companion object {
        /** The rules in [country], two letters as in "sa"; [WORLD] for one without its own here. */
        fun of(country: String): PrayerRules {
            val c = country.uppercase(Locale.ROOT)
            return entries.firstOrNull { c.length == 2 && c in it.countries.split(' ') } ?: WORLD
        }
    }
}

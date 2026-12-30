package app.darb.car.prayer

import android.app.Application
import android.telephony.TelephonyManager
import app.darb.car.DarbPrefs
import app.darb.car.countryHere
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale
import kotlin.math.abs

/** Each country's own prayer times: the right rules for it, and their times against another program's with the same angles. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class PrayerRulesTest {
    private val language = Locale.getDefault()
    private val context = RuntimeEnvironment.getApplication()

    @After fun back() = Locale.setDefault(language)

    @Test fun `every country's times are what another program makes of its angles`() {
        val seen = mutableSetOf<PrayerRules>()
        for (row in REFERENCE.trim().lines().map { it.trim().split(' ') }) {
            val rules = PrayerRules.valueOf(row[0]).also(seen::add)
            val day = LocalDate.parse(row[4]).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
            val times = PrayerTimes.of(Place(row[2].toDouble(), row[3].toDouble()), day, ramadan = false, rules)!!
            // Rounded to its nearest minute or up to the next; the Umm al-Qura's sun of midnight is a minute away at the most.
            val most = if (rules.sunAt != null) 2.0 else 1.3
            for (p in Prayer.entries) {
                val off = (times[p] - day) / 60_000.0 - row[5 + p.ordinal].toDouble()
                assertTrue("${row[1]} ${row[4]} $p: $off minutes off", abs(off) <= most)
            }
        }
        assertEquals(PrayerRules.entries.toSet(), seen)
    }

    @Test fun `each country has its own rules, once, and the others the League's`() {
        val countries = Locale.getISOCountries().associateWith(PrayerRules::of)
        for ((country, rules) in mapOf("SA" to PrayerRules.UMM_AL_QURA, "KW" to PrayerRules.KUWAIT, "AE" to PrayerRules.EMIRATES, "EG" to PrayerRules.EGYPT, "FR" to PrayerRules.WORLD)) {
            assertEquals(country, rules, countries[country])
            assertEquals("as the phone's network writes it", rules, PrayerRules.of(country.lowercase()))
        }
        for (rules in PrayerRules.entries - PrayerRules.WORLD) assertEquals("$rules", rules, PrayerRules.of(rules.country))
        assertEquals(PrayerRules.WORLD, PrayerRules.of(""))
        assertEquals("only Umm al-Qura's Isha is later in Ramadan", listOf(PrayerRules.UMM_AL_QURA), PrayerRules.entries.filter { it.ishaMinutesRamadan != it.ishaMinutes })
    }

    @Test fun `they follow the phone over a border, unless others are chosen`() {
        val phone = shadowOf(context.getSystemService(TelephonyManager::class.java))
        val prefs = DarbPrefs.of(context)
        Locale.setDefault(Locale.US)
        phone.setSimCountryIso("sa")
        phone.setNetworkCountryIso("sa")
        assertEquals(PrayerRules.UMM_AL_QURA, prefs.rulesHere(context))
        phone.setNetworkCountryIso("kw")
        assertEquals("the network's before the card's", PrayerRules.KUWAIT, prefs.rulesHere(context))

        val before = DarbPrefs.rulesChosen
        prefs.prayerRules = PrayerRules.EGYPT
        assertEquals(PrayerRules.EGYPT, prefs.rulesHere(context))
        assertTrue("the car's screen hears of it", DarbPrefs.rulesChosen > before)
        prefs.prayerRules = null
        assertNull(prefs.prayerRules)
        assertEquals(PrayerRules.KUWAIT, prefs.rulesHere(context))

        phone.setNetworkCountryIso("")
        assertEquals("SA", countryHere(context))
        phone.setSimCountryIso("")
        assertEquals("only then the language's", "US", countryHere(context))
    }

    private companion object {
        /**
         * Rules, place, latitude, longitude, date, then minutes from the date's midnight in UTC of Fajr, Dhuhr,
         * Asr, Maghrib and Isha: worked out by adhan-js 4.4.6 (MIT, by Batoul Apps) with each country's angles and minutes.
         */
        const val REFERENCE = """
        UMM_AL_QURA Riyadh 24.7136 46.6753 2027-01-05 135.4 538.5 718.7 858.5 948.5
        UMM_AL_QURA Riyadh 24.7136 46.6753 2027-03-20 99.8 540.9 747.3 904.3 994.3
        UMM_AL_QURA Riyadh 24.7136 46.6753 2027-06-21 33.1 535.0 736.1 945.2 1035.2
        UMM_AL_QURA Riyadh 24.7136 46.6753 2027-09-23 84.0 525.8 731.3 889.1 979.1
        UMM_AL_QURA Riyadh 24.7136 46.6753 2027-11-03 101.6 516.9 708.2 852.1 942.1
        KUWAIT Kuwait 29.3759 47.9774 2027-01-05 138.8 533.3 704.7 843.5 925.5
        KUWAIT Kuwait 29.3759 47.9774 2027-03-20 93.4 535.6 743.1 899.2 976.2
        KUWAIT Kuwait 29.3759 47.9774 2027-06-21 13.4 529.8 743.7 950.7 1043.2
        KUWAIT Kuwait 29.3759 47.9774 2027-09-23 77.4 520.6 727.1 884.0 960.8
        KUWAIT Kuwait 29.3759 47.9774 2027-11-03 101.5 511.6 697.6 840.7 919.0
        QATAR Doha 25.2854 51.531 2027-01-05 118.1 520.1 699.3 839.9 929.9
        QATAR Doha 25.2854 51.531 2027-03-20 81.2 522.4 729.1 886.9 976.9
        QATAR Doha 25.2854 51.531 2027-06-21 13.5 516.6 719.3 929.1 1019.1
        QATAR Doha 25.2854 51.531 2027-09-23 65.4 507.4 713.1 871.7 961.7
        QATAR Doha 25.2854 51.531 2027-11-03 83.8 498.4 689.2 834.0 924.0
        EMIRATES Dubai 25.2048 55.2708 2027-01-05 102.6 506.1 683.7 825.8 904.4
        EMIRATES Dubai 25.2048 55.2708 2027-03-20 65.9 508.5 713.4 872.3 946.1
        EMIRATES Dubai 25.2048 55.2708 2027-06-21 -1.6 502.6 703.4 914.6 1001.5
        EMIRATES Dubai 25.2048 55.2708 2027-09-23 50.1 493.4 697.4 857.2 930.8
        EMIRATES Dubai 25.2048 55.2708 2027-11-03 68.4 484.5 673.6 819.7 894.9
        OMAN Muscat 23.588 58.3829 2027-01-05 89.3 496.7 678.7 818.9 894.1
        OMAN Muscat 23.588 58.3829 2027-03-20 55.9 499.0 705.1 862.4 932.6
        OMAN Muscat 23.588 58.3829 2027-06-21 -7.2 493.2 691.0 901.0 983.6
        OMAN Muscat 23.588 58.3829 2027-09-23 40.1 484.0 689.2 847.3 917.4
        OMAN Muscat 23.588 58.3829 2027-11-03 56.2 475.0 667.5 811.8 883.5
        IRAQ Baghdad 33.3406 44.4009 2027-01-05 158.5 552.6 713.4 852.6 932.0
        IRAQ Baghdad 33.3406 44.4009 2027-03-20 104.1 555.0 760.5 917.6 991.6
        IRAQ Baghdad 33.3406 44.4009 2027-06-21 10.1 549.1 770.9 979.0 1071.5
        IRAQ Baghdad 33.3406 44.4009 2027-09-23 88.0 539.9 744.4 902.4 976.2
        IRAQ Baghdad 33.3406 44.4009 2027-11-03 118.1 531.0 709.3 853.2 928.5
        JORDAN Amman 31.9539 35.9106 2027-01-05 190.0 581.6 747.6 892.2 972.8
        JORDAN Amman 31.9539 35.9106 2027-03-20 138.8 583.9 791.5 953.2 1029.1
        JORDAN Amman 31.9539 35.9106 2027-06-21 50.0 578.1 798.5 1011.9 1105.7
        JORDAN Amman 31.9539 35.9106 2027-09-23 122.8 568.8 775.4 937.9 1013.6
        JORDAN Amman 31.9539 35.9106 2027-11-03 150.7 559.9 742.3 891.1 968.0
        SYRIA Damascus 33.5102 36.2913 2027-01-05 183.7 582.1 744.5 882.7 966.7
        SYRIA Damascus 33.5102 36.2913 2027-03-20 128.9 584.4 791.9 948.1 1026.7
        SYRIA Damascus 33.5102 36.2913 2027-06-21 31.2 578.6 802.7 1009.9 1108.1
        SYRIA Damascus 33.5102 36.2913 2027-09-23 112.8 569.3 775.8 932.8 1011.2
        SYRIA Damascus 33.5102 36.2913 2027-11-03 143.4 560.4 740.4 883.4 963.2
        EGYPT Cairo 30.0444 31.2357 2027-01-05 199.5 600.3 770.4 909.0 991.6
        EGYPT Cairo 30.0444 31.2357 2027-03-20 152.7 602.6 810.2 966.2 1043.7
        EGYPT Cairo 30.0444 31.2357 2027-06-21 68.2 596.8 812.4 1019.3 1112.9
        EGYPT Cairo 30.0444 31.2357 2027-09-23 136.8 587.5 794.0 950.9 1028.2
        EGYPT Cairo 30.0444 31.2357 2027-11-03 162.0 578.6 763.6 906.7 985.5
        TUNISIA Tunis 36.8065 10.1815 2027-01-05 300.1 691.5 838.9 979.5 1069.2
        TUNISIA Tunis 36.8065 10.1815 2027-03-20 236.9 693.8 893.9 1053.3 1137.5
        TUNISIA Tunis 36.8065 10.1815 2027-06-21 128.3 688.0 912.8 1124.3 1233.8
        TUNISIA Tunis 36.8065 10.1815 2027-09-23 220.9 678.7 877.5 1037.8 1121.7
        TUNISIA Tunis 36.8065 10.1815 2027-11-03 256.8 669.8 837.2 983.1 1068.3
        ALGERIA Algiers 36.7538 3.0588 2027-01-05 328.5 713.0 867.5 1008.5 1092.6
        ALGERIA Algiers 36.7538 3.0588 2027-03-20 265.5 715.3 922.5 1082.3 1160.8
        ALGERIA Algiers 36.7538 3.0588 2027-06-21 157.1 709.5 941.2 1153.0 1254.3
        ALGERIA Algiers 36.7538 3.0588 2027-09-23 249.5 700.2 905.9 1066.7 1145.0
        ALGERIA Algiers 36.7538 3.0588 2027-11-03 285.3 691.3 865.8 1012.1 1091.8
        MOROCCO Casablanca 33.5731 -7.5898 2027-01-05 361.3 760.6 918.0 1060.9 1139.7
        MOROCCO Casablanca 33.5731 -7.5898 2027-03-20 306.2 762.9 965.6 1126.2 1200.0
        MOROCCO Casablanca 33.5731 -7.5898 2027-06-21 209.4 757.1 976.4 1188.5 1280.5
        MOROCCO Casablanca 33.5731 -7.5898 2027-09-23 290.4 747.8 949.0 1110.6 1184.2
        MOROCCO Casablanca 33.5731 -7.5898 2027-11-03 321.0 738.9 913.6 1061.3 1136.2
        TURKEY Ankara 39.9334 32.8597 2027-01-05 213.6 598.8 743.5 884.4 968.8
        TURKEY Ankara 39.9334 32.8597 2027-03-20 142.2 601.1 806.1 967.1 1045.5
        TURKEY Ankara 39.9334 32.8597 2027-06-21 16.9 595.3 833.0 1047.6 1154.9
        TURKEY Ankara 39.9334 32.8597 2027-09-23 125.8 586.0 789.8 951.8 1029.9
        TURKEY Ankara 39.9334 32.8597 2027-11-03 167.5 577.1 744.6 891.5 970.9
        PAKISTAN Karachi 24.8607 67.0011 2027-01-05 56.6 457.2 681.0 776.9 857.9
        PAKISTAN Karachi 24.8607 67.0011 2027-03-20 20.7 459.6 721.5 823.0 899.0
        PAKISTAN Karachi 24.8607 67.0011 2027-06-21 -45.9 453.7 736.5 864.2 953.4
        PAKISTAN Karachi 24.8607 67.0011 2027-09-23 4.8 444.5 706.2 807.9 883.7
        PAKISTAN Karachi 24.8607 67.0011 2027-11-03 22.6 435.6 674.3 770.7 848.2
        INDONESIA Jakarta -6.2088 106.8456 2027-01-05 -159.3 300.8 506.4 674.6 749.8
        INDONESIA Jakarta -6.2088 106.8456 2027-03-20 -138.3 303.2 492.2 666.2 734.6
        INDONESIA Jakarta -6.2088 106.8456 2027-06-21 -140.3 297.3 498.3 650.0 724.2
        INDONESIA Jakarta -6.2088 106.8456 2027-09-23 -153.2 288.2 477.9 651.1 719.5
        INDONESIA Jakarta -6.2088 106.8456 2027-11-03 -172.4 279.2 475.1 649.0 720.4
        SINGAPORE Singapore 1.3521 103.8198 2027-01-05 -134.9 310.9 514.9 671.4 745.9
        SINGAPORE Singapore 1.3521 103.8198 2027-03-20 -127.6 313.3 495.5 675.6 744.2
        SINGAPORE Singapore 1.3521 103.8198 2027-06-21 -143.8 307.4 512.7 672.5 747.8
        SINGAPORE Singapore 1.3521 103.8198 2027-09-23 -142.7 298.3 479.6 660.5 729.1
        SINGAPORE Singapore 1.3521 103.8198 2027-11-03 -153.1 289.3 489.0 650.3 721.4
        MALAYSIA KualaLumpur 3.139 101.6869 2027-01-05 -114.6 319.4 522.5 676.9 751.4
        MALAYSIA KualaLumpur 3.139 101.6869 2027-03-20 -111.1 321.9 507.2 684.1 752.9
        MALAYSIA KualaLumpur 3.139 101.6869 2027-06-21 -129.8 316.0 521.8 684.1 759.7
        MALAYSIA KualaLumpur 3.139 101.6869 2027-09-23 -126.3 306.8 491.3 669.0 737.8
        MALAYSIA KualaLumpur 3.139 101.6869 2027-11-03 -134.4 297.8 497.9 656.9 728.0
        NORTH_AMERICA NewYork 40.7128 -74.006 2027-01-05 658.6 1022.4 1165.0 1302.8 1384.4
        NORTH_AMERICA NewYork 40.7128 -74.006 2027-03-20 584.3 1024.5 1229.8 1388.0 1463.5
        NORTH_AMERICA NewYork 40.7128 -74.006 2027-06-21 465.1 1018.8 1258.2 1470.7 1570.6
        NORTH_AMERICA NewYork 40.7128 -74.006 2027-09-23 568.9 1009.4 1212.3 1371.8 1447.0
        NORTH_AMERICA NewYork 40.7128 -74.006 2027-11-03 611.5 1000.6 1165.9 1310.2 1387.0
        WORLD London 51.5072 -0.1276 2027-01-05 362.6 726.8 829.9 966.5 1082.7
        WORLD London 51.5072 -0.1276 2027-03-20 262.7 729.0 926.3 1093.1 1194.3
        WORLD London 51.5072 -0.1276 2027-06-21 159.9 723.3 985.2 1221.5 1284.6
        WORLD London 51.5072 -0.1276 2027-09-23 245.9 714.0 909.0 1077.2 1179.0
        WORLD London 51.5072 -0.1276 2027-11-03 303.2 705.1 842.4 990.4 1097.6
        WORLD Rome 41.9028 12.4964 2027-01-05 297.8 676.3 815.1 952.9 1047.4
        WORLD Rome 41.9028 12.4964 2027-03-20 220.6 678.5 882.8 1041.8 1129.9
        WORLD Rome 41.9028 12.4964 2027-06-21 82.5 672.8 914.6 1128.8 1251.1
        WORLD Rome 41.9028 12.4964 2027-09-23 204.3 663.5 866.2 1026.2 1114.0
        WORLD Rome 41.9028 12.4964 2027-11-03 249.8 654.6 817.8 962.2 1051.3
        WORLD CapeTown -33.9249 18.4241 2027-01-05 118.7 652.6 876.5 1081.2 1177.3
        WORLD CapeTown -33.9249 18.4241 2027-03-20 205.7 654.8 860.5 1017.9 1096.3
        WORLD CapeTown -33.9249 18.4241 2027-06-21 261.8 649.1 806.9 944.9 1029.3
        WORLD CapeTown -33.9249 18.4241 2027-09-23 191.5 639.8 846.6 1003.2 1081.8
        WORLD CapeTown -33.9249 18.4241 2027-11-03 132.2 630.9 852.8 1036.0 1122.6
        """
    }
}

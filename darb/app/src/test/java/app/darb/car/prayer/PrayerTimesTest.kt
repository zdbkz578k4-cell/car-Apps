package app.darb.car.prayer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs

/** The prayer times against another program's, and which of them the sign shows. */
class PrayerTimesTest {
    private val riyadh = Place(24.7136, 46.6753)
    private fun midnight(date: String) = date.split('-').map(String::toInt).let { (y, m, d) -> LocalDate.of(y, m, d) }.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test fun `sunrise, noon, the afternoon's shadow and sunset are within a minute of an independent calculation`() {
        var most = 0L
        val rows = REFERENCE.trim().lines().map { it.trim().split(' ') }
        assertEquals(72, rows.size)
        for (row in rows) {
            val day = midnight(row[3])
            // By rules that add nothing of their own; PrayerRulesTest has Fajr and Isha.
            val times = PrayerTimes.of(Place(row[1].toDouble(), row[2].toDouble()), day, ramadan = false, PrayerRules.KUWAIT)!!
            val ours = listOf(times.sunrise, times[Prayer.DHUHR], times[Prayer.ASR], times[Prayer.MAGHRIB])
            for ((i, theirs) in row.subList(5, 9).withIndex()) {
                val off = (ours[i] - day) / 60_000 - theirs.toLong()
                most = maxOf(most, abs(off))
                assertTrue("${row[0]} ${row[3]} #$i: $off minutes from $theirs", abs(off) <= 1)
            }
        }
        assertTrue(most <= 1)
    }

    @Test fun `in Ramadan, Isha is two hours after sunset`() {
        val day = midnight("2027-2-10")
        val usual = PrayerTimes.of(riyadh, day, ramadan = false)!!
        val ramadan = PrayerTimes.of(riyadh, day, ramadan = true)!!
        assertEquals(90 * 60_000L, usual[Prayer.ISHA] - usual[Prayer.MAGHRIB])
        assertEquals(120 * 60_000L, ramadan[Prayer.ISHA] - ramadan[Prayer.MAGHRIB])
        for (p in Prayer.entries - Prayer.ISHA) assertEquals(usual[p], ramadan[p])
    }

    @Test fun `the day's prayers come in their order, wherever the sun rises and sets`() {
        for (latitude in -60..60 step 5) for (month in 1..12) {
            val times = PrayerTimes.of(Place(latitude.toDouble(), 45.0), midnight("2027-$month-15"), false)!!
            val order = Prayer.entries.map { times[it] }
            assertEquals("$latitude $month", order.sorted(), order)
            assertTrue("$latitude $month", times.sunrise in times[Prayer.FAJR]..times[Prayer.DHUHR])
        }
        assertNull("the midnight sun has no sunset to count from", PrayerTimes.of(Place(70.0, 25.0), midnight("2027-6-21"), false))
    }

    @Test fun `the sign shows the next one, and one that has just come for ten minutes`() {
        val day = midnight("2027-1-5")
        val times = PrayerTimes.of(riyadh, day, false)!!
        fun at(ms: Long) = NextPrayer.at(riyadh, ms, day) { false }!!

        val before = at(times[Prayer.MAGHRIB] - 11 * 60_000L)
        assertEquals(Prayer.MAGHRIB, before.prayer)
        assertFalse(before.now)
        assertEquals(11, before.minutesLeft(times[Prayer.MAGHRIB] - 11 * 60_000L))
        assertEquals("a started minute counts", 1, before.minutesLeft(times[Prayer.MAGHRIB] - 1))

        assertEquals(NextPrayer(Prayer.MAGHRIB, times[Prayer.MAGHRIB], now = true), at(times[Prayer.MAGHRIB]))
        assertTrue(at(times[Prayer.MAGHRIB] + 9 * 60_000L).now)
        assertEquals(NextPrayer(Prayer.ISHA, times[Prayer.ISHA], now = false), at(times[Prayer.MAGHRIB] + 10 * 60_000L))
    }

    @Test fun `after Isha it's tomorrow's Fajr`() {
        val day = midnight("2027-1-5")
        val isha = PrayerTimes.of(riyadh, day, false)!![Prayer.ISHA]
        val fajr = PrayerTimes.of(riyadh, day + PrayerTimes.DAY_MS, false)!![Prayer.FAJR]
        assertEquals(NextPrayer(Prayer.FAJR, fajr, now = false), NextPrayer.at(riyadh, isha + 60 * 60_000L, day) { false })
        assertNull("nowhere to count from", NextPrayer.at(Place(80.0, 0.0), day, midnight("2027-6-21")) { false })
    }

    @Test fun `the day's line is lit as far as now, and goes over to tomorrow after Isha`() {
        val day = midnight("2027-1-5")
        val times = PrayerTimes.of(riyadh, day, false)!!
        fun at(ms: Long) = PrayerDay.at(riyadh, ms, day) { false }!!
        val halfway = at((times[Prayer.DHUHR] + times[Prayer.ASR]) / 2)
        assertEquals(Prayer.ASR, halfway.next.prayer)
        assertEquals(.5f, halfway.part, .01f)
        assertEquals(Prayer.entries.map { times[it] }, halfway.times)
        assertEquals("just called: the whole way", 1f, at(times[Prayer.ASR] + 60_000).part, 0f)
        val evening = at(times[Prayer.ISHA] + 60 * 60_000L)
        assertEquals(Prayer.FAJR, evening.next.prayer)
        assertEquals("tomorrow's own", PrayerTimes.of(riyadh, day + PrayerTimes.DAY_MS, false)!![Prayer.FAJR], evening.times[0])
        assertEquals(0f, evening.part, 0f)
        for (minute in 0 until 1440 step 7) at(day - 180 * 60_000L + minute * 60_000L).let { assertTrue(it.part in 0f..1f) }
    }

    private companion object {
        /**
         * Place, latitude, longitude, date, then minutes from the date's midnight in UTC of Fajr,
         * sunrise, Dhuhr, Asr, Maghrib and Isha: worked out by adhan-js 4.4.6 (MIT, by Batoul Apps)
         * with its Umm al-Qura method.
         */
        const val REFERENCE = """
        Riyadh 24.7136 46.6753 2027-1-5 135 219 539 719 859 949
        Riyadh 24.7136 46.6753 2027-3-20 100 178 541 747 904 994
        Riyadh 24.7136 46.6753 2027-6-21 33 125 535 736 945 1035
        Riyadh 24.7136 46.6753 2027-9-23 84 162 526 731 889 979
        Riyadh 24.7136 46.6753 2027-11-3 102 181 517 708 852 942
        Riyadh 24.7136 46.6753 2027-12-22 130 214 532 710 850 940
        Makkah 21.4225 39.8262 2027-1-5 158 240 566 751 892 982
        Makkah 21.4225 39.8262 2027-3-20 129 205 568 773 932 1022
        Makkah 21.4225 39.8262 2027-6-21 71 159 562 762 966 1056
        Makkah 21.4225 39.8262 2027-9-23 113 190 553 757 916 1006
        Makkah 21.4225 39.8262 2027-11-3 127 205 544 739 884 974
        Makkah 21.4225 39.8262 2027-12-22 152 234 559 743 884 974
        Madinah 24.4672 39.6111 2027-1-5 163 246 567 747 887 977
        Madinah 24.4672 39.6111 2027-3-20 128 206 569 776 933 1023
        Madinah 24.4672 39.6111 2027-6-21 62 154 563 764 973 1063
        Madinah 24.4672 39.6111 2027-9-23 112 190 554 759 917 1007
        Madinah 24.4672 39.6111 2027-11-3 130 209 545 737 881 971
        Madinah 24.4672 39.6111 2027-12-22 158 241 560 739 879 969
        Jeddah 21.4858 39.1925 2027-1-5 161 242 568 754 895 985
        Jeddah 21.4858 39.1925 2027-3-20 132 208 571 776 934 1024
        Jeddah 21.4858 39.1925 2027-6-21 74 162 565 765 968 1058
        Jeddah 21.4858 39.1925 2027-9-23 116 192 556 760 919 1009
        Jeddah 21.4858 39.1925 2027-11-3 129 207 547 741 886 976
        Jeddah 21.4858 39.1925 2027-12-22 155 237 562 746 886 976
        Dammam 26.4207 50.0888 2027-1-5 124 209 525 702 841 931
        Dammam 26.4207 50.0888 2027-3-20 85 164 527 734 891 981
        Dammam 26.4207 50.0888 2027-6-21 13 107 521 727 935 1025
        Dammam 26.4207 50.0888 2027-9-23 69 148 512 718 875 965
        Dammam 26.4207 50.0888 2027-11-3 89 170 503 693 836 926
        Dammam 26.4207 50.0888 2027-12-22 119 204 518 693 833 923
        Abha 18.2164 42.5053 2027-1-5 143 223 555 745 888 978
        Abha 18.2164 42.5053 2027-3-20 120 194 558 761 921 1011
        Abha 18.2164 42.5053 2027-6-21 70 155 552 755 948 1038
        Abha 18.2164 42.5053 2027-9-23 104 179 542 745 906 996
        Abha 18.2164 42.5053 2027-11-3 114 190 534 730 877 967
        Abha 18.2164 42.5053 2027-12-22 137 217 548 737 880 970
        Tabuk 28.3838 36.555 2027-1-5 181 267 579 752 891 981
        Tabuk 28.3838 36.555 2027-3-20 138 218 581 789 945 1035
        Tabuk 28.3838 36.555 2027-6-21 60 157 576 787 994 1084
        Tabuk 28.3838 36.555 2027-9-23 122 202 566 773 930 1020
        Tabuk 28.3838 36.555 2027-11-3 144 227 557 744 888 978
        Tabuk 28.3838 36.555 2027-12-22 175 262 572 744 882 972
        Arar 30.9753 41.0381 2027-1-5 166 255 561 729 868 958
        Arar 30.9753 41.0381 2027-3-20 117 200 563 771 927 1017
        Arar 30.9753 41.0381 2027-6-21 31 133 558 776 982 1072
        Arar 30.9753 41.0381 2027-9-23 101 184 548 755 912 1002
        Arar 30.9753 41.0381 2027-11-3 128 212 539 723 866 956
        Arar 30.9753 41.0381 2027-12-22 161 250 554 720 858 948
        Cairo 30.0444 31.2357 2027-1-5 204 292 600 770 909 999
        Cairo 30.0444 31.2357 2027-3-20 157 239 603 810 966 1056
        Cairo 30.0444 31.2357 2027-6-21 74 174 597 812 1019 1109
        Cairo 30.0444 31.2357 2027-9-23 141 224 588 794 951 1041
        Cairo 30.0444 31.2357 2027-11-3 167 250 579 764 907 997
        Cairo 30.0444 31.2357 2027-12-22 199 287 593 761 900 990
        KualaLumpur 3.139 101.6869 2027-1-5 -117 -40 318 523 677 767
        KualaLumpur 3.139 101.6869 2027-3-20 -113 -42 321 507 684 774
        KualaLumpur 3.139 101.6869 2027-6-21 -132 -54 315 522 684 774
        KualaLumpur 3.139 101.6869 2027-9-23 -128 -57 306 491 669 759
        KualaLumpur 3.139 101.6869 2027-11-3 -136 -63 297 498 657 747
        KualaLumpur 3.139 101.6869 2027-12-22 -124 -47 312 516 670 760
        Sydney -33.8688 151.2093 2027-1-5 -416 -310 120 345 550 640
        Sydney -33.8688 151.2093 2027-3-20 -328 -242 123 330 487 577
        Sydney -33.8688 151.2093 2027-6-21 -272 -180 117 276 414 504
        Sydney -33.8688 151.2093 2027-9-23 -341 -256 108 315 472 562
        Sydney -33.8688 151.2093 2027-11-3 -401 -307 99 321 504 594
        Sydney -33.8688 151.2093 2027-12-22 -427 -319 113 338 546 636
        NewYork 40.7128 -74.006 2027-1-5 639 740 1021 1165 1303 1393
        NewYork 40.7128 -74.006 2027-3-20 565 660 1023 1230 1388 1478
        NewYork 40.7128 -74.006 2027-6-21 434 565 1018 1258 1471 1561
        NewYork 40.7128 -74.006 2027-9-23 550 644 1008 1212 1372 1462
        NewYork 40.7128 -74.006 2027-11-3 593 688 1000 1166 1310 1400
        NewYork 40.7128 -74.006 2027-12-22 635 737 1015 1155 1292 1382
"""
    }
}

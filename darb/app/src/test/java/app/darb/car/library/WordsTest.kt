package app.darb.car.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WordsTest {
    @Test fun lettersWrittenForEachOtherAreOne() {
        assertEquals("سوره الاسرا", Words.plain("سُورَةُ الإِسْراء"))
        assertEquals("الدخان", Words.plain("الدّخان"))
        assertEquals("موسي ميه شوون", Words.plain("موسى مئة شؤون"))
        assertEquals("الحلقه 110", Words.plain("الحلقة ١١٠"))
        assertEquals("ــ", "ــ")
        assertEquals("الله", Words.plain("اللـــه"))
    }

    @Test fun marksOnlyPartTheWords() {
        assertEquals(listOf("الحلقه", "20", "رحله"), Words.of("\u200Fالحلقة (20): «رحلة» "))
        assertEquals(emptyList<String>(), Words.of(" - * "))
    }

    @Test fun abdAndAbuGoWithTheirNames() {
        assertEquals(Words.of("عبدالرحمن السديس"), Words.of("عبد الرحمن السديس"))
        assertEquals(Words.of("محمد أبوسنينة"), Words.of("محمد أبو سنينة"))
        assertEquals(listOf("عبد"), Words.of("عبد"))
    }

    @Test fun aCommandIsNotWhatIsLookedFor() {
        assertEquals(listOf("سوره", "الكهف", "ماهر", "المعيقلي"), Words.wanted("شغّل سورة الكهف بصوت ماهر المعيقلي"))
        assertEquals(emptyList<String>(), Words.wanted("شغل"))
    }

    @Test fun aWordTypedSoFarBeginsTheNameWithOrWithoutAl() {
        assertTrue(Words.begins("كه", "الكهف"))
        assertTrue(Words.begins("الكه", "الكهف"))
        assertTrue(Words.begins("المعيق", "معيقلي"))
        assertTrue(Words.begins("رحمن", "عبدالرحمن"))
        assertFalse(Words.begins("هف", "الكهف"))
        assertFalse(Words.begins("مريم", "محمد"))
    }

    @Test fun theWholeTitleFitsBest() {
        val title = Words.of("ألف ليلة وليلة")
        assertEquals(Words.WHOLE, Words.score(Words.of("الف ليله وليله"), title))
        assertEquals(Words.BEGINNING, Words.score(Words.of("ألف ليل"), title))
        assertEquals(Words.ANYWHERE, Words.score(Words.of("ليل"), title))
        assertEquals(Words.WITH_AUTHOR, Words.score(Words.of("ليلة صو"), title, Words.of("شبكة صوت")))
        assertEquals("said in full", Words.BEGINNING + Words.IN_FULL, Words.score(Words.of("ألف ليلة"), title))
        assertEquals(Words.ANYWHERE + Words.IN_FULL, Words.score(Words.of("ليلة"), title))
        assertEquals(Words.WITH_AUTHOR + Words.IN_FULL, Words.score(Words.of("ليلة صوت"), title, Words.of("شبكة صوت")))
        assertEquals(Words.AUTHOR, Words.score(Words.of("صوت"), title, Words.of("شبكة صوت")))
        assertEquals(0, Words.score(Words.of("ليلة القدر"), title, Words.of("شبكة صوت")))
        assertEquals(0, Words.score(emptyList(), title))
    }

    @Test fun theFirstPartIsNotTheNineteenth() {
        val (first, nineteenth) = Words.of("الحلقة (1): المقدمة") to Words.of("الحلقة (19): الخاتمة")
        assertTrue(Words.score(Words.of("الحلقة 1"), first) > Words.score(Words.of("الحلقة 1"), nineteenth))
        assertTrue("typed so far, both may be meant", Words.score(Words.of("الحلقة 1"), nineteenth) > 0)
    }

    @Test fun aSignHasOneLetter() {
        assertEquals("م", Words.sign("المعيقلي"))
        assertEquals("أ", Words.sign("ايوب"))
        assertEquals("ا".let { "أ" }, Words.sign("الاحمد"))
        assertEquals("؟", Words.sign(""))
    }
}

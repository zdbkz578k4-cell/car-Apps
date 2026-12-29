package app.darb.car

import android.content.Context
import android.text.format.DateFormat
import net.prototux.aare.R
import net.prototux.aare.media.formatTime
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.util.Date
import java.util.Locale

/** One kind of digits on every screen, whatever country the phone is set to. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ar-rSA-hdpi", application = android.app.Application::class)
class DigitsTest {
    private val context: Context = RuntimeEnvironment.getApplication()
    private val before = Locale.getDefault()

    @After fun back() = Locale.setDefault(before)

    @Test fun `what the app formats itself has the road's digits, and the language stays`() {
        val riyadh = Locale("ar", "SA")
        Locale.setDefault(riyadh)
        assertEquals("the phone's own would be others", "٠:٤٠", formatTime(40_000))
        Digits.use()
        assertEquals("0:40", formatTime(40_000))
        assertEquals("1:02:03", formatTime(3_723_000))
        assertEquals("2.5", "%.1f".format(2.5f))
        assertEquals(riyadh, Locale.getDefault())
        assertEquals("ar-SA", Locale.getDefault().toLanguageTag())
        assertEquals("ar", Locale.getDefault(Locale.Category.FORMAT).language)
    }

    @Test fun `phones that have them already are left alone`() {
        for (tag in listOf("en-GB", "ar-AE", "ar-MA", "de-DE")) {
            val locale = Locale.forLanguageTag(tag)
            if (java.text.DecimalFormatSymbols.getInstance(locale).zeroDigit == '0') assertSame(tag, locale, Digits.latin(locale))
        }
        assertEquals('0', java.text.DecimalFormatSymbols.getInstance(Digits.latin(Locale("fa", "IR"))).zeroDigit)
    }

    @Test fun `a screen's texts and times have them too, and nothing else of it changes`() {
        assertEquals("٧ رسائل", context.getString(R.string.msg_message_count_many, 7))
        val screen = Digits.on(context)
        assertEquals("7 رسائل", screen.getString(R.string.msg_message_count_many, 7))
        val time = DateFormat.getTimeFormat(screen).format(Date(0))
        assertTrue(time, time.none { it in '٠'..'٩' })
        assertEquals(context.resources.displayMetrics.densityDpi, screen.resources.displayMetrics.densityDpi)
        assertEquals(context.resources.configuration.fontScale, screen.resources.configuration.fontScale)
        assertEquals(context.resources.configuration.layoutDirection, screen.resources.configuration.layoutDirection)
        assertSame(context.packageManager, screen.packageManager)
        assertNotNull(screen.theme)
        assertSame("once is enough", screen, Digits.on(screen))
    }

    @Test @Config(sdk = [25]) fun `Android 7 would take them for a part of the language's name`() {
        assertNull(Digits.over(context))
        assertSame(context, Digits.on(context))
        assertTrue("the texts are still Arabic", context.getString(R.string.msg_message_count_many, 7).contains("رسائل"))
    }

    @Test @Config(sdk = [26]) fun `Android 8 finds the Arabic texts with them`() {
        assertEquals("7 رسائل", Digits.on(context).getString(R.string.msg_message_count_many, 7))
    }

    @Test fun `what the phone wrote its own way is written again`() {
        assertEquals("منذ 5 دقائق", Digits.latin("منذ ٥ دقائق"))
        assertEquals("1234567890", Digits.latin("۱۲۳۴۵۶۷۸۹۰"))
    }
}

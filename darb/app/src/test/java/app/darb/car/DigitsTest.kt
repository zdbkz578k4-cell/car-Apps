package app.darb.car

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.text.format.DateFormat
import android.view.View
import net.prototux.aare.AareApp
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
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter
import java.util.Calendar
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
        Locale.setDefault(Locale("ar", "SA"))
        assertEquals("the phone's own would be others", "٠:٤٠", formatTime(40_000))
        Digits.use()
        assertEquals("0:40", formatTime(40_000))
        assertEquals("1:02:03", formatTime(3_723_000))
        assertEquals("2.5", "%.1f".format(2.5f))
        assertEquals("9:05", DateFormat.format("h:mm", Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 5) }))
        assertEquals("ar", Locale.getDefault().language)
        assertEquals("SA", Locale.getDefault().country)
        assertEquals("a voice is asked for the language alone", "ar-SA", Digits.language().toLanguageTag())
    }

    /** What Android does with every change of the phone's settings, telling the app or not. */
    private fun androidSetsTheDefault(app: Context) {
        val thread = ReflectionHelpers.callStaticMethod<Any>(Class.forName("android.app.ActivityThread"), "currentActivityThread")
        val settings = ReflectionHelpers.getField<Any>(thread, "mConfigurationController")
        ReflectionHelpers.callInstanceMethod<Any?>(settings, "updateLocaleListFromAppContext", ClassParameter.from(Context::class.java, app))
    }

    @Test fun `Android setting the default again leaves them as they are`() {
        Digits.use()
        androidSetsTheDefault(context)
        assertEquals("from any other context it would undo them", "٠:٤٠", formatTime(40_000))
        val app = Digits.on(context)
        androidSetsTheDefault(app)
        assertEquals("0:40", formatTime(40_000))
        assertEquals("ar-SA", Digits.language().toLanguageTag())
        RuntimeEnvironment.setQualifiers("+ar-rEG")
        androidSetsTheDefault(app)
        assertEquals("the phone's new country", "ar-EG", Digits.language().toLanguageTag())
        assertEquals("0:40", formatTime(40_000))
        RuntimeEnvironment.setQualifiers("+en-rGB")
        androidSetsTheDefault(app)
        assertEquals("en-GB", Locale.getDefault().toLanguageTag())
        assertEquals("7 messages", app.getString(R.string.msg_message_count_many, 7))
    }

    @Test fun `the app itself has them, on the context Android gave it`() {
        val given = (context as Application).baseContext
        val app = AareApp()
        ReflectionHelpers.callInstanceMethod<Any?>(app, "attach", ClassParameter.from(Context::class.java, given))
        assertEquals("7 رسائل", app.getString(R.string.msg_message_count_many, 7))
        androidSetsTheDefault(app)
        assertEquals("0:40", formatTime(40_000))
        // Android hands the app its broadcasts through that context, and stops the app if it finds another.
        assertSame(given, app.baseContext)
        assertEquals("android.app.ContextImpl", app.baseContext.javaClass.name)
    }

    @Test fun `the car's screen speaks the app's language, whatever the phone's`() {
        val screen = context.createConfigurationContext(Configuration().apply { setLocale(Locale.US) })
        assertEquals("7 messages", screen.getString(R.string.msg_message_count_many, 7))
        val ours = Digits.on(screen, context)
        assertEquals("7 رسائل", ours.getString(R.string.msg_message_count_many, 7))
        assertEquals(View.LAYOUT_DIRECTION_RTL, ours.resources.configuration.layoutDirection)
        assertEquals("ar", ours.resources.configuration.locales[0].language)
    }

    @Test @Config(sdk = [25], qualifiers = "ar-rSA-hdpi") fun `it does on Android 7 too`() {
        val screen = context.createConfigurationContext(Configuration().apply { setLocale(Locale.US) })
        assertTrue(Digits.on(screen, context).getString(R.string.msg_message_count_many, 7).contains("رسائل"))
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
        assertTrue("the texts are still Arabic", Digits.on(context).getString(R.string.msg_message_count_many, 7).contains("رسائل"))
    }

    @Test @Config(sdk = [26]) fun `Android 8 finds the Arabic texts with them`() {
        assertEquals("7 رسائل", Digits.on(context).getString(R.string.msg_message_count_many, 7))
    }

    @Test fun `what the phone wrote its own way is written again`() {
        assertEquals("منذ 5 دقائق", Digits.latin("منذ ٥ دقائق"))
        assertEquals("1234567890", Digits.latin("۱۲۳۴۵۶۷۸۹۰"))
    }
}

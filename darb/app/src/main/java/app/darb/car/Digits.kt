package app.darb.car

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import java.text.DecimalFormatSymbols
import java.util.Locale

/**
 * One kind of digits on every screen: 0 to 9, as on the road's own signs. A phone set to some of the
 * Arabic-speaking countries would write others where it does the formatting, and "5:08" beside
 * "٠:٤٠" is two clocks to read.
 */
internal object Digits {
    /** [locale] itself if it writes these digits, or its twin that does. */
    fun latin(locale: Locale): Locale =
        if (DecimalFormatSymbols.getInstance(locale).zeroDigit == '0') locale
        else Locale.Builder().setLocale(locale).setUnicodeLocaleKeyword("nu", "latn").build()

    /**
     * For all this app formats itself. Android sets the phone's own again with every change of its
     * settings. The language stays as it is for whoever asks for that alone, a voice for one.
     */
    fun use() = Locale.setDefault(Locale.Category.FORMAT, latin(Locale.getDefault(Locale.Category.FORMAT)))

    /** What to lay over [base]'s own settings for its texts and times to have them; null if they do. */
    fun over(base: Context): Configuration? {
        // Before Android 8, the digits in a language's tag were taken for a part of its name.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
        val phone = base.resources.configuration.locales
        val ours = LocaleList(*Array(phone.size()) { latin(phone[it]) })
        // A new configuration comes with a text size of its own: none, so the phone's stays.
        return if (ours == phone) null else Configuration().apply { fontScale = 0f; setLocales(ours) }
    }

    /** [base] for a screen that isn't an activity's, with these digits in its texts and times. */
    fun on(base: Context): Context {
        val over = over(base) ?: return base
        val resources = base.createConfigurationContext(over).resources
        // A screen's size comes with its context, and nothing here may change it.
        if (resources.displayMetrics.densityDpi != base.resources.displayMetrics.densityDpi) return base
        return object : ContextWrapper(base) {
            override fun getResources(): Resources = resources
        }
    }

    /** What the phone wrote its own way: "منذ ٥ دقائق". */
    fun latin(text: CharSequence): String = buildString(text.length) {
        for (c in text) append(when (c) {
            in '٠'..'٩' -> '0' + (c - '٠')
            in '۰'..'۹' -> '0' + (c - '۰')
            else -> c
        })
    }
}

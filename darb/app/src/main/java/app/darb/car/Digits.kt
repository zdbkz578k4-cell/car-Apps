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

    /** The same languages, each with these digits. */
    private fun latin(locales: LocaleList) = LocaleList(*Array(locales.size()) { latin(locales[it]) })

    /**
     * For all this app formats itself, from its start. Android sets the default again with every
     * change of the phone's settings, and doesn't always tell the app: it takes the first language
     * of the app's own resources, so those have to come from [on] too.
     */
    fun use() = LocaleList.setDefault(latin(LocaleList.getDefault()))

    /** [locale]'s language and country alone, for whoever would trip over the digits: a voice, a recognizer. */
    fun language(locale: Locale = Locale.getDefault()): Locale =
        // Locale.stripExtensions() does this, from Android 8 on.
        if (locale.extensionKeys.isEmpty()) locale else Locale.Builder().setLocale(locale).clearExtensions().build()

    /** What to lay over [base]'s own settings for its texts and times to have them; null if they do. */
    fun over(base: Context): Configuration? = over(base.resources.configuration.locales, base)

    private fun over(languages: LocaleList, base: Context): Configuration? {
        // Before Android 8, the digits in a language's tag were taken for a part of its name.
        val ours = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) languages else latin(languages)
        // A new configuration comes with a text size of its own: none, so the phone's stays.
        return if (ours == base.resources.configuration.locales) null else Configuration().apply { fontScale = 0f; setLocales(ours) }
    }

    /**
     * [base] for a screen that isn't an activity's, or for the app's own resources, with these
     * digits in its texts and times. In the language of [app]: a car's screen only knows the
     * phone's, and the owner may have picked another for this app alone. Follows both as they change.
     */
    fun on(base: Context, app: Context = base): Context = base as? RoadContext ?: RoadContext(base, app)

    private class RoadContext(base: Context, private val app: Context) : ContextWrapper(base) {
        private var languages: LocaleList? = null
        private var theirs: Resources? = null
        private var ours: Resources? = null

        @Synchronized
        override fun getResources(): Resources {
            val own = super.getResources()
            val wanted = app.resources.configuration.locales
            if (own !== theirs || wanted != languages) {
                ours = over(wanted, baseContext)?.let { baseContext.createConfigurationContext(it).resources }
                    // A screen's size comes with its context, and nothing here may change it.
                    ?.takeIf { it.displayMetrics.densityDpi == own.displayMetrics.densityDpi }
                theirs = own
                languages = wanted
            }
            return ours ?: own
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

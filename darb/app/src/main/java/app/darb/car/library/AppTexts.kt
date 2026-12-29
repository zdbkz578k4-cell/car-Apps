package app.darb.car.library

import android.content.Context
import net.prototux.aare.R
import java.text.DateFormatSymbols
import java.util.Calendar
import java.util.Locale

/** The library's words from the app's strings, in the phone's language; numbers in the digits of road signs, as everywhere in Darb. */
internal class AppTexts(private val context: Context, private val now: () -> Long = System::currentTimeMillis) : Texts {
    override fun text(id: Int, vararg args: Any): String = context.getString(id, *args)

    override fun count(id: Int, count: Int): String = context.resources.getQuantityString(id, count, String.format(Locale.ROOT, "%d", count))

    override fun day(epochMs: Long): String {
        val day = Calendar.getInstance().apply { timeInMillis = epochMs }
        val today = Calendar.getInstance().apply { timeInMillis = now() }
        val month = DateFormatSymbols.getInstance(context.resources.configuration.locales[0]).months[day.get(Calendar.MONTH)]
        val said = String.format(Locale.ROOT, "%d ", day.get(Calendar.DAY_OF_MONTH)) + month
        return if (day.get(Calendar.YEAR) == today.get(Calendar.YEAR)) said else said + String.format(Locale.ROOT, " %d", day.get(Calendar.YEAR))
    }

    override fun length(ms: Long): String {
        val minutes = ((ms + 30_000) / 60_000).coerceAtLeast(1)
        fun n(value: Long) = String.format(Locale.ROOT, "%d", value)
        return when {
            minutes < 60 -> text(R.string.darb_lib_minutes, n(minutes))
            minutes % 60 == 0L -> text(R.string.darb_lib_hours, n(minutes / 60))
            else -> text(R.string.darb_lib_hours_minutes, n(minutes / 60), n(minutes % 60))
        }
    }
}

package app.darb.car

import android.content.Context
import android.telephony.TelephonyManager
import java.util.Locale
import net.prototux.aare.car.usesFahrenheit
import net.prototux.aare.ui.car.usesMiles

/** The country the phone is in, two letters: by the mobile network, then by the SIM's own. Only without either, by the phone's language. */
internal fun countryHere(context: Context): String {
    val phone = context.getSystemService(TelephonyManager::class.java)
    return listOf(phone?.networkCountryIso, phone?.simCountryIso, Locale.getDefault().country).firstOrNull { !it.isNullOrBlank() }.orEmpty().uppercase(Locale.ROOT)
}

/** Whether the roads here count in miles: a phone set to American English in Riyadh drives on kilometres. */
internal fun milesHere(context: Context): Boolean = usesMiles(Locale("", countryHere(context)))

/** Whether the weather here is told in Fahrenheit, by the country as well. */
internal fun fahrenheitHere(context: Context): Boolean = usesFahrenheit(Locale("", countryHere(context)))

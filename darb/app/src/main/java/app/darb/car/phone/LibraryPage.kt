package app.darb.car.phone

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.darb.car.DarbPrefs
import app.darb.car.Digits
import app.darb.car.countryHere
import app.darb.car.library.player.AudioCache
import app.darb.car.prayer.PrayerRules
import java.text.Collator
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.prototux.aare.R
import net.prototux.aare.ui.Pill
import net.prototux.aare.ui.Section
import net.prototux.aare.ui.Select
import net.prototux.aare.ui.Toggle
import net.prototux.aare.ui.startSafely

/** The phone app's page of Darb's library: what the «أدب» sign opens, what's kept on the phone, and whose all of it is. */
@Composable
internal fun LibraryPage() {
    val context = LocalContext.current
    val prefs = remember { DarbPrefs.of(context) }
    val scope = rememberCoroutineScope()
    var adab by remember { mutableStateOf(if (installed(context, DarbPrefs.ADAB_PACKAGE)) prefs.adabApp else null) }
    // Opening the cache reads the disk.
    var kept by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(Unit) { kept = withContext(Dispatchers.IO) { AudioCache.size(context) } }
    var rules by remember { mutableStateOf(prefs.prayerRules) }
    var rest by remember { mutableStateOf(prefs.restReminder) }
    LibraryPage(adab, { adab = it; prefs.adabApp = it }, kept, {
        scope.launch { kept = withContext(Dispatchers.IO) { AudioCache.clear(context); AudioCache.size(context) } }
    }) {
        PrayerSection(rules, PrayerRules.of(countryHere(context))) { rules = it; prefs.prayerRules = it }
        RestSection(rest) { rest = it; prefs.restReminder = it }
    }
}

/** [adab]: whether its sign opens the Adab app, or null without one on this phone. [kept]: bytes, null while that's being read. */
@Composable
internal fun LibraryPage(adab: Boolean?, setAdab: (Boolean) -> Unit, kept: Long?, clear: () -> Unit, prayers: @Composable () -> Unit) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (adab != null) Section(stringResource(R.string.darb_page_adab)) {
            Toggle(stringResource(R.string.darb_page_adab_app), stringResource(R.string.darb_page_adab_app_text), adab, setAdab)
        }
        prayers()
        Section(stringResource(R.string.darb_page_kept)) {
            Quiet(stringResource(R.string.darb_page_kept_text))
            Spacer(Modifier.height(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(kept?.let { Digits.latin(Formatter.formatShortFileSize(context, it)) }.orEmpty(), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                if (kept != null && kept > 0) Pill(stringResource(R.string.darb_page_clear), Icons.Rounded.DeleteSweep, clear)
            }
        }
        Section(stringResource(R.string.darb_page_sources)) {
            Source(stringResource(R.string.darb_source_quran), "mp3quran.net", "https://www.mp3quran.net")
            Source(stringResource(R.string.darb_source_podcasts), stringResource(R.string.darb_source_podcasts_text), null)
            Source(stringResource(R.string.darb_source_adab), stringResource(R.string.darb_source_adab_text), null)
            Source(stringResource(R.string.darb_source_radio), "Radio Browser", "https://www.radio-browser.info")
            Spacer(Modifier.height(8.dp))
            Quiet(stringResource(R.string.darb_source_owners))
        }
    }
}

/** Whose rules the prayer times follow: the country's own ([here]), or [chosen] ones. */
@Composable
internal fun PrayerSection(chosen: PrayerRules?, here: PrayerRules, choose: (PrayerRules?) -> Unit) = Section(stringResource(R.string.darb_prayer_times)) {
    Quiet(stringResource(R.string.darb_page_prayer_text))
    Spacer(Modifier.height(12.dp))
    val world = stringResource(R.string.darb_page_prayer_world)
    fun name(rules: PrayerRules) = if (rules == PrayerRules.WORLD) world else Locale("", rules.country).displayCountry
    val own = PrayerRules.entries.filter { it != PrayerRules.WORLD }.sortedWith(compareBy(Collator.getInstance(), ::name))
    Select(null, listOf("" to stringResource(R.string.darb_page_prayer_here, name(here))) + (own + PrayerRules.WORLD).map { it.name to name(it) }, chosen?.name.orEmpty()) { picked ->
        choose(PrayerRules.entries.firstOrNull { it.name == picked })
    }
}

/** Whether the car's screen says so when it's time for a rest. */
@Composable
internal fun RestSection(on: Boolean, set: (Boolean) -> Unit) = Section(stringResource(R.string.darb_page_road)) {
    Toggle(stringResource(R.string.darb_page_rest), stringResource(R.string.darb_page_rest_text), on, set)
}

@Composable
private fun Quiet(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** One part of the library and where it comes from; [link] opens in the browser. */
@Composable
private fun Source(what: String, from: String, link: String?) {
    val context = LocalContext.current
    val open = if (link == null) Modifier else Modifier.clickable { context.startSafely(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
    Row(Modifier.fillMaxWidth().then(open).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(what, style = MaterialTheme.typography.bodyLarge)
            Quiet(from)
        }
        if (link != null) {
            Spacer(Modifier.width(12.dp))
            Icon(Icons.Rounded.OpenInNew, null, tint = MaterialTheme.colorScheme.primary)
        }
    }
}

private fun installed(context: Context, packageName: String) = runCatching { context.packageManager.getPackageInfo(packageName, 0) }.isSuccess

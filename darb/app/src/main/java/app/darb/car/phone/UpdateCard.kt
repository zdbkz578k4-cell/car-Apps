package app.darb.car.phone

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import app.darb.car.DarbPrefs
import app.darb.car.Digits
import app.darb.car.update.Trouble
import app.darb.car.update.UpdateState
import app.darb.car.update.Updates
import net.prototux.aare.BuildConfig
import net.prototux.aare.R
import net.prototux.aare.ui.Pill
import net.prototux.aare.ui.Section
import net.prototux.aare.ui.Toggle
import net.prototux.aare.ui.startSafely

/** A new version of Darb, until it's installed or put off; nothing when there's none. */
@Composable
internal fun UpdateCard() {
    val context = LocalContext.current
    val updates = remember { Updates.of(context) }
    val state by updates.state.collectAsState()
    // Android's question opens by itself, once.
    LaunchedEffect(state) { (state as? UpdateState.Asking)?.takeIf { !it.opened }?.let { it.opened = true; context.startSafely(it.question) } }
    UpdateCard(state, updates.allowed(), {
        if (updates.allowed() || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) updates.update() else context.startSafely(updates.permission())
    }, updates::later, updates::cancel, context::startSafely)
}

/** [allowed]: whether the phone lets Darb install, or the owner has to go to its settings first. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun UpdateCard(state: UpdateState, allowed: Boolean, update: () -> Unit, later: () -> Unit, cancel: () -> Unit, open: (Intent) -> Unit) {
    val release = state.release ?: return
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(colors.primaryContainer).padding(24.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.SystemUpdate, null, Modifier.size(28.dp), tint = colors.onPrimaryContainer)
            Spacer(Modifier.width(16.dp))
            Column {
                Text(stringResource(R.string.darb_update_title, release.name), style = MaterialTheme.typography.titleMedium, color = colors.onPrimaryContainer)
                val mine = BuildConfig.VERSION_NAME
                Quiet(if (release.size > 0) stringResource(R.string.darb_update_size, mine, Digits.latin(Formatter.formatShortFileSize(context, release.size)))
                    else stringResource(R.string.darb_update_yours, mine))
            }
        }
        Spacer(Modifier.height(16.dp))
        when (state) {
            is UpdateState.Newest -> Unit
            is UpdateState.Ready -> {
                // As they were written, whatever the phone's language.
                if (release.notes.isNotEmpty()) {
                    Text(release.notes, style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content), color = colors.onPrimaryContainer)
                    Spacer(Modifier.height(16.dp))
                }
                state.trouble?.let {
                    // The card's own ink: red is hard to read on its blue at night.
                    Row {
                        Icon(Icons.Rounded.ErrorOutline, null, Modifier.size(20.dp), tint = colors.onPrimaryContainer)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(it.words), style = MaterialTheme.typography.bodyMedium, color = colors.onPrimaryContainer)
                    }
                    Spacer(Modifier.height(16.dp))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                    Pill(stringResource(R.string.darb_update_now), null, update)
                    if (state.trouble == Trouble.REFUSED)
                        TextButton({ open(Intent(Intent.ACTION_VIEW, Uri.parse(Updates.PAGE))) }) { Text(stringResource(R.string.darb_update_page)) }
                    TextButton(later) { Text(stringResource(R.string.darb_update_later)) }
                }
                if (!allowed && state.trouble != Trouble.PERMISSION) {
                    Spacer(Modifier.height(8.dp))
                    Quiet(stringResource(R.string.darb_update_first))
                }
            }
            is UpdateState.Downloading -> {
                val percent = state.percent
                if (percent == null) LinearProgressIndicator(Modifier.fillMaxWidth()) else LinearProgressIndicator({ percent / 100f }, Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(if (percent == null) stringResource(R.string.darb_update_downloading) else stringResource(R.string.darb_update_percent, percent.toString()),
                        Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = colors.onPrimaryContainer)
                    TextButton(cancel) { Text(stringResource(R.string.common_cancel)) }
                }
            }
            is UpdateState.Installing -> {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Spacer(Modifier.height(12.dp))
                Text(stringResource(R.string.darb_update_installing), style = MaterialTheme.typography.bodyMedium, color = colors.onPrimaryContainer)
            }
            is UpdateState.Asking -> {
                Text(stringResource(R.string.darb_update_asking), style = MaterialTheme.typography.bodyMedium, color = colors.onPrimaryContainer)
                Spacer(Modifier.height(12.dp))
                Pill(stringResource(R.string.darb_update_finish), null) { open(state.question) }
            }
        }
    }
}

@Composable
private fun Quiet(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer)

/** On the page about Darb: whether it looks for newer versions, and to look now. */
@Composable
internal fun UpdateSection() = Section(stringResource(R.string.setup_section_updates)) {
    val context = LocalContext.current
    val updates = remember { Updates.of(context) }
    var follow by remember { mutableStateOf(DarbPrefs.of(context).updates) }
    var word by remember { mutableStateOf<String?>(null) }
    val looking = stringResource(R.string.update_checking)
    Toggle(stringResource(R.string.setup_toggle_updates_title), stringResource(R.string.darb_update_text), follow) { follow = it; updates.follow(it) }
    Row {
        TextButton(enabled = word != looking, onClick = {
            word = looking
            updates.lookNow { found ->
                // A newer one is on its own card, above.
                word = when {
                    found == null -> context.getString(R.string.update_check_failed)
                    updates.state.value is UpdateState.Newest -> context.getString(R.string.update_check_latest, BuildConfig.VERSION_NAME)
                    else -> null
                }
            }
        }) { Text(stringResource(R.string.update_check_now)) }
        TextButton({ context.startSafely(Intent(Intent.ACTION_VIEW, Uri.parse(Updates.PAGE))) }) { Text(stringResource(R.string.darb_update_page)) }
    }
    word?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

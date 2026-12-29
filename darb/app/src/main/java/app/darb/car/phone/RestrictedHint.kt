package app.darb.car.phone

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import net.prototux.aare.R
import net.prototux.aare.ui.Pill

/**
 * The way past Android's block on notification access for an app that was installed from a file:
 * under the setup's row, once it was tried in vain. [openAppInfo] opens Darb's page in the settings.
 */
@Composable
internal fun RestrictedHint(openAppInfo: () -> Unit) {
    // In line with the row's words, past its tick.
    Column(Modifier.padding(start = 38.dp, bottom = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(stringResource(R.string.darb_restricted_text), style = MaterialTheme.typography.bodySmall)
        Pill(stringResource(R.string.darb_restricted_open), null, openAppInfo)
    }
}

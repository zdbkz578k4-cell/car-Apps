package app.darb.car.phone

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import net.prototux.aare.PinnedHeadUnits
import net.prototux.aare.cert.CertificateStore

/**
 * Whether the phone has the certificate most cars ask for: a step of the setup, as a first drive fails
 * without it. Null when there's no such step: a car has taken this phone without one.
 */
internal fun certificateStep(google: Boolean, trusted: Set<String>): Boolean? = when {
    google -> true
    // Programs on a computer ("tcp") take any phone.
    trusted.any { it != "tcp" } -> null
    else -> false
}

/** [certificateStep] of this phone, read again with every [changed]. */
@Composable
internal fun rememberCertificateStep(vararg changed: Any?): Boolean? {
    val context = LocalContext.current
    val step by produceState<Boolean?>(null, *changed) {
        value = withContext(Dispatchers.IO) { certificateStep(CertificateStore(context).hasGoogleCertificate(), PinnedHeadUnits(context).all.keys) }
    }
    return step
}

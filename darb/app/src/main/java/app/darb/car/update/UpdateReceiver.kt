package app.darb.car.update

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import androidx.core.content.IntentCompat
import net.prototux.aare.service.ProjectionService

/** Hears from Android how an update of Darb went, and that the app is a new version now. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val updates = Updates.of(context)
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            updates.replaced()
            // The update ended the app: it listens for the car again, as after a restart of the phone.
            runCatching { ProjectionService.startIdleIfEnabled(context) }
        } else if (intent.hasExtra(PackageInstaller.EXTRA_STATUS)) {
            updates.answered(intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, 0), intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE),
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java), intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE))
        }
    }
}

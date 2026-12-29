package app.darb.car

import net.prototux.aare.ui.car.CarAppEntry
import net.prototux.aare.ui.car.CarAppKind

/**
 * When the car screen says that the phone's apps can't be heard in the car. Darb's own library reaches
 * the car by itself, so who listens to nothing else isn't told at every pause: only once another app's
 * sound is wanted, and once a drive.
 */
internal class SoundHint(private val say: () -> Unit) {
    /** Whether the phone passes its apps' sound on. Until the car session has tried, nothing is said. */
    var passes = true
        set(value) { field = value; check() }

    private var wanted = false
    private var said = false

    /** An app was opened on the car screen. */
    fun opened(app: CarAppEntry, own: String) { if (soundsOnPhone(app, own)) wanted() }

    /** Something plays, in the app [pkg]. */
    fun plays(pkg: String, own: String) { if (pkg != own) wanted() }

    private fun wanted() { wanted = true; check() }
    private fun check() { if (!passes && wanted && !said) { said = true; say() } }

    private fun soundsOnPhone(app: CarAppEntry, own: String) = when (app.kind) {
        CarAppKind.BROWSER, CarAppKind.PHONE_SCREEN -> true
        CarAppKind.MEDIA, CarAppKind.NAVIGATION, CarAppKind.TEMPLATED, CarAppKind.STANDALONE -> app.packageName != own
        // Calls, the assistant, messages read aloud and the videos have ways of their own; the rest is silent.
        else -> false
    }
}

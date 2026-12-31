package app.darb.car.update

import android.content.Intent
import androidx.annotation.StringRes
import net.prototux.aare.R

/** Where Darb stands with its own updates. */
internal sealed interface UpdateState {
    /** The version it's about. */
    val release: Release?

    /** The newest version is installed, as far as is known. */
    data object Newest : UpdateState { override val release = null }

    /** [release] is there to be had. [trouble]: why it isn't installed, although that was tried. */
    data class Ready(override val release: Release, val trouble: Trouble? = null) : UpdateState

    /** [percent] of it is on the phone; null while its size isn't known. */
    data class Downloading(override val release: Release, val percent: Int?) : UpdateState

    /** It's looked over and handed to Android, which ends the app when it takes it. */
    data class Installing(override val release: Release) : UpdateState

    /** Android wants the owner's word first: [question] opens its page for that. */
    class Asking(override val release: Release, val question: Intent) : UpdateState {
        /** Whether its page was opened by itself already: only once, then with a button. */
        var opened = false
    }
}

/** Why an update came to nothing, in words for the owner. */
internal enum class Trouble(@StringRes val words: Int) {
    /** Darb may not install anything yet: the phone's settings have a switch for it. */
    PERMISSION(R.string.darb_update_trouble_permission),
    DRIVING(R.string.darb_update_trouble_driving),
    NETWORK(R.string.darb_update_trouble_network),
    ROOM(R.string.darb_update_trouble_room),
    /** The file isn't the one that was published. */
    DAMAGED(R.string.darb_update_trouble_damaged),
    /** It's whole, but not this app, or not signed with its key. */
    STRANGER(R.string.darb_update_trouble_stranger),
    REFUSED(R.string.darb_update_trouble_refused),
}

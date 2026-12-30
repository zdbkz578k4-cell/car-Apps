package app.darb.car.library

import android.net.Uri
import app.darb.car.library.signs.SignProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import net.prototux.aare.BuildConfig

/** The four parts of Darb's own library, each with a sign on the home screen. In the order of its tabs. */
enum class Section(
    /** In media ids and saved positions: never change it once released. */
    val id: String,
) {
    QURAN("quran"), PODCAST("podcast"), ADAB("adab"), RADIO("radio");

    companion object {
        fun byId(id: String?): Section? = entries.firstOrNull { it.id == id }

        /** The section a media id belongs to: ids start with its name ("quran/…"). */
        fun ofMediaId(id: String?): Section? = byId(id?.substringBefore('/'))
    }
}

/** What Darb's own player is on, for the car screen, which runs in the same process. */
object LibraryNow {
    /** Darb's library among the car screen's apps. */
    const val APP_ID = "media:" + BuildConfig.APPLICATION_ID

    private val current = MutableStateFlow<Section?>(null)
    private val cover = MutableStateFlow<Art.Photo?>(null)
    private val open = MutableStateFlow<Section?>(null)

    /** The section of what plays (or is paused), or null: nothing was chosen yet. */
    val section: StateFlow<Section?> = current

    /** Its cover, if that's one of our own photographs: the car's screen shows it in its look's own light. */
    val photo: StateFlow<Art.Photo?> = cover

    /** The section whose lists or player the car's screen showed last, or null: none yet. */
    val shown: StateFlow<Section?> = open

    /** The section the way to the library leads to: the last one that isn't the Quran, which has a way of its own. */
    var beside: Section = Section.PODCAST
        private set

    /** The car's screen shows [section]. */
    fun show(section: Section?) {
        open.value = section
        if (section != null && section != Section.QURAN) beside = section
    }

    /** [picture]: the address of its cover. */
    fun set(section: Section?, picture: Uri? = null) {
        cover.value = picture?.let(SignProvider::photo)
        current.value = section
    }
}

package app.darb.car.library.signs

import app.darb.car.library.Art
import app.darb.car.library.Section

/**
 * What stands before a row of the library's lists: a surah, by its number; one letter; or a symbol.
 * Their provider answers any app, so only these are drawn, whatever it is asked for.
 */
internal data class SignFace(val section: Section, val face: String) {
    val isSymbol: Boolean get() = face in SYMBOLS

    /** A name for its file, plain letters whatever the face. */
    val file: String get() = "${section.id}-${if (face.length > 1 || face[0].isDigit()) face else "%04x".format(face[0].code)}"

    companion object {
        const val LETTERS = "letters"
        const val RECITERS = "reciters"
        const val LANGUAGES = "languages"
        const val RADIO = "radio"
        val SYMBOLS = setOf(LETTERS, RECITERS, LANGUAGES, RADIO)
        private val NUMBER = Regex("[1-9][0-9]{0,2}")

        /** From an address's two parts, or null if it's no sign of ours. */
        fun of(parts: List<String>): SignFace? {
            if (parts.size != 2) return null
            val section = Section.byId(parts[0]) ?: return null
            val face = parts[1]
            return if (NUMBER.matches(face) || face in SYMBOLS || (face.length == 1 && (face[0].isLetter() || face == "؟"))) SignFace(section, face) else null
        }
    }
}

/** Where the photographs are found. */
internal object Photos {
    const val PATH = "photo"

    /** From an address's parts, or null if there's no such photograph. */
    fun of(parts: List<String>): Art.Photo? {
        if (parts.size != 3 || parts[0] != PATH || parts[2].length > 2) return null
        val section = Section.byId(parts[1]) ?: return null
        val which = parts[2].toIntOrNull()?.takeIf { it.toString() == parts[2] } ?: return null
        return if (which in Finish.CITY.photos(section).indices) Art.Photo(section, which) else null
    }

    /** One of [section]'s: the same for the same [key], and a different one for the next. */
    fun of(section: Section, key: Int): Art.Photo = Art.Photo(section, key.mod(Finish.CITY.photos(section).size))
}

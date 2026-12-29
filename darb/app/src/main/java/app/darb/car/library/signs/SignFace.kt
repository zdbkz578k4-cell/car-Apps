package app.darb.car.library.signs

import app.darb.car.library.Section

/**
 * What one of the library's small signs shows: a surah's number, one letter, or a symbol. The signs'
 * provider answers any app, so only these are drawn, whatever it is asked for.
 */
internal data class SignFace(val section: Section, val face: String) {
    val isNumber: Boolean get() = face[0].isDigit()
    val isSymbol: Boolean get() = face in SYMBOLS

    /** A name for its file, plain letters whatever the face. */
    val file: String get() = "$LOOK-${section.id}-${if (isNumber || isSymbol) face else "%04x".format(face[0].code)}.png"

    companion object {
        /** Goes up when the signs are drawn differently, so none is left as it was. */
        private const val LOOK = 1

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
            val known = NUMBER.matches(face) || face in SYMBOLS || (face.length == 1 && (face[0] in 'ء'..'ي' || face[0].isLetter() || face == "؟"))
            return if (known) SignFace(section, face) else null
        }
    }
}

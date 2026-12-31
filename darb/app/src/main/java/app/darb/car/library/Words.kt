package app.darb.car.library

/**
 * Arabic as people type it and say it: without vowel marks, and with one form for the letters that
 * are often written for each other. Both sides of a search go through here.
 */
object Words {
    /** What only says "play", "open" or "in the voice of": never what is looked for. */
    private val COMMANDS = listOf(
        "شغل", "شغلي", "شغّلي", "افتح", "افتحي", "اسمع", "اسمعني", "سمعني", "تشغيل", "استمع", "ابغى", "أبغى", "أريد",
        "بصوت", "للقارئ", "للشيخ", "لـ", "على", "في", "من", "دروب", "duroob", "doroob", "play", "open", "listen", "to", "by",
    ).map(::plain).toSet()

    /** [text] in its plain form, words parted by single spaces. */
    fun plain(text: String): String {
        val out = StringBuilder(text.length)
        for (c in text) when (c) {
            in '\u064B'..'\u065F', '\u0670', '\u0640', 'ء' -> {} // vowel marks, the small alif, the stretch
            in '\u200B'..'\u200F', in '\u202A'..'\u202E', in '\u2060'..'\u2069', '\uFEFF' -> {}
            'أ', 'إ', 'آ', 'ٱ' -> out.append('ا')
            'ة' -> out.append('ه')
            'ى', 'ئ' -> out.append('ي')
            'ؤ' -> out.append('و')
            in '٠'..'٩' -> out.append('0' + (c - '٠'))
            in '۰'..'۹' -> out.append('0' + (c - '۰'))
            else -> when {
                c.isLetterOrDigit() -> out.append(c.lowercaseChar())
                out.isNotEmpty() && out.last() != ' ' -> out.append(' ')
            }
        }
        return out.trim().toString()
    }

    /** The words of a name or a title; «عبد الرحمن» and «أبو بكر» are one word each, as they're often written. */
    fun of(text: String): List<String> {
        val words = ArrayList<String>()
        for (word in plain(text).split(' ')) {
            if (word.isEmpty()) continue
            if (words.isNotEmpty() && words.last() in JOINED) words[words.lastIndex] = words.last() + word
            else words += word
        }
        return words
    }

    /** What's looked for in a search or a spoken command. */
    fun wanted(text: String): List<String> = of(text).filter { it !in COMMANDS }

    /** Whether the word typed so far, [typed], may be the beginning of [word], with or without «ال». */
    fun begins(typed: String, word: String): Boolean {
        val bare = bare(typed)
        return bare(word).startsWith(bare) || word.startsWith(typed) || (bare.length >= 4 && word.contains(bare))
    }

    /** The one letter that stands for a name or a title on a sign: [word]'s first, without its «ال». */
    fun sign(word: String): String = when (val letter = bare(word).firstOrNull()) {
        null -> "؟"
        'ا' -> "أ"
        else -> letter.toString()
    }

    /** [word] without its «ال» («و», «ب» and the like stay: they're rare in names). */
    fun bare(word: String): String = if (word.length > 3 && word.startsWith("ال")) word.substring(2) else word

    /**
     * How well a [title] fits what's [wanted]; 0 if a word is missing from it and from [also]
     * (its author, say). The whole title is best, then its beginning, then its words anywhere; each
     * of them a little better ([IN_FULL]) where no word is only begun: «الحلقة 1» is not «الحلقة 19».
     */
    fun score(wanted: List<String>, title: List<String>, also: List<String> = emptyList()): Int {
        if (wanted.isEmpty()) return 0
        val inTitle = wanted.count { typed -> title.any { begins(typed, it) } }
        val fits = when {
            inTitle == wanted.size && wanted.size == title.size && wanted.zip(title).all { (a, b) -> bare(a) == bare(b) } -> return WHOLE
            inTitle == wanted.size && title.isNotEmpty() && (wanted.size == title.size || begins(wanted.first(), title.first())) -> BEGINNING
            inTitle == wanted.size -> ANYWHERE
            wanted.all { typed -> title.any { begins(typed, it) } || also.any { begins(typed, it) } } -> if (inTitle > 0) WITH_AUTHOR else return AUTHOR
            else -> return 0
        }
        val inFull = wanted.all { said -> title.any { bare(it) == bare(said) } || also.any { bare(it) == bare(said) } }
        return if (inFull) fits + IN_FULL else fits
    }

    const val WHOLE = 100
    const val BEGINNING = 80
    const val ANYWHERE = 60
    const val WITH_AUTHOR = 50
    const val AUTHOR = 40
    const val IN_FULL = 5

    private val JOINED = setOf("عبد", "ابو", "ابي")
}

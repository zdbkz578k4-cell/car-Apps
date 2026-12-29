package app.darb.car.library

import net.prototux.aare.R
import org.w3c.dom.Element
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/** The app's own Arabic, read from its file: what the lists say in these tests is what the car's screen says. */
object ArabicTexts : Texts {
    private val strings = HashMap<String, String>()
    private val plurals = HashMap<String, Map<String, String>>()

    init {
        val root = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(File("src/main/res/values-ar/strings_darb.xml")).documentElement
        fun Element.all(tag: String) = getElementsByTagName(tag).let { list -> List(list.length) { list.item(it) as Element } }
        root.all("string").forEach { strings[it.getAttribute("name")] = it.textContent.replace("\\'", "'") }
        root.all("plurals").forEach { p -> plurals[p.getAttribute("name")] = p.all("item").associate { it.getAttribute("quantity") to it.textContent } }
    }

    private val names = (R.string::class.java.fields + R.plurals::class.java.fields).filter { it.name.startsWith("darb_") }.associate { it.getInt(null) to it.name }

    override fun text(id: Int, vararg args: Any): String = strings.getValue(names.getValue(id)).format(Locale.ROOT, *args)

    /** Unicode's rule for Arabic. */
    override fun count(id: Int, count: Int): String {
        val quantity = when {
            count == 0 -> "zero"
            count == 1 -> "one"
            count == 2 -> "two"
            count % 100 in 3..10 -> "few"
            count % 100 in 11..99 -> "many"
            else -> "other"
        }
        return plurals.getValue(names.getValue(id)).getValue(quantity).format(Locale.ROOT, count.toString())
    }

    override fun day(epochMs: Long): String = SimpleDateFormat("d/M/yyyy", Locale.ROOT).format(Date(epochMs))
    override fun length(ms: Long): String = "${ms / 60_000} د"
}

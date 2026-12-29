package app.darb.car.library

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** What was last read of a podcast's feed, kept so its new episodes are there at once, and without a network. */
internal class FeedFile(private val file: File) {
    class Kept(val feed: Feed, val readAt: Long, val version: Web.Version)

    fun read(): Kept? = runCatching {
        if (!file.exists()) return null
        val root = JSONObject(file.readText())
        val list = root.getJSONArray("episodes")
        val episodes = List(list.length()) { i -> list.getJSONArray(i).let { Episode(it.getString(0), it.getString(1), it.getLong(2), it.getLong(3)) } }
        Kept(Feed(root.optBoolean("serial"), episodes), root.getLong("readAt"),
            Web.Version(root.optString("etag").ifEmpty { null }, root.optString("modified").ifEmpty { null }))
    }.getOrNull()

    fun write(kept: Kept) {
        val list = JSONArray()
        for (e in kept.feed.episodes) list.put(JSONArray().put(e.url).put(e.title).put(e.durationMs).put(e.publishedMs))
        val root = JSONObject().put("readAt", kept.readAt).put("serial", kept.feed.serial)
            .put("etag", kept.version.etag.orEmpty()).put("modified", kept.version.modified.orEmpty()).put("episodes", list)
        file.replaceWith(root.toString())
    }
}

/** Writes a file whole or not at all. */
internal fun File.replaceWith(text: String) {
    parentFile?.mkdirs()
    val part = File("$path.part")
    part.writeText(text)
    if (!part.renameTo(this)) { delete(); part.renameTo(this) }
}

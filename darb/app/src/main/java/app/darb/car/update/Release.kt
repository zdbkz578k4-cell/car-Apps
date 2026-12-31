package app.darb.car.update

import org.json.JSONObject

/** A published version of Darb, as darb/update.json tells of it: the release workflow writes that file. */
internal data class Release(val code: Long, val name: String, val url: String, val sha256: String, val size: Long, val notes: String) {
    companion object {
        private val HASH = Regex("[0-9a-f]{64}")

        /** What [text] offers to the [light] build or to the whole one; null if anything of it is missing, or can't be. */
        fun read(text: String, light: Boolean): Release? = runCatching {
            val all = JSONObject(text)
            // Each build is renewed by its own kind: the light one leaves out what some phones refuse.
            val file = if (light) all.getJSONObject("light") else all
            Release(all.getLong("versionCode"), all.getString("versionName").trim(), file.getString("apkUrl").trim(),
                file.getString("sha256").trim().lowercase(), file.optLong("size"), all.optString("notes").trim())
        }.getOrNull()?.takeIf { it.code > 0 && it.name.isNotEmpty() && it.url.startsWith("http") && HASH.matches(it.sha256) }
    }
}

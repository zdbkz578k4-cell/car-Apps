package app.darb.car.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** What the phone makes of darb/update.json. */
class ReleaseTest {
    private val hash = "ab12".repeat(16)
    private val other = "cd34".repeat(16)
    private val text = """{ "versionCode": 301, "versionName": "0.3.1", "notes": "• الأول\n• الثاني\n",
        "apkUrl": "https://example.test/Darb-0.3.1.apk", "sha256": "$hash", "size": 23000000,
        "light": { "apkUrl": "https://example.test/Darb-0.3.1-light.apk", "sha256": "$other", "size": 22000000 } }"""

    @Test fun `each build is offered its own kind`() {
        assertEquals(Release(301, "0.3.1", "https://example.test/Darb-0.3.1.apk", hash, 23_000_000, "• الأول\n• الثاني"), Release.read(text, light = false))
        assertEquals(Release(301, "0.3.1", "https://example.test/Darb-0.3.1-light.apk", other, 22_000_000, "• الأول\n• الثاني"), Release.read(text, light = true))
    }

    @Test fun `it does without a size and without notes`() {
        val bare = """{"versionCode":301,"versionName":"0.3.1","apkUrl":"https://example.test/a.apk","sha256":"${hash.uppercase()}"}"""
        assertEquals(Release(301, "0.3.1", "https://example.test/a.apk", hash, 0, ""), Release.read(bare, light = false))
        assertNull("it has nothing for the light build", Release.read(bare, light = true))
    }

    @Test fun `what isn't whole is no version`() {
        for (broken in listOf("", "404: Not Found", "[]", "{}", text.dropLast(1), text.replace("301", "0"), text.replace("301", "\"new\""), text.replace("\"0.3.1\"", "\" \""),
            text.replace(hash, "ab12"), text.replace(hash, "zz12".repeat(16)), text.replace("https://example.test/Darb-0.3.1.apk", "file:///sdcard/a.apk"), text.replace("\"apkUrl\"", "\"url\"")))
            assertNull(broken, Release.read(broken, light = false))
    }
}

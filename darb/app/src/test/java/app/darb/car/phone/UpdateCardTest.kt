package app.darb.car.phone

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import app.darb.car.ui.DrawnScreen
import app.darb.car.ui.words
import app.darb.car.update.Release
import app.darb.car.update.Trouble
import app.darb.car.update.UpdateState
import app.darb.car.update.Updates
import net.prototux.aare.BuildConfig
import net.prototux.aare.R
import net.prototux.aare.ui.theme.PhoneTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowChoreographer
import java.time.Duration

/** The card of a new version on a small phone: what it says at each step, and what its buttons do. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ar-ldrtl-w360dp-h640dp-mdpi", application = android.app.Application::class)
class UpdateCardTest {
    private val context = RuntimeEnvironment.getApplication()
    private val release = Release(301, "0.3.1", "https://example.test/a.apk", "00".repeat(32), 23_400_000, "• الأول\n• الثاني")
    private val question = Intent("android.content.pm.action.CONFIRM_INSTALL")
    private val done = mutableListOf<Any>()

    private fun say(id: Int, vararg with: Any) = context.getString(id, *with)

    private fun <T> card(state: UpdateState, allowed: Boolean = true, look: (DrawnScreen<ComponentActivity>) -> T): T =
        DrawnScreen(Robolectric.buildActivity(ComponentActivity::class.java).setup(), 360, 640).use { screen ->
            // The bar of an unknown length never comes to rest: its pictures wait for the test's clock, instead of moving it on.
            ShadowChoreographer.setPaused(true)
            ShadowChoreographer.setFrameDelay(Duration.ofMillis(16))
            try {
                screen.activity.setContent { PhoneTheme(dark = false) { UpdateCard(state, allowed, { done += "update" }, { done += "later" }, { done += "cancel" }, { done += it }) } }
                look(screen)
            } finally {
                ShadowChoreographer.setPaused(false)
            }
        }

    private fun DrawnScreen<*>.texts() = nodes().mapNotNull { it.words }

    /** Presses the button that says [text]. */
    private fun DrawnScreen<*>.press(text: String) = press(generateSequence(nodes().single { it.words == text }) { it.parent }.first { SemanticsActions.OnClick in it.config })

    @Test fun `there's none while the newest version is installed`() = assertEquals(emptyList<String>(), card(UpdateState.Newest) { it.texts() })

    @Test fun `it says what's new, and waits for the owner`() = card(UpdateState.Ready(release)) { screen ->
        assertEquals(listOf(say(R.string.darb_update_title, "0.3.1"), say(R.string.darb_update_size, BuildConfig.VERSION_NAME, "23 م.ب"), release.notes, say(R.string.darb_update_now), say(R.string.darb_update_later)),
            screen.texts().map { it.replace(Regex("23.م"), "23 م").replace("\u200F", "") })
        screen.press(say(R.string.darb_update_now))
        screen.press(say(R.string.darb_update_later))
        assertEquals(listOf<Any>("update", "later"), done)
    }

    @Test fun `it tells of the phone's settings before it opens them`() {
        val first = say(R.string.darb_update_first)
        assertTrue(first in card(UpdateState.Ready(release), allowed = false) { it.texts() })
        assertTrue(first !in card(UpdateState.Ready(release)) { it.texts() })
        // Said once is enough.
        val back = card(UpdateState.Ready(release, Trouble.PERMISSION), allowed = false) { it.texts() }
        assertTrue(first !in back && say(R.string.darb_update_trouble_permission) in back)
    }

    @Test fun `each trouble is told, and one that a hand may mend opens the page of all versions`() {
        for (trouble in Trouble.entries) card(UpdateState.Ready(release, trouble)) { screen ->
            assertTrue("$trouble", say(trouble.words) in screen.texts())
            // Not for a file with somebody else's key: that's nothing to install by hand either.
            val page = trouble == Trouble.REFUSED
            assertEquals("$trouble", page, say(R.string.darb_update_page) in screen.texts())
            if (page) { done.clear(); screen.press(say(R.string.darb_update_page)); assertEquals(Updates.PAGE, (done.single() as Intent).dataString) }
        }
    }

    @Test fun `it shows how far the download is, and stops it`() {
        fun progress(nodes: List<SemanticsNode>) = nodes.firstNotNullOf { it.config.getOrNull(SemanticsProperties.ProgressBarRangeInfo) }
        card(UpdateState.Downloading(release, 45)) { screen ->
            assertTrue(say(R.string.darb_update_percent, "45") in screen.texts())
            assertEquals(0.45f, progress(screen.nodes()).current, 0f)
            screen.press(say(R.string.common_cancel))
            assertEquals(listOf<Any>("cancel"), done)
        }
        assertTrue(say(R.string.darb_update_downloading) in card(UpdateState.Downloading(release, null)) { it.texts() })
        assertTrue(say(R.string.darb_update_installing) in card(UpdateState.Installing(release)) { it.texts() })
    }

    @Test fun `Android's question can be opened again`() = card(UpdateState.Asking(release, question)) { screen ->
        screen.press(say(R.string.darb_update_finish))
        assertEquals(listOf<Any>(question), done)
    }
}

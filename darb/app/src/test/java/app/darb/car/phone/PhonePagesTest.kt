package app.darb.car.phone

import android.content.Intent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.dp
import app.darb.car.ui.DrawnScreen
import app.darb.car.ui.layout
import app.darb.car.ui.words
import app.darb.car.update.Updates
import net.prototux.aare.R
import net.prototux.aare.permissions.Capability
import net.prototux.aare.ui.MainActivity
import net.prototux.aare.ui.theme.CarThemes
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

/** Every page of the phone's app on a small phone, all of its height at once: no word is cut in two for want of room. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class)
class PhonePagesTest {
    // The light build has no messages.
    private val pages = listOfNotNull(R.string.darb_page_title, R.string.setup_page_car_screen_title, R.string.setup_page_apps_title,
        R.string.assistant_settings_title, R.string.msg_settings_title.takeIf { Capability.NOTIFICATION_LISTENER.applies }, R.string.audio_settings_title,
        R.string.setup_page_connection_title,
        R.string.setup_page_car_data_title, R.string.home_page_title, R.string.setup_page_advanced_title, R.string.setup_page_about_title)

    @Test fun `no word is cut in two in Arabic`() = assertEquals(emptyList<String>(), cutWords("ar-ldrtl"))

    @Test fun `nor in English`() = assertEquals(emptyList<String>(), cutWords("en-ldltr"))

    @Test fun `the name at the top is written whole on every phone, in every look`() {
        val cut = mutableListOf<String>()
        for (language in listOf("ar-ldrtl", "en-ldltr")) for (wide in listOf(320, 360, 412, 600)) {
            RuntimeEnvironment.setQualifiers("$language-w${wide}dp-h700dp-mdpi")
            DrawnScreen(Robolectric.buildActivity(ComponentActivity::class.java).setup(), wide, 700).use { screen ->
                val written = listOf(R.string.app_name, R.string.setup_tagline).map(screen.activity::getString)
                for (look in listOf("darb_city", "darb_titanium", "darb")) {
                    screen.activity.setContent { PhoneTheme(dark = true) { Column(Modifier.padding(16.dp)) { PhoneHeader(CarThemes.byId(look), night = true) } } }
                    screen.settle()
                    val texts = screen.nodes().mapNotNull { it.layout }.filter { it.layoutInput.text.text in written }
                    assertEquals("$look has the name and the line under it", written, texts.map { it.layoutInput.text.text })
                    cut += texts.filter { it.didOverflowHeight || cut(it).isNotEmpty() }.map { "$look, $language, $wide: ${it.layoutInput.text.text}" }
                }
            }
        }
        assertEquals(emptyList<String>(), cut)
    }

    @Test fun `the first page is where it was left when another closes`() {
        RuntimeEnvironment.setQualifiers("ar-ldrtl-w360dp-h640dp-mdpi")
        DrawnScreen(Robolectric.buildActivity(MainActivity::class.java).setup(), 360, 640).use { screen ->
            val last = screen.activity.getString(R.string.setup_page_about_title)
            fun row() = screen.nodes().lastOrNull { it.words == last }
            fun top() = row()?.boundsInRoot?.top
            screen.nodes().first { SemanticsActions.ScrollBy in it.config }.config[SemanticsActions.ScrollBy].action!!(0f, 20_000f)
            for (i in 1..50) if (row() == null) Thread.sleep(20)
            val before = top()
            assertTrue("the last page is listed: $before", before != null && before > 0)
            assertTrue(generateSequence(row()!!) { it.parent }.first { SemanticsActions.OnClick in it.config }.config[SemanticsActions.OnClick].action!!())
            assertEquals("its title is at its top", last, screen.nodes().firstNotNullOf { it.words })
            screen.activity.onBackPressedDispatcher.onBackPressed()
            assertEquals(before, top())
        }
    }

    @Test fun `the notification of a new version opens the first page, where that is`() {
        RuntimeEnvironment.setQualifiers("ar-ldrtl-w360dp-h${HEIGHT}dp-mdpi")
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        DrawnScreen(controller, 360, HEIGHT).use { screen ->
            val about = screen.activity.getString(R.string.setup_page_about_title)
            val row = generateSequence(screen.nodes().last { it.words == about }) { it.parent }.first { SemanticsActions.OnClick in it.config }
            assertTrue(row.config[SemanticsActions.OnClick].action!!())
            assertEquals(about, screen.nodes().firstNotNullOf { it.words })
            controller.newIntent(Intent(Updates.ACTION_SHOW))
            screen.settle()
            assertTrue("the list of pages is back", screen.nodes().count { it.words in pages.map(screen.activity::getString) } > 5)
            // Once: the owner may leave it again.
            assertTrue(!Updates.wanted.value)
        }
    }

    private fun cutWords(language: String): List<String> {
        RuntimeEnvironment.setQualifiers("$language-w360dp-h${HEIGHT}dp-mdpi")
        val found = mutableListOf<String>()
        DrawnScreen(Robolectric.buildActivity(MainActivity::class.java).setup(), 360, HEIGHT).use { screen ->
            fun look(page: String) = screen.nodes().also { nodes -> found += nodes.mapNotNull { it.layout }.flatMap(::cut).map { "$page: $it" } }
            var home = look("the first page")
            // It takes a moment to look for the certificate, and to say that it's missing.
            val step = screen.activity.getString(R.string.darb_cert_step_title)
            for (i in 1..50) if (home.none { it.words == step }) { Thread.sleep(100); home = look("the first page") }
            assertTrue("the certificate is a step of the setup", home.any { it.words == step })
            for (title in pages.map(screen.activity::getString)) {
                // The last row that says so: a page's own comes after the setup's.
                val row = generateSequence(home.last { it.words == title }) { it.parent }.first { SemanticsActions.OnClick in it.config }
                assertTrue(row.config[SemanticsActions.OnClick].action!!())
                assertEquals("its title is at its top", title, look(title).firstNotNullOf { it.words })
                screen.activity.onBackPressedDispatcher.onBackPressed()
                home = screen.nodes()
            }
        }
        return found
    }

    /** The words of [r] with a line's end inside them; a file's long path has to break somewhere. */
    private fun cut(r: TextLayoutResult): List<String> {
        val text = r.layoutInput.text.text
        return (0 until r.lineCount - 1).map { r.getLineEnd(it) }.filter { text[it - 1].isLetter() && text[it].isLetter() }
            .map { end -> text.substring(0, end).takeLastWhile { !it.isWhitespace() } + "|" + text.substring(end).takeWhile { !it.isWhitespace() } }
            .filter { '/' !in it }.map { "${text.take(60)} ($it)" }
    }

    private companion object { const val HEIGHT = 9000 }
}

package app.darb.car.ui.cockpit

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import app.darb.car.ui.called
import app.darb.car.ui.contrast
import app.darb.car.ui.layout
import app.darb.car.ui.words
import net.prototux.aare.R
import net.prototux.aare.host.CardNotice
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A navigation app that has something to say instead of its map says all of it in the home screen's card. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ar-ldrtl-w800dp-h480dp-land-mdpi", application = android.app.Application::class)
class CardNoticeTest {
    @Test fun `what a navigation app says is whole in the card, on every screen`() {
        val icon = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF20984A.toInt()) }
        for ((w, h) in listOf(800 to 480, 1024 to 600, 1280 to 720, 1280 to 480, 1024 to 768, 1920 to 720, 1536 to 598, 1920 to 640, 720 to 1280)) for (arabic in listOf(true, false)) for (look in listOf(Look.CITY, Look.TITANIUM)) for (night in listOf(true, false)) {
            // Its own message when it's open on the phone as well, then why it doesn't come up at all.
            for (id in listOf(null, R.string.carapp_error_no_answer, R.string.carapp_error_google_only)) {
                var said = ""
                var card = Rect.Zero
                cockpit(w, h, cockpitState(look, night), arabic = arabic, map = { _, m ->
                    said = if (id != null) stringResource(id, "Organic Maps") else if (arabic) "أنت تستخدم الآن Organic Maps على شاشة الهاتف" else "You are now using Organic Maps on the phone screen"
                    Box(m.onGloballyPositioned { card = it.boundsInRoot() }) { CardNotice(icon, said) }
                }).use { screen ->
                    val nodes = screen.nodes()
                    val name = "$w x $h $look ${if (night) "by night" else "by day"}: $said"
                    val text = nodes.single { it.words == said }
                    val laid = text.layout!!
                    assertFalse("$name is cut", laid.hasVisualOverflow || (0 until laid.lineCount).any(laid::isLineEllipsized))
                    assertTrue("$name: ${text.boundsInRoot} in $card", card.width > 0 && text.boundsInRoot.let { it.top >= card.top && it.bottom <= card.bottom && it.left >= card.left && it.right <= card.right })
                    // The sign that a touch opens it stays clear.
                    val open = nodes.single { it.called == screen.activity.getString(R.string.darb_map_open) }
                    assertFalse("$name is under the sign", open.boundsInRoot.overlaps(text.boundsInRoot))
                    // Between the words and the card's rim there's nothing but what they're read on.
                    val picture = screen.picture()
                    val behind = (0..20).map { Color(picture.getPixel((card.left + 4).toInt(), (text.boundsInRoot.top + text.boundsInRoot.height * it / 20).toInt().coerceAtMost(h - 1))) }
                    val least = behind.minOf { contrast(laid.layoutInput.style.color, it) }
                    assertTrue("$name: contrast $least", least >= 4.5)
                    // Read at an arm's length: as the smallest words of the cockpit.
                    assertTrue("$name: ${laid.layoutInput.style.fontSize}", laid.layoutInput.style.fontSize.value >= 11f)
                }
            }
        }
    }
}

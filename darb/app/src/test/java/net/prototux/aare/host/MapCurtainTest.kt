package net.prototux.aare.host

import android.graphics.Bitmap
import android.graphics.Color
import android.view.PixelCopy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** When a navigation app's map has something to show, and when an app that didn't answer is asked again. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class MapCurtainTest {
    private val black = Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLACK) }

    @Test fun `a map isn't there until something is drawn that isn't black`() {
        assertFalse("nothing was drawn", hasPicture(PixelCopy.ERROR_SOURCE_NO_DATA, black))
        assertFalse("still black", hasPicture(PixelCopy.SUCCESS, black))
        assertTrue("one road at night", hasPicture(PixelCopy.SUCCESS, black.copy(Bitmap.Config.ARGB_8888, true).apply { setPixel(7, 3, 0xFF2A2B2E.toInt()) }))
    }

    @Test fun `a map that can't be looked at isn't waited for`() {
        assertTrue(hasPicture(PixelCopy.ERROR_SOURCE_INVALID, black))
        assertTrue(hasPicture(PixelCopy.ERROR_UNKNOWN, black))
    }

    @Test fun `an app that takes long to start is waited for, one that stays black not as long`() {
        val slow = MapPatience()
        for (ms in 0L until MapPatience.LONGEST_MS step 80) assertFalse("$ms", slow.over(PixelCopy.ERROR_SOURCE_NO_DATA, 1_000 + ms))
        assertTrue(slow.over(PixelCopy.ERROR_SOURCE_NO_DATA, 1_000 + MapPatience.LONGEST_MS))
        val black = MapPatience()
        assertFalse(black.over(PixelCopy.ERROR_SOURCE_NO_DATA, 0))
        assertFalse(black.over(PixelCopy.SUCCESS, 20_000)); assertFalse(black.over(PixelCopy.SUCCESS, 20_000 + MapPatience.BLACK_MS - 1))
        assertTrue(black.over(PixelCopy.SUCCESS, 20_000 + MapPatience.BLACK_MS))
    }

    @Test fun `an app that's still starting is waited for, one that's up has to answer soon`() {
        val limit = AnswerLimit(askedAt = 1_000)
        // A phone that's busy as the car connects took 14 seconds to start one, and another 12 to load its map.
        assertTrue(1_000 + 14_000 < limit.due)
        limit.up(15_000)
        assertEquals(25_000, limit.due)
        limit.up(16_000)
        assertEquals(26_000, limit.due)
        limit.accepted(17_000)
        assertTrue(17_000 + 12_000 < limit.due)
        // Never up at all: not for ever.
        assertEquals(31_000, AnswerLimit(askedAt = 1_000).due)
    }

    @Test fun `an app that gave no answer is asked once more, while it's on screen`() {
        assertTrue(asksAgain(visible = true, askedAgain = false))
        assertFalse(asksAgain(visible = true, askedAgain = true))
        assertFalse(asksAgain(visible = false, askedAgain = false))
    }
}

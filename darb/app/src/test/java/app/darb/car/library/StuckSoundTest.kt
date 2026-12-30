package app.darb.car.library

import app.darb.car.library.player.StuckSound
import org.junit.Assert.assertEquals
import org.junit.Test

class StuckSoundTest {
    /** Asked every two seconds from [from] to [to], staying at 727 ms with [aheadMs] loaded: when it's begun again. */
    private fun StuckSound.waits(from: Long, to: Long, aheadMs: Long = 89_000, at: (Long) -> Long = { 727 }): List<Long> =
        (from..to step 2_000).filter { at(it, at(it), aheadMs) }

    @Test fun `with all of it loaded and no sound it's begun again, later each time`() {
        assertEquals(listOf(10_000L, 30_000L, 70_000L, 150_000L, 230_000L), StuckSound().waits(0, 240_000))
    }

    @Test fun `on a road without a network it waits as long as that takes`() {
        assertEquals(emptyList<Long>(), StuckSound().waits(0, 600_000, aheadMs = 3_000))
    }

    @Test fun `a player that moves on isn't stuck`() {
        assertEquals(emptyList<Long>(), StuckSound().waits(0, 600_000, at = { it / 4 }))
    }

    @Test fun `time in which the phone itself stood still isn't the player's`() {
        val sound = StuckSound()
        assertEquals(emptyList<Long>(), sound.waits(0, 2_000))
        // Asked half a minute late, then as usual: it had no turn in between to show that it plays.
        assertEquals(false, sound.at(32_000, 727, 89_000))
        assertEquals(listOf(36_000L), sound.waits(34_000, 38_000))
    }

    @Test fun `after playing well a new trouble is mended as soon as the first`() {
        val sound = StuckSound()
        assertEquals(listOf(10_000L), sound.waits(0, 12_000))
        sound.plays()
        sound.settled()
        assertEquals(listOf(210_000L), sound.waits(200_000, 212_000))
        // Not settled in between: twice the time.
        sound.plays()
        assertEquals(listOf(320_000L), sound.waits(300_000, 322_000))
    }
}

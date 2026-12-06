package ch.kidsplayer.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepTimerTest {
    private var now = 0L
    private val timer = SleepTimer { now }

    @Test
    fun `expires after configured minutes, exactly once`() {
        timer.onPlaybackStarted(30)
        now += 29 * 60_000L
        assertFalse(timer.consumeExpired())
        now += 60_000L
        assertTrue(timer.consumeExpired())
        assertFalse(timer.consumeExpired())
        assertNull(timer.remainingMs())
    }

    @Test
    fun `further taps do not extend the timer`() {
        timer.onPlaybackStarted(10)
        now += 9 * 60_000L
        timer.onPlaybackStarted(10)
        assertEquals(60_000L, timer.remainingMs())
    }

    @Test
    fun `zero minutes disables`() {
        timer.onPlaybackStarted(0)
        now += 999 * 60_000L
        assertFalse(timer.consumeExpired())
        assertNull(timer.remainingMs())
    }

    @Test
    fun `new playback after expiry starts new countdown`() {
        timer.onPlaybackStarted(5)
        now += 5 * 60_000L
        assertTrue(timer.consumeExpired())
        timer.onPlaybackStarted(5)
        assertEquals(5 * 60_000L, timer.remainingMs())
    }
}

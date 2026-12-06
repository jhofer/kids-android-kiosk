package ch.kidsplayer.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyUsageTest {
    private val day1 = "2026-12-06"
    private val day2 = "2026-12-07"

    @Test
    fun `adds time on the same day`() {
        val u = DailyUsage().plus(day1, 60_000).plus(day1, 30_000)
        assertEquals(90_000, u.usedMs)
        assertEquals(1, u.usedMinutes(day1))
    }

    @Test
    fun `new day starts at zero`() {
        val u = DailyUsage(day1, 80 * 60_000L)
        assertEquals(0, u.usedMinutes(day2))
        assertEquals(DailyUsage(day2, 5_000), u.plus(day2, 5_000))
    }

    @Test
    fun `limit reached at exactly the limit, zero means no limit`() {
        val u = DailyUsage(day1, 90 * 60_000L)
        assertTrue(u.limitReached(day1, 90))
        assertFalse(DailyUsage(day1, 90 * 60_000L - 1).limitReached(day1, 90))
        assertFalse(u.limitReached(day1, 0))
        assertFalse(u.limitReached(day2, 90))
    }

    @Test
    fun `extra time extends the limit for today only`() {
        val u = DailyUsage(day1, 90 * 60_000L).withExtra(day1, 15)
        assertFalse(u.limitReached(day1, 90))
        assertTrue(u.plus(day1, 15 * 60_000L).limitReached(day1, 90))
        assertEquals(15, u.extraMinutes(day1))
        assertEquals(0, u.extraMinutes(day2))
    }

    @Test
    fun `negative deltas are ignored`() {
        assertEquals(10_000, DailyUsage(day1, 10_000).plus(day1, -60_000).usedMs)
    }

    @Test
    fun `limit fraction includes extra time, none without limit`() {
        val u = DailyUsage("2026-12-06", usedMs = 30 * 60_000L, extraMs = 30 * 60_000L)
        assertEquals(0.5f, u.limitFraction("2026-12-06", 30)!!, 0.001f)
        assertEquals(0f, u.limitFraction("2026-12-07", 30)!!, 0.001f)
        assertEquals(null, u.limitFraction("2026-12-06", 0))
    }
}

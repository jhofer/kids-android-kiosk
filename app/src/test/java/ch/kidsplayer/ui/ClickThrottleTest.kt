package ch.kidsplayer.ui

import ch.kidsplayer.ui.common.ClickThrottle
import ch.kidsplayer.ui.common.guard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClickThrottleTest {
    @Test
    fun `wild tapping only fires once per interval`() {
        var now = 1_000L
        val t = ClickThrottle(700) { now }
        var count = 0
        val click = t.guard { count++ }
        repeat(10) { click(); now += 50 }   // 10 Taps in 500 ms
        assertEquals(1, count)
        now += 300
        click()
        assertEquals(2, count)
    }

    @Test
    fun `first tap at time zero is accepted`() {
        val t = ClickThrottle(700) { 0L }
        assertTrue(t.tryAcquire())
        assertFalse(t.tryAcquire())
    }
}

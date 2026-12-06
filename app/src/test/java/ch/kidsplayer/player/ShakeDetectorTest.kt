package ch.kidsplayer.player

import org.junit.Assert.assertEquals
import org.junit.Test

class ShakeDetectorTest {
    private val strong = 3.5f * 9.80665f
    private val rest = 9.80665f

    private fun ShakeDetector.feed(vararg samples: Pair<Long, Float>) = samples.count { (t, a) -> onSample(t, a, 0f, 0f) }

    @Test
    fun `three strong jolts within the window are a shake`() {
        val d = ShakeDetector()
        assertEquals(1, d.feed(0L to strong, 300L to strong, 600L to strong))
    }

    @Test
    fun `lying still or a single bump is not a shake`() {
        val d = ShakeDetector()
        assertEquals(0, d.feed(0L to rest, 100L to rest, 200L to strong, 5_000L to strong))
    }

    @Test
    fun `samples of one jolt count only once`() {
        val d = ShakeDetector()
        assertEquals(0, d.feed(0L to strong, 20L to strong, 40L to strong, 60L to strong))
    }

    @Test
    fun `jolts spread too far apart are not a shake`() {
        val d = ShakeDetector()
        assertEquals(0, d.feed(0L to strong, 1_000L to strong, 2_600L to strong, 4_200L to strong))
    }

    @Test
    fun `cooldown after a shake`() {
        val d = ShakeDetector()
        assertEquals(1, d.feed(0L to strong, 200L to strong, 400L to strong, 600L to strong, 800L to strong, 1_000L to strong))
    }
}

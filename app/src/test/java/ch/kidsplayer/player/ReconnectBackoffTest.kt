package ch.kidsplayer.player

import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ReconnectBackoffTest {
    @Test
    fun `grows exponentially and is capped`() {
        val b = ReconnectBackoff(baseMs = 1_000, maxMs = 60_000, random = Random(1))
        val delays = List(12) { b.nextDelayMs() }
        assertTrue(delays[0] in 1_000..1_200)
        assertTrue(delays[1] in 2_000..2_400)
        assertTrue(delays[2] in 4_000..4_800)
        assertTrue(delays.all { it <= 72_000 })
        assertTrue(delays.last() >= 60_000)
        b.reset()
        assertTrue(b.nextDelayMs() < 1_300)
    }
}

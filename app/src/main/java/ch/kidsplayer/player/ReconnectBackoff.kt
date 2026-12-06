package ch.kidsplayer.player

import kotlin.math.min
import kotlin.random.Random

/** Exponentieller Backoff mit etwas Zufall: 1s, 2s, 4s, … bis max. 60s. */
class ReconnectBackoff(
    private val baseMs: Long = 1_000,
    private val maxMs: Long = 60_000,
    private val random: Random = Random.Default,
) {
    var attempt: Int = 0
        private set

    fun nextDelayMs(): Long {
        val exp = baseMs shl min(attempt, 16)
        attempt++
        val capped = min(exp, maxMs)
        return capped + random.nextLong(0, (capped / 5).coerceAtLeast(1))
    }

    fun reset() {
        attempt = 0
    }
}

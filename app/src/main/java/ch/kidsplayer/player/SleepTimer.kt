package ch.kidsplayer.player

/**
 * Sleep timer: the first playback starts the countdown; further taps do NOT extend it.
 * When it expires, playback is paused. A new playback afterwards starts a new countdown.
 */
class SleepTimer(private val clock: () -> Long) {
    private var deadline: Long? = null

    fun onPlaybackStarted(minutes: Int) {
        if (minutes <= 0) {
            deadline = null
            return
        }
        if (deadline == null) deadline = clock() + minutes * 60_000L
    }

    /** Remaining time in ms, or null if no timer is running. */
    fun remainingMs(): Long? = deadline?.let { (it - clock()).coerceAtLeast(0) }

    /** true exactly once when the timer has expired; resets it. */
    fun consumeExpired(): Boolean {
        val d = deadline ?: return false
        if (clock() < d) return false
        deadline = null
        return true
    }

    fun cancel() {
        deadline = null
    }
}

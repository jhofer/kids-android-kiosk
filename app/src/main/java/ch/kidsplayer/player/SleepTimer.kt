package ch.kidsplayer.player

/**
 * Schlaf-Timer: Die erste Wiedergabe startet den Countdown; weiteres Tippen verlängert ihn NICHT.
 * Nach Ablauf wird pausiert. Eine neue Wiedergabe danach startet einen neuen Countdown.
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

    /** Restzeit in ms oder null, wenn kein Timer läuft. */
    fun remainingMs(): Long? = deadline?.let { (it - clock()).coerceAtLeast(0) }

    /** true genau einmal, wenn der Timer abgelaufen ist; setzt ihn zurück. */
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

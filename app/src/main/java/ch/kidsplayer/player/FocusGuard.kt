package ch.kidsplayer.player

/** What is currently playing – independent of the Spotify SDK so [FocusGuard] is testable without Android. */
data class PlaybackSnapshot(
    val trackUri: String?,
    val playing: Boolean,
    /** Position according to the last player event … */
    val positionMs: Long = 0,
    /** … and when (elapsedRealtime) that event arrived. */
    val positionAtMs: Long = 0,
)

sealed interface FocusState {
    /** Child may choose. */
    data object Free : FocusState

    /** Song is chosen: screen off until it ends. */
    data class Chosen(val trackUri: String) : FocusState

    /** Zapped for too long: music off, everything locked until [untilMs]. */
    data class Penalty(val untilMs: Long) : FocusState
}

/**
 * How far both locks are already "charged" (0..1), `null` = not currently running.
 * [choose]: chosen song → screen off; [zap]: zapping → 5-min lock.
 */
data class FocusProgress(val choose: Float? = null, val zap: Float? = null)

/**
 * Against zapping and "staring at the screen":
 * - If a song started by the child plays for [chooseMs] without change → [FocusState.Chosen] until the
 *   song ends (different song, restart/repeat, pause/stop ≥ [endPauseMs]). Songs that continue on
 *   their own afterwards (album) do not lock again – otherwise the whole album would stay black.
 *   Only a new choice by the child locks again.
 * - If the child keeps choosing something else for [zapLimitMs] without a song being chosen
 *   → [FocusState.Penalty] for [penaltyMs]. A zapping phase ends when nothing has been tapped
 *   for [zapIdleMs].
 */
class FocusGuard(
    /** Adjustable in the parent area. */
    var chooseMs: Long = 10_000,
    var zapLimitMs: Long = 60_000,
    private val zapIdleMs: Long = 30_000,
    private val penaltyMs: Long = 5 * 60_000,
    private val endPauseMs: Long = 3_000,
) {
    var state: FocusState = FocusState.Free
        private set

    private var candidateUri: String? = null
    private var candidateSince = 0L
    private var lastEstimate = 0L
    private var pausedSince: Long? = null
    private var zapStart: Long? = null
    private var lastAction = 0L
    /** Child has started something itself since the last lock. */
    private var armed = false

    /** Child tapped something (tile, play/pause, next, previous). */
    fun onKidAction(now: Long) {
        if (state != FocusState.Free) return
        armed = true
        if (zapStart == null || now - lastAction > zapIdleMs) zapStart = now
        lastAction = now
    }

    /** Parents: lift the lock immediately. */
    fun release() {
        state = FocusState.Free
        candidateUri = null
        zapStart = null
        pausedSince = null
        armed = false
    }

    fun update(now: Long, snap: PlaybackSnapshot): FocusState {
        val estimate = if (snap.playing) snap.positionMs + (now - snap.positionAtMs).coerceAtLeast(0) else snap.positionMs
        // Restart (previous button, repeat): position jumps back significantly. Pauses don't count.
        val restarted = snap.playing && snap.trackUri == candidateUri && estimate + 3_000 < lastEstimate
        if (snap.playing) lastEstimate = estimate
        pausedSince = if (snap.playing) null else (pausedSince ?: now)

        when (val s = state) {
            is FocusState.Penalty -> if (now >= s.untilMs) release()
            is FocusState.Chosen -> {
                val ended = snap.trackUri != s.trackUri || restarted ||
                    (pausedSince?.let { now - it >= endPauseMs } ?: false)
                if (ended) {
                    release()
                    startCandidate(now, snap)
                }
            }
            FocusState.Free -> {
                val zs = zapStart
                if (zs != null && now - lastAction > zapIdleMs) zapStart = null
                if (zs != null && zapStart != null && now - zs >= zapLimitMs) {
                    release()
                    state = FocusState.Penalty(now + penaltyMs)
                    return state
                }
                if (!snap.playing || snap.trackUri == null) {
                    candidateUri = null
                } else if (snap.trackUri != candidateUri || restarted) {
                    startCandidate(now, snap)
                } else if (armed && now - candidateSince >= chooseMs) {
                    state = FocusState.Chosen(snap.trackUri)
                    zapStart = null
                    armed = false
                }
            }
        }
        return state
    }

    /** Progress towards the next automatic lock (for the bars at the screen edge). */
    fun progress(now: Long): FocusProgress {
        if (state != FocusState.Free) return FocusProgress()
        val choose = if (armed && candidateUri != null) fraction(now - candidateSince, chooseMs) else null
        val zs = zapStart
        val zap = if (zs != null && now - lastAction <= zapIdleMs) fraction(now - zs, zapLimitMs) else null
        return FocusProgress(choose, zap)
    }

    private fun fraction(elapsed: Long, total: Long) = (elapsed.toFloat() / total).coerceIn(0f, 1f)

    private fun startCandidate(now: Long, snap: PlaybackSnapshot) {
        candidateUri = snap.trackUri.takeIf { snap.playing }
        candidateSince = now
    }
}

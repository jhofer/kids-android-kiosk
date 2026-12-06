package ch.kidsplayer.player

/** Was gerade läuft – unabhängig vom Spotify-SDK, damit [FocusGuard] ohne Android testbar ist. */
data class PlaybackSnapshot(
    val trackUri: String?,
    val playing: Boolean,
    /** Position laut letztem Player-Ereignis … */
    val positionMs: Long = 0,
    /** … und wann (elapsedRealtime) dieses Ereignis kam. */
    val positionAtMs: Long = 0,
)

sealed interface FocusState {
    /** Kind darf wählen. */
    data object Free : FocusState

    /** Lied ist gewählt: Bildschirm aus, bis es zu Ende ist. */
    data class Chosen(val trackUri: String) : FocusState

    /** Zu lange gezappt: Musik aus, alles gesperrt bis [untilMs]. */
    data class Penalty(val untilMs: Long) : FocusState
}

/**
 * Gegen Zapping und "am Bildschirm kleben":
 * - Läuft ein vom Kind gestartetes Lied [chooseMs] ohne Wechsel → [FocusState.Chosen] bis das Lied
 *   endet (anderes Lied, Neustart/Wiederholung, Pause/Stopp ≥ [endPauseMs]). Lieder, die danach
 *   von selbst weiterlaufen (Album), sperren nicht erneut – sonst bliebe das ganze Album schwarz.
 *   Erst eine neue Wahl des Kindes sperrt wieder.
 * - Wählt das Kind [zapLimitMs] lang immer wieder etwas anderes, ohne dass ein Lied gewählt wird
 *   → [FocusState.Penalty] für [penaltyMs]. Eine Zapping-Phase endet, wenn [zapIdleMs] lang nichts
 *   angetippt wurde.
 */
class FocusGuard(
    private val chooseMs: Long = 10_000,
    private val zapLimitMs: Long = 60_000,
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
    /** Kind hat seit der letzten Sperre selbst etwas gestartet. */
    private var armed = false

    /** Kind hat etwas angetippt (Kachel, Play/Pause, Vor, Zurück). */
    fun onKidAction(now: Long) {
        if (state != FocusState.Free) return
        armed = true
        if (zapStart == null || now - lastAction > zapIdleMs) zapStart = now
        lastAction = now
    }

    /** Eltern: Sperre sofort aufheben. */
    fun release() {
        state = FocusState.Free
        candidateUri = null
        zapStart = null
        pausedSince = null
        armed = false
    }

    fun update(now: Long, snap: PlaybackSnapshot): FocusState {
        val estimate = if (snap.playing) snap.positionMs + (now - snap.positionAtMs).coerceAtLeast(0) else snap.positionMs
        // Neustart (Zurück-Taste, Wiederholung): Position springt deutlich zurück. Pausen zählen nicht.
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

    private fun startCandidate(now: Long, snap: PlaybackSnapshot) {
        candidateUri = snap.trackUri.takeIf { snap.playing }
        candidateSince = now
    }
}

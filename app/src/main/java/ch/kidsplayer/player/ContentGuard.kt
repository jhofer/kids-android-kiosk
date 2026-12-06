package ch.kidsplayer.player

/**
 * Hält die Wiedergabe im gewählten Album bzw. in der gewählten Playlist. Nach dem letzten Lied
 * spielt Spotify sonst per "Autoplay" fremde, ähnliche Lieder.
 *
 * - Fremdes Lied kurz nach "Weiter" (letztes Lied, z. B. Single) → [Action.RESTART]: von vorn.
 * - Fremdes Lied ohne "Weiter" (Album zu Ende) → [Action.STOP]: anhalten; das nächste Play
 *   startet das Gewählte von vorn ([restartPending]).
 *
 * Erkennung: bei Alben gehört jedes Lied zum Album; bei Playlists meldet Spotify den Kontext-Typ
 * "music_autoplay" (die Kontext-URI bleibt dabei gleich – auf dem P30 Pro beobachtet) oder einen
 * anderen Kontext.
 */
class ContentGuard(
    private val nextWindowMs: Long = 5_000,
    /** Nach einer neuen Wahl/Aktion kommen noch Ereignisse vom alten Stand – nicht werten. */
    private val graceMs: Long = 4_000,
) {
    enum class Action { NONE, RESTART, STOP }

    var contextUri: String? = null
        private set

    /** Album ist zu Ende gelaufen: Play soll von vorn beginnen statt Autoplay fortzusetzen. */
    var restartPending = false
        private set

    private var lastNextAt: Long? = null
    /** Bis dann werden Zustände nicht gewertet; danach den letzten Zustand erneut prüfen. */
    var graceUntil = Long.MIN_VALUE
        private set

    fun onPlay(uri: String, now: Long) {
        contextUri = uri
        restartPending = false
        lastNextAt = null
        graceUntil = now + graceMs
    }

    fun onNext(now: Long) {
        lastNextAt = now
    }

    /**
     * Neuer Player-Zustand. [trackAlbumUri]: Album des laufenden Lieds; [playerContextUri]:
     * Wiedergabe-Kontext laut Spotify (kann fehlen); [autoplay]: Spotify meldet Kontext-Typ Autoplay.
     */
    fun onState(
        now: Long,
        trackAlbumUri: String?,
        playerContextUri: String?,
        paused: Boolean,
        autoplay: Boolean = false,
    ): Action {
        val ctx = contextUri ?: return Action.NONE
        if (paused || now < graceUntil) return Action.NONE
        val foreign = if (ctx.startsWith(ALBUM_PREFIX)) {
            trackAlbumUri != null && trackAlbumUri != ctx
        } else {
            autoplay || (!playerContextUri.isNullOrBlank() && idOf(playerContextUri) != idOf(ctx))
        }
        if (!foreign) return Action.NONE
        val next = lastNextAt
        lastNextAt = null
        graceUntil = now + graceMs
        return if (next != null && now - next <= nextWindowMs) {
            restartPending = false
            Action.RESTART
        } else {
            restartPending = true
            Action.STOP
        }
    }

    private companion object {
        const val ALBUM_PREFIX = "spotify:album:"

        /** Letzter Teil der URI – Spotify meldet Playlists teils als spotify:user:…:playlist:ID. */
        fun idOf(uri: String) = uri.substringAfterLast(':')
    }
}

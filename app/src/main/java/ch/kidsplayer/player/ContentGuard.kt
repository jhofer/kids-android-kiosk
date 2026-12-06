package ch.kidsplayer.player

/**
 * Hält die Wiedergabe in den Kacheln der Kinder. Nach dem letzten Lied spielt Spotify sonst per
 * "Autoplay" fremde, ähnliche Lieder. Stattdessen meldet [onState] das Ende des Gewählten
 * ([Action.FINISHED]) – egal ob von selbst zu Ende gelaufen oder per "Weiter" beim letzten Lied –
 * und der Aufrufer startet das Album der nächsten Kachel ([nextInList]).
 *
 * Erkennung: bei Alben gehört jedes Lied zum Album; bei Playlists meldet Spotify den Kontext-Typ
 * "music_autoplay" (die Kontext-URI bleibt dabei gleich – auf dem P30 Pro beobachtet) oder einen
 * anderen Kontext.
 */
class ContentGuard(
    /** Nach einer neuen Wahl kommen noch Ereignisse vom alten Stand – nicht werten. */
    private val graceMs: Long = 4_000,
) {
    enum class Action { NONE, FINISHED }

    var contextUri: String? = null
        private set

    /** Bis dann werden Zustände nicht gewertet; danach den letzten Zustand erneut prüfen. */
    var graceUntil = Long.MIN_VALUE
        private set

    fun onPlay(uri: String, now: Long) {
        contextUri = uri
        graceUntil = now + graceMs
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
        graceUntil = now + graceMs
        return Action.FINISHED
    }

    companion object {
        private const val ALBUM_PREFIX = "spotify:album:"

        /** Letzter Teil der URI – Spotify meldet Playlists teils als spotify:user:…:playlist:ID. */
        private fun idOf(uri: String) = uri.substringAfterLast(':')

        /** Nächste Kachel nach [current]; nach der letzten wieder die erste. Unbekannt → [current]. */
        fun nextInList(uris: List<String>, current: String): String {
            val i = uris.indexOf(current)
            return if (i < 0) current else uris[(i + 1) % uris.size]
        }
    }
}

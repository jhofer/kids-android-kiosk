package ch.kidsplayer.player

/**
 * Keeps playback within the kids' tiles. Otherwise, after the last song Spotify plays unrelated,
 * similar songs via "Autoplay". Instead, [onState] reports the end of the chosen item
 * ([Action.FINISHED]) – whether it ran out by itself or via "Next" on the last song –
 * and the caller starts the album of the next tile ([nextInList]).
 *
 * Detection: for albums, every song belongs to the album; for playlists, Spotify reports the
 * context type "music_autoplay" (the context URI stays the same – observed on the P30 Pro) or a
 * different context.
 *
 * Spotify also reports what is playing on other devices with the same account (Spotify Connect).
 * If the music was paused for longer than [releaseMs] and something continues playing afterwards
 * without the app having started it ([onPlay]/[onResume]), it is no longer the kids' music: the
 * guard lets go ([released]) instead of pulling playback back with the next tile.
 * TODO(device): If another device takes over while the kids' music is still playing (without a
 * pause), this rule does not apply – check what Spotify reports then.
 */
class ContentGuard(
    /** After a new choice, events from the old state still arrive – ignore them. */
    private val graceMs: Long = 4_000,
    /** Paused this long, then something foreign → no longer belongs to the kids. */
    private val releaseMs: Long = 30_000,
) {
    enum class Action { NONE, FINISHED }

    var contextUri: String? = null
        private set

    /** States are ignored until then; afterwards re-check the last state. */
    var graceUntil = Long.MIN_VALUE
        private set

    /** Playback does not belong to the kids (anymore) – do nothing until the app starts it again. */
    var released = false
        private set

    private var pausedSince: Long? = null

    fun onPlay(uri: String, now: Long) {
        contextUri = uri
        graceUntil = now + graceMs
        released = false
        pausedSince = null
    }

    /** The app resumes playback (kids' play button): responsible again. */
    fun onResume(now: Long) {
        if (contextUri == null) return
        released = false
        pausedSince = null
        graceUntil = maxOf(graceUntil, now + graceMs)
    }

    /**
     * New player state. [trackAlbumUri]: album of the current song; [playerContextUri]:
     * playback context according to Spotify (may be missing); [autoplay]: Spotify reports context type autoplay.
     */
    fun onState(
        now: Long,
        trackAlbumUri: String?,
        playerContextUri: String?,
        paused: Boolean,
        autoplay: Boolean = false,
    ): Action {
        val ctx = contextUri ?: return Action.NONE
        if (now < graceUntil) return Action.NONE
        if (paused) {
            if (pausedSince == null) pausedSince = now
            return Action.NONE
        }
        val since = pausedSince
        pausedSince = null
        if (since != null && now - since >= releaseMs) released = true
        if (released) return Action.NONE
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

        /** Last part of the URI – Spotify sometimes reports playlists as spotify:user:…:playlist:ID. */
        private fun idOf(uri: String) = uri.substringAfterLast(':')

        /** Next tile after [current]; after the last one, the first again. Unknown → [current]. */
        fun nextInList(uris: List<String>, current: String): String {
            val i = uris.indexOf(current)
            return if (i < 0) current else uris[(i + 1) % uris.size]
        }
    }
}

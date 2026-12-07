package ch.kidsplayer.player

import android.graphics.Bitmap
import kotlinx.coroutines.flow.StateFlow

enum class ConnectionStatus {
    /** Not connected yet, or connection is being established. */
    CONNECTING,
    CONNECTED,
    /** Connection lost, reconnect running with backoff. */
    RECONNECTING,
    /** Persistent problem (Spotify missing, not authorized, ...) – parents must help. */
    UNAVAILABLE,
}

data class PlayerUiState(
    val connection: ConnectionStatus = ConnectionStatus.CONNECTING,
    val trackTitle: String? = null,
    val artist: String? = null,
    val trackUri: String? = null,
    val albumUri: String? = null,
    /** Last chosen tile (album/playlist), also after automatically switching to the next one. */
    val contextUri: String? = null,
    /** Playback position according to the last Spotify event and its time (elapsedRealtime). */
    val positionMs: Long = 0,
    val positionAtMs: Long = 0,
    val isPaused: Boolean = true,
    val cover: Bitmap? = null,
    /** Current song is on repeat. */
    val repeatOne: Boolean = false,
    /** Technical reason (only for the parent area, never for kids). */
    val problem: String? = null,
    /**
     * Spotify is playing something the kids did not start – usually another device with the
     * same account (Spotify Connect). Then don't intervene, don't count, don't pause.
     */
    val elsewhere: Boolean = false,
) {
    /** The kids' music is currently playing (connected, not paused, not from elsewhere). */
    val kidsPlaying: Boolean get() = connection == ConnectionStatus.CONNECTED && !isPaused && !elsewhere
}

/** Abstraction over the music source so UI and tests don't depend directly on the Spotify SDK. */
interface MusicPlayer {
    val state: StateFlow<PlayerUiState>
    fun connect()
    fun disconnect()
    fun play(uri: String)
    fun pause()
    fun resume()
    fun togglePause()
    fun next()
    fun previous()
    /** Repeat the current song (on/off). */
    fun setRepeatOne(enabled: Boolean)
}

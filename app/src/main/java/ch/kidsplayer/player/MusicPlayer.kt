package ch.kidsplayer.player

import android.graphics.Bitmap
import kotlinx.coroutines.flow.StateFlow

enum class ConnectionStatus {
    /** Noch nicht verbunden bzw. Verbindung wird aufgebaut. */
    CONNECTING,
    CONNECTED,
    /** Verbindung weg, Reconnect läuft mit Backoff. */
    RECONNECTING,
    /** Dauerhaftes Problem (Spotify fehlt, nicht autorisiert, ...) – Eltern müssen helfen. */
    UNAVAILABLE,
}

data class PlayerUiState(
    val connection: ConnectionStatus = ConnectionStatus.CONNECTING,
    val trackTitle: String? = null,
    val artist: String? = null,
    val trackUri: String? = null,
    val albumUri: String? = null,
    /** Zuletzt gewählte Kachel (Album/Playlist), auch nach automatischem Wechsel zur nächsten. */
    val contextUri: String? = null,
    /** Wiedergabeposition laut letztem Spotify-Ereignis und dessen Zeitpunkt (elapsedRealtime). */
    val positionMs: Long = 0,
    val positionAtMs: Long = 0,
    val isPaused: Boolean = true,
    val cover: Bitmap? = null,
    /** Aktuelles Lied läuft in Dauerschleife. */
    val repeatOne: Boolean = false,
    /** Technischer Grund (nur für den Elternbereich, nie für Kinder). */
    val problem: String? = null,
    /**
     * Spotify spielt etwas, das nicht die Kinder gestartet haben – meist ein anderes Gerät mit
     * demselben Konto (Spotify Connect). Dann nicht eingreifen, nicht zählen, nicht pausieren.
     */
    val elsewhere: Boolean = false,
) {
    /** Musik der Kinder läuft gerade (verbunden, nicht pausiert, nicht von anderswo). */
    val kidsPlaying: Boolean get() = connection == ConnectionStatus.CONNECTED && !isPaused && !elsewhere
}

/** Abstraktion über die Musikquelle, damit UI und Tests nicht direkt am Spotify-SDK hängen. */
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
    /** Aktuelles Lied in Dauerschleife (an/aus). */
    fun setRepeatOne(enabled: Boolean)
}

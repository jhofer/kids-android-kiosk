package ch.kidsplayer.player

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** Spieler ohne Spotify – für Previews und die UI-Entwicklung. */
class FakeMusicPlayer : MusicPlayer {
    private val _state = MutableStateFlow(PlayerUiState(connection = ConnectionStatus.CONNECTED))
    override val state: StateFlow<PlayerUiState> = _state
    private var n = 1

    override fun connect() = Unit
    override fun disconnect() = Unit
    override fun play(uri: String) = _state.update { it.copy(trackTitle = "Lied $n", artist = uri, isPaused = false) }
    override fun pause() = _state.update { it.copy(isPaused = true) }
    override fun resume() = _state.update { it.copy(isPaused = false) }
    override fun togglePause() = _state.update { it.copy(isPaused = !it.isPaused) }
    override fun next() = _state.update { it.copy(trackTitle = "Lied ${++n}") }
    override fun previous() = _state.update { it.copy(trackTitle = "Lied ${(--n).coerceAtLeast(1)}") }
}

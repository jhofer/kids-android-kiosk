package ch.kidsplayer.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ch.kidsplayer.AppContainer
import ch.kidsplayer.config.ContentItem
import ch.kidsplayer.player.PlayerUiState
import ch.kidsplayer.ui.home.Tile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

sealed interface Screen {
    data object Home : Screen
    data class Player(val item: ContentItem) : Screen
}

class MainViewModel(private val c: AppContainer) : ViewModel() {

    private val _screen = MutableStateFlow<Screen>(Screen.Home)
    val screen: StateFlow<Screen> = _screen.asStateFlow()

    val tiles: StateFlow<List<Tile>> = MutableStateFlow(FAKE_ITEMS)
        .map { items -> items.map { Tile(it, it.coverUrl) } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val player: StateFlow<PlayerUiState> = c.musicPlayer.state

    fun onTileClick(item: ContentItem) {
        c.musicPlayer.play(item.spotifyUri)
        _screen.value = Screen.Player(item)
    }

    fun togglePause() = c.musicPlayer.togglePause()
    fun next() = c.musicPlayer.next()
    fun previous() = c.musicPlayer.previous()
    fun goHome() = _screen.update { Screen.Home }

    companion object {
        fun factory(c: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { MainViewModel(c) }
        }

        private val FAKE_ITEMS = listOf(
            ContentItem("a", "Gute Nacht Lieder", "spotify:playlist:fake1", null, "#FFC86B"),
            ContentItem("b", "Tierlieder", "spotify:album:fake2", null, "#8FD9B6"),
            ContentItem("c", "Hörspiel", "spotify:album:fake3", null, "#8EC5FF"),
            ContentItem("d", "Tanzen", "spotify:playlist:fake4", null, "#FFA38F"),
            ContentItem("e", "Kinderlieder", "spotify:track:fake5", null, "#B9A7F2"),
        )
    }
}

package ch.kidsplayer.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ch.kidsplayer.ui.home.HomeScreen
import ch.kidsplayer.ui.player.PlayerScreen

@Composable
fun KidsPlayerRoot(vm: MainViewModel) {
    val screen by vm.screen.collectAsStateWithLifecycle()
    val tiles by vm.tiles.collectAsStateWithLifecycle()
    val player by vm.player.collectAsStateWithLifecycle()

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            AnimatedContent(screen, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "screen") { s ->
                when (s) {
                    Screen.Home -> HomeScreen(tiles, vm::onTileClick)
                    is Screen.Player -> PlayerScreen(
                        state = player,
                        fallbackCover = tiles.firstOrNull { it.item.id == s.item.id }?.cover,
                        accentHex = s.item.color,
                        onTogglePause = vm::togglePause,
                        onNext = vm::next,
                        onPrevious = vm::previous,
                        onHome = vm::goHome,
                    )
                }
            }
        }
    }
}

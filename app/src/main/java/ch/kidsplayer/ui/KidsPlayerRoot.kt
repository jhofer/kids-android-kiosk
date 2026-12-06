package ch.kidsplayer.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ch.kidsplayer.player.FocusProgress
import ch.kidsplayer.player.FocusState
import ch.kidsplayer.ui.common.Blackout
import ch.kidsplayer.ui.common.FocusBars
import ch.kidsplayer.ui.common.BluetoothButton
import ch.kidsplayer.ui.common.BluetoothPicker
import ch.kidsplayer.ui.common.HiddenParentCorner
import ch.kidsplayer.ui.common.MusicSleeping
import ch.kidsplayer.ui.home.HomeScreen
import ch.kidsplayer.ui.night.NightScreen
import ch.kidsplayer.ui.parents.ParentScreen
import ch.kidsplayer.ui.parents.PinPad
import ch.kidsplayer.ui.theme.tileColor
import ch.kidsplayer.ui.player.PlayerScreen

@Composable
fun KidsPlayerRoot(vm: MainViewModel) {
    val screen by vm.screen.collectAsStateWithLifecycle()
    val tiles by vm.tiles.collectAsStateWithLifecycle()
    val player by vm.player.collectAsStateWithLifecycle()
    val night by vm.nightActive.collectAsStateWithLifecycle()
    val onlyTimeUp by vm.onlyTimeUp.collectAsStateWithLifecycle()
    val pinMessage by vm.pinMessage.collectAsStateWithLifecycle()
    val pinBusy by vm.pinBusy.collectAsStateWithLifecycle()
    val parentState by vm.parentState.collectAsStateWithLifecycle()
    val bt by vm.bluetooth.collectAsStateWithLifecycle()
    val pullRefreshing by vm.pullRefreshing.collectAsStateWithLifecycle()
    val trackPosition by vm.trackPosition.collectAsStateWithLifecycle()
    val focus by vm.focusState.collectAsStateWithLifecycle()
    val focusProgress by vm.focusProgress.collectAsStateWithLifecycle()
    val limitProgress by vm.limitProgress.collectAsStateWithLifecycle()
    var showBtPicker by rememberSaveable { mutableStateOf(false) }

    val kidsScreen = screen is Screen.Home || screen is Screen.Player

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                AnimatedContent(screen, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "screen") { s ->
                    when (s) {
                        Screen.Home -> HomeScreen(
                            tiles, vm::onTileClick,
                            refreshing = pullRefreshing,
                            onRefresh = vm::pullToRefresh,
                            topEnd = {
                                if (bt.available && !bt.permissionMissing) {
                                    BluetoothButton(bt, onClick = {
                                        vm.refreshBluetooth()
                                        showBtPicker = true
                                    })
                                }
                            },
                        )
                        is Screen.Player -> PlayerScreen(
                            state = player,
                            fallbackCover = tiles.firstOrNull { it.item.id == s.item.id }?.cover,
                            accent = tileColor(s.item),
                            trackPosition = trackPosition?.toString(),
                            onTogglePause = vm::togglePause,
                            onNext = vm::next,
                            onPrevious = vm::previous,
                            onToggleRepeat = vm::toggleRepeat,
                            onHome = vm::goHome,
                        )
                        Screen.PinEntry -> PinPad(
                            title = "Eltern-PIN",
                            message = pinMessage,
                            busy = pinBusy,
                            onSubmit = vm::submitPin,
                            onCancel = vm::goHome,
                        )
                        is Screen.PinSetup -> PinPad(
                            title = if (s.firstEntry == null) "Neue Eltern-PIN festlegen" else "PIN wiederholen",
                            message = pinMessage,
                            busy = pinBusy,
                            onSubmit = vm::submitNewPin,
                            onCancel = if (s.canCancel) vm::cancelPin else null,
                            resetKey = s.firstEntry,
                        )
                        Screen.Parents -> parentState?.let { ParentScreen(it, vm) } ?: MusicSleeping()
                    }
                }
            }

            // Bluetooth-Auswahl über der Übersicht (ohne PIN).
            AnimatedVisibility(showBtPicker && screen == Screen.Home && !night, enter = fadeIn(), exit = fadeOut()) {
                BluetoothPicker(
                    state = bt,
                    onConnect = vm::connectBluetooth,
                    onPhoneSpeaker = vm::usePhoneSpeaker,
                    onClose = { showBtPicker = false },
                )
            }

            // Nachtsperre/Tageslimit liegt über der Kinder-Oberfläche (nicht über PIN/Elternbereich).
            AnimatedVisibility(night && kidsScreen, enter = fadeIn(), exit = fadeOut()) {
                NightScreen(timeUp = onlyTimeUp)
            }

            // Fokus-Modus: Balken am Rand zeigen, wann die automatische Sperre kommt.
            if (kidsScreen && !night) {
                FocusBars(if (focus == FocusState.Free) focusProgress else FocusProgress(), limitProgress)
            }

            // Fokus-Modus: Lied gewählt / Zapping-Sperre → nur Schwarz, alle Taps werden geschluckt.
            if (focus != FocusState.Free && kidsScreen) Blackout()

            // Versteckter Zugang: 3 s auf die obere linke Ecke drücken – auch auf dem Schlafbildschirm.
            if (kidsScreen) HiddenParentCorner(onUnlockRequest = vm::requestParents)
        }
    }
}

package ch.kidsplayer.player

import android.os.SystemClock
import ch.kidsplayer.data.Settings
import ch.kidsplayer.kiosk.NightWindow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalTime

/**
 * Setzt die Eltern-Regeln durch, unabhängig davon, welcher Bildschirm gerade sichtbar ist:
 * maximale Lautstärke, Schlaf-Timer und Nachtsperre.
 */
class ParentalControls(
    private val scope: CoroutineScope,
    private val settings: Flow<Settings>,
    private val player: MusicPlayer,
    private val volume: VolumeEnforcer,
    private val now: () -> LocalTime = { LocalTime.now() },
) {
    private val sleepTimer = SleepTimer { SystemClock.elapsedRealtime() }
    private var current = Settings()

    private val _nightActive = MutableStateFlow(false)
    val nightActive: StateFlow<Boolean> = _nightActive.asStateFlow()

    private val _sleepRemainingMin = MutableStateFlow<Int?>(null)
    val sleepRemainingMin: StateFlow<Int?> = _sleepRemainingMin.asStateFlow()

    fun start() {
        volume.start()
        scope.launch {
            settings.collect { s ->
                current = s
                volume.maxPercent = s.maxVolumePercent
                if (s.sleepTimerMinutes == 0) sleepTimer.cancel()
                evaluate()
            }
        }
        scope.launch {
            while (isActive) {
                evaluate()
                delay(15_000)
            }
        }
    }

    /** Vom UI aufzurufen, wenn das Kind Musik startet (Kachel oder Play). */
    fun onPlaybackRequested() {
        sleepTimer.onPlaybackStarted(current.sleepTimerMinutes)
        updateRemaining()
    }

    /** Ob gerade gespielt werden darf (Nachtsperre). */
    fun playbackAllowed(): Boolean = !_nightActive.value

    private fun evaluate() {
        val night = current.nightLockEnabled &&
            NightWindow(current.nightStartMinutes, current.nightEndMinutes).isActive(now())
        if (night && !_nightActive.value) {
            player.pause()
            sleepTimer.cancel()
        }
        _nightActive.value = night

        if (sleepTimer.consumeExpired()) player.pause()
        updateRemaining()
        // Lautstärke regelmässig nachziehen (falls ein Beobachter-Event verpasst wurde).
        volume.enforce()
    }

    private fun updateRemaining() {
        _sleepRemainingMin.value = sleepTimer.remainingMs()?.let { ((it + 59_999) / 60_000).toInt() }
    }
}

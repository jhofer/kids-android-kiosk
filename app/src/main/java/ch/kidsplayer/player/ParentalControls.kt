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
import java.time.LocalDate
import java.time.LocalTime

/**
 * Setzt die Eltern-Regeln durch, unabhängig davon, welcher Bildschirm gerade sichtbar ist:
 * maximale Lautstärke, Schlaf-Timer, Nachtsperre und Tageslimit.
 */
class ParentalControls(
    private val scope: CoroutineScope,
    private val settings: Flow<Settings>,
    private val player: MusicPlayer,
    private val volume: VolumeEnforcer,
    private val usageStore: UsageStore,
    private val now: () -> LocalTime = { LocalTime.now() },
    private val today: () -> String = { LocalDate.now().toString() },
    private val elapsed: () -> Long = { SystemClock.elapsedRealtime() },
) {
    private var usage = DailyUsage()
    private var usageLoaded = false
    private var lastTickMs: Long? = null
    private var wasPlaying = false

    private val _timeUp = MutableStateFlow(false)
    /** Tageslimit erreicht: Kinder-Oberfläche zeigt den Mond (wie die Nachtsperre). */
    val timeUp: StateFlow<Boolean> = _timeUp.asStateFlow()

    private val _usedTodayMin = MutableStateFlow(0)
    val usedTodayMin: StateFlow<Int> = _usedTodayMin.asStateFlow()

    private val _limitProgress = MutableStateFlow<Float?>(null)
    /** Wie viel vom Tageslimit verbraucht ist (0..1), `null` = kein Limit – für den Balken. */
    val limitProgress: StateFlow<Float?> = _limitProgress.asStateFlow()

    private val sleepTimer = SleepTimer { SystemClock.elapsedRealtime() }
    private var current = Settings()

    private val _nightActive = MutableStateFlow(false)
    val nightActive: StateFlow<Boolean> = _nightActive.asStateFlow()

    private val _sleepRemainingMin = MutableStateFlow<Int?>(null)
    val sleepRemainingMin: StateFlow<Int?> = _sleepRemainingMin.asStateFlow()

    fun start() {
        volume.start()
        scope.launch {
            usage = runCatching { usageStore.loadUsage() }.getOrDefault(DailyUsage())
            usageLoaded = true
            evaluate()
        }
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
                delay(TICK_MS)
            }
        }
    }

    /** Vom UI aufzurufen, wenn das Kind Musik startet (Kachel oder Play). */
    fun onPlaybackRequested() {
        sleepTimer.onPlaybackStarted(current.sleepTimerMinutes)
        updateRemaining()
    }

    /** Ob gerade gespielt werden darf (Nachtsperre, Tageslimit). */
    fun playbackAllowed(): Boolean = !_nightActive.value && !_timeUp.value

    /** Eltern: heutigen Zähler zurücksetzen. */
    fun resetToday() = adjustUsage { DailyUsage(today(), 0) }

    /** Eltern: [minutes] Extra-Zeit für heute. */
    fun grantExtra(minutes: Int) = adjustUsage { it.withExtra(today(), minutes) }

    private fun adjustUsage(change: (DailyUsage) -> DailyUsage) {
        usage = change(usage.forDay(today()))
        scope.launch { runCatching { usageStore.saveUsage(usage) } }
        evaluate()
    }

    /** Zählt die Zeit seit dem letzten Tick, wenn dazwischen Musik lief. */
    private fun trackUsage() {
        val nowMs = elapsed()
        val ps = player.state.value
        val playing = ps.connection == ConnectionStatus.CONNECTED && !ps.isPaused
        val last = lastTickMs
        if (usageLoaded && last != null && wasPlaying) {
            // Begrenzen: lange Lücken (z. B. Prozess eingefroren) nicht voll anrechnen.
            usage = usage.plus(today(), (nowMs - last).coerceAtMost(2 * TICK_MS))
            scope.launch { runCatching { usageStore.saveUsage(usage) } }
        }
        lastTickMs = nowMs
        wasPlaying = playing
        _usedTodayMin.value = usage.usedMinutes(today())
    }

    private fun evaluate() {
        trackUsage()
        val up = usageLoaded && usage.limitReached(today(), current.dailyLimitMinutes)
        if (up && !_timeUp.value) {
            player.pause()
            sleepTimer.cancel()
        }
        _timeUp.value = up
        _limitProgress.value = if (usageLoaded) usage.limitFraction(today(), current.dailyLimitMinutes) else null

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

    private companion object {
        const val TICK_MS = 15_000L
    }
}

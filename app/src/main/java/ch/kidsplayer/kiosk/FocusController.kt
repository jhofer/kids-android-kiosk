package ch.kidsplayer.kiosk

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import ch.kidsplayer.player.ConnectionStatus
import ch.kidsplayer.player.FocusGuard
import ch.kidsplayer.player.FocusProgress
import ch.kidsplayer.player.FocusState
import ch.kidsplayer.player.MusicPlayer
import ch.kidsplayer.player.PlaybackSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Setzt [FocusGuard] durch: Lied gewählt → Bildschirm aus, bis es zu Ende ist;
 * zu lange gezappt → Musik aus, Bildschirm aus, 5 min gesperrt.
 * Wird der Bildschirm in dieser Zeit eingeschaltet, zeigt die App nur Schwarz und schaltet ihn
 * nach [RELOCK_MS] wieder aus (Zeit genug für die versteckte Eltern-Ecke).
 */
class FocusController(
    private val context: Context,
    private val scope: CoroutineScope,
    private val player: MusicPlayer,
    private val kiosk: KioskManager,
    private val enabled: Flow<Boolean>,
    /** (Lied gewählt nach, Zapping-Sperre nach) in Sekunden. */
    private val timings: Flow<Pair<Int, Int>>,
) {
    private val guard = FocusGuard()
    private var isEnabled = true
    private var relockJob: Job? = null
    /** Ursprünglicher Bildschirm-Timeout, solange wir ihn verkürzt haben. */
    /** Dauerhaft gespeichert: wird die App während der Sperre beendet (Update, Absturz), stellt
     *  der nächste Start die alten Werte wieder her. */
    private val prefs = context.getSharedPreferences("focus_saved_settings", Context.MODE_PRIVATE)
    private var savedTimeout: Int?
        get() = prefs.getInt(KEY_TIMEOUT, -1).takeIf { it >= 0 }
        set(v) = prefs.edit(commit = true) { if (v == null) remove(KEY_TIMEOUT) else putInt(KEY_TIMEOUT, v) }
    private var savedStayOn: Int?
        get() = prefs.getInt(KEY_STAY_ON, -1).takeIf { it >= 0 }
        set(v) = prefs.edit(commit = true) { if (v == null) remove(KEY_STAY_ON) else putInt(KEY_STAY_ON, v) }

    private val _state = MutableStateFlow<FocusState>(FocusState.Free)
    val state: StateFlow<FocusState> = _state.asStateFlow()
    private val _progress = MutableStateFlow(FocusProgress())
    /** Wie nah die automatische Sperre ist – für die Balken am Bildschirmrand. */
    val progress: StateFlow<FocusProgress> = _progress.asStateFlow()

    /** Elternbereich/PIN offen: nichts sperren, Eingaben zählen nicht. */
    @Volatile var parentsActive: Boolean = false
        set(value) {
            field = value
            // Eltern sollen nicht nach 5 s aus dem Elternbereich fliegen.
            if (value) restoreTimeout() else scheduleRelock()
        }

    private val screenOnReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_ON) scheduleRelock()
        }
    }

    fun start() {
        // Nach Absturz/Neustart: verkürzten Timeout nicht stehen lassen.
        restoreTimeout()
        if (kiosk.screenOffTimeout() <= SHORT_TIMEOUT_MS) kiosk.setScreenOffTimeout(DEFAULT_TIMEOUT_MS)
        ContextCompat.registerReceiver(
            context, screenOnReceiver, IntentFilter(Intent.ACTION_SCREEN_ON), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        scope.launch {
            enabled.collect { on ->
                isEnabled = on
                if (!on) release()
            }
        }
        scope.launch {
            timings.collect { (choose, zap) ->
                guard.chooseMs = choose * 1_000L
                guard.zapLimitMs = zap * 1_000L
            }
        }
        scope.launch {
            while (isActive) {
                tick()
                delay(1_000)
            }
        }
    }

    fun onKidAction() {
        if (!isEnabled || parentsActive) return
        val now = SystemClock.elapsedRealtime()
        guard.onKidAction(now)
        _progress.value = guard.progress(now)
    }

    /** Darf das Kind gerade etwas starten? (Nicht während der Zapping-Sperre.) */
    fun playbackAllowed(): Boolean = _state.value !is FocusState.Penalty

    /** Eltern: Sperre aufheben. */
    fun release() {
        guard.release()
        _progress.value = FocusProgress()
        relockJob?.cancel()
        _state.value = FocusState.Free
        restoreTimeout()
    }

    private fun tick() {
        if (!isEnabled || parentsActive) {
            _progress.value = FocusProgress()
            return
        }
        val ps = player.state.value
        val snap = PlaybackSnapshot(
            trackUri = ps.trackUri,
            playing = ps.connection == ConnectionStatus.CONNECTED && !ps.isPaused,
            positionMs = ps.positionMs,
            positionAtMs = ps.positionAtMs,
        )
        val before = _state.value
        val time = SystemClock.elapsedRealtime()
        val now = guard.update(time, snap)
        _progress.value = guard.progress(time)
        if (now == before) return
        _state.value = now
        Log.i(TAG, "Fokus: $before → $now")
        when (now) {
            is FocusState.Chosen -> screenOff()
            is FocusState.Penalty -> {
                player.pause()
                screenOff()
            }
            FocusState.Free -> {
                relockJob?.cancel()
                restoreTimeout()
            }
        }
    }

    /** Bildschirm wieder an, obwohl gesperrt → nach kurzer Zeit erneut aus. */
    private fun scheduleRelock() {
        relockJob?.cancel()
        if (_state.value == FocusState.Free) return
        relockJob = scope.launch {
            delay(RELOCK_MS)
            if (_state.value != FocusState.Free && !parentsActive) screenOff()
        }
    }

    private fun screenOff() {
        if (parentsActive) return
        // Ohne Device Owner bleibt nur der schwarze Bildschirm; das System schaltet dann selbst ab.
        if (kiosk.lockScreenNow()) return
        // Ausweg: System schaltet nach wenigen Sekunden ab (Bildschirm ist bis dahin schwarz).
        if (savedTimeout == null) {
            val current = kiosk.screenOffTimeout()
            if (kiosk.setScreenOffTimeout(SHORT_TIMEOUT_MS)) {
                savedTimeout = current.takeIf { it > SHORT_TIMEOUT_MS } ?: DEFAULT_TIMEOUT_MS
            }
        }
        if (savedStayOn == null) {
            val stayOn = kiosk.stayOnWhilePluggedIn()
            if (stayOn != 0 && kiosk.setStayOnWhilePluggedIn(0)) savedStayOn = stayOn
        }
    }

    private fun restoreTimeout() {
        savedStayOn?.let { savedStayOn = null; kiosk.setStayOnWhilePluggedIn(it) }
        val t = savedTimeout ?: return
        savedTimeout = null
        kiosk.setScreenOffTimeout(t)
    }

    private companion object {
        const val TAG = "FocusController"
        /** Zeit bis zum erneuten Ausschalten – länger als die 3 s der Eltern-Ecke. */
        const val RELOCK_MS = 5_000L
        const val SHORT_TIMEOUT_MS = 5_000
        const val DEFAULT_TIMEOUT_MS = 30_000
        const val KEY_TIMEOUT = "screen_off_timeout"
        const val KEY_STAY_ON = "stay_on_while_plugged_in"
    }
}

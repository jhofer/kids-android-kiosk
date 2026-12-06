package ch.kidsplayer.ui

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ch.kidsplayer.AppContainer
import ch.kidsplayer.config.ContentItem
import ch.kidsplayer.data.PinAttemptLimiter
import ch.kidsplayer.data.PinHasher
import ch.kidsplayer.data.Settings
import ch.kidsplayer.player.PlayerUiState
import ch.kidsplayer.player.BtState
import ch.kidsplayer.player.FocusProgress
import ch.kidsplayer.player.FocusState
import ch.kidsplayer.player.TrackPosition
import ch.kidsplayer.player.SpotifyAuth
import ch.kidsplayer.ui.home.Tile
import ch.kidsplayer.ui.parents.ParentActions
import ch.kidsplayer.ui.parents.ParentUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface Screen {
    data object Home : Screen
    data class Player(val item: ContentItem) : Screen
    /** PIN festlegen (erster Start) oder ändern. [firstEntry] = bereits einmal eingegebene PIN. */
    data class PinSetup(val firstEntry: String? = null, val canCancel: Boolean = false) : Screen
    data object PinEntry : Screen
    data object Parents : Screen
}

/** Einmalige Aktionen, die die Activity ausführen muss. */
sealed interface UiEvent {
    data object StartSpotifyAuth : UiEvent
    data object StopKiosk : UiEvent
    data object StartKiosk : UiEvent
    data object RemoveDeviceOwner : UiEvent
    data object OpenBluetoothSettings : UiEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(private val c: AppContainer) : ViewModel(), ParentActions {

    private val _screen = MutableStateFlow<Screen>(Screen.Home)
    val screen: StateFlow<Screen> = _screen.asStateFlow()

    private val _pinMessage = MutableStateFlow<String?>(null)
    val pinMessage: StateFlow<String?> = _pinMessage.asStateFlow()
    private val _pinBusy = MutableStateFlow(false)
    val pinBusy: StateFlow<Boolean> = _pinBusy.asStateFlow()
    private val pinLimiter = PinAttemptLimiter(clock = { SystemClock.elapsedRealtime() })

    private val _parentMessage = MutableStateFlow<String?>(null)
    private val _events = Channel<UiEvent>(Channel.BUFFERED)
    val events: Flow<UiEvent> = _events.receiveAsFlow()

    /** null, solange DataStore noch lädt. */
    val settings: StateFlow<Settings?> = c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val tiles: StateFlow<List<Tile>> = combine(c.configRepository.state, c.coverCache.version) { cfg, _ ->
        cfg.items.map { Tile(it, c.coverCache.modelFor(it.coverUrl)) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val player: StateFlow<PlayerUiState> = c.musicPlayer.state

    /** Fokus-Modus: Lied gewählt oder Zapping-Sperre → Kinder sehen nur Schwarz. */
    val focusState: StateFlow<FocusState> = c.focus.state
    val focusProgress: StateFlow<FocusProgress> = c.focus.progress
    val limitProgress: StateFlow<Float?> = c.parentalControls.limitProgress

    /** "3/22": Position des laufenden Titels, nur wenn ein Album gewählt wurde. */
    val trackPosition: StateFlow<TrackPosition?> = combine(_screen, player) { s, p ->
        val item = (s as? Screen.Player)?.item
        if (item != null && item.spotifyUri == p.albumUri && p.trackUri != null) Triple(p.albumUri, p.trackUri, p.trackTitle) else null
    }.distinctUntilChanged().mapLatest { key ->
        key?.let { (album, track, name) ->
            runCatching { c.albumTracks.position(album, track, name) }
                .onFailure { Log.w("MainViewModel", "Titelnummer nicht ermittelt", it) }.getOrNull()
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Inhalte/Playlist werden gerade geladen (Ziehen-Anzeige in der Übersicht). */
    val contentLoading: StateFlow<Boolean> = c.configRepository.state.map { it.loading }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    private val _pullRefreshing = MutableStateFlow(false)
    val pullRefreshing: StateFlow<Boolean> = _pullRefreshing.asStateFlow()
    /** Mond über der Kinder-Oberfläche: Nachtsperre oder Tageslimit erreicht. */
    val nightActive: StateFlow<Boolean> = combine(c.parentalControls.nightActive, c.parentalControls.timeUp) { n, t -> n || t }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)
    /** Nur das Tageslimit sperrt (keine Nachtsperre): Sanduhr statt Mond. */
    val onlyTimeUp: StateFlow<Boolean> = combine(c.parentalControls.nightActive, c.parentalControls.timeUp) { n, t -> t && !n }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    private val kioskStatus = c.kiosk.status

    val parentState: StateFlow<ParentUiState?> = combine(
        settings, c.configRepository.state, player,
        combine(kioskStatus, c.parentalControls.sleepRemainingMin, c.parentalControls.usedTodayMin, ::Triple),
        combine(_parentMessage, c.spotifyClientId.value, c.parentalControls.nightActive, c.parentalControls.timeUp) { m, id, n, t ->
            ParentExtras(m, id, n, t)
        },
    ) { s, cfg, p, (kiosk, sleep, used), x ->
        s?.let {
            ParentUiState(
                it, cfg, p, kiosk, sleep, x.message, usedTodayMin = used, spotifyClientId = x.clientId,
                nightLockActive = x.night, timeUp = x.timeUp,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    init {
        viewModelScope.launch {
            c.configRepository.loadLocal()
            val s = settings.filterNotNull().first()
            // Erster Start: Eltern legen zuerst eine PIN fest.
            if (!s.hasPin) _screen.value = Screen.PinSetup()
            c.configRepository.refresh(s.configUrl)
        }
        viewModelScope.launch {
            // Im Elternbereich/PIN nichts sperren und Eingaben nicht als Zapping zählen.
            _screen.collect { s -> c.focus.parentsActive = s !is Screen.Home && s !is Screen.Player }
        }
        viewModelScope.launch {
            // Album zu Ende → nächste Kachel läuft: Player zeigt sie an.
            player.map { it.contextUri }.distinctUntilChanged().collect { uri ->
                val s = _screen.value
                if (s is Screen.Player && uri != null && uri != s.item.spotifyUri) {
                    tiles.value.firstOrNull { it.item.spotifyUri == uri }?.let { _screen.value = Screen.Player(it.item) }
                }
            }
        }
        viewModelScope.launch {
            // Bei Beginn der Nachtsperre zurück zur Übersicht (Schlafbildschirm liegt darüber).
            nightActive.collect { night -> if (night && _screen.value is Screen.Player) _screen.value = Screen.Home }
        }
    }

    // --- Kinder ------------------------------------------------------------------------------

    fun onTileClick(item: ContentItem) {
        c.focus.onKidAction()
        if (!c.parentalControls.playbackAllowed() || !c.focus.playbackAllowed()) return
        c.parentalControls.onPlaybackRequested()
        c.musicPlayer.play(item.spotifyUri)
        _screen.value = Screen.Player(item)
    }

    fun togglePause() {
        c.focus.onKidAction()
        if (player.value.isPaused) {
            if (!c.parentalControls.playbackAllowed() || !c.focus.playbackAllowed()) return
            c.parentalControls.onPlaybackRequested()
        }
        c.musicPlayer.togglePause()
    }

    /** Übersicht lange nach unten gezogen: Config und Playlist-Alben neu laden. */
    fun pullToRefresh() {
        if (_pullRefreshing.value || contentLoading.value) return
        viewModelScope.launch {
            _pullRefreshing.value = true
            try {
                c.configRepository.refresh(settings.value?.configUrl)
            } finally {
                _pullRefreshing.value = false
            }
        }
    }

    fun next() {
        c.focus.onKidAction()
        c.musicPlayer.next()
    }

    fun previous() {
        c.focus.onKidAction()
        c.musicPlayer.previous()
    }
    fun toggleRepeat() = c.musicPlayer.setRepeatOne(!player.value.repeatOne)

    // --- Bluetooth (Kinder, ohne PIN) ---------------------------------------------------------
    val bluetooth: StateFlow<BtState> = c.bluetooth.state
    fun refreshBluetooth() = c.bluetooth.refresh()
    fun connectBluetooth(address: String) = c.bluetooth.connect(address)
    fun usePhoneSpeaker() = c.bluetooth.disconnectAll()
    override fun openBluetoothSettings() {
        _events.trySend(UiEvent.OpenBluetoothSettings)
    }

    fun goHome() {
        // Aus PIN-Einrichtung beim ersten Start kommt man nicht ohne PIN heraus.
        val s = _screen.value
        if (s is Screen.PinSetup && !s.canCancel) return
        _screen.value = Screen.Home
    }

    /** Bildschirm aus → nach dem Entsperren immer die Übersicht zeigen, Elternbereich schliessen. */
    fun onScreenOff() {
        val s = _screen.value
        if (s is Screen.PinSetup && !s.canCancel) return
        _screen.value = Screen.Home
        _pinMessage.value = null
    }

    // --- PIN -----------------------------------------------------------------------------------

    fun requestParents() {
        _pinMessage.value = null
        _screen.value = Screen.PinEntry
    }

    fun submitPin(pin: String) {
        if (pinLimiter.isLocked()) {
            _pinMessage.value = "Zu viele Versuche. Bitte ${(pinLimiter.remainingLockMs() + 999) / 1000} s warten."
            return
        }
        viewModelScope.launch {
            _pinBusy.value = true
            val stored = settings.value?.pinHash
            val ok = withContext(Dispatchers.Default) { PinHasher.verify(pin, stored) }
            _pinBusy.value = false
            if (ok) {
                pinLimiter.onSuccess()
                _pinMessage.value = null
                _parentMessage.value = null
                _screen.value = Screen.Parents
            } else {
                pinLimiter.onFailure()
                _pinMessage.value = "Falsche PIN"
            }
        }
    }

    fun submitNewPin(pin: String) {
        val s = _screen.value as? Screen.PinSetup ?: return
        if (s.firstEntry == null) {
            _pinMessage.value = null
            _screen.value = s.copy(firstEntry = pin)
            return
        }
        if (s.firstEntry != pin) {
            _pinMessage.value = "PINs stimmen nicht überein – bitte neu festlegen"
            _screen.value = s.copy(firstEntry = null)
            return
        }
        viewModelScope.launch {
            _pinBusy.value = true
            val hash = withContext(Dispatchers.Default) { PinHasher.hash(pin) }
            c.settings.setPinHash(hash)
            _pinBusy.value = false
            _pinMessage.value = null
            _parentMessage.value = if (s.canCancel) "PIN geändert" else
                "PIN gespeichert. Jetzt bitte Spotify autorisieren und die Config-URL setzen."
            _screen.value = Screen.Parents
        }
    }

    fun cancelPin() {
        _pinMessage.value = null
        _screen.value = if ((_screen.value as? Screen.PinSetup)?.canCancel == true) Screen.Parents else Screen.Home
    }

    // --- Elternbereich -------------------------------------------------------------------------

    override fun closeParents() {
        _screen.value = Screen.Home
    }

    override fun saveConfigUrl(url: String) {
        viewModelScope.launch {
            c.settings.setConfigUrl(url)
            reload(url.trim())
        }
    }

    override fun reloadContent() {
        viewModelScope.launch { reload(settings.value?.configUrl) }
    }

    private suspend fun reload(url: String?) {
        if (url.isNullOrBlank()) {
            _parentMessage.value = "Keine Config-URL gesetzt – es wird die lokale Kopie verwendet."
            c.configRepository.loadLocal()
            c.configRepository.refreshPlaylists()
            return
        }
        _parentMessage.value = "Lade Inhalte …"
        val ok = c.configRepository.refresh(url)
        _parentMessage.value = if (ok) "Inhalte aktualisiert" else "Laden fehlgeschlagen – bisherige Inhalte bleiben aktiv."
    }

    override fun setMaxVolume(percent: Int) {
        viewModelScope.launch { c.settings.setMaxVolume(percent) }
    }

    override fun setSleepTimer(minutes: Int) {
        viewModelScope.launch { c.settings.setSleepTimer(minutes) }
    }

    override fun setFocusMode(enabled: Boolean) {
        viewModelScope.launch { c.settings.setFocusMode(enabled) }
    }

    override fun setFocusChooseSec(sec: Int) {
        viewModelScope.launch { c.settings.setFocusChooseSec(sec) }
    }

    override fun setFocusZapSec(sec: Int) {
        viewModelScope.launch { c.settings.setFocusZapSec(sec) }
    }

    override fun setShakeToStop(enabled: Boolean) {
        viewModelScope.launch { c.settings.setShakeToStop(enabled) }
    }

    override fun releaseFocusLock() = c.focus.release()

    override fun setDailyLimit(minutes: Int) {
        viewModelScope.launch { c.settings.setDailyLimit(minutes) }
    }

    override fun grantExtraTime(minutes: Int) = c.parentalControls.grantExtra(minutes)

    override fun resetDailyUsage() = c.parentalControls.resetToday()

    override fun setNightLock(enabled: Boolean, start: Int, end: Int) {
        viewModelScope.launch { c.settings.setNightLock(enabled, start, end) }
    }

    override fun saveSpotifyClientId(clientId: String) {
        c.spotifyClientId.set(clientId)
        _parentMessage.value = if (c.spotifyClientId.get().isBlank()) {
            "Client-ID entfernt"
        } else {
            "Client-ID gespeichert – jetzt „Spotify neu autorisieren“"
        }
        c.musicPlayer.reconnectNow()
    }

    override fun reauthorizeSpotify() {
        _events.trySend(UiEvent.StartSpotifyAuth)
    }

    fun onSpotifyAuthResult(outcome: SpotifyAuth.Outcome) {
        _parentMessage.value = when (outcome) {
            is SpotifyAuth.Outcome.Success -> "Spotify autorisiert – verbinde neu …"
            SpotifyAuth.Outcome.Cancelled -> "Autorisierung abgebrochen"
            is SpotifyAuth.Outcome.Failed -> "Autorisierung fehlgeschlagen: ${outcome.reason}"
        }
        if (outcome is SpotifyAuth.Outcome.Success) {
            c.musicPlayer.reconnectNow()
            viewModelScope.launch {
                val token = outcome.accessToken
                if (token.isNullOrBlank()) {
                    _parentMessage.value = "Spotify autorisiert, aber ohne Web-API-Token – Playlist-Alben nicht verfügbar."
                    return@launch
                }
                c.spotifyTokens.save(token, outcome.expiresInSec, outcome.refreshToken)
                c.configRepository.refreshPlaylists()
            }
        }
    }

    fun showParentMessage(message: String) {
        _parentMessage.value = message
    }

    fun onSpotifyAuthUnavailable(reason: String) {
        _parentMessage.value = reason
    }

    override fun reconnectSpotify() = c.musicPlayer.reconnectNow()

    override fun changePin() {
        _pinMessage.value = null
        _screen.value = Screen.PinSetup(canCancel = true)
    }

    override fun stopKiosk() {
        _events.trySend(UiEvent.StopKiosk)
        _parentMessage.value = "Kiosk pausiert. Er startet beim nächsten App-/Geräteneustart automatisch wieder."
    }

    override fun startKiosk() {
        _events.trySend(UiEvent.StartKiosk)
        _parentMessage.value = null
    }

    override fun removeDeviceOwner() {
        _events.trySend(UiEvent.RemoveDeviceOwner)
        _parentMessage.value = "Device Owner entfernt – KidsPlayer ist jetzt eine normale App."
    }

    companion object {
        fun factory(c: AppContainer): ViewModelProvider.Factory = viewModelFactory {
            initializer { MainViewModel(c) }
        }
    }
}

private data class ParentExtras(val message: String?, val clientId: String, val night: Boolean, val timeUp: Boolean)

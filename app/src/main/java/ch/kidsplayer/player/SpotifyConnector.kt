package ch.kidsplayer.player

import android.content.Context
import android.util.Log
import com.spotify.android.appremote.api.ConnectionParams
import com.spotify.android.appremote.api.Connector
import com.spotify.android.appremote.api.SpotifyAppRemote
import com.spotify.android.appremote.api.error.AuthenticationFailedException
import com.spotify.android.appremote.api.error.CouldNotFindSpotifyApp
import com.spotify.android.appremote.api.error.NotLoggedInException
import com.spotify.android.appremote.api.error.UnsupportedFeatureVersionException
import com.spotify.android.appremote.api.error.UserNotAuthorizedException
import com.spotify.protocol.client.Subscription
import com.spotify.protocol.types.Image
import com.spotify.protocol.types.PlayerState
import com.spotify.protocol.types.Repeat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Verbindung zur Spotify-App über das App Remote SDK.
 *
 * - [connect] / [disconnect] werden an den Lebenszyklus der App gekoppelt.
 * - Bricht die Verbindung ab, wird automatisch mit exponentiellem Backoff neu verbunden.
 * - Der Zustand wird als [StateFlow] bereitgestellt; die UI zeigt bei Problemen nur ein Symbol.
 *
 * Alle SDK-Callbacks kommen auf dem Main-Thread; [scope] muss ebenfalls Main sein.
 */
class SpotifyConnector(
    context: Context,
    private val clientId: () -> String,
    private val redirectUri: String,
    private val scope: CoroutineScope,
    /** Album/Playlist, das nach dem Ende von [String] folgt (nächste Kachel). */
    private val nextContent: (String) -> String = { it },
) : MusicPlayer {

    private val appContext = context.applicationContext
    private val _state = MutableStateFlow(PlayerUiState())
    override val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var remote: SpotifyAppRemote? = null
    private var playerStateSub: Subscription<PlayerState>? = null
    private var reconnectJob: Job? = null
    private var connecting = false
    private var wanted = false
    private var pendingPlayUri: String? = null
    private var lastImageUri: String? = null
    private val backoff = ReconnectBackoff()

    private val connected: SpotifyAppRemote?
        get() = remote?.takeIf { it.isConnected }

    override fun connect() {
        wanted = true
        if (connected != null || connecting || reconnectJob?.isActive == true) return
        doConnect()
    }

    /** Sofort neu verbinden (z. B. nach erneuter Autorisierung im Elternbereich). */
    fun reconnectNow() {
        reconnectJob?.cancel()
        reconnectJob = null
        backoff.reset()
        dropRemote()
        wanted = true
        doConnect()
    }

    override fun disconnect() {
        wanted = false
        reconnectJob?.cancel()
        reconnectJob = null
        dropRemote()
    }

    private fun doConnect() {
        val clientId = clientId()
        if (clientId.isBlank()) {
            markUnavailable("Spotify Client-ID fehlt – im Elternbereich unter „Spotify“ eintragen")
            return
        }
        if (!SpotifyAppRemote.isSpotifyInstalled(appContext)) {
            markUnavailable("Spotify-App ist nicht installiert")
            scheduleReconnect()
            return
        }
        connecting = true
        _state.update {
            it.copy(connection = if (backoff.attempt == 0) ConnectionStatus.CONNECTING else ConnectionStatus.RECONNECTING)
        }
        val params = ConnectionParams.Builder(clientId)
            .setRedirectUri(redirectUri)
            // Keine Spotify-Dialoge vor dem Kind – die Autorisierung macht der Elternbereich.
            .showAuthView(false)
            .build()

        SpotifyAppRemote.connect(appContext, params, object : Connector.ConnectionListener {
            override fun onConnected(spotifyAppRemote: SpotifyAppRemote) {
                connecting = false
                if (!wanted) {
                    SpotifyAppRemote.disconnect(spotifyAppRemote)
                    return
                }
                Log.i(TAG, "Verbunden mit Spotify")
                remote = spotifyAppRemote
                backoff.reset()
                _state.update { it.copy(connection = ConnectionStatus.CONNECTED, problem = null) }
                subscribePlayerState(spotifyAppRemote)
                pendingPlayUri?.let { uri ->
                    pendingPlayUri = null
                    play(uri)
                }
            }

            override fun onFailure(error: Throwable) {
                // Wird sowohl bei fehlgeschlagenem Verbindungsaufbau als auch bei späterem
                // Verbindungsverlust aufgerufen.
                connecting = false
                Log.w(TAG, "Spotify-Verbindung fehlgeschlagen/verloren", error)
                dropRemote()
                handleFailure(error)
            }
        })
    }

    private fun handleFailure(error: Throwable) {
        when (error) {
            is NotLoggedInException, is UserNotAuthorizedException, is AuthenticationFailedException ->
                markUnavailable("Spotify-Autorisierung nötig (Elternbereich → Spotify neu autorisieren)")
            is CouldNotFindSpotifyApp -> markUnavailable("Spotify-App nicht gefunden")
            is UnsupportedFeatureVersionException -> markUnavailable("Spotify-App ist zu alt – bitte aktualisieren")
            is UnsupportedOperationException -> {
                // Stub-Build ohne SDK – Reconnect sinnlos.
                markUnavailable(error.message ?: "Spotify SDK fehlt")
                return
            }
            else -> _state.update {
                it.copy(connection = ConnectionStatus.RECONNECTING, problem = error.message ?: error.javaClass.simpleName)
            }
        }
        // Auch bei "dauerhaften" Fehlern langsam weiter probieren – z. B. wenn Spotify gerade
        // aktualisiert wird oder die Eltern nebenher autorisieren.
        scheduleReconnect()
    }

    private fun scheduleReconnect() {
        if (!wanted || reconnectJob?.isActive == true) return
        val wait = backoff.nextDelayMs()
        Log.i(TAG, "Reconnect in ${wait}ms (Versuch ${backoff.attempt})")
        reconnectJob = scope.launch {
            delay(wait)
            reconnectJob = null
            if (wanted && connected == null && !connecting) doConnect()
        }
    }

    private fun markUnavailable(reason: String) {
        _state.update { it.copy(connection = ConnectionStatus.UNAVAILABLE, problem = reason) }
    }

    private fun dropRemote() {
        playerStateSub?.cancel()
        playerStateSub = null
        remote?.let { SpotifyAppRemote.disconnect(it) }
        remote = null
        lastImageUri = null
    }

    private val contentGuard = ContentGuard()
    @Volatile private var playerContextUri: String? = null
    @Volatile private var playerContextAutoplay = false
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var lastTrackAlbumUri: String? = null
    private var lastPaused = true
    /** Ein fremdes Lied, das während der Schonfrist kam, sonst nie mehr geprüft würde. */
    private val recheckContent = Runnable { guardContent(lastTrackAlbumUri, lastPaused) }

    private fun subscribePlayerState(r: SpotifyAppRemote) {
        val sub = r.playerApi.subscribeToPlayerState()
        sub.setEventCallback { ps -> onPlayerState(r, ps) }
        sub.setErrorCallback { t -> Log.w(TAG, "PlayerState-Abo Fehler", t) }
        playerStateSub = sub
        r.playerApi.subscribeToPlayerContext().setEventCallback { ctx ->
            Log.i(TAG, "Wiedergabe-Kontext: ${ctx.uri} (${ctx.type})")
            playerContextUri = ctx.uri
            playerContextAutoplay = ctx.type == "music_autoplay"
            guardContent(lastTrackAlbumUri, lastPaused)
        }
    }

    private fun onPlayerState(r: SpotifyAppRemote, ps: PlayerState) {
        val track = ps.track
        _state.update {
            it.copy(
                trackTitle = track?.name,
                artist = track?.artist?.name,
                trackUri = track?.uri,
                albumUri = track?.album?.uri,
                positionMs = ps.playbackPosition,
                positionAtMs = android.os.SystemClock.elapsedRealtime(),
                isPaused = ps.isPaused,
                repeatOne = ps.playbackOptions?.repeatMode == Repeat.ONE,
            )
        }
        guardContent(track?.album?.uri, ps.isPaused)
        val imageUri = track?.imageUri
        if (imageUri != null && imageUri.raw != lastImageUri) {
            lastImageUri = imageUri.raw
            val call = r.imagesApi.getImage(imageUri, Image.Dimension.LARGE)
            call.setResultCallback { bitmap -> _state.update { s -> s.copy(cover = bitmap) } }
            call.setErrorCallback { t -> Log.w(TAG, "Cover nicht geladen", t) }
        }
    }

    /** Kein Spotify-Autoplay: fremde Lieder nach dem Ende des Gewählten verhindern. */
    private fun guardContent(trackAlbumUri: String?, paused: Boolean) {
        val now = android.os.SystemClock.elapsedRealtime()
        lastTrackAlbumUri = trackAlbumUri
        lastPaused = paused
        mainHandler.removeCallbacks(recheckContent)
        if (now < contentGuard.graceUntil) {
            mainHandler.postDelayed(recheckContent, contentGuard.graceUntil - now + 200)
            return
        }
        val action = contentGuard.onState(now, trackAlbumUri, playerContextUri, paused, playerContextAutoplay)
        val elsewhere = contentGuard.released && !paused
        if (elsewhere != _state.value.elsewhere) {
            Log.i(TAG, if (elsewhere) "Spotify spielt anderswo (nicht für die Kinder) – greife nicht ein" else "Wiedergabe wieder für die Kinder")
            _state.update { it.copy(elsewhere = elsewhere) }
        }
        when (action) {
            ContentGuard.Action.NONE -> Unit
            ContentGuard.Action.FINISHED -> contentGuard.contextUri?.let {
                val next = nextContent(it)
                Log.i(TAG, "$it zu Ende (sonst Spotify-Autoplay) → $next")
                play(next, fromStart = true)
            }
        }
    }

    // --- Steuerung -------------------------------------------------------------------------

    override fun play(uri: String) = play(uri, fromStart = false)

    /** [fromStart]: beim ersten Lied beginnen – Spotify setzt kürzlich gespielte Alben sonst fort. */
    private fun play(uri: String, fromStart: Boolean) {
        val r = connected
        if (r == null) {
            // Wunsch merken und abspielen, sobald die Verbindung steht.
            pendingPlayUri = uri
            connect()
            return
        }
        _state.update { it.copy(cover = null) }
        lastImageUri = null
        contentGuard.onPlay(uri, android.os.SystemClock.elapsedRealtime())
        _state.update { it.copy(contextUri = uri, elsewhere = false) }
        val call = if (fromStart) r.playerApi.skipToIndex(uri, 0) else r.playerApi.play(uri)
        call.setErrorCallback { t -> Log.w(TAG, "play($uri) fehlgeschlagen", t) }
        // Neue Auswahl startet ohne Dauerschleife – sonst liefe unbemerkt das erste Lied endlos.
        if (_state.value.repeatOne) setRepeatOne(false)
    }

    override fun pause() {
        // Läuft die Musik auf einem anderen Gerät, gehört sie nicht den Kindern – nicht anhalten.
        if (_state.value.elsewhere) return
        connected?.playerApi?.pause()
    }

    override fun resume() {
        val r = connected ?: return
        contentGuard.onResume(android.os.SystemClock.elapsedRealtime())
        _state.update { it.copy(elsewhere = false) }
        r.playerApi.resume()
    }

    override fun togglePause() {
        if (_state.value.isPaused) resume() else pause()
    }

    override fun next() {
        connected?.playerApi?.skipNext()
    }

    override fun setRepeatOne(enabled: Boolean) {
        val r = connected ?: return
        // Sofort anzeigen; das PlayerState-Abo bestätigt bzw. korrigiert den Zustand.
        _state.update { it.copy(repeatOne = enabled) }
        r.playerApi.setRepeat(if (enabled) Repeat.ONE else Repeat.OFF)
            .setErrorCallback { t -> Log.w(TAG, "setRepeat fehlgeschlagen", t) }
    }

    override fun previous() {
        connected?.playerApi?.skipPrevious()
    }

    private companion object {
        const val TAG = "SpotifyConnector"
    }
}

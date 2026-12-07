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
 * Connection to the Spotify app via the App Remote SDK.
 *
 * - [connect] / [disconnect] are tied to the app's lifecycle.
 * - If the connection drops, it reconnects automatically with exponential backoff.
 * - The state is exposed as a [StateFlow]; on problems the UI shows only an icon.
 *
 * All SDK callbacks arrive on the main thread; [scope] must be Main as well.
 */
class SpotifyConnector(
    context: Context,
    private val clientId: () -> String,
    private val redirectUri: String,
    private val scope: CoroutineScope,
    /** Album/playlist that follows after [String] ends (next tile). */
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

    /** Reconnect immediately (e.g. after re-authorization in the parent area). */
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
            // No Spotify dialogs in front of the child – authorization is done in the parent area.
            .showAuthView(false)
            .build()

        SpotifyAppRemote.connect(appContext, params, object : Connector.ConnectionListener {
            override fun onConnected(spotifyAppRemote: SpotifyAppRemote) {
                connecting = false
                if (!wanted) {
                    SpotifyAppRemote.disconnect(spotifyAppRemote)
                    return
                }
                Log.i(TAG, "Connected to Spotify")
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
                // Called both when establishing the connection fails and when the connection
                // is lost later.
                connecting = false
                Log.w(TAG, "Spotify connection failed/lost", error)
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
                // Stub build without SDK – reconnecting is pointless.
                markUnavailable(error.message ?: "Spotify SDK fehlt")
                return
            }
            else -> _state.update {
                it.copy(connection = ConnectionStatus.RECONNECTING, problem = error.message ?: error.javaClass.simpleName)
            }
        }
        // Keep retrying slowly even on "permanent" errors – e.g. while Spotify is being
        // updated or the parents are authorizing in the meantime.
        scheduleReconnect()
    }

    private fun scheduleReconnect() {
        if (!wanted || reconnectJob?.isActive == true) return
        val wait = backoff.nextDelayMs()
        Log.i(TAG, "Reconnect in ${wait}ms (attempt ${backoff.attempt})")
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
    /** A foreign song that arrived during the grace period would otherwise never be checked again. */
    private val recheckContent = Runnable { guardContent(lastTrackAlbumUri, lastPaused) }

    private fun subscribePlayerState(r: SpotifyAppRemote) {
        val sub = r.playerApi.subscribeToPlayerState()
        sub.setEventCallback { ps -> onPlayerState(r, ps) }
        sub.setErrorCallback { t -> Log.w(TAG, "PlayerState subscription error", t) }
        playerStateSub = sub
        r.playerApi.subscribeToPlayerContext().setEventCallback { ctx ->
            Log.i(TAG, "Playback context: ${ctx.uri} (${ctx.type})")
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
            call.setErrorCallback { t -> Log.w(TAG, "Cover not loaded", t) }
        }
    }

    /** No Spotify autoplay: prevent foreign songs after the chosen item ends. */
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
            Log.i(TAG, if (elsewhere) "Spotify playing elsewhere (not for the kids) – not intervening" else "Playback is for the kids again")
            _state.update { it.copy(elsewhere = elsewhere) }
        }
        when (action) {
            ContentGuard.Action.NONE -> Unit
            ContentGuard.Action.FINISHED -> contentGuard.contextUri?.let {
                val next = nextContent(it)
                Log.i(TAG, "$it finished (otherwise Spotify autoplay) → $next")
                play(next, fromStart = true)
            }
        }
    }

    // --- Controls --------------------------------------------------------------------------

    override fun play(uri: String) = play(uri, fromStart = false)

    /** [fromStart]: start at the first song – otherwise Spotify resumes recently played albums. */
    private fun play(uri: String, fromStart: Boolean) {
        val r = connected
        if (r == null) {
            // Remember the request and play as soon as the connection is up.
            pendingPlayUri = uri
            connect()
            return
        }
        _state.update { it.copy(cover = null) }
        lastImageUri = null
        contentGuard.onPlay(uri, android.os.SystemClock.elapsedRealtime())
        _state.update { it.copy(contextUri = uri, elsewhere = false) }
        val call = if (fromStart) r.playerApi.skipToIndex(uri, 0) else r.playerApi.play(uri)
        call.setErrorCallback { t -> Log.w(TAG, "play($uri) failed", t) }
        // A new choice starts without repeat – otherwise the first song would loop endlessly unnoticed.
        if (_state.value.repeatOne) setRepeatOne(false)
    }

    override fun pause() {
        // If the music is playing on another device, it isn't the kids' – don't pause it.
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
        // Show immediately; the PlayerState subscription confirms or corrects the state.
        _state.update { it.copy(repeatOne = enabled) }
        r.playerApi.setRepeat(if (enabled) Repeat.ONE else Repeat.OFF)
            .setErrorCallback { t -> Log.w(TAG, "setRepeat failed", t) }
    }

    /**
     * Spotify's skipPrevious only restarts the current song once it has played for a few seconds;
     * kids expect the previous song. So jump to the start first – then skipPrevious always goes back.
     */
    override fun previous() {
        val api = connected?.playerApi ?: return
        api.seekTo(0)
            .setResultCallback { api.skipPrevious() }
            .setErrorCallback { t ->
                Log.w(TAG, "seekTo failed", t)
                api.skipPrevious()
            }
    }

    private companion object {
        const val TAG = "SpotifyConnector"
    }
}

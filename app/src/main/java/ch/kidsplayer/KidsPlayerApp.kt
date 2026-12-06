package ch.kidsplayer

import android.app.Application
import ch.kidsplayer.config.ConfigRepository
import ch.kidsplayer.data.CoverCache
import ch.kidsplayer.data.SettingsStore
import ch.kidsplayer.data.SpotifyClientIdStore
import ch.kidsplayer.data.SpotifyTokenStore
import ch.kidsplayer.kiosk.KioskManager
import ch.kidsplayer.player.ParentalControls
import ch.kidsplayer.kiosk.FocusController
import ch.kidsplayer.player.AlbumTrackIndex
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import ch.kidsplayer.player.BluetoothAudio
import ch.kidsplayer.player.ContentGuard
import ch.kidsplayer.player.NotAuthorizedException
import ch.kidsplayer.player.ShakeToStop
import ch.kidsplayer.player.SpotifyConnector
import ch.kidsplayer.player.SpotifyWebApi
import ch.kidsplayer.player.WebApiException
import ch.kidsplayer.player.VolumeEnforcer
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Dispatchers
import java.io.File

/** Manuelle DI: ein Container pro Prozess. */
class AppContainer(val app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val settings = SettingsStore(app, BuildConfig.DEFAULT_CONFIG_URL)
    val coverCache = CoverCache(File(app.filesDir, "covers"))
    val spotifyTokens = SpotifyTokenStore(app)
    val spotifyClientId = SpotifyClientIdStore(app, BuildConfig.SPOTIFY_CLIENT_ID)
    val spotifyWebApi = SpotifyWebApi(spotifyTokens, spotifyClientId::get)
    val configRepository = ConfigRepository(
        cacheFile = File(app.filesDir, "config-cache.json"),
        readBundled = { app.assets.open("default-config.json").bufferedReader().use { it.readText() } },
        coverCache = coverCache,
        albumCacheFile = File(app.filesDir, "playlist-albums-cache.json"),
        albumSource = spotifyWebApi,
        errorText = { id, e ->
            when {
                e is NotAuthorizedException -> "Playlist-Alben: bitte „Spotify neu autorisieren“ (Playlist-Rechte fehlen)."
                e is WebApiException && e.status == 403 ->
                    "Playlist $id gehört nicht dem angemeldeten Spotify-Konto (Spotify erlaubt nur eigene/kollaborative Playlists)."
                e is WebApiException && e.status == 404 -> "Playlist $id nicht gefunden."
                e is WebApiException && e.status == 429 -> "Playlist $id: Spotify-Limit erreicht, später erneut versuchen."
                else -> "Playlist $id nicht geladen: ${e.message} – zuletzt bekannte Alben bleiben."
            }
        },
    )
    val musicPlayer = SpotifyConnector(
        context = app,
        clientId = spotifyClientId::get,
        redirectUri = BuildConfig.SPOTIFY_REDIRECT_URI,
        scope = appScope,
        // Album zu Ende → nächste Kachel (statt Spotify-Autoplay mit fremden Liedern).
        nextContent = { uri ->
            ContentGuard.nextInList(configRepository.state.value.items.map { it.spotifyUri }, uri)
        },
    )
    val kiosk = KioskManager(app, MainActivity::class.java)
    val bluetooth = BluetoothAudio(app, appScope)
    val focus = FocusController(
        context = app,
        scope = appScope,
        player = musicPlayer,
        kiosk = kiosk,
        enabled = settings.settings.map { it.focusMode }.distinctUntilChanged(),
        timings = settings.settings.map { it.focusChooseSec to it.focusZapSec }.distinctUntilChanged(),
    )
    val shakeToStop = ShakeToStop(
        context = app,
        scope = appScope,
        player = musicPlayer,
        enabled = settings.settings.map { it.shakeToStop }.distinctUntilChanged(),
    )
    val albumTracks by lazy { AlbumTrackIndex(spotifyWebApi) }
    val parentalControls = ParentalControls(
        scope = appScope,
        settings = settings.settings,
        player = musicPlayer,
        volume = VolumeEnforcer(app),
        usageStore = settings,
    )
}

class KidsPlayerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.parentalControls.start()
        container.bluetooth.start()
        container.focus.start()
        container.shakeToStop.start()
        // Verbindung zu Spotify halten, solange der Prozess lebt; beim Zurückkehren in den
        // Vordergrund sicherstellen, dass sie steht (connect() ist idempotent).
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = container.musicPlayer.connect()
        })
    }
}

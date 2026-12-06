package ch.kidsplayer

import android.app.Application
import ch.kidsplayer.config.ConfigRepository
import ch.kidsplayer.data.CoverCache
import ch.kidsplayer.data.SettingsStore
import ch.kidsplayer.kiosk.KioskManager
import ch.kidsplayer.player.ParentalControls
import ch.kidsplayer.player.SpotifyConnector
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
    val configRepository = ConfigRepository(
        cacheFile = File(app.filesDir, "config-cache.json"),
        readBundled = { app.assets.open("default-config.json").bufferedReader().use { it.readText() } },
        coverCache = coverCache,
    )
    val musicPlayer = SpotifyConnector(
        context = app,
        clientId = BuildConfig.SPOTIFY_CLIENT_ID,
        redirectUri = BuildConfig.SPOTIFY_REDIRECT_URI,
        scope = appScope,
    )
    val kiosk = KioskManager(app, MainActivity::class.java)
    val parentalControls = ParentalControls(
        scope = appScope,
        settings = settings.settings,
        player = musicPlayer,
        volume = VolumeEnforcer(app),
    )
}

class KidsPlayerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.parentalControls.start()
        // Verbindung zu Spotify halten, solange der Prozess lebt; beim Zurückkehren in den
        // Vordergrund sicherstellen, dass sie steht (connect() ist idempotent).
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = container.musicPlayer.connect()
        })
    }
}

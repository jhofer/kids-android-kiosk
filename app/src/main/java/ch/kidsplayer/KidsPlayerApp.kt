package ch.kidsplayer

import android.app.Application
import ch.kidsplayer.config.ConfigRepository
import ch.kidsplayer.data.CoverCache
import ch.kidsplayer.data.SettingsStore
import ch.kidsplayer.player.FakeMusicPlayer
import ch.kidsplayer.player.MusicPlayer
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
    val musicPlayer: MusicPlayer = FakeMusicPlayer()
}

class KidsPlayerApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}

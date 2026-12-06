package ch.kidsplayer

import android.app.Application
import ch.kidsplayer.player.FakeMusicPlayer
import ch.kidsplayer.player.MusicPlayer

/** Manuelle DI: ein Container pro Prozess. */
class AppContainer(val app: Application) {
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

package ch.kidsplayer

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import ch.kidsplayer.player.SpotifyAuth
import ch.kidsplayer.ui.KidsPlayerRoot
import ch.kidsplayer.ui.MainViewModel
import ch.kidsplayer.ui.UiEvent
import ch.kidsplayer.ui.theme.KidsPlayerTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val container get() = (application as KidsPlayerApp).container
    private val vm: MainViewModel by viewModels { MainViewModel.factory(container) }

    private val spotifyAuthLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        vm.onSpotifyAuthResult(SpotifyAuth.parseResult(result.resultCode, result.data))
    }

    private val screenOffReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == Intent.ACTION_SCREEN_OFF) vm.onScreenOff()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ContextCompat.registerReceiver(
            this, screenOffReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF), ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                vm.events.collect { event ->
                    when (event) {
                        UiEvent.StartSpotifyAuth -> startSpotifyAuth()
                    }
                }
            }
        }
        setContent {
            KidsPlayerTheme {
                // Zurück-Taste führt nie aus der App heraus, höchstens zur Übersicht.
                BackHandler { vm.goHome() }
                KidsPlayerRoot(vm)
            }
        }
    }

    override fun onDestroy() {
        unregisterReceiver(screenOffReceiver)
        super.onDestroy()
    }

    private fun startSpotifyAuth() {
        if (BuildConfig.SPOTIFY_CLIENT_ID.isBlank()) {
            vm.onSpotifyAuthUnavailable("SPOTIFY_CLIENT_ID fehlt in local.properties – App neu bauen.")
            return
        }
        try {
            spotifyAuthLauncher.launch(
                SpotifyAuth.createIntent(this, BuildConfig.SPOTIFY_CLIENT_ID, BuildConfig.SPOTIFY_REDIRECT_URI),
            )
        } catch (e: ActivityNotFoundException) {
            vm.onSpotifyAuthUnavailable("Spotify-Login konnte nicht gestartet werden: ${e.message}")
        }
    }
}

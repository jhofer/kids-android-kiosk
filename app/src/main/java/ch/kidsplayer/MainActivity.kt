package ch.kidsplayer

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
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

    private val handler = Handler(Looper.getMainLooper())
    private var authInProgress = false

    private val spotifyAuthLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        authInProgress = false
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
                        UiEvent.StopKiosk -> container.kiosk.stopForMaintenance(this@MainActivity)
                        UiEvent.StartKiosk -> container.kiosk.resume(this@MainActivity)
                        UiEvent.RemoveDeviceOwner -> container.kiosk.removeDeviceOwner(this@MainActivity)
                        UiEvent.OpenBluetoothSettings -> openBluetoothSettings()
                    }
                }
            }
        }
        requestBluetoothPermissionIfNeeded()
        setContent {
            KidsPlayerTheme {
                // Zurück-Taste führt nie aus der App heraus, höchstens zur Übersicht.
                BackHandler { vm.goHome() }
                KidsPlayerRoot(vm)
            }
        }
    }

    /** Android 12+ ohne Device Owner: einmal nach der Bluetooth-Berechtigung fragen. */
    private val btPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { container.bluetooth.start() }

    private fun requestBluetoothPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !container.bluetooth.hasConnectPermission() &&
            !container.kiosk.isDeviceOwner
        ) {
            btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
        }
    }

    private fun openBluetoothSettings() {
        val open = {
            runCatching { startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                .onFailure { vm.showParentMessage("Bluetooth-Einstellungen konnten nicht geöffnet werden.") }
        }
        if (container.kiosk.isLockTaskActive) {
            // Im Kiosk sind fremde Apps gesperrt: kurz verlassen. Zurück in KidsPlayer → onResume
            // startet den Kiosk wieder (kein Wartungsmodus nötig).
            container.kiosk.pauseBriefly(this)
            handler.postDelayed({ open() }, 300)
        } else {
            open()
        }
    }

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(reclaimForeground)
        // Kiosk (Lock-Task) betreten, falls Device Owner und nicht im Wartungsmodus.
        container.kiosk.enterIfPossible(this)
        container.bluetooth.refresh()
    }

    override fun onStop() {
        super.onStop()
        // Im Kiosk darf Spotify (Lock-Task-Paket) zwar starten, aber seine Oberfläche soll nicht
        // vor dem Kind stehen bleiben: KidsPlayer kurz danach wieder nach vorne holen.
        // Nicht bei ausgeschaltetem Bildschirm und nicht während der Spotify-Autorisierung.
        val power = getSystemService(POWER_SERVICE) as PowerManager
        if (container.kiosk.isLockTaskActive && power.isInteractive && !authInProgress && !isFinishing) {
            handler.postDelayed(reclaimForeground, 1_500)
        }
    }

    private val reclaimForeground = Runnable {
        // TODO: Auf echtem Gerät prüfen, ob Spotify beim Verbinden seine UI zeigt und ob das
        //  Zurückholen (Background-Activity-Start als Device Owner) auf allen Android-Versionen klappt.
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
    }

    override fun onDestroy() {
        handler.removeCallbacks(reclaimForeground)
        unregisterReceiver(screenOffReceiver)
        super.onDestroy()
    }

    private fun startSpotifyAuth() {
        val clientId = container.spotifyClientId.get()
        if (clientId.isBlank()) {
            vm.onSpotifyAuthUnavailable("Spotify Client-ID fehlt – zuerst oben eintragen und speichern.")
            return
        }
        try {
            authInProgress = true
            spotifyAuthLauncher.launch(
                SpotifyAuth.createIntent(this, clientId, BuildConfig.SPOTIFY_REDIRECT_URI),
            )
        } catch (e: ActivityNotFoundException) {
            authInProgress = false
            vm.onSpotifyAuthUnavailable("Spotify-Login konnte nicht gestartet werden: ${e.message}")
        }
    }
}

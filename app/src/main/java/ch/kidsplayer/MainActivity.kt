package ch.kidsplayer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import ch.kidsplayer.ui.KidsPlayerRoot
import ch.kidsplayer.ui.MainViewModel
import ch.kidsplayer.ui.theme.KidsPlayerTheme

class MainActivity : ComponentActivity() {

    private val container get() = (application as KidsPlayerApp).container
    private val vm: MainViewModel by viewModels { MainViewModel.factory(container) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KidsPlayerTheme {
                // Zurück-Taste führt nie aus der App heraus, höchstens zur Übersicht.
                BackHandler { vm.goHome() }
                KidsPlayerRoot(vm)
            }
        }
    }
}

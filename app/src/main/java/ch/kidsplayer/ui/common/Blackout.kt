package ch.kidsplayer.ui.common

import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.activity.compose.LocalActivity

/**
 * Schwarzer Bildschirm ohne jede Reaktion (Fokus-Modus). Helligkeit auf Minimum, falls das
 * Ausschalten per Device Owner nicht klappt – dann schaltet das System nach dem Timeout ab.
 * Kleiner roter Punkt oben links (an der Eltern-Ecke): zeigt bei wenig Licht, dass der
 * Bildschirm an und nur schwarz ist.
 */
@Composable
fun Blackout() {
    val activity = LocalActivity.current
    DisposableEffect(activity) {
        val window = activity?.window
        window?.attributes = window?.attributes?.apply { screenBrightness = 0.01f }
        onDispose {
            window?.attributes = window?.attributes?.apply {
                screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
        }
    }
    Box(
        Modifier.fillMaxSize().background(Color.Black)
            .clickable(interactionSource = null, indication = null) {},
    ) {
        Box(
            Modifier.safeDrawingPadding().padding(start = 20.dp, top = 12.dp).size(6.dp)
                .background(Color.Red, CircleShape),
        )
    }
}

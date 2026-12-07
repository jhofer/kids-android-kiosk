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
 * Black screen that ignores all input (focus mode). Brightness at minimum in case turning the
 * screen off via Device Owner fails – the system then switches it off after the timeout.
 * Small red dot in the top-left (at the parent corner): shows in low light that the
 * screen is on and just black.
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

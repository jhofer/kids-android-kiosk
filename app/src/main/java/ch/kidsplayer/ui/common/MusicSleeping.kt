package ch.kidsplayer.ui.common

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ch.kidsplayer.R
import ch.kidsplayer.ui.theme.Lavender

/**
 * Kindgerechte Fehleranzeige: ein grosser, langsam "atmender" Mond – kein Text, keine Fehlermeldung.
 */
@Composable
fun MusicSleeping(modifier: Modifier = Modifier, iconSize: Dp = 180.dp) {
    val transition = rememberInfiniteTransition(label = "sleep")
    val breath by transition.animateFloat(
        initialValue = 0.92f, targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(2600), RepeatMode.Reverse), label = "breath",
    )
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Icon(
            imageVector = Icons.Rounded.Bedtime,
            contentDescription = stringResource(R.string.cd_music_sleeping),
            tint = Lavender,
            modifier = Modifier.size(iconSize).scale(breath).alpha(0.9f),
        )
    }
}

package ch.kidsplayer.ui.night

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.HourglassBottom
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ch.kidsplayer.R
import ch.kidsplayer.ui.theme.NightSky
import ch.kidsplayer.ui.theme.Sun
import kotlin.random.Random

/**
 * Dunkler Schlafbildschirm: Mond + sanft funkelnde Sterne, keine Bedienung. [timeUp]: gesperrt wegen
 * Tageslimit (nicht Nachtsperre) – Sanduhr statt Mond, damit Eltern den Grund erkennen.
 */
@Composable
fun NightScreen(timeUp: Boolean = false) {
    val stars = remember {
        val r = Random(42)
        List(28) { Triple(r.nextFloat(), r.nextFloat(), 1.5f + r.nextFloat() * 2.5f) }
    }
    val twinkle by rememberInfiniteTransition(label = "stars").animateFloat(
        0.25f, 0.7f, infiniteRepeatable(tween(4000), RepeatMode.Reverse), label = "twinkle",
    )
    Box(
        Modifier
            .fillMaxSize()
            .background(NightSky)
            // Alle Taps schlucken, damit nichts an die Kacheln darunter durchgeht.
            .clickable(interactionSource = null, indication = null) {},
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            stars.forEachIndexed { i, (x, y, radius) ->
                val a = if (i % 2 == 0) twinkle else 0.95f - twinkle
                drawCircle(Color.White.copy(alpha = a), radius.dp.toPx(), Offset(x * size.width, y * size.height))
            }
        }
        Icon(
            if (timeUp) Icons.Rounded.HourglassBottom else Icons.Rounded.Bedtime,
            contentDescription = stringResource(if (timeUp) R.string.cd_time_up else R.string.cd_night),
            tint = Sun, modifier = Modifier.size(160.dp).alpha(0.6f),
        )
    }
}

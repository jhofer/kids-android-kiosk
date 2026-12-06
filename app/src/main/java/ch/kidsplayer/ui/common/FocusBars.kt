package ch.kidsplayer.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import ch.kidsplayer.player.FocusProgress

private val ChooseColor = Color(0xFF4A90D9)
private val ZapColor = Color(0xFFE8833A)
private val LimitColor = Color(0xFF8E6BC7)
private val Thickness = 6.dp

/**
 * Schmale Balken am Bildschirmrand, die sich füllen:
 * - links (blau): bis der Bildschirm beim gewählten Lied ausgeht,
 * - rechts (orange): bis die Zapping-Sperre greift,
 * - unten (lila): verbrauchte Hörzeit des Tageslimits.
 * Ohne laufenden Zähler bzw. ohne Limit unsichtbar. Fangen keine Taps ab.
 *
 * Etwas Abstand zum Rand: Beim P30 Pro sind die Seiten gebogen, Balken direkt am Rand sieht man nicht.
 */
@Composable
fun FocusBars(progress: FocusProgress, limit: Float?) {
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
        VerticalBar(progress.choose, ChooseColor, Alignment.CenterStart)
        VerticalBar(progress.zap, ZapColor, Alignment.CenterEnd)
        if (limit != null) {
            val shape = RoundedCornerShape(Thickness / 2)
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth(0.4f).height(Thickness).clip(shape)
                    .background(LimitColor.copy(alpha = 0.25f)),
            ) {
                Box(Modifier.fillMaxWidth(animated(limit)).height(Thickness).background(LimitColor, shape))
            }
        }
    }
}

@Composable
private fun BoxScope.VerticalBar(value: Float?, color: Color, alignment: Alignment) {
    if (value == null) return
    val shown = animated(value)
    val shape = RoundedCornerShape(Thickness / 2)
    Box(
        Modifier.align(alignment).fillMaxHeight(0.4f).width(Thickness).clip(shape)
            .background(color.copy(alpha = 0.25f)),
    ) {
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxHeight(shown).width(Thickness)
                .background(color, shape),
        )
    }
}

/** Die Zähler springen im Sekundentakt – dazwischen gleichmässig weiterlaufen lassen. */
@Composable
private fun animated(value: Float): Float {
    val v by animateFloatAsState(value.coerceIn(0f, 1f), tween(1_000, easing = LinearEasing), label = "bar")
    return v
}

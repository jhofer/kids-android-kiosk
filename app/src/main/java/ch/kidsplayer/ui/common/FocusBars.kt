package ch.kidsplayer.ui.common

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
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

/**
 * Zwei schmale Balken am linken und rechten Bildschirmrand (Fokus-Modus), die sich von unten
 * füllen: links bis der Bildschirm beim gewählten Lied ausgeht, rechts bis die Zapping-Sperre
 * greift. Ohne laufenden Zähler unsichtbar. Fangen keine Taps ab.
 */
@Composable
fun FocusBars(progress: FocusProgress) {
    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        Bar(progress.choose, Color(0xFF6FA8DC), Alignment.CenterStart)
        Bar(progress.zap, Color(0xFFE8833A), Alignment.CenterEnd)
    }
}

@Composable
private fun BoxScope.Bar(value: Float?, color: Color, alignment: Alignment) {
    if (value == null) return
    // Der Zähler springt im Sekundentakt – dazwischen gleichmässig weiterlaufen lassen.
    val shown by animateFloatAsState(value, tween(1_000, easing = LinearEasing), label = "focusBar")
    val shape = RoundedCornerShape(3.dp)
    Box(
        Modifier.align(alignment).fillMaxHeight(0.4f).width(5.dp).clip(shape)
            .background(color.copy(alpha = 0.2f)),
    ) {
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxHeight(shown.coerceIn(0f, 1f)).width(5.dp)
                .background(color, shape),
        )
    }
}

package ch.kidsplayer.ui.common

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Löst erst aus, wenn der Finger [durationMs] lang ununterbrochen liegen bleibt. */
fun Modifier.longHold(durationMs: Long, onTriggered: () -> Unit): Modifier = pointerInput(durationMs) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        var heldLongEnough = true
        withTimeoutOrNull(durationMs) {
            waitForUpOrCancellation()
            heldLongEnough = false
        }
        if (heldLongEnough) {
            onTriggered()
            waitForUpOrCancellation()
        }
    }
}

/**
 * Unsichtbare Fläche oben links. 3 Sekunden drücken öffnet den Elternbereich.
 * Muss als letztes Kind in einer Box liegen, damit sie über dem Inhalt liegt.
 */
@Composable
fun HiddenParentCorner(onUnlockRequest: () -> Unit, size: Dp = 80.dp, holdMs: Long = 3_000) {
    val callback by rememberUpdatedState(onUnlockRequest)
    Box(Modifier.size(size).longHold(holdMs) { callback() })
}

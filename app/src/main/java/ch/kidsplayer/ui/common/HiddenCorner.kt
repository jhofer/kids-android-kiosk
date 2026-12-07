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

/** Triggers only once the finger has stayed down uninterrupted for [durationMs]. */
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
 * Invisible area in the top-left corner. Pressing it for 3 seconds opens the parent area.
 * Must be the last child in a Box so that it sits above the content.
 */
@Composable
fun HiddenParentCorner(onUnlockRequest: () -> Unit, size: Dp = 64.dp, holdMs: Long = 3_000) {
    val callback by rememberUpdatedState(onUnlockRequest)
    Box(Modifier.size(size).longHold(holdMs) { callback() })
}

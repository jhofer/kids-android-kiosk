package ch.kidsplayer.ui.common

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Lässt höchstens einen Klick pro [intervalMs] durch – schützt vor wildem Mehrfachtippen.
 * Die Zeitquelle ist injizierbar, damit die Logik ohne Android testbar ist.
 */
class ClickThrottle(
    private val intervalMs: Long = 700,
    private val clock: () -> Long = { SystemClock.elapsedRealtime() },
) {
    private var last = Long.MIN_VALUE / 2

    fun tryAcquire(): Boolean {
        val now = clock()
        if (now - last < intervalMs) return false
        last = now
        return true
    }
}

/** Ein gemeinsamer Throttle pro Bildschirm: verhindert auch schnelles Abwechseln zwischen Buttons. */
@Composable
fun rememberClickThrottle(intervalMs: Long = 700): ClickThrottle = remember { ClickThrottle(intervalMs) }

fun ClickThrottle.guard(action: () -> Unit): () -> Unit = { if (tryAcquire()) action() }

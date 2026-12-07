package ch.kidsplayer.ui.common

import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * Lets at most one click per [intervalMs] through – protects against wild repeated tapping.
 * The time source is injectable so the logic can be tested without Android.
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

/** One shared throttle per screen: also prevents rapid switching between buttons. */
@Composable
fun rememberClickThrottle(intervalMs: Long = 700): ClickThrottle = remember { ClickThrottle(intervalMs) }

fun ClickThrottle.guard(action: () -> Unit): () -> Unit = { if (tryAcquire()) action() }

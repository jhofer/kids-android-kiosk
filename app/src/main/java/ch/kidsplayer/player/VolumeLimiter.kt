package ch.kidsplayer.player

import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings

/** Pure calculation logic of the volume limit (no Android, testable). */
object VolumeLimit {
    /** Highest allowed volume index for [percent] % of [maxIndex]. */
    fun allowedMaxIndex(maxIndex: Int, percent: Int): Int {
        if (maxIndex <= 0) return 0
        val p = percent.coerceIn(0, 100)
        if (p == 0) return 0
        // Round down, but at least step 1 – otherwise e.g. 5 % with 15 steps would be muted.
        return (maxIndex * p / 100).coerceIn(1, maxIndex)
    }

    /** New index if [current] is too loud; otherwise null (nothing to do). */
    fun clampOrNull(current: Int, maxIndex: Int, percent: Int): Int? {
        val allowed = allowedMaxIndex(maxIndex, percent)
        return if (current > allowed) allowed else null
    }
}

/**
 * Enforces the maximum volume (STREAM_MUSIC) via AudioManager:
 * observes volume changes (hardware keys, Spotify) and immediately turns it back down.
 */
class VolumeEnforcer(context: Context) {
    private val appContext = context.applicationContext
    private val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val handler = Handler(Looper.getMainLooper())

    @Volatile
    var maxPercent: Int = 100
        set(value) {
            field = value.coerceIn(0, 100)
            enforce()
        }

    private val observer = object : ContentObserver(handler) {
        override fun onChange(selfChange: Boolean) = enforce()
    }

    fun start() {
        appContext.contentResolver.registerContentObserver(Settings.System.CONTENT_URI, true, observer)
        enforce()
    }

    fun stop() {
        appContext.contentResolver.unregisterContentObserver(observer)
    }

    fun enforce() {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val current = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
        VolumeLimit.clampOrNull(current, max, maxPercent)?.let {
            runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, it, 0) }
        }
    }
}

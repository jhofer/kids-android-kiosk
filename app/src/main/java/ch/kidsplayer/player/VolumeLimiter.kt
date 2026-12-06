package ch.kidsplayer.player

import android.content.Context
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings

/** Reine Rechenlogik der Lautstärkebegrenzung (ohne Android, testbar). */
object VolumeLimit {
    /** Höchster erlaubter Lautstärke-Index für [percent] % von [maxIndex]. */
    fun allowedMaxIndex(maxIndex: Int, percent: Int): Int {
        if (maxIndex <= 0) return 0
        val p = percent.coerceIn(0, 100)
        if (p == 0) return 0
        // Abrunden, aber mindestens Stufe 1 – sonst wäre z. B. 5 % bei 15 Stufen stumm.
        return (maxIndex * p / 100).coerceIn(1, maxIndex)
    }

    /** Neuer Index, falls [current] zu laut ist; sonst null (nichts zu tun). */
    fun clampOrNull(current: Int, maxIndex: Int, percent: Int): Int? {
        val allowed = allowedMaxIndex(maxIndex, percent)
        return if (current > allowed) allowed else null
    }
}

/**
 * Setzt die maximale Lautstärke (STREAM_MUSIC) per AudioManager durch:
 * beobachtet Lautstärkeänderungen (Hardware-Tasten, Spotify) und regelt sofort zurück.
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

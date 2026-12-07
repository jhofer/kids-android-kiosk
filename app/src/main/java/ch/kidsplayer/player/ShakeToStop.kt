package ch.kidsplayer.player

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.math.sqrt

/**
 * Detects shaking: [peaks] strong spikes (≥ [thresholdG] g) within [windowMs].
 * Single bumps (phone falls down, is put down) are not enough. Testable without Android.
 */
class ShakeDetector(
    private val thresholdG: Float = 2.5f,
    private val peaks: Int = 3,
    private val windowMs: Long = 1_500,
    /** A spike spans several samples – the next one only counts after this gap. */
    private val minGapMs: Long = 120,
    /** After a detected shake, report nothing for this long. */
    private val cooldownMs: Long = 2_000,
) {
    private val times = ArrayDeque<Long>()
    private var lastShake = Long.MIN_VALUE / 2

    /** Acceleration in m/s² (incl. gravity). `true` = shaken. */
    fun onSample(now: Long, x: Float, y: Float, z: Float): Boolean {
        val g = sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH
        if (g < thresholdG || now - lastShake < cooldownMs) return false
        if (times.isNotEmpty() && now - times.last() < minGapMs) return false
        times.addLast(now)
        while (times.isNotEmpty() && now - times.first() > windowMs) times.removeFirst()
        if (times.size < peaks) return false
        times.clear()
        lastShake = now
        return true
    }
}

/**
 * Shake the phone → music stops. The sensor only runs while music is playing and the feature is
 * enabled in the parent area (battery).
 *
 * TODO(device): Android 9+ delivers no accelerometer data to background apps. Check whether shaking
 *  still gets through with the screen off (focus mode) – otherwise use a foreground service.
 */
class ShakeToStop(
    context: Context,
    private val scope: CoroutineScope,
    private val player: MusicPlayer,
    private val enabled: Flow<Boolean>,
) : SensorEventListener {
    private val sensors = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accel: Sensor? = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val detector = ShakeDetector()
    private var registered = false

    fun start() {
        if (accel == null) return
        scope.launch {
            val playing = player.state.map { it.kidsPlaying }
            combine(enabled, playing) { on, p -> on && p }.distinctUntilChanged().collect { listen(it) }
        }
    }

    private fun listen(on: Boolean) {
        if (on == registered) return
        registered = on
        if (on) sensors.registerListener(this, accel, SensorManager.SENSOR_DELAY_GAME) else sensors.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val v = event.values
        if (detector.onSample(SystemClock.elapsedRealtime(), v[0], v[1], v[2])) {
            Log.i("ShakeToStop", "Shaken – music stops")
            player.pause()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
}

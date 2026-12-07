package ch.kidsplayer.player

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothClass
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AudioDeviceKind { HEADPHONES, SPEAKER, OTHER }

data class BtAudioDevice(
    val address: String,
    val name: String,
    val kind: AudioDeviceKind,
    val connected: Boolean,
)

data class BtState(
    /** Device has Bluetooth. */
    val available: Boolean = false,
    val enabled: Boolean = false,
    /** Android 12+: BLUETOOTH_CONNECT is missing (Device Owner grants it automatically). */
    val permissionMissing: Boolean = false,
    /** Paired audio devices (headphones, speakers). */
    val devices: List<BtAudioDevice> = emptyList(),
    /** Address of the device currently being connected. */
    val connecting: String? = null,
) {
    val connectedDevice: BtAudioDevice? get() = devices.firstOrNull { it.connected }
}

/** Maps the Bluetooth device class to an icon (pure function, testable). */
fun audioKindFor(majorClass: Int?, deviceClass: Int?, hasAudioSink: Boolean = false): AudioDeviceKind? {
    if (majorClass == null) return AudioDeviceKind.OTHER // class unknown → offer it anyway
    if (majorClass != BluetoothClass.Device.Major.AUDIO_VIDEO) {
        // Some headphones (e.g. paired via BLE) report no audio class but do offer A2DP.
        return if (hasAudioSink) AudioDeviceKind.OTHER else null
    }
    return when (deviceClass) {
        BluetoothClass.Device.AUDIO_VIDEO_HEADPHONES,
        BluetoothClass.Device.AUDIO_VIDEO_WEARABLE_HEADSET,
        BluetoothClass.Device.AUDIO_VIDEO_HANDSFREE,
        -> AudioDeviceKind.HEADPHONES
        BluetoothClass.Device.AUDIO_VIDEO_LOUDSPEAKER,
        BluetoothClass.Device.AUDIO_VIDEO_HIFI_AUDIO,
        BluetoothClass.Device.AUDIO_VIDEO_PORTABLE_AUDIO,
        BluetoothClass.Device.AUDIO_VIDEO_CAR_AUDIO,
        -> AudioDeviceKind.SPEAKER
        else -> AudioDeviceKind.OTHER
    }
}

/**
 * Connects music output to already paired Bluetooth devices (A2DP) – for the kids, without a PIN.
 * Pairing new devices remains up to the parents (system settings).
 *
 * Android offers apps no public "connect this A2DP device" API; the hidden method
 * BluetoothA2dp.connect() is used via reflection. On Android 10 (P30 Pro) it is allowed,
 * from Android 11+ it is increasingly blocked – then connect() fails (see [connectSupported]).
 */
@SuppressLint("MissingPermission") // checked via hasConnectPermission()
class BluetoothAudio(private val context: Context, private val scope: CoroutineScope) {

    private val adapter: BluetoothAdapter? =
        context.getSystemService(BluetoothManager::class.java)?.adapter
    private var a2dp: BluetoothA2dp? = null
    private var pendingAddress: String? = null
    private var timeoutJob: Job? = null

    private val _state = MutableStateFlow(BtState(available = adapter != null))
    val state: StateFlow<BtState> = _state.asStateFlow()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            when (intent.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    if (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1) == BluetoothAdapter.STATE_ON) {
                        ensureProxy()
                        pendingAddress?.let { addr -> scope.launch { delay(500); connectNow(addr) } }
                    }
                }
                BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED -> {
                    val s = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)
                    if (s == BluetoothProfile.STATE_CONNECTED || s == BluetoothProfile.STATE_DISCONNECTED) {
                        @Suppress("DEPRECATION")
                        val dev = intent.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                        if (s == BluetoothProfile.STATE_CONNECTED && dev?.address == _state.value.connecting) {
                            finishConnecting()
                        }
                    }
                }
            }
            refresh()
        }
    }

    fun start() {
        if (adapter == null) return
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        ensureProxy()
        refresh()
    }

    fun hasConnectPermission(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED

    private fun ensureProxy() {
        val a = adapter ?: return
        if (a2dp != null || !hasConnectPermission() || !a.isEnabled) return
        a.getProfileProxy(context, object : BluetoothProfile.ServiceListener {
            override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
                a2dp = proxy as BluetoothA2dp
                refresh()
                pendingAddress?.let { connectNow(it) }
            }

            override fun onServiceDisconnected(profile: Int) {
                a2dp = null
                refresh()
            }
        }, BluetoothProfile.A2DP)
    }

    fun refresh() {
        val a = adapter ?: return
        if (!hasConnectPermission()) {
            _state.update { it.copy(enabled = a.isEnabled, permissionMissing = true, devices = emptyList()) }
            return
        }
        val connected = runCatching { a2dp?.connectedDevices.orEmpty().map { it.address }.toSet() }.getOrDefault(emptySet())
        val devices = runCatching { a.bondedDevices.orEmpty() }.getOrDefault(emptySet()).mapNotNull { d ->
            val cls = d.bluetoothClass
            val sink = runCatching { d.uuids.orEmpty().any { it.uuid == A2DP_SINK } }.getOrDefault(false)
            val kind = audioKindFor(cls?.majorDeviceClass, cls?.deviceClass, sink) ?: return@mapNotNull null
            Log.d(TAG, "Paired: ${d.name} class=${cls?.deviceClass?.let(Integer::toHexString)} sink=$sink → $kind")
            BtAudioDevice(d.address, d.name ?: d.address, kind, d.address in connected)
        }.sortedBy { it.name.lowercase() }
        _state.update { it.copy(enabled = a.isEnabled, permissionMissing = false, devices = devices) }
    }

    /** Connects to a paired device; turns Bluetooth on if needed. */
    fun connect(address: String) {
        val a = adapter ?: return
        if (!hasConnectPermission()) return
        pendingAddress = address
        _state.update { it.copy(connecting = address) }
        timeoutJob?.cancel()
        timeoutJob = scope.launch {
            delay(CONNECT_TIMEOUT_MS)
            Log.w(TAG, "Connecting to $address: timed out")
            finishConnecting()
        }
        if (!a.isEnabled) {
            // Allowed for all apps up to Android 12, afterwards only for Device Owner.
            @Suppress("DEPRECATION")
            if (!a.enable()) {
                Log.w(TAG, "Bluetooth could not be turned on")
                finishConnecting()
            }
            return // continues in ACTION_STATE_CHANGED → STATE_ON
        }
        if (a2dp == null) ensureProxy() else connectNow(address)
    }

    /** Back to the phone speaker: disconnect all A2DP connections. */
    fun disconnectAll() {
        val p = a2dp ?: return
        pendingAddress = null
        finishConnecting()
        runCatching { p.connectedDevices }.getOrDefault(emptyList()).forEach { invoke(p, "disconnect", it) }
    }

    private fun connectNow(address: String) {
        val p = a2dp ?: return
        val a = adapter ?: return
        pendingAddress = null
        val device = runCatching { a.getRemoteDevice(address) }.getOrNull() ?: return finishConnecting()
        // Only one music output at a time: disconnect the others first.
        runCatching { p.connectedDevices }.getOrDefault(emptyList())
            .filter { it.address != address }
            .forEach { invoke(p, "disconnect", it) }
        if (device.address in runCatching { p.connectedDevices.map { it.address } }.getOrDefault(emptyList())) {
            finishConnecting()
            return
        }
        if (!invoke(p, "connect", device)) finishConnecting()
    }

    private fun finishConnecting() {
        timeoutJob?.cancel()
        timeoutJob = null
        _state.update { it.copy(connecting = null) }
        refresh()
    }

    private fun invoke(proxy: BluetoothA2dp, method: String, device: BluetoothDevice): Boolean = try {
        val m = BluetoothA2dp::class.java.getMethod(method, BluetoothDevice::class.java)
        (m.invoke(proxy, device) as? Boolean) ?: true
    } catch (e: ReflectiveOperationException) {
        // TODO(device): Possibly blocked from Android 11+ – then only pairing/connecting via settings remains.
        Log.w(TAG, "BluetoothA2dp.$method not available", e)
        false
    } catch (e: SecurityException) {
        Log.w(TAG, "BluetoothA2dp.$method denied", e)
        false
    }

    private companion object {
        const val TAG = "BluetoothAudio"
        const val CONNECT_TIMEOUT_MS = 15_000L
        val A2DP_SINK: java.util.UUID = java.util.UUID.fromString("0000110B-0000-1000-8000-00805F9B34FB")
    }
}

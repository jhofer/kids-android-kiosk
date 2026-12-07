package ch.kidsplayer.kiosk

import android.app.Activity
import android.app.ActivityManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.UserManager
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Kiosk mode via Device Owner rights:
 * - only KidsPlayer and Spotify may run in lock task
 * - no notifications, no Home/Overview button, status bar and keyguard off
 * - KidsPlayer is pinned as the home screen (HOME)
 *
 * Without Device Owner the app runs normally; the parent area then shows a notice.
 */
class KioskManager(context: Context, private val homeActivity: Class<out Activity>) {

    private val appContext = context.applicationContext
    private val dpm = appContext.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val admin: ComponentName = AdminReceiver.component(appContext)
    private val pkg: String = appContext.packageName

    /** Paused from the parent area (maintenance). Lasts until the next app/device restart. */
    @Volatile
    var maintenance: Boolean = false
        private set

    private val _status = MutableStateFlow(KioskStatus())
    val status: StateFlow<KioskStatus> = _status.asStateFlow()

    val isDeviceOwner: Boolean get() = dpm.isDeviceOwnerApp(pkg)

    val isLockTaskActive: Boolean get() = am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE

    fun refreshStatus() {
        _status.value = KioskStatus(
            isDeviceOwner = isDeviceOwner,
            lockTaskActive = isLockTaskActive,
            isDefaultLauncher = isDefaultLauncher(),
        )
    }

    /** Applies all Device Owner policies. Idempotent; a no-op without Device Owner. */
    fun applyPolicies() {
        if (!isDeviceOwner) return
        runCatching {
            dpm.setLockTaskPackages(admin, arrayOf(pkg, SPOTIFY_PACKAGE))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                // NONE = no Home, no Overview, no notifications, no system info,
                // no power menu (switching off only via long press → restart).
                dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_NONE)
            }
            dpm.setStatusBarDisabled(admin, true)
            // Only works if no screen lock (PIN/pattern) is set up.
            dpm.setKeyguardDisabled(admin, true)
            // Safe mode would bypass the kiosk.
            dpm.addUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)
            setAsPersistentHome()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // The kids' Bluetooth button: grant the permission without prompting.
                dpm.setPermissionGrantState(
                    admin, pkg, android.Manifest.permission.BLUETOOTH_CONNECT,
                    DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED,
                )
            }
        }.onFailure { Log.e(TAG, "Could not apply kiosk policies", it) }
        refreshStatus()
    }

    /** Call on start/resume of the activity. */
    fun enterIfPossible(activity: Activity) {
        if (!isDeviceOwner) {
            refreshStatus()
            return
        }
        if (!maintenance) {
            applyPolicies()
            if (dpm.isLockTaskPermitted(pkg) && !isLockTaskActive) {
                runCatching { activity.startLockTask() }.onFailure { Log.e(TAG, "startLockTask failed", it) }
            }
        }
        refreshStatus()
    }

    /** Stops the kiosk for maintenance: lock task off, status bar back on. */
    fun stopForMaintenance(activity: Activity) {
        maintenance = true
        runCatching { activity.stopLockTask() }
        if (isDeviceOwner) runCatching { dpm.setStatusBarDisabled(admin, false) }
        refreshStatus()
    }

    /**
     * Leaves lock task only briefly (e.g. for the Bluetooth settings), without maintenance mode:
     * on the next onResume of KidsPlayer the kiosk is active again automatically.
     */
    fun pauseBriefly(activity: Activity) {
        runCatching { activity.stopLockTask() }.onFailure { Log.w(TAG, "stopLockTask failed", it) }
        refreshStatus()
    }

    /** Turns the screen off immediately (like the power button). Without a screen lock no code is required. */
    fun lockScreenNow(): Boolean = runCatching { dpm.lockNow(); true }
        .onFailure { Log.w(TAG, "lockNow not allowed", it) }
        .getOrDefault(false)

    /**
     * Sets the screen timeout (Device Owner, Android 9+, no extra policy). Fallback when
     * [lockScreenNow] is not allowed (force-lock missing because Device Owner was set before the update).
     */
    fun setScreenOffTimeout(ms: Int): Boolean {
        if (!isDeviceOwner || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return runCatching {
            dpm.setSystemSetting(admin, android.provider.Settings.System.SCREEN_OFF_TIMEOUT, ms.toString())
            true
        }.onFailure { Log.w(TAG, "Screen timeout not set", it) }.getOrDefault(false)
    }

    /** „Beim Laden aktiv lassen“ ("Stay awake", developer option) – otherwise keeps the screen on when plugged in. */
    fun setStayOnWhilePluggedIn(value: Int): Boolean {
        if (!isDeviceOwner) return false
        return runCatching {
            dpm.setGlobalSetting(admin, android.provider.Settings.Global.STAY_ON_WHILE_PLUGGED_IN, value.toString())
            true
        }.onFailure { Log.w(TAG, "stay_on_while_plugged_in not set", it) }.getOrDefault(false)
    }

    fun stayOnWhilePluggedIn(): Int = runCatching {
        android.provider.Settings.Global.getInt(appContext.contentResolver, android.provider.Settings.Global.STAY_ON_WHILE_PLUGGED_IN)
    }.getOrDefault(0)

    fun screenOffTimeout(): Int = runCatching {
        android.provider.Settings.System.getInt(appContext.contentResolver, android.provider.Settings.System.SCREEN_OFF_TIMEOUT)
    }.getOrDefault(30_000)

    fun resume(activity: Activity) {
        maintenance = false
        enterIfPossible(activity)
    }

    /**
     * Emergency exit: revoke all policies and give up Device Owner status.
     * Afterwards KidsPlayer is a normal app and can be uninstalled.
     */
    fun removeDeviceOwner(activity: Activity) {
        if (!isDeviceOwner) return
        stopForMaintenance(activity)
        runCatching {
            dpm.setLockTaskPackages(admin, emptyArray())
            dpm.setKeyguardDisabled(admin, false)
            dpm.clearUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)
            dpm.clearPackagePersistentPreferredActivities(admin, pkg)
            @Suppress("DEPRECATION")
            dpm.clearDeviceOwnerApp(pkg)
        }.onFailure { Log.e(TAG, "Could not remove Device Owner", it) }
        refreshStatus()
    }

    private fun setAsPersistentHome() {
        val filter = IntentFilter(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addCategory(Intent.CATEGORY_DEFAULT)
        }
        dpm.addPersistentPreferredActivity(admin, filter, ComponentName(appContext, homeActivity))
    }

    private fun isDefaultLauncher(): Boolean {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val info = appContext.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return info?.activityInfo?.packageName == pkg
    }

    companion object {
        const val SPOTIFY_PACKAGE = "com.spotify.music"
        private const val TAG = "KioskManager"
    }
}

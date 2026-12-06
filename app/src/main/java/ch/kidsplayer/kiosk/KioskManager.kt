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
 * Kiosk-Modus über Device-Owner-Rechte:
 * - nur KidsPlayer und Spotify dürfen im Lock-Task laufen
 * - keine Benachrichtigungen, kein Home/Übersicht-Button, Statusleiste und Keyguard aus
 * - KidsPlayer ist fest als Startbildschirm (HOME) gesetzt
 *
 * Ohne Device-Owner läuft die App normal; der Elternbereich zeigt dann einen Hinweis.
 */
class KioskManager(context: Context, private val homeActivity: Class<out Activity>) {

    private val appContext = context.applicationContext
    private val dpm = appContext.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private val am = appContext.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val admin: ComponentName = AdminReceiver.component(appContext)
    private val pkg: String = appContext.packageName

    /** Vom Elternbereich pausiert (Wartung). Gilt bis zum nächsten Neustart der App/des Geräts. */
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

    /** Setzt alle Device-Owner-Richtlinien. Idempotent; ohne Device-Owner ein No-op. */
    fun applyPolicies() {
        if (!isDeviceOwner) return
        runCatching {
            dpm.setLockTaskPackages(admin, arrayOf(pkg, SPOTIFY_PACKAGE))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                // NONE = kein Home, keine Übersicht, keine Benachrichtigungen, keine Systeminfos,
                // kein Power-Menü (Ausschalten nur über langes Drücken → Neustart).
                dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_NONE)
            }
            dpm.setStatusBarDisabled(admin, true)
            // Funktioniert nur, wenn keine Displaysperre (PIN/Muster) eingerichtet ist.
            dpm.setKeyguardDisabled(admin, true)
            // Abgesicherter Modus würde den Kiosk umgehen.
            dpm.addUserRestriction(admin, UserManager.DISALLOW_SAFE_BOOT)
            setAsPersistentHome()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                // Bluetooth-Knopf der Kinder: Berechtigung ohne Rückfrage erteilen.
                dpm.setPermissionGrantState(
                    admin, pkg, android.Manifest.permission.BLUETOOTH_CONNECT,
                    DevicePolicyManager.PERMISSION_GRANT_STATE_GRANTED,
                )
            }
        }.onFailure { Log.e(TAG, "Kiosk-Richtlinien konnten nicht gesetzt werden", it) }
        refreshStatus()
    }

    /** Beim Start/Resume der Activity aufrufen. */
    fun enterIfPossible(activity: Activity) {
        if (!isDeviceOwner) {
            refreshStatus()
            return
        }
        if (!maintenance) {
            applyPolicies()
            if (dpm.isLockTaskPermitted(pkg) && !isLockTaskActive) {
                runCatching { activity.startLockTask() }.onFailure { Log.e(TAG, "startLockTask fehlgeschlagen", it) }
            }
        }
        refreshStatus()
    }

    /** Kiosk für Wartung beenden: Lock-Task aus, Statusleiste wieder an. */
    fun stopForMaintenance(activity: Activity) {
        maintenance = true
        runCatching { activity.stopLockTask() }
        if (isDeviceOwner) runCatching { dpm.setStatusBarDisabled(admin, false) }
        refreshStatus()
    }

    /**
     * Lock-Task nur kurz verlassen (z. B. für die Bluetooth-Einstellungen), ohne Wartungsmodus:
     * beim nächsten onResume von KidsPlayer ist der Kiosk automatisch wieder aktiv.
     */
    fun pauseBriefly(activity: Activity) {
        runCatching { activity.stopLockTask() }.onFailure { Log.w(TAG, "stopLockTask fehlgeschlagen", it) }
        refreshStatus()
    }

    /** Bildschirm sofort ausschalten (wie Ein/Aus-Taste). Ohne Displaysperre geht kein Code verloren. */
    fun lockScreenNow(): Boolean = runCatching { dpm.lockNow(); true }
        .onFailure { Log.w(TAG, "lockNow nicht erlaubt", it) }
        .getOrDefault(false)

    /**
     * Bildschirm-Timeout setzen (Device Owner, ab Android 9, ohne extra Policy). Ausweg, wenn
     * [lockScreenNow] nicht erlaubt ist (force-lock fehlt, weil Device Owner vor dem Update gesetzt wurde).
     */
    fun setScreenOffTimeout(ms: Int): Boolean {
        if (!isDeviceOwner || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return runCatching {
            dpm.setSystemSetting(admin, android.provider.Settings.System.SCREEN_OFF_TIMEOUT, ms.toString())
            true
        }.onFailure { Log.w(TAG, "Bildschirm-Timeout nicht gesetzt", it) }.getOrDefault(false)
    }

    /** „Beim Laden aktiv lassen“ (Entwickleroption) – hält den Bildschirm sonst am Kabel wach. */
    fun setStayOnWhilePluggedIn(value: Int): Boolean {
        if (!isDeviceOwner) return false
        return runCatching {
            dpm.setGlobalSetting(admin, android.provider.Settings.Global.STAY_ON_WHILE_PLUGGED_IN, value.toString())
            true
        }.onFailure { Log.w(TAG, "stay_on_while_plugged_in nicht gesetzt", it) }.getOrDefault(false)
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
     * Notausgang: alle Richtlinien zurücknehmen und Device-Owner-Status abgeben.
     * Danach ist KidsPlayer eine normale App und kann deinstalliert werden.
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
        }.onFailure { Log.e(TAG, "Device Owner konnte nicht entfernt werden", it) }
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

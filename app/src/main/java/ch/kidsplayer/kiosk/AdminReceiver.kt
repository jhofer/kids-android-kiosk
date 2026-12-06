package ch.kidsplayer.kiosk

import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Device-Admin-Empfänger. Wird per
 *   adb shell dpm set-device-owner ch.kidsplayer/.kiosk.AdminReceiver
 * zum Device Owner gemacht – erst dann sind Lock-Task (Kiosk) und Statusleisten-Sperre möglich.
 */
class AdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        Log.i(TAG, "Device Admin aktiviert")
    }

    override fun onDisabled(context: Context, intent: Intent) {
        Log.i(TAG, "Device Admin deaktiviert")
    }

    override fun onLockTaskModeEntering(context: Context, intent: Intent, pkg: String) {
        Log.i(TAG, "Lock-Task aktiv ($pkg)")
    }

    override fun onLockTaskModeExiting(context: Context, intent: Intent) {
        Log.i(TAG, "Lock-Task beendet")
    }

    companion object {
        private const val TAG = "AdminReceiver"
        fun component(context: Context) = ComponentName(context.applicationContext, AdminReceiver::class.java)
    }
}

package ch.kidsplayer.kiosk

import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Device admin receiver. Made Device Owner via
 *   adb shell dpm set-device-owner ch.kidsplayer/.kiosk.AdminReceiver
 * – only then are lock task (kiosk) and status bar blocking possible.
 */
class AdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        Log.i(TAG, "Device admin enabled")
    }

    override fun onDisabled(context: Context, intent: Intent) {
        Log.i(TAG, "Device admin disabled")
    }

    override fun onLockTaskModeEntering(context: Context, intent: Intent, pkg: String) {
        Log.i(TAG, "Lock task active ($pkg)")
    }

    override fun onLockTaskModeExiting(context: Context, intent: Intent) {
        Log.i(TAG, "Lock task ended")
    }

    companion object {
        private const val TAG = "AdminReceiver"
        fun component(context: Context) = ComponentName(context.applicationContext, AdminReceiver::class.java)
    }
}

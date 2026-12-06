package ch.kidsplayer.kiosk

import android.app.admin.DevicePolicyManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import ch.kidsplayer.MainActivity

/**
 * Nach einem Update (`adb install -r`) beendet Android die App, und vorne stünde der System-Launcher.
 * Als Device Owner darf KidsPlayer sich aus dem Hintergrund wieder starten → Kiosk ist sofort zurück.
 */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
        if (dpm?.isDeviceOwnerApp(context.packageName) != true) return
        runCatching {
            context.startActivity(
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }.onFailure { Log.w("UpdateReceiver", "Neustart nach Update fehlgeschlagen", it) }
    }
}

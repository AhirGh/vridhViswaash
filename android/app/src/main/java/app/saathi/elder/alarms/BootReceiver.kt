package app.saathi.elder.alarms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Alarms are cleared by a reboot or an app update; this puts them back. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            Alarms.rearm(context)
        }
    }
}

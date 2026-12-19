package app.saathi.elder.alarms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** The Taken and Later buttons on the alarm notification. They work with the screen locked and the app closed. */
class RingActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val info = RingInfo.from(intent) ?: return
        when (intent.action) {
            ACTION_TAKEN -> RingActions.taken(context, info)
            ACTION_LATER -> if (!RingActions.later(context, info)) return
            else -> return
        }
        // Finish the send before the system may stop this process; whatever cannot be sent stays queued.
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try { RingActions.send(context) } finally { pending.finish() }
        }
    }

    companion object {
        const val ACTION_TAKEN = "app.saathi.elder.RING_TAKEN"
        const val ACTION_LATER = "app.saathi.elder.RING_LATER"
    }
}

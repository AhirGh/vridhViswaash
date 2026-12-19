package app.saathi.elder.alarms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Fires at medicine time, and again for each reminder. Starts the loud alarm notification, which opens the big ringing screen,
 * and sets the next reminder in case nobody answers. See RingPolicy for the rules.
 */
class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val info = RingInfo.from(intent) ?: return
        fire(context.applicationContext, info)
    }

    companion object {
        /** One ring for one dose. Nothing happens if the dose is already taken or has rung too many times. */
        fun fire(context: Context, info: RingInfo) {
            val ledger = RingLedger(context)
            val key = ledger.key(info.date, info.time)
            if (!RingPolicy.shouldRing(ledger.isTaken(key), ledger.rings(key))) return
            ledger.addRing(key)
            RingNotifier.showLoud(context, info)
            RingPolicy.gapAfter(info.level)?.let { RingScheduler.schedule(context, info.copy(level = info.level + 1), it) }
            RingActions.sendInBackground(context) // a good moment to send answers that were waiting for the network
        }
    }
}

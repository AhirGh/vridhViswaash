package app.saathi.elder.alarms

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.saathi.elder.MainActivity

/**
 * The "ring again" alarms: the next reminder when nobody answered, and the 10-minute "Later".
 * One per dose time. Their request numbers (9000 and up) never meet the 7-day schedule's (4000 and up).
 */
object RingScheduler {
    private const val REQUEST_BASE = 9000

    fun schedule(context: Context, info: RingInfo, minutes: Int) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val show = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val at = System.currentTimeMillis() + minutes * 60_000L
        manager.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pending(context, info, PendingIntent.FLAG_UPDATE_CURRENT)!!)
    }

    /** Stops the next reminder for this dose time. Safe to call when there is none. */
    fun cancel(context: Context, time: String) {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = pending(context, RingInfo(time, emptyList(), emptyList()), PendingIntent.FLAG_NO_CREATE) ?: return
        manager.cancel(pi)
        pi.cancel()
    }

    private fun pending(context: Context, info: RingInfo, flag: Int): PendingIntent? =
        PendingIntent.getBroadcast(
            context, REQUEST_BASE + RingPolicy.minuteOfDay(info.time),
            info.putInto(Intent(context, AlarmReceiver::class.java)), PendingIntent.FLAG_IMMUTABLE or flag,
        )
}

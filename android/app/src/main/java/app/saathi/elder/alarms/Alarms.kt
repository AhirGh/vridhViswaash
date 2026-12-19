package app.saathi.elder.alarms

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import app.saathi.elder.MainActivity
import app.saathi.elder.data.MedicineToday
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import org.json.JSONArray
import org.json.JSONObject

/**
 * Medicine alarms that ring with the app closed.
 * Uses AlarmManager.setAlarmClock: it fires on time even in Doze and needs no exact-alarm permission.
 * The schedule is saved so BootReceiver can re-arm it after a reboot or app update.
 */
object Alarms {
    const val CHANNEL_ID = "medicines"
    private const val DAYS_AHEAD = 7
    private const val REQUEST_BASE = 4000
    private const val PREFS = "saathi_alarms"
    private const val KEY = "schedule"
    private val IST = ZoneId.of("Asia/Kolkata")

    data class Slot(val time: String, val names: List<String>)

    fun slotsFor(meds: List<MedicineToday>): List<Slot> =
        meds.flatMap { m -> m.times.map { it to m.name } }
            .groupBy({ it.first }, { it.second })
            .map { (time, names) -> Slot(time, names) }
            .sortedBy { it.time }

    /** Alarm instants (epoch millis) for the next [DAYS_AHEAD] days, in India time, after [now]. */
    fun upcoming(slots: List<Slot>, now: ZonedDateTime = ZonedDateTime.now(IST)): List<Pair<Long, Slot>> {
        val today: LocalDate = now.withZoneSameInstant(IST).toLocalDate()
        val out = mutableListOf<Pair<Long, Slot>>()
        for (day in 0 until DAYS_AHEAD) {
            for (slot in slots) {
                val at = ZonedDateTime.of(today.plusDays(day.toLong()), LocalTime.parse(slot.time), IST)
                if (at.isAfter(now)) out += at.toInstant().toEpochMilli() to slot
            }
        }
        return out
    }

    fun schedule(context: Context, meds: List<MedicineToday>) {
        val slots = slotsFor(meds)
        save(context, slots)
        arm(context, slots)
    }

    /** Called at boot and after an app update. */
    fun rearm(context: Context) = arm(context, load(context))

    private fun arm(context: Context, slots: List<Slot>) {
        ensureChannel(context)
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        cancelAll(context, manager)
        val show = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        upcoming(slots).forEachIndexed { i, (millis, slot) ->
            val intent = Intent(context, AlarmReceiver::class.java).apply {
                putExtra(AlarmReceiver.EXTRA_TIME, slot.time)
                putExtra(AlarmReceiver.EXTRA_NAMES, slot.names.joinToString(", "))
            }
            val pi = PendingIntent.getBroadcast(
                context, REQUEST_BASE + i, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            manager.setAlarmClock(AlarmManager.AlarmClockInfo(millis, show), pi)
        }
    }

    private fun cancelAll(context: Context, manager: AlarmManager) {
        for (i in 0 until 7 * 20) {
            val pi = PendingIntent.getBroadcast(
                context, REQUEST_BASE + i, Intent(context, AlarmReceiver::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
            ) ?: continue
            manager.cancel(pi)
            pi.cancel()
        }
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Medicine reminders", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Rings when it is time for a medicine"
                enableVibration(true)
            },
        )
    }

    private fun save(context: Context, slots: List<Slot>) {
        val arr = JSONArray()
        slots.forEach { arr.put(JSONObject().put("time", it.time).put("names", JSONArray(it.names))) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }

    private fun load(context: Context): List<Slot> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val names = o.getJSONArray("names")
            Slot(o.getString("time"), (0 until names.length()).map { names.getString(it) })
        }
    }
}

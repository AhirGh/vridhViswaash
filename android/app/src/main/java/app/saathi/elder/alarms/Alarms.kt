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
    private const val KEY_ARMED_AT = "armedAt"
    private const val KEY_DISABLED_SLOTS = "disabled_slots"
    private const val REARM_AFTER_MS = 6 * 60 * 60 * 1000L
    private val IST = ZoneId.of("Asia/Kolkata")

    /** One dose time with the medicines due then. [ids] line up with [names] so the ringing screen can mark each one taken. */
    data class Slot(val time: String, val names: List<String>, val ids: List<String> = emptyList())

    fun slotsFor(meds: List<MedicineToday>): List<Slot> =
        meds.flatMap { m -> m.times.map { Triple(it, m.id, m.name) } }
            .groupBy { it.first }
            .map { (time, rows) -> Slot(time, rows.map { it.third }, rows.map { it.second }) }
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

    /**
     * Called every time the app loads its medicines (every 15 seconds while it is open).
     * It only re-arms when the schedule changed, the alarms are gone (force-stop clears them) or the 7-day window is 6 hours old.
     * [force] re-arms regardless (the Settings button). It also passes the server's "taken" doses to the ring ledger.
     */
    fun isSlotEnabled(context: Context, time: String): Boolean {
        val disabled = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_DISABLED_SLOTS, emptySet()).orEmpty()
        return time !in disabled
    }

    fun setSlotEnabled(context: Context, time: String, enabled: Boolean, meds: List<MedicineToday> = emptyList()) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cur = prefs.getStringSet(KEY_DISABLED_SLOTS, emptySet()).orEmpty().toMutableSet()
        if (enabled) cur.remove(time) else cur.add(time)
        prefs.edit().putStringSet(KEY_DISABLED_SLOTS, cur).apply()
        if (meds.isNotEmpty()) schedule(context, meds, force = true)
    }

    fun schedule(context: Context, meds: List<MedicineToday>, force: Boolean = false) {
        RingActions.syncFromServer(context, meds)
        val slots = slotsFor(meds).filter { isSlotEnabled(context, it.time) }
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val changed = load(context) != slots
        val old = System.currentTimeMillis() - prefs.getLong(KEY_ARMED_AT, 0L) > REARM_AFTER_MS
        val gone = upcoming(slots).isNotEmpty() && !isArmed(context)
        if (!(force || changed || old || gone)) return
        save(context, slots)
        arm(context, slots)
        prefs.edit().putLong(KEY_ARMED_AT, System.currentTimeMillis()).apply()
    }

    /** True when the system still holds our first alarm. A force-stop or a "clear data" removes it. */
    private fun isArmed(context: Context): Boolean =
        PendingIntent.getBroadcast(
            context, REQUEST_BASE, Intent(context, AlarmReceiver::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_NO_CREATE,
        ) != null

    /** Rings now, the same way a real dose does (screen, sound, reminders), so it can be tried without waiting for a dose time. */
    fun testRing(context: Context) {
        val ctx = context.applicationContext
        val time = LocalTime.now(IST).withSecond(0).withNano(0).toString().take(5)
        val ledger = RingLedger(ctx)
        ledger.reset(ledger.key(RingClock.today(), time))
        AlarmReceiver.fire(ctx, RingInfo(time, listOf("Test medicine"), emptyList()))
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
            // No date here: the receiver uses the day the alarm actually fires.
            val intent = Intent(context, AlarmReceiver::class.java)
                .putExtra(RingInfo.EXTRA_TIME, slot.time)
                .putStringArrayListExtra(RingInfo.EXTRA_NAMES, ArrayList(slot.names))
                .putStringArrayListExtra(RingInfo.EXTRA_IDS, ArrayList(slot.ids))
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
        slots.forEach { arr.put(JSONObject().put("time", it.time).put("names", JSONArray(it.names)).put("ids", JSONArray(it.ids))) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }

    private fun load(context: Context): List<Slot> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            val names = o.getJSONArray("names")
            val ids = o.optJSONArray("ids") // older saves have none
            Slot(
                o.getString("time"),
                (0 until names.length()).map { names.getString(it) },
                if (ids == null) emptyList() else (0 until ids.length()).map { ids.getString(it) },
            )
        }
    }
}

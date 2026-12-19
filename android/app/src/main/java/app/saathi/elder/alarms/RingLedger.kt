package app.saathi.elder.alarms

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * What this phone remembers about today's doses, so the alarm works with the app closed and the server unreachable:
 * which doses are taken, how many times each has rung, how many "Later"s she used, and the answers not yet sent to the server.
 */
class RingLedger(context: Context) {
    /** One answer waiting to be sent: status is "taken" or "snoozed". */
    data class Pending(val medicineId: String, val time: String, val status: String, val date: String)

    private val prefs = context.applicationContext.getSharedPreferences("saathi_ring", Context.MODE_PRIVATE)

    fun key(date: String, time: String) = "$date|$time"

    fun isTaken(key: String): Boolean = prefs.getBoolean("t|$key", false)
    fun rings(key: String): Int = prefs.getInt("r|$key", 0)
    fun snoozes(key: String): Int = prefs.getInt("s|$key", 0)

    fun markTaken(key: String): Boolean = synchronized(LOCK) {
        val was = isTaken(key)
        purgeOld(key.substringBefore('|'))
        prefs.edit().putBoolean("t|$key", true).apply()
        !was
    }

    fun addRing(key: String) = synchronized(LOCK) { prefs.edit().putInt("r|$key", rings(key) + 1).apply() }
    fun addSnooze(key: String) = synchronized(LOCK) { prefs.edit().putInt("s|$key", snoozes(key) + 1).apply() }

    /** Forget a dose completely (used by the test button so it can be run again). */
    fun reset(key: String) = synchronized(LOCK) { prefs.edit().remove("t|$key").remove("r|$key").remove("s|$key").apply() }

    fun enqueue(items: List<Pending>) {
        if (items.isEmpty()) return
        synchronized(LOCK) { writeOutbox(readOutbox() + items) }
    }

    fun pending(): List<Pending> = synchronized(LOCK) { readOutbox() }

    fun remove(item: Pending) = synchronized(LOCK) { writeOutbox(readOutbox().filterNot { it == item }) }

    private fun purgeOld(today: String) {
        val old = prefs.all.keys.filter { k -> k.length > 12 && k[1] == '|' && k.substring(2, 12) < today }
        if (old.isNotEmpty()) prefs.edit().apply { old.forEach { remove(it) } }.apply()
    }

    private fun readOutbox(): List<Pending> {
        val raw = prefs.getString("outbox", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Pending(o.getString("id"), o.getString("time"), o.getString("status"), o.getString("date"))
            }
        }.getOrDefault(emptyList())
    }

    private fun writeOutbox(items: List<Pending>) {
        val arr = JSONArray()
        items.forEach { arr.put(JSONObject().put("id", it.medicineId).put("time", it.time).put("status", it.status).put("date", it.date)) }
        prefs.edit().putString("outbox", arr.toString()).apply()
    }

    private companion object {
        val LOCK = Any()
    }
}

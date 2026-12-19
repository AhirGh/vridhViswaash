package app.saathi.server.notify

import app.saathi.server.FeedEvent
import app.saathi.server.Store
import app.saathi.server.formatClock
import app.saathi.server.fromIst
import app.saathi.server.istDateKey
import app.saathi.server.newId
import java.time.Duration
import java.time.Instant
import java.util.concurrent.ConcurrentHashMap

/**
 * Family alerts module, part 3: the missed-dose watch. Every tick it looks at each person's doses for today.
 * A dose that is [grace] late and not marked taken is told to the family once. "Later" (snoozed) restarts the wait.
 * Doses that were already overdue when the watch started are not announced (so a restart does not spam the family).
 */
class DoseWatcher(
    private val stores: () -> Map<String, Store>,
    private val emit: (Store, AlertEvent) -> Unit,
    private val grace: Duration,
    private val lookback: Duration = Duration.ofHours(3),
) {
    private val announced = ConcurrentHashMap.newKeySet<String>()

    /** Marks everything that is overdue right now as already handled. Call once at start. */
    fun prime() = scan { _, _, key, _, _, _ -> announced.add(key) }

    fun tick() = scan { owner, store, key, med, time, lateBy ->
        if (key in announced) return@scan
        announced.add(key)
        if (lateBy > lookback) return@scan
        val now = store.now()
        store.update { db ->
            db.feed.add(0, FeedEvent(newId("f"), now.toString(), "medicine", "Missed ${med.name}", "${formatClock(time)} dose not taken", "attention"))
            while (db.feed.size > 200) db.feed.removeAt(db.feed.size - 1)
        }
        emit(store, AlertEvent.MissedDose(med.name, med.dose, time))
    }

    /** Calls [onLate] for each dose that is past its wait and not taken. */
    private fun scan(onLate: (String, Store, String, app.saathi.server.Medicine, String, Duration) -> Unit) {
        for ((owner, store) in stores()) {
            val now = store.now()
            val today = istDateKey(now)
            val db = store.read()
            for (med in db.medicines.toList()) for (time in med.times) {
                val due = fromIst(today, time)
                if (now.isBefore(due)) continue
                val logs = db.doseLogs.filter { it.medicineId == med.id && it.date == today && it.time == time }
                if (logs.any { it.status == "taken" }) continue
                val snoozedAt = logs.filter { it.status == "snoozed" }.maxOfOrNull { Instant.parse(it.at) }
                val waitFrom = snoozedAt ?: due
                if (Duration.between(waitFrom, now) < grace) continue
                onLate(owner, store, "$owner|${med.id}|$today|$time|${snoozedAt ?: ""}", med, time, Duration.between(due, now))
            }
        }
    }
}

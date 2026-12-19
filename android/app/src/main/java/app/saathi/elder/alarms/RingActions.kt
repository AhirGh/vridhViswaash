package app.saathi.elder.alarms

import android.content.Context
import app.saathi.elder.auth.Auth
import app.saathi.elder.data.ApiException
import app.saathi.elder.data.MedicineToday
import app.saathi.elder.data.SaathiApi
import app.saathi.elder.data.ServerSettings
import app.saathi.elder.data.UnauthorizedException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/**
 * What "Taken" and "Later" do. The phone side happens at once and never waits for the network:
 * the dose is remembered, the ringing stops, the next reminder is cancelled or set.
 * The answer to the server goes into a small queue and is sent now, or later when the server can be reached.
 */
object RingActions {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sendLock = Mutex()

    fun taken(context: Context, info: RingInfo) {
        val ctx = context.applicationContext
        val ledger = RingLedger(ctx)
        ledger.markTaken(ledger.key(info.date, info.time))
        stopEverything(ctx, info.time)
        ledger.enqueue(info.ids.map { RingLedger.Pending(it, info.time, "taken", info.date) })
        sendInBackground(ctx)
    }

    /** Returns false when "Later" is used up for this dose (the buttons hide it, this is the safety net). */
    fun later(context: Context, info: RingInfo): Boolean {
        val ctx = context.applicationContext
        val ledger = RingLedger(ctx)
        val key = ledger.key(info.date, info.time)
        if (!RingPolicy.canSnooze(ledger.snoozes(key))) return false
        ledger.addSnooze(key)
        stopEverything(ctx, info.time)
        RingScheduler.schedule(ctx, info.copy(level = 0), RingPolicy.SNOOZE_MIN)
        ledger.enqueue(info.ids.map { RingLedger.Pending(it, info.time, "snoozed", info.date) })
        sendInBackground(ctx)
        return true
    }

    /** Called with each state from the server: doses it already shows as taken stop ringing here too. Also sends queued answers. */
    fun syncFromServer(context: Context, meds: List<MedicineToday>) {
        val ctx = context.applicationContext
        val ledger = RingLedger(ctx)
        val today = RingClock.today()
        for (m in meds) for (d in m.doses) {
            if (d.status == "taken" && ledger.markTaken(ledger.key(today, d.time))) stopEverything(ctx, d.time)
        }
        if (ledger.pending().isNotEmpty()) sendInBackground(ctx)
    }

    /** Asks the server whether this dose is already taken (for example from the home screen). False when it cannot be reached. */
    suspend fun takenOnServer(context: Context, info: RingInfo): Boolean {
        val state = withTimeoutOrNull(5_000) { runCatching { api(context).state() }.getOrNull() } ?: return false
        val rows = state.medicinesToday.flatMap { m -> m.doses.filter { it.time == info.time } }
        if (rows.isEmpty() || rows.any { it.status != "taken" }) return false
        val ledger = RingLedger(context)
        ledger.markTaken(ledger.key(info.date, info.time))
        stopEverything(context.applicationContext, info.time)
        return true
    }

    /** Sends the queued answers. Stops at the first failure that is worth retrying; drops the ones that can never succeed. */
    suspend fun send(context: Context) = sendLock.withLock {
        // One sender at a time, so a queued answer is never sent twice.
        val ledger = RingLedger(context)
        val today = RingClock.today()
        val api = api(context)
        for (item in ledger.pending()) {
            if (RingPolicy.isStale(item.date, today)) { ledger.remove(item); continue }
            try {
                if (item.status == "taken") api.taken(item.medicineId, item.time) else api.later(item.medicineId, item.time)
                ledger.remove(item)
            } catch (e: ApiException) {
                if (RingPolicy.isPermanentFailure(e.message)) ledger.remove(item) else break
            } catch (e: UnauthorizedException) {
                break // signed out: keep the answers until she signs in again
            } catch (e: Exception) {
                break // no network
            }
        }
    }

    fun sendInBackground(context: Context) {
        val ctx = context.applicationContext
        scope.launch { send(ctx) }
    }

    private fun stopEverything(ctx: Context, time: String) {
        RingScheduler.cancel(ctx, time)
        RingNotifier.cancel(ctx, time)
    }

    private fun api(context: Context): SaathiApi {
        val ctx = context.applicationContext
        return SaathiApi(ServerSettings(ctx)) { Auth.idToken(ctx) }
    }
}

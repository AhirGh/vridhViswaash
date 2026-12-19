package app.saathi.server

import com.google.cloud.firestore.DocumentReference
import java.time.Instant
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/** The one Firestore document that holds an elder's data. The real one wraps Firestore; tests use a fake. */
interface ElderDoc {
    /** The document's fields, or null when the document does not exist yet. */
    fun read(): Map<String, Any?>?
    fun write(data: Map<String, Any?>)
}

class FirestoreElderDoc(private val ref: DocumentReference) : ElderDoc {
    override fun read(): Map<String, Any?>? {
        val snap = ref.get().get(15, TimeUnit.SECONDS)
        return if (snap.exists()) snap.data else null
    }

    override fun write(data: Map<String, Any?>) {
        ref.set(data).get(20, TimeUnit.SECONDS)
    }
}

/**
 * Keeps the whole Db in one document: elders/{elderId} = { schema, updatedAt, data: {...} }.
 * Writes happen on a background thread so a request never waits for the network. Only the newest
 * state is written (older ones are dropped), and a failed write is retried. SOS never waits on this.
 *
 * Limits to remember: one document may be at most 1 MiB, and this assumes ONE server instance.
 */
class FirestoreStorage(
    private val doc: ElderDoc,
    private val now: () -> Instant = { Instant.now() },
    private val log: (String) -> Unit = { println("[saathi] $it") },
    private val retryDelayMs: Long = 5_000,
) : DbStorage {
    private val pending = AtomicReference<Map<String, Any?>?>(null)
    private val retryScheduled = AtomicBoolean(false)
    private val warnedBig = AtomicBoolean(false)
    private val worker = ScheduledThreadPoolExecutor(1) { r -> Thread(r, "saathi-firestore").apply { isDaemon = true } }

    override fun load(): Db? {
        val d = doc.read() ?: return null
        val schema = (d["schema"] as? Number)?.toLong() ?: 1L
        check(schema <= SCHEMA) { "The Firestore document was written by a newer version (schema $schema). Update the server." }
        val data = d["data"] as? Map<*, *> ?: error("The Firestore document has no 'data' field, so it was not read.")
        @Suppress("UNCHECKED_CAST")
        return dbFromFirestoreMap(data as Map<String, Any?>)
    }

    override fun save(db: Db) {
        // Snapshot now, under the Store lock: the Db is mutable and keeps changing after this returns.
        val json = SaathiJson.encodeToJsonElement(Db.serializer(), db)
        val bytes = json.toString().toByteArray().size
        if (bytes > WARN_BYTES && warnedBig.compareAndSet(false, true)) {
            log("WARNING: the saved data is $bytes bytes. A Firestore document holds at most 1 MiB. Trim old feed and dose entries or split the data.")
        }
        @Suppress("UNCHECKED_CAST")
        val data = jsonToFirestore(json) as Map<String, Any?>
        pending.set(mapOf("schema" to SCHEMA, "updatedAt" to now().toString(), "data" to data))
        worker.execute { drain() }
    }

    override fun flush(): Boolean {
        try {
            worker.submit { drain() }.get(20, TimeUnit.SECONDS)
        } catch (e: Exception) {
            log("Firestore flush did not finish: ${e.message}")
        }
        return pending.get() == null
    }

    private fun drain() {
        val next = pending.getAndSet(null) ?: return
        try {
            doc.write(next)
        } catch (e: Exception) {
            log("Firestore write failed (${e.message}). Keeping the data in memory and retrying in ${retryDelayMs / 1000}s.")
            pending.compareAndSet(null, next) // a newer state, if one arrived meanwhile, wins
            if (retryScheduled.compareAndSet(false, true)) {
                worker.schedule({ retryScheduled.set(false); drain() }, retryDelayMs, TimeUnit.MILLISECONDS)
            }
        }
    }

    companion object {
        const val SCHEMA = 1L
        private const val WARN_BYTES = 800_000
    }
}

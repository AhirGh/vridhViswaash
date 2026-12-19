package app.saathi.server

import java.time.Instant
import java.util.UUID

fun newId(prefix: String): String = "${prefix}_${UUID.randomUUID().toString().take(8)}"

/**
 * The data store: the live copy is in memory, and every change is handed to the storage
 * (a JSON file or Firestore). Thread safe. With no storage it lives in memory only (tests).
 */
class Store(private val storage: DbStorage? = null, val now: () -> Instant = { Instant.now() }) {
    private var db: Db

    init {
        // If load() throws, the store does not start. We never seed over data we could not read.
        db = storage?.load() ?: seedDb(now()).also { storage?.save(it) }
    }

    @Synchronized fun read(): Db = db

    @Synchronized fun <T> update(fn: (Db) -> T): T {
        val result = fn(db)
        storage?.save(db)
        return result
    }

    @Synchronized fun reset() {
        db = seedDb(now())
        storage?.save(db)
    }

    /** Waits for pending writes (used on shutdown). True when everything is saved. */
    fun flush(): Boolean = storage?.flush() ?: true
}

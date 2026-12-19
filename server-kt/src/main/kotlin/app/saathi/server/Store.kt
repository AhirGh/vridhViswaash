package app.saathi.server

import java.nio.file.Files
import java.nio.file.Path
import java.time.Instant
import java.util.UUID
import kotlinx.serialization.encodeToString

fun newId(prefix: String): String = "${prefix}_${UUID.randomUUID().toString().take(8)}"

/** The data store: in memory, saved to a JSON file when a path is given. Thread safe. */
class Store(private val file: Path? = null, val now: () -> Instant = { Instant.now() }) {
    private var db: Db

    init {
        db = if (file != null && Files.exists(file)) {
            SaathiJson.decodeFromString<Db>(Files.readString(file))
        } else {
            seedDb(now()).also { save(it) }
        }
    }

    private fun save(d: Db) {
        val f = file ?: return
        f.parent?.let { Files.createDirectories(it) }
        Files.writeString(f, SaathiJson.encodeToString(d))
    }

    @Synchronized fun read(): Db = db

    @Synchronized fun <T> update(fn: (Db) -> T): T {
        val result = fn(db)
        save(db)
        return result
    }

    @Synchronized fun reset() {
        db = seedDb(now())
        save(db)
    }
}

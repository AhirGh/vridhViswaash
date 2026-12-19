package app.saathi.server

import java.nio.file.Files
import java.nio.file.Path

/** Where the Db is kept between runs. The Store holds the live copy in memory and calls save after each change. */
interface DbStorage {
    /** The saved Db, or null when nothing is saved yet. Throws when what is saved cannot be read: never guess. */
    fun load(): Db?

    /** Called after every change while the Store holds its lock, so it must be quick. */
    fun save(db: Db)

    /** Waits until pending writes are done. True when nothing is left unsaved. */
    fun flush(): Boolean = true
}

/** The local file store: data/db.json. Used for tests, offline demos and when no Firebase key is set up. */
class JsonFileStorage(private val file: Path) : DbStorage {
    override fun load(): Db? =
        if (Files.exists(file)) SaathiJson.decodeFromString(Db.serializer(), Files.readString(file)) else null

    override fun save(db: Db) {
        file.parent?.let { Files.createDirectories(it) }
        Files.writeString(file, SaathiJson.encodeToString(Db.serializer(), db))
    }
}

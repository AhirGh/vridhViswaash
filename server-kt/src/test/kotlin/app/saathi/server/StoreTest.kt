package app.saathi.server

import java.nio.file.Files
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class StoreTest {
    @Test
    fun `seed has Kamala, three contacts, doctors with future slots, medicines`() {
        val db = newStore().read()
        assertEquals("Kamala Roy", db.elder.name)
        assertEquals(3, db.contacts.size)
        assertTrue(db.doctors.size > 2)
        for (d in db.doctors) {
            assertTrue(d.slots.isNotEmpty())
            for (s in d.slots) assertTrue(Instant.parse(s).isAfter(NOW))
        }
        assertTrue(db.medicines.size > 2)
        for (m in db.medicines) assertTrue(db.products.any { it.id == m.productId })
    }

    @Test
    fun `update persists to file and reloads`() {
        val file = Files.createTempDirectory("saathi-").resolve("db.json")
        val a = Store(JsonFileStorage(file)) { NOW }
        a.update { it.elder.name = "Changed" }
        val b = Store(JsonFileStorage(file)) { NOW }
        assertEquals("Changed", b.read().elder.name)
    }

    @Test
    fun `reset restores the seed`() {
        val store = newStore()
        store.update { it.contacts.clear() }
        store.reset()
        assertEquals(3, store.read().contacts.size)
    }

    @Test
    fun `a store with empty storage seeds it once`() {
        val storage = MemoryStorage()
        val store = Store(storage) { NOW }
        assertEquals(1, storage.saves)
        assertEquals("Kamala Roy", storage.saved!!.elder.name)
        assertEquals("Kamala Roy", store.read().elder.name)
    }

    @Test
    fun `a store loads what the storage already has and does not seed over it`() {
        val existing = newStore().read().also { it.elder.name = "Loaded" }
        val storage = MemoryStorage(existing)
        val store = Store(storage) { NOW }
        assertEquals("Loaded", store.read().elder.name)
        assertEquals(0, storage.saves)
    }

    @Test
    fun `a failing load stops the store and writes nothing`() {
        val storage = MemoryStorage().also { it.failLoad = true }
        assertFailsWith<IllegalStateException> { Store(storage) { NOW } }
        assertEquals(0, storage.saves)
    }

    @Test
    fun `update and reset both save through the storage`() {
        val storage = MemoryStorage()
        val store = Store(storage) { NOW }
        store.update { it.elder.name = "Changed" }
        assertEquals("Changed", storage.saved!!.elder.name)
        store.reset()
        assertEquals("Kamala Roy", storage.saved!!.elder.name)
        assertEquals(3, storage.saves)
    }

    @Test
    fun `flush asks the storage to finish writing`() {
        val storage = MemoryStorage()
        val store = Store(storage) { NOW }
        assertTrue(store.flush())
        assertEquals(1, storage.flushes)
    }
}

/** A storage that keeps the Db in memory and counts what the store asks of it. */
class MemoryStorage(var saved: Db? = null) : DbStorage {
    var saves = 0
    var flushes = 0
    var failLoad = false

    override fun load(): Db? {
        if (failLoad) throw IllegalStateException("cannot read")
        return saved
    }

    override fun save(db: Db) {
        saves++
        saved = db
    }

    override fun flush(): Boolean {
        flushes++
        return true
    }
}

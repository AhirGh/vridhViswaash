package app.saathi.server

import java.nio.file.Files
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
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
        val a = Store(file) { NOW }
        a.update { it.elder.name = "Changed" }
        val b = Store(file) { NOW }
        assertEquals("Changed", b.read().elder.name)
    }

    @Test
    fun `reset restores the seed`() {
        val store = newStore()
        store.update { it.contacts.clear() }
        store.reset()
        assertEquals(3, store.read().contacts.size)
    }
}

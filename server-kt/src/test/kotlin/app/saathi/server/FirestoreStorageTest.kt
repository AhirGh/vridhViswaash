package app.saathi.server

import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** A stand-in for the one Firestore document, so these tests need no network and no key. */
class FakeElderDoc : ElderDoc {
    @Volatile var stored: Map<String, Any?>? = null
    val writes = CopyOnWriteArrayList<Map<String, Any?>>()
    @Volatile var failNext = 0
    @Volatile var gate: CountDownLatch? = null
    val entered = CountDownLatch(1)

    override fun read(): Map<String, Any?>? = stored

    override fun write(data: Map<String, Any?>) {
        entered.countDown()
        gate?.await(5, TimeUnit.SECONDS)
        if (failNext > 0) {
            failNext--
            throw RuntimeException("network is down")
        }
        writes.add(data)
        stored = data
    }
}

class FirestoreStorageTest {
    private val quiet: (String) -> Unit = {}

    private fun storage(doc: FakeElderDoc, retryDelayMs: Long = 60_000) =
        FirestoreStorage(doc, now = { NOW }, log = quiet, retryDelayMs = retryDelayMs)

    private fun nameIn(write: Map<String, Any?>): Any? =
        ((write["data"] as Map<*, *>)["elder"] as Map<*, *>)["name"]

    @Test
    fun `load returns null when the document does not exist yet`() {
        assertNull(storage(FakeElderDoc()).load())
    }

    @Test
    fun `save then flush writes a wrapped document with schema, time and data`() {
        val doc = FakeElderDoc()
        val s = storage(doc)
        s.save(newStore().read())
        assertTrue(s.flush())
        val written = doc.writes.single()
        assertEquals(1L, written["schema"])
        assertEquals(NOW.toString(), written["updatedAt"])
        assertTrue(written["data"] is Map<*, *>)
    }

    @Test
    fun `load reads back what save wrote`() {
        val doc = FakeElderDoc()
        val s = storage(doc)
        val db = newStore().read()
        db.elder.name = "Saved name"
        s.save(db)
        s.flush()
        assertEquals("Saved name", storage(doc).load()!!.elder.name)
    }

    @Test
    fun `load fails loudly on a document without data instead of letting a seed overwrite it`() {
        val doc = FakeElderDoc().also { it.stored = mapOf("schema" to 1L) }
        assertFailsWith<IllegalStateException> { storage(doc).load() }
    }

    @Test
    fun `load refuses a document written by a newer version`() {
        val doc = FakeElderDoc().also { it.stored = mapOf("schema" to 99L, "data" to emptyMap<String, Any?>()) }
        assertFailsWith<IllegalStateException> { storage(doc).load() }
    }

    @Test
    fun `rapid saves are coalesced and the newest state wins`() {
        val doc = FakeElderDoc().also { it.gate = CountDownLatch(1) }
        val s = storage(doc)
        val db = newStore().read()
        db.elder.name = "A"
        s.save(db)
        assertTrue(doc.entered.await(5, TimeUnit.SECONDS))
        db.elder.name = "B"
        s.save(db)
        db.elder.name = "C"
        s.save(db)
        doc.gate!!.countDown()
        assertTrue(s.flush())
        assertEquals(listOf<Any?>("A", "C"), doc.writes.map { nameIn(it) })
    }

    @Test
    fun `save never throws when Firestore is down, and the next flush retries`() {
        // 2 failures: one for the background write, one for the first flush's own attempt.
        val doc = FakeElderDoc().also { it.failNext = 2 }
        val s = storage(doc)
        s.save(newStore().read())
        assertFalse(s.flush())
        assertTrue(doc.writes.isEmpty())
        assertTrue(s.flush())
        assertEquals(1, doc.writes.size)
    }

    @Test
    fun `a failed write is retried on its own after the delay`() {
        val doc = FakeElderDoc().also { it.failNext = 1 }
        val s = storage(doc, retryDelayMs = 20)
        s.save(newStore().read())
        val deadline = System.currentTimeMillis() + 5_000
        while (doc.writes.isEmpty() && System.currentTimeMillis() < deadline) Thread.sleep(10)
        assertEquals(1, doc.writes.size)
    }
}

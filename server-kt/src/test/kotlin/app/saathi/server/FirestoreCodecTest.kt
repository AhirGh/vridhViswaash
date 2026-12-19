package app.saathi.server

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonPrimitive

class FirestoreCodecTest {
    private fun sampleDb(): Db {
        val db = newStore().read()
        db.elder.name = "কমলা রায়"
        db.pendingActions.add(
            BookAppointmentAction(
                id = "act_1", summary = "Dr. Sen, tomorrow 10:00",
                payload = BookPayload("doc_1", "2026-12-19T04:30:00Z", "Dr. Sen", "General", "Care Clinic", 300),
                conversationId = "c1", createdTurn = 1, status = "awaiting", createdAt = "2026-12-18T14:30:00Z",
            ),
        )
        db.alerts.add(Alert("al_1", "sos", "test", "2026-12-18T14:30:00Z", "open", mutableListOf(AlertStep("2026-12-18T14:30:00Z", "called Arjun"))))
        return db
    }

    private fun assertOnlyFirestoreTypes(value: Any?, path: String = "root") {
        when (value) {
            null, is String, is Long, is Double, is Boolean -> Unit
            is Map<*, *> -> value.forEach { (k, v) ->
                assertTrue(k is String && k.isNotEmpty(), "bad key at $path")
                assertOnlyFirestoreTypes(v, "$path.$k")
            }
            is List<*> -> value.forEachIndexed { i, v ->
                assertTrue(v !is List<*>, "Firestore does not allow a list inside a list ($path[$i])")
                assertOnlyFirestoreTypes(v, "$path[$i]")
            }
            else -> throw AssertionError("type ${value::class} at $path is not accepted by Firestore")
        }
    }

    @Test
    fun `round trip keeps every field, including Bangla text and the pending action kind`() {
        val a = sampleDb()
        val back = dbFromFirestoreMap(dbToFirestoreMap(a))
        assertEquals(SaathiJson.encodeToString(Db.serializer(), a), SaathiJson.encodeToString(Db.serializer(), back))
        assertEquals("কমলা রায়", back.elder.name)
        assertTrue(back.pendingActions.single() is BookAppointmentAction)
    }

    @Test
    fun `whole numbers become Long and booleans stay booleans`() {
        val map = dbToFirestoreMap(sampleDb())
        val elder = map["elder"] as Map<*, *>
        assertTrue(elder["age"] is Long)
        val settings = map["settings"] as Map<*, *>
        assertEquals(false, settings["speakSlower"])
    }

    @Test
    fun `the pending action keeps its kind so it can be read back`() {
        val pending = (dbToFirestoreMap(sampleDb())["pendingActions"] as List<*>).single() as Map<*, *>
        assertEquals("book_appointment", pending["kind"])
    }

    @Test
    fun `everything we write is a type Firestore accepts`() {
        assertOnlyFirestoreTypes(dbToFirestoreMap(sampleDb()))
    }

    @Test
    fun `reading accepts Int Long and Double the way Firestore returns them`() {
        assertEquals(JsonPrimitive(5L), firestoreToJson(5))
        assertEquals(JsonPrimitive(5L), firestoreToJson(5L))
        assertEquals(JsonPrimitive(1.5), firestoreToJson(1.5))
    }

    @Test
    fun `a value type we never write is refused instead of guessed`() {
        assertFailsWith<IllegalArgumentException> { firestoreToJson(java.util.Date()) }
    }
}

package app.saathi.server.ocr

import app.saathi.server.Agent
import app.saathi.server.ConfirmBy
import app.saathi.server.SaathiJson
import app.saathi.server.UserStores
import app.saathi.server.confirmPending
import app.saathi.server.newStore
import app.saathi.server.saathiModule
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class ScanParseTest {
    private val good = """
        ```json
        {"doctor":"Dr. Sen","issuedOn":"2026-12-10","notes":"review in 2 weeks","medicines":[
          {"name":"Amlodipine","dose":"5 mg tablet","times":["8:00","21:00","21:00"],"instructions":"after food","durationDays":30,"confidence":"high"},
          {"name":"Metformin","dose":"500 mg","times":["25:99","x","14:00"],"confidence":"maybe","durationDays":9000},
          {"name":"   ","times":["08:00"]}
        ]}
        ```
    """.trimIndent()

    @Test
    fun `reads a fenced answer, cleans times, durations and confidence, drops nameless medicines`() {
        val r = assertNotNull(parseScan(good))
        assertEquals("Dr. Sen", r.doctor)
        assertEquals(2, r.medicines.size)
        assertEquals(listOf("08:00", "21:00"), r.medicines[0].times)
        assertEquals(30, r.medicines[0].durationDays)
        assertEquals(listOf("14:00"), r.medicines[1].times)
        assertEquals("medium", r.medicines[1].confidence)
        assertNull(r.medicines[1].durationDays)
    }

    @Test
    fun `an answer that is not JSON gives null, and an empty list is a valid answer`() {
        assertNull(parseScan("sorry I cannot read this"))
        assertEquals(0, parseScan("""{"doctor":"","medicines":[]}""")!!.medicines.size)
    }

    @Test
    fun `at most twelve medicines are kept`() {
        val many = (1..20).joinToString(",") { """{"name":"M$it","times":["08:00"]}""" }
        assertEquals(12, parseScan("""{"medicines":[$many]}""")!!.medicines.size)
    }

    @Test
    fun `clock times are checked`() {
        assertEquals("08:00", cleanTime("8:00"))
        assertEquals("23:59", cleanTime(" 23:59 "))
        assertNull(cleanTime("24:00"))
        assertNull(cleanTime("08.00"))
        assertNull(cleanTime("morning"))
    }

    @Test
    fun `the card sentence names each medicine, its time, and flags a doubtful reading`() {
        val r = parseScan("""{"medicines":[{"name":"Amlodipine","dose":"5 mg","times":["08:00"]},{"name":"Zzz","confidence":"low"}]}""")!!
        val s = summaryOf(r)
        assertTrue(s.startsWith("Add 2 medicines"))
        assertTrue(s.contains("Amlodipine 5 mg at 8:00"))
        assertTrue(s.contains("Zzz at no fixed time (please check this one)"))
    }

    @Test
    fun `cautious confidence downgrades optimistic high labels when fields are incomplete or handwritten`() {
        val missingDose = parseScan("""{"legibility":"printed","medicines":[{"name":"Aspirin","dose":"","times":["08:00"],"confidence":"high","confidenceScore":98}]}""")!!
        assertEquals("medium", missingDose.medicines[0].confidence)
        assertEquals("medium", missingDose.overallConfidence)
        assertTrue(missingDose.requiresConfirmation)
        assertTrue(missingDose.overallConfidenceScore < 80)

        val handwritten = parseScan("""{"legibility":"clear_handwriting","medicines":[{"name":"Metformin","dose":"500 mg","times":["08:00","20:00"],"confidence":"high","confidenceScore":95}]}""")!!
        assertEquals("medium", handwritten.medicines[0].confidence)
        assertEquals("medium", handwritten.overallConfidence)
        assertTrue(handwritten.requiresConfirmation)

        val mixed = parseScan("""{"legibility":"printed","medicines":[{"name":"Amlodipine","dose":"5 mg","times":["08:00"],"durationDays":30,"confidence":"high","confidenceScore":90},{"name":"Glimepiride?","dose":"1 mg","times":[],"confidence":"medium","confidenceScore":70}]}""")!!
        assertEquals("low", mixed.medicines[1].confidence)
        assertEquals("low", mixed.overallConfidence)
        assertTrue(mixed.overallConfidenceScore < 60)
        assertTrue(mixed.requiresConfirmation)
    }
}

class ScanFlowTest {
    private val answer = """{"doctor":"Dr. Sen","medicines":[{"name":"Amlodipine","dose":"5 mg","times":["08:00"],"durationDays":10}]}"""

    @Test
    fun `a scan makes a record and a waiting card, and nothing is added until yes`() {
        val store = newStore()
        val before = store.read().medicines.size
        val out = recordScan(store, parseScan(answer)!!, "2026-12-18T14:30:00Z")
        assertEquals(1, store.read().prescriptions.size)
        assertEquals("awaiting", out.pending.status)
        assertEquals(before, store.read().medicines.size)

        confirmPending(store, out.pending.id, ConfirmBy.Button)
        assertEquals(before + 1, store.read().medicines.size)
        val added = store.read().medicines.last()
        assertEquals("Amlodipine", added.name)
        assertEquals(10, added.stockDays)
        assertEquals(listOf("08:00"), added.times)
    }

    @Test
    fun `confirming twice or scanning the same medicine again does not duplicate it`() {
        val store = newStore()
        val first = recordScan(store, parseScan(answer)!!, "2026-12-18T14:30:00Z")
        confirmPending(store, first.pending.id, ConfirmBy.Button)
        assertTrue(confirmPending(store, first.pending.id, ConfirmBy.Button).isError)
        val second = recordScan(store, parseScan(answer)!!, "2026-12-18T14:31:00Z")
        confirmPending(store, second.pending.id, ConfirmBy.Button)
        assertEquals(1, store.read().medicines.count { it.name == "Amlodipine" })
    }

    @Test
    fun `a new scan cancels an older card that is still waiting`() {
        val store = newStore()
        val a = recordScan(store, parseScan(answer)!!, "2026-12-18T14:30:00Z")
        recordScan(store, parseScan(answer)!!, "2026-12-18T14:31:00Z")
        assertEquals("cancelled", store.read().pendingActions.first { it.id == a.pending.id }.status)
    }

    private fun postScan(transport: OcrTransport?, body: String): Pair<HttpStatusCode, String> = runBlocking {
        val store = newStore()
        var result: Pair<HttpStatusCode, String>? = null
        testApplication {
            application {
                saathiModule(store, Agent("offline", null))
                ocrModule(UserStores.single(store), emptyMap(), transport)
            }
            val res = client.post("/api/prescription/scan") { contentType(ContentType.Application.Json); setBody(body) }
            result = res.status to res.bodyAsText()
        }
        result!!
    }

    @Test
    fun `the route returns the record and a card of kind add_medicines`() {
        val (status, text) = postScan({ _, _, _ -> answer }, """{"image":"AAAA","mime":"image/jpeg"}""")
        assertEquals(HttpStatusCode.OK, status)
        val pending = SaathiJson.parseToJsonElement(text).jsonObject["pending"]!!.jsonObject
        assertEquals("add_medicines", pending["kind"]!!.jsonPrimitive.content)
    }

    @Test
    fun `bad input, an unreadable picture, a failing reader and a missing key give clear errors`() {
        assertEquals(HttpStatusCode.BadRequest, postScan({ _, _, _ -> answer }, """{"image":"AAAA","mime":"text/html"}""").first)
        assertEquals(HttpStatusCode.BadRequest, postScan({ _, _, _ -> answer }, """{"mime":"image/jpeg"}""").first)
        assertEquals(HttpStatusCode.UnprocessableEntity, postScan({ _, _, _ -> """{"medicines":[]}""" }, """{"image":"AAAA"}""").first)
        assertEquals(HttpStatusCode.BadGateway, postScan({ _, _, _ -> error("down") }, """{"image":"AAAA"}""").first)
        assertEquals(HttpStatusCode.ServiceUnavailable, postScan(null, """{"image":"AAAA"}""").first)
        assertFalse(postScan({ _, _, _ -> error("down") }, """{"image":"AAAA"}""").second.contains("down"))
    }

    @Test
    fun `save endpoint persists custom multi-time routines and enforces double-check for medium or low confidence`() = runBlocking {
        val store = newStore()
        val scanOut = recordScan(
            store,
            parseScan("""{"legibility":"clear_handwriting","medicines":[{"name":"Dolo","dose":"650 mg","times":["08:00"],"confidence":"medium"}]}""")!!,
            "2026-12-19T10:00:00Z",
        )
        testApplication {
            application {
                saathiModule(store, Agent("offline", null))
                ocrModule(UserStores.single(store), emptyMap()) { _, _, _ -> answer }
            }

            // Medium confidence without userVerified must be blocked with 400
            val blocked = client.post("/api/prescription/save") {
                contentType(ContentType.Application.Json)
                setBody("""{"prescriptionName":"Fever Rx","pendingActionId":"${scanOut.pending.id}","scanConfidence":"medium","userVerified":false,"medicines":[{"name":"Dolo","dose":"650 mg","timesPerDay":3,"times":["08:00","14:00","21:00"]}]}""")
            }
            assertEquals(HttpStatusCode.BadRequest, blocked.status)

            // Same request with userVerified=true succeeds and stores edited 3 daily times
            val ok = client.post("/api/prescription/save") {
                contentType(ContentType.Application.Json)
                setBody("""{"prescriptionName":"Fever Rx","pendingActionId":"${scanOut.pending.id}","scanConfidence":"medium","scanConfidenceScore":62,"userVerified":true,"medicines":[{"name":"Dolo","dose":"650 mg","timesPerDay":3,"times":["08:00","14:00","21:00"],"instructions":"after food","durationDays":5}]}""")
            }
            assertEquals(HttpStatusCode.OK, ok.status)

            // Manual routine creation without prior OCR scan succeeds directly
            val manual = client.post("/api/prescription/save") {
                contentType(ContentType.Application.Json)
                setBody("""{"prescriptionName":"Eye Drops","scanConfidence":"manual","medicines":[{"name":"Refresh Tears","dose":"1 drop","timesPerDay":4,"times":["07:30","12:00","17:30","22:00"],"durationDays":15}]}""")
            }
            assertEquals(HttpStatusCode.OK, manual.status)

            // Invalid time rejects cleanly
            val badTime = client.post("/api/prescription/save") {
                contentType(ContentType.Application.Json)
                setBody("""{"scanConfidence":"manual","medicines":[{"name":"TestMed","times":["99:00"]}]}""")
            }
            assertEquals(HttpStatusCode.BadRequest, badTime.status)
        }

        val db = store.read()
        val dolo = db.medicines.first { it.name == "Dolo" }
        assertEquals(listOf("08:00", "14:00", "21:00"), dolo.times)
        assertEquals(5, dolo.stockDays)
        assertEquals("confirmed", db.pendingActions.first { it.id == scanOut.pending.id }.status)
        assertTrue(db.medicines.any { it.name == "Refresh Tears" && it.times.size == 4 })
    }
}

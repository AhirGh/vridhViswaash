package app.saathi.server

import app.saathi.server.live.LiveSession
import app.saathi.server.ocr.parseScan
import app.saathi.server.ocr.summaryOf
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class LanguageTest {
    private fun propose(store: Store, lang: Lang?): String {
        val doc = store.read().doctors[0]
        val ctx = if (lang == null) ToolCtx(store, "c", 0) else ToolCtx(store, "c", 0, lang)
        runTool("propose_appointment", obj("doctor_id" to doc.id, "slot" to doc.slots[0]), ctx)
        return store.read().pendingActions.last().summary
    }

    @Test
    fun `the yes card is in English when no language is given, as before`() {
        val store = newStore()
        val doc = store.read().doctors[0]
        val s = propose(store, null)
        assertEquals("Book ${doc.name} (${doc.specialty}) on ${formatSlot(doc.slots[0])} at ${doc.clinic}, ${doc.area}. Fee ₹${doc.fee}.", s)
    }

    @Test
    fun `the yes card for a booking is written in Hindi and in Bangla, with the doctor and the fee`() {
        val doc = newStore().read().doctors[0]
        val hi = propose(newStore(), Lang.HI)
        val bn = propose(newStore(), Lang.BN)
        assertTrue(hi.contains("अपॉइंटमेंट") && hi.contains(doc.name) && hi.contains("₹${doc.fee}"))
        assertTrue(bn.contains("অ্যাপয়েন্টমেন্ট") && bn.contains(doc.name) && bn.contains("₹${doc.fee}"))
        assertNotEquals(hi, bn)
    }

    @Test
    fun `the yes card for a medicine order follows the language`() {
        val store = newStore()
        val p = store.read().products[0]
        val ctx = ToolCtx(store, "c", 0, Lang.BN)
        runTool("propose_medicine_order", obj("items" to listOf(obj("product_id" to p.id, "quantity" to 2))), ctx)
        val summary = store.read().pendingActions.last().summary
        assertTrue(summary.contains("অর্ডার") && summary.contains(p.name))
    }

    @Test
    fun `the scan card follows the language, and English is unchanged`() {
        val r = parseScan("""{"medicines":[{"name":"Amlodipine","dose":"5 mg","times":["08:00"]}]}""")!!
        assertTrue(summaryOf(r).startsWith("Add 1 medicine from the prescription"))
        assertTrue(summaryOf(r, Lang.HI).contains("दवा") && summaryOf(r, Lang.HI).contains("Amlodipine"))
        assertTrue(summaryOf(r, Lang.BN).contains("ওষুধ") && summaryOf(r, Lang.BN).contains("Amlodipine"))
    }

    @Test
    fun `live talk writes the yes card in the call's language`() = runBlocking {
        val store = newStore()
        val doc = store.read().doctors[0]
        val s = LiveSession(store, Lang.BN, { }, { }, { 0L }) { }
        s.onUpstream("""{"toolCall":{"functionCalls":[{"id":"c1","name":"propose_appointment","args":{"doctor_id":"${doc.id}","slot":"${doc.slots[0]}"}}]}}""")
        assertTrue(store.read().pendingActions.single().summary.contains("অ্যাপয়েন্টমেন্ট"))
    }

    @Test
    fun `the account remembers the language, and only writes when it changed`() {
        val store = newStore()
        assertEquals(Lang.BN, store.read().elder.language)
        rememberLanguage(store, Lang.HI)
        assertEquals(Lang.HI, store.read().elder.language)
        assertEquals(Lang.HI, store.read().settings.language)
        rememberLanguage(store, Lang.HI)
        assertEquals(Lang.HI, store.read().elder.language)
    }

    private fun app(store: Store = newStore(), block: suspend ApplicationTestBuilder.() -> Unit) = runBlocking {
        testApplication {
            application { saathiModule(store, Agent("offline", null)) }
            block()
        }
    }

    private suspend fun ApplicationTestBuilder.postJson(path: String, body: String) =
        client.post(path) { contentType(ContentType.Application.Json); setBody(body) }

    @Test
    fun `the settings endpoint saves en, hi or bn for the account and refuses anything else`() {
        val store = newStore()
        app(store) {
            assertEquals(HttpStatusCode.OK, postJson("/api/settings", """{"language":"en"}""").status)
            assertEquals(Lang.EN, store.read().elder.language)
            val state = SaathiJson.parseToJsonElement(client.get("/api/state").bodyAsText()).jsonObject
            assertEquals("en", state["elder"]!!.jsonObject["language"]!!.jsonPrimitive.content)
            assertEquals(HttpStatusCode.BadRequest, postJson("/api/settings", """{"language":"fr"}""").status)
            // No language given: nothing changes.
            assertEquals(HttpStatusCode.OK, postJson("/api/settings", "{}").status)
            assertEquals(Lang.EN, store.read().elder.language)
        }
        assertEquals(Lang.EN, store.read().elder.language)
    }

    @Test
    fun `talking in a language makes the account remember it`() {
        val store = newStore()
        app(store) { postJson("/api/talk", """{"text":"doctor","lang":"hi"}""") }
        assertEquals(Lang.HI, store.read().elder.language)
    }

    @Test
    fun `a Hindi request gets a Hindi yes card`() {
        val store = newStore()
        app(store) { postJson("/api/talk", """{"text":"doctor","lang":"hi"}""") }
        val summary = store.read().pendingActions.single().summary
        assertTrue(summary.contains("अपॉइंटमेंट"))
    }
}

package app.saathi.server

import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject

class ShortcutTest {
    /** A store with a doctor booking waiting for her yes in a fresh conversation (turn 1). */
    private fun waiting(): Triple<Store, Conversation, String> {
        val store = newStore()
        val conv = newConversation()
        val doc = store.read().doctors[0]
        val out = runTool("propose_appointment", obj("doctor_id" to doc.id, "slot" to doc.slots[0]), ToolCtx(store, conv.id, 1))
        conv.turn = 1
        return Triple(store, conv, out.result.str("pending_action_id"))
    }

    @Test
    fun `a clear yes books it without the AI and gives the answer in her language`() {
        for ((text, lang) in listOf("yes" to Lang.EN, "haan" to Lang.HI, "হ্যাঁ" to Lang.BN, "haan kar do na" to Lang.HI)) {
            val (store, conv, _) = waiting()
            val r = shortcutAnswer(conv, text, lang, store)
            assertNotNull(r, text)
            assertEquals("shortcut", r.mode)
            assertEquals(1, store.read().appointments.size, text)
            assertTrue(r.actions.any { it is ClientAction.Done }, text)
            if (lang == Lang.BN) assertTrue(Regex("[\\u0980-\\u09FF]").containsMatchIn(r.reply))
        }
    }

    @Test
    fun `a clear no cancels it`() {
        for (text in listOf("no", "না", "nahi")) {
            val (store, conv, id) = waiting()
            val r = shortcutAnswer(conv, text, Lang.EN, store)
            assertNotNull(r, text)
            assertEquals(0, store.read().appointments.size)
            assertEquals("cancelled", store.read().pendingActions.first { it.id == id }.status)
        }
    }

    @Test
    fun `unclear text, no waiting card, or another conversation's card returns null`() {
        val (store, conv, _) = waiting()
        assertNull(shortcutAnswer(conv, "what is the fee?", Lang.EN, store))
        assertEquals(0, store.read().appointments.size)

        val other = newConversation()
        assertNull(shortcutAnswer(other, "yes", Lang.EN, store))

        val empty = newStore()
        assertNull(shortcutAnswer(newConversation(), "yes", Lang.EN, empty))
    }

    @Test
    fun `the exchange is added to the AI history so later turns have context`() {
        val (store, conv, _) = waiting()
        shortcutAnswer(conv, "yes", Lang.EN, store)
        assertEquals(listOf("user", "model"), conv.contents.map { it.role })
        assertEquals(listOf("user", "assistant"), conv.claude.map { it.role })
        assertEquals("yes", conv.contents[0].parts[0].text)
    }

    private fun talk(store: Store, agent: Agent, body: String): Pair<HttpStatusCode, String> = runBlocking {
        var out: Pair<HttpStatusCode, String>? = null
        testApplication {
            application { saathiModule(store, agent) }
            val r = client.post("/api/talk") { contentType(ContentType.Application.Json); setBody(body) }
            out = r.status to r.bodyAsText()
        }
        out!!
    }

    @Test
    fun `the talk route answers a yes without calling the AI`() {
        val store = newStore()
        val doc = store.read().doctors[0]
        runTool("propose_appointment", obj("doctor_id" to doc.id, "slot" to doc.slots[0]), ToolCtx(store, "convX", 0))
        var aiCalls = 0
        val agent = Agent("fake") { _, _, _, _ -> aiCalls++; error("the AI must not be called for a plain yes") }

        val (status, body) = talk(store, agent, """{"conversationId":"convX","text":"haan","lang":"hi"}""")
        assertEquals(HttpStatusCode.OK, status)
        assertEquals("shortcut", SaathiJson.parseToJsonElement(body).jsonObject.str("mode"))
        assertEquals(0, aiCalls)
        assertEquals(1, store.read().appointments.size)
    }

    @Test
    fun `the talk route still sends a real question to the AI`() {
        val store = newStore()
        val doc = store.read().doctors[0]
        runTool("propose_appointment", obj("doctor_id" to doc.id, "slot" to doc.slots[0]), ToolCtx(store, "convY", 0))
        var aiCalls = 0
        val agent = Agent("fake") { _, _, _, _ -> aiCalls++; AgentReply("the fee is 500 rupees", emptyList(), "fake") }

        val (_, body) = talk(store, agent, """{"conversationId":"convY","text":"how much is the fee?","lang":"en"}""")
        assertEquals("fake", SaathiJson.parseToJsonElement(body).jsonObject.str("mode"))
        assertEquals(1, aiCalls)
        assertEquals(0, store.read().appointments.size)
    }
}

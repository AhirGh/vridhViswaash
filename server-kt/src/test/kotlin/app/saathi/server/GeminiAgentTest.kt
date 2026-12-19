package app.saathi.server

import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject

class GeminiAgentTest {
    private lateinit var store: Store
    private lateinit var conv: Conversation

    @BeforeTest
    fun setUp() {
        store = newStore()
        conv = newConversation()
    }

    private fun call(name: String, args: JsonObject) = GPart(functionCall = GFunctionCall(name, args))
    private fun reply(vararg parts: GPart, finish: String = "STOP") =
        GenerateResponse(listOf(GCandidate(GContent("model", parts.toList()), finish)))

    private class Fake(script: List<GenerateResponse>) : GeminiTransport {
        val queue = ArrayDeque(script)
        val requests = mutableListOf<Pair<String, GenerateRequest>>()
        override suspend fun generate(model: String, request: GenerateRequest): GenerateResponse {
            requests += model to request.copy(contents = request.contents.toList())
            return queue.removeFirstOrNull() ?: error("script ran out")
        }
    }

    private fun turn(text: String, lang: Lang, t: GeminiTransport, model: String = "m") =
        runBlocking { geminiTurn(conv, text, lang, store, t, model) }

    @Test
    fun `runs a tool then returns the final text and the actions`() {
        val f = Fake(listOf(reply(call("call_contact", obj("name" to "Arjun"))), reply(GPart(text = "Calling Arjun now."))))
        val r = turn("call my son", Lang.EN, f)
        assertEquals("Calling Arjun now.", r.reply)
        assertEquals("gemini", r.mode)
        assertEquals("Arjun", (r.actions[0] as ClientAction.Call).name)
        val last = f.requests[1].second.contents.last()
        assertEquals("user", last.role)
        assertEquals("call_contact", last.parts[0].functionResponse!!.name)
    }

    @Test
    fun `returns all tool results of one response in one user turn`() {
        val f = Fake(
            listOf(
                reply(call("get_today", obj()), call("find_doctors", obj("query" to "knee"))),
                reply(GPart(text = "ok")),
            ),
        )
        turn("knee doctor", Lang.EN, f)
        assertEquals(2, f.requests[1].second.contents.last().parts.size)
    }

    @Test
    fun `sends model, 15 tools, system prompt with her language and the user text`() {
        val f = Fake(listOf(reply(GPart(text = "নমস্কার"))))
        turn("hello", Lang.BN, f, "gemini-x")
        val (model, req) = f.requests[0]
        assertEquals("gemini-x", model)
        assertEquals(15, req.tools[0].functionDeclarations.size)
        assertTrue(req.systemInstruction.parts[0].text!!.contains("Bangla"))
        assertEquals("hello", req.contents[0].parts[0].text)
        // no-argument tools omit their schema; others use Gemini's uppercase type names
        assertEquals(null, req.tools[0].functionDeclarations.first { it.name == "get_today" }.parameters)
        assertEquals("OBJECT", (req.tools[0].functionDeclarations.first { it.name == "find_doctors" }.parameters!!["type"] as kotlinx.serialization.json.JsonPrimitive).content)
    }

    @Test
    fun `a safety block gives the safe reply`() {
        val f = Fake(listOf(reply(finish = "SAFETY")))
        assertTrue(turn("x", Lang.EN, f).reply.contains("call your family"))
    }

    @Test
    fun `when Gemini fails the offline agent answers and history is rolled back`() {
        val failing = GeminiTransport { _, _ -> error("quota") }
        val r = turn("call arjun", Lang.EN, failing)
        assertEquals("offline", r.mode)
        assertEquals("Arjun", (r.actions[0] as ClientAction.Call).name)
        assertEquals(0, conv.contents.size)
    }

    @Test
    fun `a booking proposed in one turn is confirmed in the next`() {
        val doc = store.read().doctors[0]
        val first = Fake(listOf(reply(call("propose_appointment", obj("doctor_id" to doc.id, "slot" to doc.slots[0]))), reply(GPart(text = "Shall I book?"))))
        val r1 = turn("book dr sen", Lang.EN, first)
        val pendingId = (r1.actions[0] as ClientAction.Confirm).pending.id
        val second = Fake(listOf(reply(call("confirm_pending_action", obj("pending_action_id" to pendingId))), reply(GPart(text = "Booked."))))
        turn("yes", Lang.EN, second)
        assertEquals(1, store.read().appointments.size)
    }
}

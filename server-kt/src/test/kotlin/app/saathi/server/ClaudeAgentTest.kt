package app.saathi.server

import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject

class ClaudeAgentTest {
    private lateinit var store: Store
    private lateinit var conv: Conversation

    @BeforeTest
    fun setUp() {
        store = newStore()
        conv = newConversation()
    }

    private class Fake(script: List<ClaudeResponse>) : ClaudeTransport {
        val queue = ArrayDeque(script)
        val sent = mutableListOf<Pair<String, List<ClaudeMsg>>>()
        override fun send(system: String, messages: List<ClaudeMsg>): ClaudeResponse {
            sent += system to messages.toList()
            return queue.removeFirstOrNull() ?: error("script ran out")
        }
    }

    private fun use(id: String, name: String, input: JsonObject) = ClaudeBlock.ToolUse(id, name, input)
    private fun turn(text: String, lang: Lang, t: ClaudeTransport) = runBlocking { claudeTurn(conv, text, lang, store, t) }

    @Test
    fun `runs a tool then returns the final text and the collected actions`() {
        val f = Fake(
            listOf(
                ClaudeResponse("tool_use", listOf(use("t1", "call_contact", obj("name" to "Arjun")))),
                ClaudeResponse("end_turn", listOf(ClaudeBlock.Text("Calling Arjun now."))),
            ),
        )
        val r = turn("call my son", Lang.EN, f)
        assertEquals("Calling Arjun now.", r.reply)
        assertEquals("claude", r.mode)
        assertEquals("Arjun", (r.actions[0] as ClientAction.Call).name)
        val last = f.sent[1].second.last()
        assertEquals("user", last.role)
        assertEquals("t1", (last.blocks[0] as ClaudeBlock.ToolResult).toolUseId)
    }

    @Test
    fun `returns every tool result of one response in a single user message`() {
        val f = Fake(
            listOf(
                ClaudeResponse("tool_use", listOf(use("a", "get_today", obj()), use("b", "find_doctors", obj("query" to "knee")))),
                ClaudeResponse("end_turn", listOf(ClaudeBlock.Text("ok"))),
            ),
        )
        turn("knee doctor", Lang.EN, f)
        assertEquals(listOf("a", "b"), f.sent[1].second.last().blocks.map { (it as ClaudeBlock.ToolResult).toolUseId })
    }

    @Test
    fun `puts her language in the system text and the user words first`() {
        val f = Fake(listOf(ClaudeResponse("end_turn", listOf(ClaudeBlock.Text("নমস্কার")))))
        turn("hello", Lang.BN, f)
        val (system, msgs) = f.sent[0]
        assertTrue(system.contains("Bangla"))
        assertEquals("hello", (msgs[0].blocks[0] as ClaudeBlock.Text).text)
    }

    @Test
    fun `a refusal gives a safe spoken reply`() {
        val f = Fake(listOf(ClaudeResponse("refusal", emptyList())))
        val r = turn("something odd", Lang.EN, f)
        assertTrue(r.reply.contains("call your family"))
        assertEquals("claude", r.mode)
    }

    @Test
    fun `when Claude fails the offline agent answers and history is rolled back`() {
        val failing = ClaudeTransport { _, _ -> error("network down") }
        val r = turn("call arjun", Lang.EN, failing)
        assertEquals("offline", r.mode)
        assertEquals("Arjun", (r.actions[0] as ClientAction.Call).name)
        assertEquals(0, conv.claude.size)
    }

    @Test
    fun `a booking proposed in one turn is confirmed by the model in the next`() {
        val doc = store.read().doctors[0]
        val first = Fake(
            listOf(
                ClaudeResponse("tool_use", listOf(use("p", "propose_appointment", obj("doctor_id" to doc.id, "slot" to doc.slots[0])))),
                ClaudeResponse("end_turn", listOf(ClaudeBlock.Text("Shall I book?"))),
            ),
        )
        val r1 = turn("book dr sen", Lang.EN, first)
        val pendingId = (r1.actions[0] as ClientAction.Confirm).pending.id
        val second = Fake(
            listOf(
                ClaudeResponse("tool_use", listOf(use("c", "confirm_pending_action", obj("pending_action_id" to pendingId)))),
                ClaudeResponse("end_turn", listOf(ClaudeBlock.Text("Booked."))),
            ),
        )
        turn("yes", Lang.EN, second)
        assertEquals(1, store.read().appointments.size)
    }
}

package app.saathi.server

import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OfflineAgentTest {
    private lateinit var store: Store

    @BeforeTest
    fun setUp() { store = newStore() }

    private fun turn(text: String, lang: Lang, n: Int) = offlineTurn(text, lang, ctx(store, n))

    @Test
    fun `call arjun starts a call`() {
        val r = turn("please call arjun", Lang.EN, 1)
        assertEquals("offline", r.mode)
        assertEquals("Arjun", (r.actions[0] as ClientAction.Call).name)
    }

    @Test
    fun `help phrases raise SOS`() {
        for (text in listOf("help me", "bachao", "বাঁচাও", "मदद करो", "I fell down")) {
            val s = newStore()
            val r = offlineTurn(text, Lang.BN, ToolCtx(s, "c1", 1))
            assertTrue(r.actions[0] is ClientAction.Sos, text)
            assertEquals("open", s.read().alerts[0].status)
        }
    }

    @Test
    fun `asking for a knee doctor proposes Dr Mukherjee`() {
        val r = turn("I need a doctor for my knee", Lang.EN, 1)
        val a = r.actions[0] as ClientAction.Confirm
        assertTrue(a.pending.summary.contains("Dr. Mukherjee"))
    }

    @Test
    fun `yes after a proposal confirms it`() {
        for (yes in listOf("haan", "হ্যাঁ", "হ্যা", "ji theek hai", "yes please")) {
            val s = newStore()
            offlineTurn("doctor", Lang.EN, ToolCtx(s, "c1", 1))
            val r = offlineTurn(yes, Lang.EN, ToolCtx(s, "c1", 2))
            assertEquals(1, s.read().appointments.size, yes)
            assertTrue(r.actions.any { it is ClientAction.Done }, yes)
        }
    }

    @Test
    fun `haan kar do na confirms rather than cancels`() {
        turn("doctor", Lang.EN, 1)
        turn("haan kar do na", Lang.HI, 2)
        assertEquals(1, store.read().appointments.size)
    }

    @Test
    fun `no after a proposal cancels it`() {
        for (no in listOf("no", "না", "nahi", "na rehne do")) {
            val s = newStore()
            offlineTurn("doctor", Lang.EN, ToolCtx(s, "c1", 1))
            offlineTurn(no, Lang.EN, ToolCtx(s, "c1", 2))
            assertEquals(0, s.read().appointments.size, no)
            assertEquals("cancelled", s.read().pendingActions[0].status, no)
        }
    }

    @Test
    fun `medicine words list todays medicines`() {
        for (text in listOf("dawai", "ওষুধ", "my medicines")) {
            val r = turn(text, Lang.EN, 1)
            assertTrue(r.reply.contains("Metformin"), text)
        }
    }

    @Test
    fun `order my bp tablets proposes Amlodipine`() {
        val r = turn("order my bp tablets", Lang.EN, 1)
        val a = r.actions[0] as ClientAction.Confirm
        assertTrue(a.pending.summary.contains("Amlodipine"))
    }

    @Test
    fun `unknown request gets a help reply in Bangla`() {
        val r = turn("what is the weather", Lang.BN, 1)
        assertEquals(0, r.actions.size)
        assertTrue(Regex("[\\u0980-\\u09FF]").containsMatchIn(r.reply))
    }
}

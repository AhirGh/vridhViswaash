package app.saathi.server

import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int

class ToolsTest {
    private lateinit var store: Store

    @BeforeTest
    fun setUp() { store = newStore() }

    private fun call(name: String, input: JsonObject, turn: Int, conv: String = "c1") = runTool(name, input, ctx(store, turn, conv))

    private fun proposeFirstSlot(turn: Int = 1): Triple<Doctor, String, ToolOutcome> {
        val doc = store.read().doctors[0]
        val slot = doc.slots[0]
        return Triple(doc, slot, call("propose_appointment", obj("doctor_id" to doc.id, "slot" to slot), turn))
    }

    private fun pendingId(o: ToolOutcome) = o.result.str("pending_action_id")

    @Test
    fun `every tool is declared with a closed schema`() {
        assertEquals(15, TOOL_DEFS.size)
        for (t in TOOL_DEFS) assertEquals(JsonPrimitive(false), t.schema["additionalProperties"])
    }

    @Test
    fun `propose then confirm in a later turn books it and removes the slot`() {
        val (_, slot, out) = proposeFirstSlot(1)
        assertFalse(out.isError)
        assertTrue(out.actions[0] is ClientAction.Confirm)
        val c = call("confirm_pending_action", obj("pending_action_id" to pendingId(out)), 2)
        assertFalse(c.isError)
        val db = store.read()
        assertEquals(1, db.appointments.size)
        assertEquals(slot, db.appointments[0].time)
        assertFalse(slot in db.doctors[0].slots)
        assertTrue(db.feed.any { it.kind == "appointment" })
    }

    @Test
    fun `confirm in the same turn as the proposal is refused`() {
        val (_, _, out) = proposeFirstSlot(1)
        val c = call("confirm_pending_action", obj("pending_action_id" to pendingId(out)), 1)
        assertTrue(c.isError)
        assertEquals(0, store.read().appointments.size)
    }

    @Test
    fun `confirm from another conversation is refused`() {
        val (_, _, out) = proposeFirstSlot(1)
        val c = call("confirm_pending_action", obj("pending_action_id" to pendingId(out)), 5, "other")
        assertTrue(c.isError)
    }

    @Test
    fun `a taken or past slot is refused`() {
        val doc = store.read().doctors[0]
        val past = call("propose_appointment", obj("doctor_id" to doc.id, "slot" to "2026-12-17T05:00:00Z"), 1)
        assertTrue(past.isError)

        val (_, slot, out) = proposeFirstSlot(1)
        confirmPending(store, pendingId(out), ConfirmBy.Button)
        val again = call("propose_appointment", obj("doctor_id" to doc.id, "slot" to slot), 3)
        assertTrue(again.isError)
    }

    @Test
    fun `button confirm works any time`() {
        val (_, _, out) = proposeFirstSlot(1)
        val c = confirmPending(store, pendingId(out), ConfirmBy.Button)
        assertFalse(c.isError)
        assertEquals(1, store.read().appointments.size)
    }

    @Test
    fun `a cancelled action cannot be confirmed`() {
        val (_, _, out) = proposeFirstSlot(1)
        cancelPending(store, pendingId(out))
        val c = confirmPending(store, pendingId(out), ConfirmBy.Button)
        assertTrue(c.isError)
        assertEquals(0, store.read().appointments.size)
    }

    @Test
    fun `find_doctors ranks the knee doctor first for knee pain`() {
        val out = call("find_doctors", obj("query" to "knee pain"), 1)
        assertEquals("Dr. Mukherjee", out.result.arr("doctors")[0].str("name"))
    }

    @Test
    fun `order total is the sum of price times quantity and confirm places the order`() {
        val out = call(
            "propose_medicine_order",
            obj("items" to listOf(obj("product_id" to "p_amlo", "quantity" to 2), obj("product_id" to "p_para", "quantity" to 1))),
            1,
        )
        assertFalse(out.isError)
        assertEquals(110, (out.result["total_rupees"] as JsonPrimitive).int)
        confirmPending(store, pendingId(out), ConfirmBy.Button)
        val db = store.read()
        assertEquals(1, db.orders.size)
        assertEquals(110, db.orders[0].total)
    }

    @Test
    fun `unknown product is refused`() {
        val out = call("propose_medicine_order", obj("items" to listOf(obj("product_id" to "p_nope", "quantity" to 1))), 1)
        assertTrue(out.isError)
    }

    @Test
    fun `search finds her BP tablets for bp`() {
        val out = call("search_medicines", obj("query" to "bp tablets"), 1)
        assertEquals("p_amlo", out.result.arr("products")[0].str("product_id"))
    }

    private fun dose(out: ToolOutcome, medicineId: String, time: String): String =
        out.result.arr("medicines").first { it.str("medicine_id") == medicineId }.arr("doses").first { it.str("time") == time }.str("status")

    @Test
    fun `get_today shows dose status and marking taken twice keeps one log`() {
        assertEquals("due", dose(call("get_today", obj(), 1), "m_metf", "20:00"))
        call("mark_medicine_taken", obj("medicine_id" to "m_metf", "time" to "20:00"), 1)
        call("mark_medicine_taken", obj("medicine_id" to "m_metf", "time" to "20:00"), 1)
        assertEquals(1, store.read().doseLogs.count { it.status == "taken" })
        assertEquals("taken", dose(call("get_today", obj(), 2), "m_metf", "20:00"))
    }

    @Test
    fun `call_contact finds Arjun case-insensitively`() {
        val out = call("call_contact", obj("name" to "ARJUN"), 1)
        assertEquals(ClientAction.Call("Arjun", "+910000000001"), out.actions[0])
    }

    @Test
    fun `call_contact finds the son by relation`() {
        val out = call("call_contact", obj("name" to "my son"), 1)
        assertEquals("Arjun", (out.actions[0] as ClientAction.Call).name)
    }

    @Test
    fun `send_sos opens an alert and an urgent feed event`() {
        val out = call("send_sos", obj("reason" to "I fell in the bathroom"), 1)
        val db = store.read()
        assertEquals("open", db.alerts[0].status)
        assertTrue(db.feed.any { it.kind == "sos" && it.severity == "urgent" })
        assertTrue(out.actions[0] is ClientAction.Sos)
    }

    @Test
    fun `save_checkin stores one check-in per day`() {
        call("save_checkin", obj("sleep" to "poor", "pain" to "knee", "mood" to "a little low", "notes" to ""), 1)
        call("save_checkin", obj("sleep" to "ok", "pain" to "knee", "mood" to "better", "notes" to ""), 2)
        val db = store.read()
        assertEquals(1, db.checkins.size)
        assertEquals("better", db.checkins[0].mood)
    }

    @Test
    fun `unknown tool returns an error`() {
        assertTrue(call("make_tea", obj(), 1).isError)
    }
}

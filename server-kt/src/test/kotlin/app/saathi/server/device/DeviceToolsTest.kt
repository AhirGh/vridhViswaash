package app.saathi.server.device

import app.saathi.server.ClientAction
import app.saathi.server.SaathiJson
import app.saathi.server.ToolOutcome
import app.saathi.server.ctx
import app.saathi.server.newStore
import app.saathi.server.obj
import app.saathi.server.str
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class DeviceToolsTest {
    private val store = newStore()

    @BeforeTest
    fun clean() = resetDeviceGate()

    private fun run(name: String, input: JsonObject, turn: Int = 1, conv: String = "c1"): ToolOutcome? =
        runDeviceTool(name, input, ctx(store, turn, conv))

    private fun device(o: ToolOutcome?): ClientAction.Device = o!!.actions.single() as ClientAction.Device

    @Test
    fun `every device tool has a closed schema and a declaration`() {
        assertEquals(10, DEVICE_TOOL_DEFS.size)
        for (t in DEVICE_TOOL_DEFS) assertEquals(JsonPrimitive(false), t.schema["additionalProperties"], t.name)
        val decl = deviceDeclarations().associateBy { it.name }
        assertEquals(DEVICE_TOOL_DEFS.map { it.name }.toSet(), decl.keys)
        assertNull(decl.getValue("open_camera").parameters, "a no-argument tool must leave out parameters for Gemini")
        assertNotNull(decl.getValue("open_app").parameters)
    }

    @Test
    fun `names do not clash with the normal tools`() {
        val normal = app.saathi.server.TOOL_DEFS.map { it.name }.toSet()
        assertTrue(DEVICE_TOOL_DEFS.none { it.name in normal })
    }

    @Test
    fun `a normal tool is not a device tool`() {
        assertNull(run("call_contact", obj("name" to "Arjun")))
        assertNull(run("get_today", obj()))
    }

    @Test
    fun `open app sends the name to the phone`() {
        val d = device(run("open_app", obj("app_name" to "  WhatsApp ")))
        assertEquals("open_app", d.command)
        assertEquals("WhatsApp", d.arg)
    }

    @Test
    fun `open app without a name is an error`() {
        assertTrue(run("open_app", obj("app_name" to "  "))!!.isError)
    }

    @Test
    fun `torch on and off, anything else is refused`() {
        assertEquals("on", device(run("set_torch", obj("state" to "ON"))).arg)
        assertEquals("off", device(run("set_torch", obj("state" to "off"))).arg)
        assertTrue(run("set_torch", obj("state" to "blink"))!!.isError)
    }

    @Test
    fun `camera opens`() {
        assertEquals("camera", device(run("open_camera", obj())).command)
    }

    @Test
    fun `a saved contact is looked up on the phone`() {
        val d = device(run("call_saved_contact", obj("name" to "Sharma uncle")))
        assertEquals("call_contact", d.command)
        assertEquals("Sharma uncle", d.arg)
        assertTrue(run("call_saved_contact", obj("name" to ""))!!.isError)
    }

    @Test
    fun `number is read back first and only called after her yes in a later turn`() {
        val first = run("call_number", obj("number" to "98300 12345", "confirmed" to false), turn = 3)!!
        assertTrue(first.actions.isEmpty())
        assertEquals("9 8 3 0 0 1 2 3 4 5", first.result.str("number"))

        // Same turn: she has not answered yet.
        val same = run("call_number", obj("number" to "9830012345", "confirmed" to true), turn = 3)!!
        assertTrue(same.isError)
        assertTrue(same.actions.isEmpty())

        val later = run("call_number", obj("number" to "9830012345", "confirmed" to true), turn = 4)!!
        assertFalse(later.isError)
        val d = device(later)
        assertEquals("call_number", d.command)
        assertEquals("9830012345", d.arg)
    }

    @Test
    fun `confirming without a read back is refused`() {
        val out = run("call_number", obj("number" to "9830012345", "confirmed" to true), turn = 5)!!
        assertTrue(out.isError)
        assertTrue(out.actions.isEmpty())
    }

    @Test
    fun `confirming a different number than the one read back is refused`() {
        run("call_number", obj("number" to "9830012345", "confirmed" to false), turn = 1)
        val out = run("call_number", obj("number" to "9830099999", "confirmed" to true), turn = 2)!!
        assertTrue(out.isError)
        assertTrue(out.actions.isEmpty())
    }

    @Test
    fun `a confirmation works once only`() {
        run("call_number", obj("number" to "9830012345", "confirmed" to false), turn = 1)
        assertFalse(run("call_number", obj("number" to "9830012345", "confirmed" to true), turn = 2)!!.isError)
        assertTrue(run("call_number", obj("number" to "9830012345", "confirmed" to true), turn = 3)!!.isError)
    }

    @Test
    fun `another conversation cannot use my read back`() {
        run("call_number", obj("number" to "9830012345", "confirmed" to false), turn = 1, conv = "a")
        assertTrue(run("call_number", obj("number" to "9830012345", "confirmed" to true), turn = 2, conv = "b")!!.isError)
    }

    @Test
    fun `emergency numbers dial at once`() {
        val d = device(run("call_number", obj("number" to "112", "confirmed" to false)))
        assertEquals("112", d.arg)
    }

    @Test
    fun `dial codes and junk are refused`() {
        for (bad in listOf("*#06#", "*401*9830012345#", "12345", "abc", "", "+", "1234567890123456", "98300#12345")) {
            assertNull(cleanNumber(bad), bad)
        }
        assertTrue(run("call_number", obj("number" to "*#21#", "confirmed" to false))!!.isError)
    }

    @Test
    fun `numbers are cleaned`() {
        assertEquals("9830012345", cleanNumber("98300-12345"))
        assertEquals("+919830012345", cleanNumber(" +91 98300 12345 "))
        assertEquals("0332234567", cleanNumber("(033) 2234567"))
        assertNull(cleanNumber("911")) // three digits, not an emergency line of ours
    }

    // ---- batch 2 ----

    @Test
    fun `volume up down max, anything else refused`() {
        for (d in listOf("up", "down", "max")) assertEquals(d, device(run("set_volume", obj("direction" to d.uppercase()))).arg)
        assertEquals("volume", device(run("set_volume", obj("direction" to "up"))).command)
        assertTrue(run("set_volume", obj("direction" to "loud"))!!.isError)
    }

    @Test
    fun `alarm time is checked and written HH MM with her label`() {
        val d = device(run("set_alarm", obj("time" to "6:30", "label" to "  temple  ")))
        assertEquals("alarm", d.command)
        assertEquals("06:30", d.arg)
        assertEquals("temple", d.text)
        assertEquals("23:59", device(run("set_alarm", obj("time" to "23:59", "label" to ""))).arg)
        assertEquals("00:00", device(run("set_alarm", obj("time" to "0:00", "label" to ""))).arg)
        for (bad in listOf("24:00", "7", "7:5", "seven", "", "12:60", "6:30pm")) {
            assertTrue(run("set_alarm", obj("time" to bad, "label" to ""))!!.isError, bad)
        }
    }

    @Test
    fun `timer minutes are limited`() {
        assertEquals("10", device(run("set_timer", obj("minutes" to 10))).arg)
        assertEquals("720", device(run("set_timer", obj("minutes" to 720))).arg)
        for (bad in listOf(0, -5, 721, 100000)) assertTrue(run("set_timer", obj("minutes" to bad))!!.isError, "$bad")
        assertTrue(run("set_timer", obj("minutes" to "soon"))!!.isError)
    }

    @Test
    fun `whatsapp to someone in the care circle carries their number and her words`() {
        val out = run("send_whatsapp", obj("name" to "son", "message" to "  Come on Sunday  "))!!
        assertFalse(out.isError)
        val d = device(out)
        assertEquals("whatsapp", d.command)
        assertEquals("Arjun", d.arg)
        assertEquals("+910000000001", d.phone)
        assertEquals("Come on Sunday", d.text)
        assertTrue("NOT sent" in out.result.str("say"))
    }

    @Test
    fun `whatsapp by circle name and by two word name`() {
        assertEquals("+910000000002", device(run("send_whatsapp", obj("name" to "Mrs Das", "message" to "hi"))).phone)
        assertEquals("+910000000001", device(run("send_whatsapp", obj("name" to "Arjun", "message" to "hi"))).phone)
    }

    @Test
    fun `whatsapp to a stranger leaves the number to the phone book, and Sonia is not the son`() {
        val d = device(run("send_whatsapp", obj("name" to "Sonia", "message" to "hello")))
        assertEquals("Sonia", d.arg)
        assertEquals("", d.phone)
    }

    @Test
    fun `whatsapp needs a name and a message and is trimmed`() {
        assertTrue(run("send_whatsapp", obj("name" to "", "message" to "hi"))!!.isError)
        assertTrue(run("send_whatsapp", obj("name" to "Arjun", "message" to "  "))!!.isError)
        val long = device(run("send_whatsapp", obj("name" to "Arjun", "message" to "x".repeat(900))))
        assertEquals(500, long.text.length)
    }

    @Test
    fun `notification bar has two panels`() {
        assertEquals("notifications", device(run("open_notification_bar", obj("panel" to "notifications"))).command)
        assertEquals("quick_settings", device(run("open_notification_bar", obj("panel" to "QUICK_SETTINGS"))).arg)
        assertTrue(run("open_notification_bar", obj("panel" to "wifi"))!!.isError)
    }

    @Test
    fun `the action reaches the phone as type device`() {
        val a = device(run("open_app", obj("app_name" to "YouTube")))
        val json = SaathiJson.encodeToJsonElement(ClientAction.serializer(), a).jsonObject
        assertEquals("device", json["type"]!!.jsonPrimitive.content)
        assertEquals("open_app", json["command"]!!.jsonPrimitive.content)
        assertEquals("YouTube", json["arg"]!!.jsonPrimitive.content)
    }
}

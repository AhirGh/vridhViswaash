package app.saathi.server.live

import app.saathi.server.ConfirmBy
import app.saathi.server.Lang
import app.saathi.server.SaathiJson
import app.saathi.server.Store
import app.saathi.server.ToolCtx
import app.saathi.server.confirmPending
import app.saathi.server.newStore
import app.saathi.server.obj
import app.saathi.server.runTool
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class LiveExtraTest {
    private fun session(upstream: MutableList<String>, store: Store) =
        LiveSession(store, Lang.EN, { upstream += it }, { }, { 0L }) { }

    @Test
    fun `setup asks Gemini to ignore quiet background voices and to wait while she thinks`() {
        val vad = buildSetup("m", "Kore", Lang.EN, "x").jsonObject["setup"]!!.jsonObject["realtimeInputConfig"]!!.jsonObject["automaticActivityDetection"]!!.jsonObject
        assertEquals("START_SENSITIVITY_LOW", vad["startOfSpeechSensitivity"]!!.jsonPrimitive.content)
        assertEquals("END_SENSITIVITY_LOW", vad["endOfSpeechSensitivity"]!!.jsonPrimitive.content)
    }

    @Test
    fun `a pause from the phone becomes an audio stream end`() = runBlocking {
        val up = mutableListOf<String>()
        session(up, newStore()).onPhonePause()
        assertTrue(up.single().contains("audioStreamEnd"))
    }

    @Test
    fun `what was said is kept in the voice log when the turn ends, newest first`() = runBlocking {
        val store = newStore()
        val s = session(mutableListOf(), store)
        s.onUpstream("""{"serverContent":{"inputTranscription":{"text":"I need "}}}""")
        s.onUpstream("""{"serverContent":{"inputTranscription":{"text":"a doctor"}}}""")
        s.onUpstream("""{"serverContent":{"outputTranscription":{"text":"Which doctor?"},"turnComplete":true}}""")
        val log = store.read().voiceLog
        assertEquals(listOf("assistant", "user"), log.map { it.role })
        assertEquals("I need a doctor", log[1].text)
        assertEquals("Which doctor?", log[0].text)
    }

    @Test
    fun `text said before the call ends without a turn end is saved by finish`() = runBlocking {
        val store = newStore()
        val s = session(mutableListOf(), store)
        s.onUpstream("""{"serverContent":{"inputTranscription":{"text":"goodbye"}}}""")
        s.finish()
        assertEquals("goodbye", store.read().voiceLog.single().text)
    }

    @Test
    fun `the voice log never grows past 300 lines`() {
        val store = newStore()
        val s = session(mutableListOf(), store)
        runBlocking {
            repeat(200) {
                s.onUpstream("""{"serverContent":{"inputTranscription":{"text":"a"},"outputTranscription":{"text":"b"},"turnComplete":true}}""")
            }
        }
        assertEquals(300, store.read().voiceLog.size)
    }
}

class NewToolsTest {
    private fun call(store: Store, name: String, vararg args: Pair<String, Any?>) = runTool(name, obj(*args), ToolCtx(store, "c1", 0))

    @Test
    fun `scanning a prescription by voice opens the camera screen on the phone`() {
        val out = call(newStore(), "open_prescription_scan")
        assertEquals("scan", SaathiJson.encodeToJsonElement(app.saathi.server.ClientAction.serializer(), out.actions.single()).jsonObject["type"]!!.jsonPrimitive.content)
    }

    @Test
    fun `snooze records later for a dose`() {
        val store = newStore()
        val med = store.read().medicines[0]
        val out = call(store, "snooze_medicine", "medicine_id" to med.id, "time" to med.times[0])
        assertEquals("snoozed", out.result["recorded"]!!.jsonPrimitive.content)
    }

    @Test
    fun `cancelling an appointment frees the slot and shows it as cancelled`() {
        val store = newStore()
        val doc = store.read().doctors[0]
        val slot = doc.slots[0]
        val propose = call(store, "propose_appointment", "doctor_id" to doc.id, "slot" to slot)
        confirmPending(store, store.read().pendingActions.single().id, ConfirmBy.Button)
        val id = store.read().appointments.single().id
        assertTrue(slot !in store.read().doctors[0].slots)
        assertTrue(!propose.isError)

        val out = call(store, "cancel_appointment", "appointment_id" to id)
        assertTrue(!out.isError)
        assertEquals("cancelled", store.read().appointments.single().status)
        assertTrue(slot in store.read().doctors[0].slots)
        assertTrue(call(store, "cancel_appointment", "appointment_id" to id).isError)
    }
}

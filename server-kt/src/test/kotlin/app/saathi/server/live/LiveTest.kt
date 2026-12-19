package app.saathi.server.live

import app.saathi.server.Lang
import app.saathi.server.NOW
import app.saathi.server.SaathiJson
import app.saathi.server.newStore
import app.saathi.server.obj
import java.util.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertContentEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class LiveProtocolTest {
    @Test
    fun `setup names the model, audio output, voice, language, tools and transcription`() {
        val setup = buildSetup("gemini-3.8-live", "Kore", Lang.BN, "You are Saathi.").jsonObject["setup"]!!.jsonObject
        assertEquals("models/gemini-3.8-live", setup["model"]!!.jsonPrimitive.content)
        val gen = setup["generationConfig"]!!.jsonObject
        assertEquals("AUDIO", gen["responseModalities"]!!.jsonArray.single().jsonPrimitive.content)
        val speech = gen["speechConfig"]!!.jsonObject
        assertEquals("bn", speech["languageCode"]!!.jsonPrimitive.content)
        assertEquals("Kore", speech["voiceConfig"]!!.jsonObject["prebuiltVoiceConfig"]!!.jsonObject["voiceName"]!!.jsonPrimitive.content)
        assertTrue(setup["systemInstruction"].toString().contains("You are Saathi."))
        val decls = setup["tools"]!!.jsonArray.single().jsonObject["functionDeclarations"]!!.jsonArray
        assertEquals(15, decls.size)
        assertTrue(decls.any { it.jsonObject["name"]!!.jsonPrimitive.content == "send_sos" })
        assertTrue("inputAudioTranscription" in setup && "outputAudioTranscription" in setup)
    }

    @Test
    fun `language codes per language`() {
        assertEquals("en-IN", liveLanguageCode(Lang.EN))
        assertEquals("hi", liveLanguageCode(Lang.HI))
        assertEquals("bn", liveLanguageCode(Lang.BN))
    }

    @Test
    fun `audio from the phone becomes a realtime input message`() {
        val msg = SaathiJson.parseToJsonElement(audioMessage(byteArrayOf(1, 2, 3))).jsonObject["realtimeInput"]!!.jsonObject["audio"]!!.jsonObject
        assertEquals("audio/pcm;rate=16000", msg["mimeType"]!!.jsonPrimitive.content)
        assertContentEquals(byteArrayOf(1, 2, 3), Base64.getDecoder().decode(msg["data"]!!.jsonPrimitive.content))
    }

    @Test
    fun `a server message with audio, transcripts and turn end gives all its events`() {
        val data = Base64.getEncoder().encodeToString(byteArrayOf(9, 8))
        val raw = """{"serverContent":{"modelTurn":{"parts":[{"inlineData":{"mimeType":"audio/pcm;rate=24000","data":"$data"}}]},
            "inputTranscription":{"text":"namaskar"},"outputTranscription":{"text":"hello"},"turnComplete":true}}"""
        val events = parseServerMessage(raw)
        assertContentEquals(byteArrayOf(9, 8), (events[0] as LiveEvent.Audio).pcm)
        assertEquals(LiveEvent.InputText("namaskar"), events[1])
        assertEquals(LiveEvent.OutputText("hello"), events[2])
        assertEquals(LiveEvent.TurnComplete, events[3])
    }

    @Test
    fun `setup complete, interrupted, go away and tool calls are recognised`() {
        assertEquals(listOf<LiveEvent>(LiveEvent.SetupComplete), parseServerMessage("""{"setupComplete":{}}"""))
        assertEquals(listOf<LiveEvent>(LiveEvent.Interrupted), parseServerMessage("""{"serverContent":{"interrupted":true}}"""))
        assertEquals(listOf<LiveEvent>(LiveEvent.GoAway), parseServerMessage("""{"goAway":{"timeLeft":"10s"}}"""))
        val calls = parseServerMessage("""{"toolCall":{"functionCalls":[{"id":"c1","name":"get_today","args":{}}]}}""")
        assertEquals("get_today", (calls.single() as LiveEvent.ToolCalls).calls.single().name)
        assertEquals("c1", (calls.single() as LiveEvent.ToolCalls).calls.single().id)
    }

    @Test
    fun `a message we cannot read gives no events and no crash`() {
        assertTrue(parseServerMessage("not json at all").isEmpty())
        assertTrue(parseServerMessage("""{"serverContent":"surprise"}""").isEmpty())
        assertTrue(parseServerMessage("[]").isEmpty())
    }

    @Test
    fun `tool answers carry the call id and name`() {
        val msg = toolResponseMessage(listOf(Triple("c1", "get_today", obj("output" to obj("ok" to true)))))
        val r = SaathiJson.parseToJsonElement(msg).jsonObject["toolResponse"]!!.jsonObject["functionResponses"]!!.jsonArray.single().jsonObject
        assertEquals("c1", r["id"]!!.jsonPrimitive.content)
        assertEquals("get_today", r["name"]!!.jsonPrimitive.content)
    }
}

class LiveSessionTest {
    private class Wire {
        val upstream = mutableListOf<String>()
        val phone = mutableListOf<PhoneOut>()
        var now = 1_000L
    }

    private fun session(wire: Wire, store: app.saathi.server.Store = newStore()) =
        LiveSession(store, Lang.EN, { wire.upstream += it }, { wire.phone += it }, { wire.now }) { }

    private fun Wire.phoneTypes(): List<String> =
        phone.filterIsInstance<PhoneOut.Json>().map { SaathiJson.parseToJsonElement(it.text).jsonObject["type"]!!.jsonPrimitive.content }

    private fun toolCall(id: String, name: String, args: String) =
        """{"toolCall":{"functionCalls":[{"id":"$id","name":"$name","args":$args}]}}"""

    private fun answerOf(wire: Wire, index: Int): JsonObject =
        SaathiJson.parseToJsonElement(wire.upstream[index]).jsonObject["toolResponse"]!!.jsonObject["functionResponses"]!!.jsonArray.single().jsonObject["response"]!!.jsonObject

    @Test
    fun `setup complete tells the phone it is ready and makes Saathi greet her by name`() = runBlocking {
        val w = Wire()
        session(w).onUpstream("""{"setupComplete":{}}""")
        assertEquals(listOf("ready"), w.phoneTypes())
        assertTrue(w.upstream.single().contains("Greet Kamala"))
    }

    @Test
    fun `microphone audio goes up and Saathi's voice comes down`() = runBlocking {
        val w = Wire()
        val s = session(w)
        s.onPhoneAudio(byteArrayOf(5, 6))
        assertTrue(w.upstream.single().contains("realtimeInput"))
        val data = Base64.getEncoder().encodeToString(byteArrayOf(7))
        s.onUpstream("""{"serverContent":{"modelTurn":{"parts":[{"inlineData":{"data":"$data"}}]}}}""")
        assertContentEquals(byteArrayOf(7), (w.phone.single() as PhoneOut.Audio).pcm)
    }

    @Test
    fun `transcripts, interruption and turn end are passed to the phone`() = runBlocking {
        val w = Wire()
        val s = session(w)
        s.onUpstream("""{"serverContent":{"inputTranscription":{"text":"hi"}}}""")
        s.onUpstream("""{"serverContent":{"outputTranscription":{"text":"hello"}}}""")
        s.onUpstream("""{"serverContent":{"interrupted":true}}""")
        s.onUpstream("""{"serverContent":{"turnComplete":true}}""")
        assertEquals(listOf("user", "model", "interrupted", "turn"), w.phoneTypes())
    }

    @Test
    fun `a tool call runs the real tool, answers Gemini and shows the phone the yes-no card`() = runBlocking {
        val store = newStore()
        val doc = store.read().doctors[0]
        val w = Wire()
        val s = session(w, store)
        s.onUpstream(toolCall("c1", "propose_appointment", """{"doctor_id":"${doc.id}","slot":"${doc.slots[0]}"}"""))
        assertTrue("action" in w.phoneTypes() && "changed" in w.phoneTypes())
        val action = w.phone.filterIsInstance<PhoneOut.Json>().map { SaathiJson.parseToJsonElement(it.text).jsonObject }.first { it["type"]!!.jsonPrimitive.content == "action" }
        assertEquals("confirm", action["action"]!!.jsonObject["type"]!!.jsonPrimitive.content)
        assertTrue("output" in answerOf(w, 0))
        assertEquals(1, store.read().pendingActions.size)
        assertEquals(0, store.read().appointments.size)
    }

    @Test
    fun `confirming in the same turn is refused, and allowed after her next turn`() = runBlocking {
        val store = newStore()
        val doc = store.read().doctors[0]
        val w = Wire()
        val s = session(w, store)
        s.onUpstream(toolCall("c1", "propose_appointment", """{"doctor_id":"${doc.id}","slot":"${doc.slots[0]}"}"""))
        val pendingId = store.read().pendingActions.single().id

        s.onUpstream(toolCall("c2", "confirm_pending_action", """{"pending_action_id":"$pendingId"}"""))
        assertTrue("error" in answerOf(w, 1))
        assertEquals(0, store.read().appointments.size)

        s.onUpstream("""{"serverContent":{"turnComplete":true}}""")
        s.onUpstream(toolCall("c3", "confirm_pending_action", """{"pending_action_id":"$pendingId"}"""))
        assertEquals(1, store.read().appointments.size)
    }

    @Test
    fun `an unknown tool gives an error answer instead of a crash`() = runBlocking {
        val w = Wire()
        session(w).onUpstream(toolCall("c1", "launch_rocket", "{}"))
        assertTrue("error" in answerOf(w, 0))
    }

    @Test
    fun `idle time counts from the last thing said`() = runBlocking {
        val w = Wire()
        val s = session(w)
        w.now = 61_000
        assertEquals(60_000, s.idleMillis())
        s.onUpstream("""{"serverContent":{"inputTranscription":{"text":"hi"}}}""")
        assertEquals(0, s.idleMillis())
    }

    @Test
    fun `NOW is the fixed test time so seeded slots are in the future`() {
        assertTrue(newStore().read().doctors[0].slots.all { java.time.Instant.parse(it).isAfter(NOW) })
    }

    @Test
    fun `a JSON array of calls is answered in one batch`() = runBlocking {
        val w = Wire()
        val raw = """{"toolCall":{"functionCalls":[{"id":"a","name":"get_today","args":{}},{"id":"b","name":"get_today","args":{}}]}}"""
        session(w).onUpstream(raw)
        val answers = SaathiJson.parseToJsonElement(w.upstream.single()).jsonObject["toolResponse"]!!.jsonObject["functionResponses"]!!.jsonArray
        assertEquals(2, (answers as JsonArray).size)
    }
}

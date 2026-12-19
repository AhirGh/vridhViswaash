package app.saathi.server.live

import app.saathi.server.ChatMessage
import app.saathi.server.ClientAction
import app.saathi.server.Lang
import app.saathi.server.SaathiJson
import app.saathi.server.Store
import app.saathi.server.ToolCtx
import app.saathi.server.langName
import app.saathi.server.newId
import app.saathi.server.obj
import app.saathi.server.device.runDeviceTool
import app.saathi.server.runTool
import kotlin.coroutines.cancellation.CancellationException

/** What goes down to the phone: raw speaker audio, or one JSON line of status. */
sealed interface PhoneOut {
    class Audio(val pcm: ByteArray) : PhoneOut
    class Json(val text: String) : PhoneOut
}

/**
 * Live voice module, part 2: the brain of one call. It knows nothing about sockets: bytes and strings go in,
 * and it hands strings and audio out through [toUpstream] (to Gemini) and [toPhone]. Same tools and same
 * "she must say yes in a LATER turn" gate as the typed assistant. A turn is one finished model answer.
 */
class LiveSession(
    private val store: Store,
    private val lang: Lang,
    private val toUpstream: suspend (String) -> Unit,
    private val toPhone: suspend (PhoneOut) -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
    private val log: (String) -> Unit = { println("[saathi][live] $it") },
) {
    val conversationId: String = newId("live")
    private var turn = 0
    @Volatile private var lastActivity = clock()
    private val userSaid = StringBuilder()
    private val modelSaid = StringBuilder()

    /** How long nothing has been said by her or by Saathi. The route ends a call that stays silent. */
    fun idleMillis(): Long = clock() - lastActivity

    private suspend fun phoneJson(vararg pairs: Pair<String, Any?>) = toPhone(PhoneOut.Json(obj(*pairs).toString()))

    suspend fun onPhoneAudio(pcm: ByteArray) = toUpstream(audioMessage(pcm))

    /** The phone's noise filter found a second of quiet and stopped sending audio. */
    suspend fun onPhonePause() = toUpstream(audioEndMessage())

    /** Keeps what was said in the Db (newest first, last 300 lines) so it can be looked back on. Never throws. */
    private fun saveSaid() {
        val u = userSaid.toString().trim()
        val m = modelSaid.toString().trim()
        userSaid.clear()
        modelSaid.clear()
        if (u.isEmpty() && m.isEmpty()) return
        runCatching {
            val at = store.now().toString()
            store.update { db ->
                if (u.isNotEmpty()) db.voiceLog.add(0, ChatMessage(newId("vl"), "user", u.take(1000), lang, "live", at))
                if (m.isNotEmpty()) db.voiceLog.add(0, ChatMessage(newId("vl"), "assistant", m.take(1000), lang, "live", at))
                while (db.voiceLog.size > 300) db.voiceLog.removeAt(db.voiceLog.size - 1)
            }
        }
    }

    /** The call is over: save whatever was said last. */
    fun finish() = saveSaid()

    suspend fun onPhoneText(text: String) {
        lastActivity = clock()
        toUpstream(textMessage(text.take(500)))
    }

    /** One raw message from Gemini. */
    suspend fun onUpstream(raw: String) {
        for (event in parseServerMessage(raw)) {
            when (event) {
                LiveEvent.SetupComplete -> {
                    phoneJson("type" to "ready")
                    val first = store.read().elder.name.substringBefore(' ')
                    toUpstream(textMessage("The call has just started. Greet $first warmly in ${langName(lang)} and ask how you can help."))
                }
                is LiveEvent.Audio -> { lastActivity = clock(); toPhone(PhoneOut.Audio(event.pcm)) }
                is LiveEvent.InputText -> { lastActivity = clock(); userSaid.append(event.text); phoneJson("type" to "user", "text" to event.text) }
                is LiveEvent.OutputText -> { lastActivity = clock(); modelSaid.append(event.text); phoneJson("type" to "model", "text" to event.text) }
                LiveEvent.Interrupted -> { saveSaid(); phoneJson("type" to "interrupted") }
                LiveEvent.TurnComplete -> { turn += 1; saveSaid(); phoneJson("type" to "turn") }
                LiveEvent.GoAway -> phoneJson("type" to "ending")
                is LiveEvent.ToolCalls -> runCalls(event.calls)
            }
        }
    }

    private suspend fun runCalls(calls: List<LiveCall>) {
        val ctx = ToolCtx(store, conversationId, turn, lang)
        val answers = calls.map { c ->
            val outcome = try {
                runDeviceTool(c.name, c.args, ctx) ?: runTool(c.name, c.args, ctx)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("tool ${c.name} failed: ${e.message}")
                null
            }
            if (outcome == null) {
                Triple(c.id, c.name, obj("error" to "that did not work"))
            } else {
                for (a in outcome.actions) {
                    phoneJson("type" to "action", "action" to SaathiJson.encodeToJsonElement(ClientAction.serializer(), a))
                }
                Triple(c.id, c.name, if (outcome.isError) obj("error" to outcome.result["error"]) else obj("output" to outcome.result))
            }
        }
        log("tools ${calls.map { it.name }} turn=$turn")
        phoneJson("type" to "changed")
        toUpstream(toolResponseMessage(answers))
    }
}

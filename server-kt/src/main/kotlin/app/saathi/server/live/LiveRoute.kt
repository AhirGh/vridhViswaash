package app.saathi.server.live

import app.saathi.server.AuthUserKey
import app.saathi.server.Lang
import app.saathi.server.SAFE_REPLY
import app.saathi.server.SYSTEM_PROMPT
import app.saathi.server.device.DEVICE_ADDENDUM
import app.saathi.server.device.deviceDeclarations
import app.saathi.server.geminiDeclarations
import app.saathi.server.SaathiJson
import app.saathi.server.UserStores
import app.saathi.server.contextNote
import app.saathi.server.obj
import app.saathi.server.rememberLanguage
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.server.application.Application
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.response.respond
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.CloseReason
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Live voice module, part 3: the phone talks to /api/live, and this relays to Gemini Live.
 * The Gemini key stays on the server. This module is separate on purpose: if it is off, broken or
 * out of quota, the rest of the app (typed talk, buttons, alarms, SOS) is not touched.
 *
 * Phone to server: binary frames = microphone audio (PCM 16 bit, 16 kHz, mono);
 *                  text frames = {"type":"text","text":"..."} or {"type":"end"}.
 * Server to phone: binary frames = Saathi's voice (PCM 16 bit, 24 kHz, mono);
 *                  text frames = {"type":"ready|user|model|interrupted|turn|action|changed|ending|ended|error", ...}.
 *
 * Settings: SAATHI_LIVE=off switches it off; GEMINI_LIVE_MODEL, GEMINI_LIVE_VOICE, SAATHI_LIVE_IDLE_SECONDS (default 60).
 */
fun Application.liveModule(stores: UserStores, env: Map<String, String>) {
    val key = (env["GEMINI_API_KEY"] ?: env["GOOGLE_API_KEY"])?.trim()?.takeIf { it.isNotEmpty() }
    val off = env["SAATHI_LIVE"]?.trim().equals("off", ignoreCase = true)
    if (off || key == null) {
        println("[saathi] live voice: off${if (key == null) " (no Gemini key)" else ""}")
        return
    }
    val model = env["GEMINI_LIVE_MODEL"]?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_LIVE_MODEL
    val voice = env["GEMINI_LIVE_VOICE"]?.trim()?.takeIf { it.isNotEmpty() } ?: DEFAULT_LIVE_VOICE
    val idleMs = (env["SAATHI_LIVE_IDLE_SECONDS"]?.trim()?.toLongOrNull() ?: 60L) * 1000
    val client = HttpClient(CIO) { install(io.ktor.client.plugins.websocket.WebSockets) }
    println("[saathi] live voice: on  model=$model voice=$voice")

    install(WebSockets)
    routing {
        // What was said in live calls (newest first), for the family or for a look back.
        get("/api/voicelog") {
            val user = call.attributes.getOrNull(AuthUserKey)
            val store = user?.let { stores.forUser(it.uid) } ?: stores.default
            call.respond(store.read().voiceLog.take(60))
        }

        webSocket("/api/live") {
            val phone = this
            val user = call.attributes.getOrNull(AuthUserKey)
            val store = user?.let { stores.forUser(it.uid) } ?: stores.default
            val lang = Lang.fromCode(call.request.queryParameters["lang"]) ?: store.read().elder.language
            Lang.fromCode(call.request.queryParameters["lang"])?.let { rememberLanguage(store, it) }

            suspend fun tell(vararg pairs: Pair<String, Any?>) = phone.send(Frame.Text(obj(*pairs).toString()))
            fun redact(s: String?): String = (s ?: "unknown problem").replace(key, "***").take(200)

            try {
                val system = "$SYSTEM_PROMPT\n\n${contextNote(store.now(), lang)}\n\n$LIVE_ADDENDUM\n\n$DEVICE_ADDENDUM"
                val setup = buildSetup(model, voice, lang, system, geminiDeclarations() + deviceDeclarations()).toString()
                client.webSocket("$LIVE_WS_URL?key=$key") {
                    val upstream = this
                    val session = LiveSession(
                        store, lang,
                        toUpstream = { upstream.send(Frame.Text(it)) },
                        toPhone = {
                            when (it) {
                                is PhoneOut.Audio -> phone.send(Frame.Binary(true, it.pcm))
                                is PhoneOut.Json -> phone.send(Frame.Text(it.text))
                            }
                        },
                    )
                    upstream.send(Frame.Text(setup))

                    val reader = launch {
                        try {
                            for (frame in upstream.incoming) {
                                val raw = when (frame) {
                                    is Frame.Text -> frame.readText()
                                    is Frame.Binary -> frame.data.decodeToString() // Gemini sends its JSON in binary frames
                                    else -> null
                                } ?: continue
                                session.onUpstream(raw)
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            println("[saathi][live] relay error: ${redact(e.message)}")
                        }
                        val why = withTimeoutOrNull(500) { upstream.closeReason.await() }?.message
                        runCatching { tell("type" to "ended", "reason" to redact(why)) }
                        runCatching { phone.close(CloseReason(CloseReason.Codes.NORMAL, "ended")) }
                    }
                    val watchdog = launch {
                        while (isActive) {
                            delay(5_000)
                            if (session.idleMillis() > idleMs) {
                                runCatching { tell("type" to "ended", "reason" to "quiet for too long") }
                                runCatching { phone.close(CloseReason(CloseReason.Codes.NORMAL, "idle")) }
                                break
                            }
                        }
                    }
                    try {
                        for (frame in phone.incoming) {
                            when (frame) {
                                is Frame.Binary -> session.onPhoneAudio(frame.data)
                                is Frame.Text -> {
                                    val msg = runCatching { SaathiJson.parseToJsonElement(frame.readText()).jsonObject }.getOrNull() ?: continue
                                    when (msg["type"]?.jsonPrimitive?.content) {
                                        "text" -> session.onPhoneText(msg["text"]?.jsonPrimitive?.content.orEmpty())
                                        "pause" -> session.onPhonePause()
                                        "end" -> break
                                    }
                                }
                                else -> {}
                            }
                        }
                    } finally {
                        reader.cancel()
                        watchdog.cancel()
                        session.finish()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                println("[saathi][live] could not run the call: ${redact(e.message)}")
                runCatching { tell("type" to "error", "message" to "Live voice is not available right now: ${redact(e.message)}", "fallback" to SAFE_REPLY.getValue(lang)) }
            } finally {
                runCatching { phone.close() }
            }
        }
    }
}

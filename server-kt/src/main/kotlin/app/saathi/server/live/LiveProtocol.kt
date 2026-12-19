package app.saathi.server.live

import app.saathi.server.GFunctionDeclaration
import app.saathi.server.Lang
import app.saathi.server.SaathiJson
import app.saathi.server.geminiDeclarations
import app.saathi.server.obj
import java.util.Base64
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/*
 * Live voice module, part 1: the Gemini Live API message shapes (WebSocket "BidiGenerateContent").
 * Pure functions only, no sockets, so they are easy to test. Nothing here touches the rest of the server
 * except the tool list and the Json setup.
 */

const val LIVE_WS_URL = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1beta.GenerativeService.BidiGenerateContent"

/** Recommended by Google for low-latency voice agents. Change with GEMINI_LIVE_MODEL if it is retired. */
const val DEFAULT_LIVE_MODEL = "gemini-3.8-live"
const val DEFAULT_LIVE_VOICE = "Kore"

/** Language code that sets the voice accent of the answer. */
fun liveLanguageCode(lang: Lang): String = when (lang) {
    Lang.EN -> "en-IN"
    Lang.HI -> "hi"
    Lang.BN -> "bn"
}

/** What a live call needs on top of the normal rulebook: short spoken replies and a start-of-call greeting. */
val LIVE_ADDENDUM = """
You are on a live voice call. You hear her through a microphone and she hears you at once.
- Keep every reply to one or two short sentences. Speak slowly and calmly.
- If you did not hear her clearly, ask her to say it again. Never guess a name, a time or a yes.
- Never read out ids or codes. When you propose a booking or an order, say the summary once and wait for her answer.
- You may be interrupted by her at any time. Stop and listen.
- Background noise and other people talking nearby are not her. Answer only what is clearly meant for you; if unsure, stay quiet or ask her gently.
- If she wants her medicines read from a paper prescription, call open_prescription_scan.
""".trimIndent()

/** The first message of every session. Gemini waits for nothing else before it answers. */
fun buildSetup(model: String, voice: String, lang: Lang, systemText: String, declarations: List<GFunctionDeclaration> = geminiDeclarations()): JsonObject =
    obj(
        "setup" to obj(
            "model" to "models/$model",
            "generationConfig" to obj(
                "responseModalities" to listOf("AUDIO"),
                "speechConfig" to obj(
                    "voiceConfig" to obj("prebuiltVoiceConfig" to obj("voiceName" to voice)),
                    "languageCode" to liveLanguageCode(lang),
                ),
            ),
            "systemInstruction" to obj("parts" to listOf(obj("text" to systemText))),
            "tools" to listOf(
                obj("functionDeclarations" to SaathiJson.encodeToJsonElement(ListSerializer(GFunctionDeclaration.serializer()), declarations)),
            ),
            // Low start sensitivity: quiet background voices and noise do not start a turn. Low end sensitivity: she may pause to think.
            "realtimeInputConfig" to obj(
                "automaticActivityDetection" to obj(
                    "startOfSpeechSensitivity" to "START_SENSITIVITY_LOW",
                    "endOfSpeechSensitivity" to "END_SENSITIVITY_LOW",
                    "prefixPaddingMs" to 100,
                    "silenceDurationMs" to 700,
                ),
            ),
            "inputAudioTranscription" to obj(),
            "outputAudioTranscription" to obj(),
        ),
    )

/** One function call the model wants us to run. */
data class LiveCall(val id: String?, val name: String, val args: JsonObject)

/** What a message from Gemini means to us. One message can carry several of these. */
sealed interface LiveEvent {
    data object SetupComplete : LiveEvent
    class Audio(val pcm: ByteArray) : LiveEvent
    data class InputText(val text: String) : LiveEvent
    data class OutputText(val text: String) : LiveEvent
    data object Interrupted : LiveEvent
    data object TurnComplete : LiveEvent
    data class ToolCalls(val calls: List<LiveCall>) : LiveEvent
    data object GoAway : LiveEvent
}

/** Reads one JSON message from Gemini. A message we cannot read gives no events (never throws). */
fun parseServerMessage(raw: String): List<LiveEvent> {
    val root = runCatching { SaathiJson.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return emptyList()
    val out = mutableListOf<LiveEvent>()
    runCatching {
        if ("setupComplete" in root) out += LiveEvent.SetupComplete
        root["serverContent"]?.jsonObject?.let { sc ->
            sc["modelTurn"]?.jsonObject?.get("parts")?.jsonArray?.forEach { part ->
                val data = part.jsonObject["inlineData"]?.jsonObject?.get("data")?.jsonPrimitive?.contentOrNull
                if (data != null) out += LiveEvent.Audio(Base64.getDecoder().decode(data))
            }
            sc["inputTranscription"]?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull?.let { out += LiveEvent.InputText(it) }
            sc["outputTranscription"]?.jsonObject?.get("text")?.jsonPrimitive?.contentOrNull?.let { out += LiveEvent.OutputText(it) }
            if (sc["interrupted"]?.jsonPrimitive?.booleanOrNull == true) out += LiveEvent.Interrupted
            if (sc["turnComplete"]?.jsonPrimitive?.booleanOrNull == true) out += LiveEvent.TurnComplete
        }
        root["toolCall"]?.jsonObject?.get("functionCalls")?.jsonArray?.let { arr ->
            val calls = arr.mapNotNull { c ->
                val o = c.jsonObject
                val name = o["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                LiveCall(o["id"]?.jsonPrimitive?.contentOrNull, name, o["args"] as? JsonObject ?: JsonObject(emptyMap()))
            }
            if (calls.isNotEmpty()) out += LiveEvent.ToolCalls(calls)
        }
        if ("goAway" in root) out += LiveEvent.GoAway
    }
    return out
}

/** Microphone audio from the phone: raw 16 bit PCM, 16 kHz, mono. */
fun audioMessage(pcm: ByteArray): String =
    obj("realtimeInput" to obj("audio" to obj("data" to Base64.getEncoder().encodeToString(pcm), "mimeType" to "audio/pcm;rate=16000"))).toString()

/** The phone stopped sending audio because nobody is speaking: tell Gemini so it finishes the turn. */
fun audioEndMessage(): String = obj("realtimeInput" to obj("audioStreamEnd" to true)).toString()

fun textMessage(text: String): String = obj("realtimeInput" to obj("text" to text)).toString()

/** The answers to a batch of function calls: (id, name, response). */
fun toolResponseMessage(responses: List<Triple<String?, String, JsonObject>>): String =
    obj(
        "toolResponse" to obj(
            "functionResponses" to JsonArray(responses.map { (id, name, response) -> obj("id" to id, "name" to name, "response" to response) }),
        ),
    ).toString()

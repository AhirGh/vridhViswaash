package app.saathi.elder.live

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import app.saathi.elder.data.ClientAction
import app.saathi.elder.data.PendingAction
import app.saathi.elder.data.SaathiJson
import java.util.concurrent.TimeUnit
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import okio.ByteString.Companion.toByteString

/**
 * Live voice module (phone side), part 2: one live call. Opens a WebSocket to the Saathi server (/api/live),
 * sends the microphone, plays Saathi's voice, and shows what was said and any yes/no card.
 *
 * It is separate on purpose. Everything is wrapped so a failure here only ends the live call and shows a message;
 * the rest of the app keeps working. [onChanged] asks the app to reload its data. [onAction] lets the app dial a call.
 */
class LiveController(
    private val context: Context,
    private val baseUrl: () -> String,
    private val token: suspend () -> String?,
    private val langCode: String,
    private val onChanged: () -> Unit,
    private val onAction: (ClientAction) -> Unit,
) {
    enum class Status { IDLE, CONNECTING, LISTENING, SPEAKING, ENDED, FAILED }
    data class Line(val fromMe: Boolean, val text: String)

    var status by mutableStateOf(Status.IDLE); private set
    var message by mutableStateOf<String?>(null); private set
    var card by mutableStateOf<PendingAction?>(null)
    val lines = mutableStateListOf<Line>()

    private val main = Handler(Looper.getMainLooper())
    private val http = OkHttpClient.Builder().pingInterval(20, TimeUnit.SECONDS).readTimeout(0, TimeUnit.MILLISECONDS).build()
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val speaker = SpeakerPlayer()
    private val echoSafe = MicStreamer.hasEchoCancelling()
    private val gate = NoiseGate()
    /** On: only clear speech above the room's noise is sent (saves AI cost). Off: everything is sent. */
    var noiseFilter by mutableStateOf(true)
    private val mic = MicStreamer { chunk ->
        // On a phone without echo cancelling, do not listen while Saathi talks (she would hear herself).
        if (!echoSafe && speaking) return@MicStreamer
        val socket = ws ?: return@MicStreamer
        if (noiseFilter) {
            val r = gate.process(chunk)
            r.send.forEach { socket.send(it.toByteString()) }
            if (r.pause) socket.send("""{"type":"pause"}""")
        } else {
            socket.send(chunk.toByteString())
        }
    }
    @Volatile private var ws: WebSocket? = null
    @Volatile private var speaking = false
    @Volatile private var finished = false
    private var openUser = -1
    private var openModel = -1
    private var savedMode = AudioManager.MODE_NORMAL
    private var savedSpeaker = false

    val active: Boolean get() = status == Status.CONNECTING || status == Status.LISTENING || status == Status.SPEAKING

    suspend fun start() {
        if (ws != null) return
        finished = false
        lines.clear()
        card = null
        message = null
        status = Status.CONNECTING
        try {
            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                finish(Status.FAILED, "The microphone is switched off for Saathi. Allow it in the phone's app settings.")
                return
            }
            val tok = token()
            val url = baseUrl().replaceFirst("http", "ws") + "/api/live?lang=$langCode"
            val request = Request.Builder().url(url).apply { tok?.let { header("Authorization", "Bearer $it") } }.build()
            routeAudio(true)
            if (!speaker.start()) {
                finish(Status.FAILED, "The phone's speaker could not be opened.")
                return
            }
            ws = http.newWebSocket(request, listener)
        } catch (e: Exception) {
            finish(Status.FAILED, "Live talk could not start: ${e.message}")
        }
    }

    /** End the call. Safe to call many times. */
    fun stop() {
        runCatching { ws?.send("""{"type":"end"}""") }
        finish(Status.ENDED, null)
    }

    /** Tell Saathi something happened outside the voice, e.g. she pressed the Yes button. */
    fun note(text: String) {
        val json = JsonObject(mapOf("type" to kotlinx.serialization.json.JsonPrimitive("text"), "text" to kotlinx.serialization.json.JsonPrimitive(text)))
        runCatching { ws?.send(json.toString()) }
    }

    private fun routeAudio(on: Boolean) {
        runCatching {
            if (on) {
                savedMode = audio.mode
                savedSpeaker = audio.isSpeakerphoneOn
                audio.mode = AudioManager.MODE_IN_COMMUNICATION
                audio.isSpeakerphoneOn = true
            } else {
                audio.isSpeakerphoneOn = savedSpeaker
                audio.mode = savedMode
            }
        }
    }

    private fun finish(end: Status, why: String?) {
        if (finished) return
        finished = true
        speaking = false
        runCatching { mic.stop() }
        runCatching { speaker.stop() }
        runCatching { routeAudio(false) }
        runCatching { ws?.close(1000, null) }
        ws = null
        message = why
        status = end
    }

    private fun addText(fromMe: Boolean, text: String) {
        if (fromMe) {
            openModel = -1
            if (openUser < 0) { lines += Line(true, text); openUser = lines.lastIndex }
            else lines[openUser] = lines[openUser].copy(text = lines[openUser].text + text)
        } else {
            openUser = -1
            if (openModel < 0) { lines += Line(false, text); openModel = lines.lastIndex }
            else lines[openModel] = lines[openModel].copy(text = lines[openModel].text + text)
        }
    }

    private fun handle(text: String) {
        val msg = runCatching { SaathiJson.parseToJsonElement(text).jsonObject }.getOrNull() ?: return
        when (msg["type"]?.jsonPrimitive?.contentOrNull) {
            "ready" -> {
                if (finished) return
                status = Status.LISTENING
                if (!mic.start()) finish(Status.FAILED, "The microphone could not be opened. Is another app using it?")
            }
            "user" -> addText(true, msg["text"]?.jsonPrimitive?.contentOrNull.orEmpty())
            "model" -> addText(false, msg["text"]?.jsonPrimitive?.contentOrNull.orEmpty())
            "interrupted" -> { speaker.clear(); speaking = false; if (status == Status.SPEAKING) status = Status.LISTENING }
            "turn" -> {
                openUser = -1; openModel = -1
                // Give the last of the voice time to finish before we listen again.
                main.postDelayed({ speaking = false; if (status == Status.SPEAKING) status = Status.LISTENING }, 700)
            }
            "action" -> msg["action"]?.let { el ->
                runCatching { SaathiJson.decodeFromJsonElement(ClientAction.serializer(), el) }.getOrNull()?.let { a ->
                    when (a.type) {
                        "confirm" -> card = a.pending
                        "done" -> card = null
                        else -> runCatching { onAction(a) }
                    }
                }
            }
            "changed" -> runCatching { onChanged() }
            "ending" -> message = "This call will end in a moment. Tap Start again to continue."
            "ended" -> finish(Status.ENDED, msg["reason"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() && it != "unknown problem" })
            "error" -> finish(Status.FAILED, msg["message"]?.jsonPrimitive?.contentOrNull ?: "Live talk is not available.")
        }
    }

    private val listener = object : WebSocketListener() {
        override fun onMessage(webSocket: WebSocket, text: String) { main.post { runCatching { handle(text) } } }

        override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
            if (finished) return
            speaking = true
            speaker.enqueue(bytes.toByteArray())
            main.post { if (status == Status.LISTENING) status = Status.SPEAKING }
        }

        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { main.post { finish(Status.ENDED, null) } }

        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
            main.post {
                val why = when (response?.code) {
                    401 -> "Please sign in again, then start live talk."
                    404 -> "Live talk is switched off on the server."
                    else -> "Could not reach the server for live talk (${t.message ?: "no answer"}). Is it running?"
                }
                finish(Status.FAILED, why)
            }
        }
    }
}

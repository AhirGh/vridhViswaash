package app.saathi.server.notify

import app.saathi.server.SaathiJson
import app.saathi.server.obj
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/** One message sent to our bot. */
data class TgUpdate(val id: Long, val chatId: Long, val text: String?, val firstName: String?)

/** The two things we need from Telegram. Replaced by a fake in tests. */
interface TelegramApi {
    suspend fun sendMessage(chatId: Long, text: String)

    /** New messages after [offset]; waits up to [timeoutSeconds] for one (long polling, so no public address is needed). */
    suspend fun updates(offset: Long, timeoutSeconds: Int): List<TgUpdate>
}

/** Reads Telegram's getUpdates answer. Throws with Telegram's own description when it says not ok. */
fun parseUpdates(body: String): List<TgUpdate> {
    val root = SaathiJson.parseToJsonElement(body).jsonObject
    check(root["ok"]?.jsonPrimitive?.booleanOrNull == true) {
        "Telegram said: ${root["description"]?.jsonPrimitive?.contentOrNull ?: "not ok"}"
    }
    return (root["result"] as? JsonArray).orEmpty().mapNotNull { el ->
        val u = el as? JsonObject ?: return@mapNotNull null
        val id = u["update_id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
        val msg = u["message"] as? JsonObject ?: return@mapNotNull null
        val chat = (msg["chat"] as? JsonObject)?.get("id")?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
        TgUpdate(
            id, chat,
            msg["text"]?.jsonPrimitive?.contentOrNull,
            ((msg["from"] as? JsonObject)?.get("first_name"))?.jsonPrimitive?.contentOrNull,
        )
    }
}

/** Talks to api.telegram.org directly (no n8n). The token is never put in an error message. */
class TelegramHttp(
    private val token: String,
    private val http: HttpClient = HttpClient(CIO) {
        install(HttpTimeout) {
            connectTimeoutMillis = 10_000
            requestTimeoutMillis = 45_000
        }
    },
) : TelegramApi {
    private fun url(method: String) = "https://api.telegram.org/bot$token/$method"
    private fun safe(e: Exception) = IllegalStateException((e.message ?: "request failed").replace(token, "***").take(200))

    override suspend fun sendMessage(chatId: Long, text: String) {
        try {
            val res = http.post(url("sendMessage")) {
                contentType(ContentType.Application.Json)
                setBody(obj("chat_id" to chatId, "text" to text.take(3500)).toString())
            }
            if (!res.status.isSuccess()) throw IllegalStateException("Telegram HTTP ${res.status.value}: ${res.bodyAsText().take(120)}")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw safe(e)
        }
    }

    override suspend fun updates(offset: Long, timeoutSeconds: Int): List<TgUpdate> =
        try {
            parseUpdates(
                http.get(url("getUpdates")) {
                    parameter("offset", offset)
                    parameter("timeout", timeoutSeconds)
                    parameter("allowed_updates", "[\"message\"]")
                }.bodyAsText(),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw safe(e)
        }
}

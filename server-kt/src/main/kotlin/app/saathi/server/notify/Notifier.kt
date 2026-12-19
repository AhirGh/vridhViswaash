package app.saathi.server.notify

import app.saathi.server.Store
import app.saathi.server.istDateKey
import app.saathi.server.obj
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Family alerts module, part 2: sends an alert to every Telegram chat linked to this person, and (if set) to n8n.
 * One chat failing never stops the others, and nothing here ever throws into the code that raised the alert.
 */
class Notifier(
    private val links: LinkStore,
    private val telegram: TelegramApi?,
    private val n8n: N8nSink?,
    private val ownerOf: (Store) -> String?,
    private val scope: CoroutineScope,
    private val log: (String) -> Unit = { println("[saathi][notify] $it") },
) {
    private val lowStockSent = ConcurrentHashMap.newKeySet<String>()

    /** Called from [AlertHub]: quick, and does the sending in the background. */
    fun handle(store: Store, event: AlertEvent) {
        val owner = ownerOf(store) ?: return
        scope.launch { runCatching { deliver(owner, store, event) }.onFailure { if (it is CancellationException) throw it } }
    }

    suspend fun deliver(owner: String, store: Store, event: AlertEvent) {
        // A refill reminder is sent once a day per medicine, however many doses are marked.
        if (event is AlertEvent.LowStock && !lowStockSent.add("$owner|${event.medicine}|${istDateKey(store.now())}")) return
        val text = familyText(store.read().elder.name.substringBefore(' '), event)
        n8n?.send(owner, event, text)
        send(owner, text)
    }

    /** Sends [text] to each linked chat. Returns how many got it. */
    suspend fun send(owner: String, text: String): Int {
        val api = telegram ?: return 0
        var sent = 0
        for (chat in links.chatsOf(owner)) {
            try {
                api.sendMessage(chat, text)
                sent++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("could not send to one family chat: ${e.message}")
            }
        }
        return sent
    }

    suspend fun sendTest(owner: String, store: Store): Int =
        send(owner, familyText(store.read().elder.name.substringBefore(' '), AlertEvent.Test))
}

/** Optional: also posts each alert to an n8n webhook, for flows you build there. Failures are only logged. */
class N8nSink(
    private val url: String,
    private val http: HttpClient = HttpClient(CIO) { install(HttpTimeout) { requestTimeoutMillis = 10_000 } },
    private val log: (String) -> Unit = { println("[saathi][notify] $it") },
) {
    suspend fun send(owner: String, event: AlertEvent, text: String) {
        try {
            http.post(url) {
                contentType(ContentType.Application.Json)
                setBody(obj("event" to (event::class.simpleName ?: "Event"), "owner" to owner, "text" to text).toString())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            log("n8n webhook failed: ${e.message?.replace(url, "***")}")
        }
    }
}

/** Listens to the bot. A family member opens the link from the app, which sends "/start CODE", and gets linked. */
class TelegramPoller(
    private val api: TelegramApi,
    private val links: LinkStore,
    private val elderNameOf: (String) -> String?,
    private val log: (String) -> Unit = { println("[saathi][notify] $it") },
) {
    private var offset = 0L

    /** Handles what arrived. Returns how many messages there were. */
    suspend fun pollOnce(timeoutSeconds: Int = 25): Int {
        val updates = api.updates(offset, timeoutSeconds)
        for (u in updates) {
            offset = maxOf(offset, u.id + 1)
            handle(u)
        }
        return updates.size
    }

    suspend fun handle(u: TgUpdate) {
        val text = u.text?.trim() ?: return
        suspend fun reply(t: String) = api.sendMessage(u.chatId, t)
        when {
            text.startsWith("/start") -> {
                val code = text.removePrefix("/start").trim()
                if (code.isEmpty()) {
                    reply("Hello. To get Saathi alerts, open the link from the Saathi app (Settings, Family alerts).")
                } else {
                    val owner = links.redeem(code, u.chatId)
                    if (owner == null) reply("That code is not valid or has expired. Make a new link in the Saathi app.")
                    else reply("Connected. You will get Saathi alerts about ${elderNameOf(owner) ?: "your family member"}. Send /stop to stop them.")
                }
            }
            text.startsWith("/stop") -> {
                links.removeChat(u.chatId)
                reply("Stopped. You will not get Saathi alerts here any more.")
            }
            else -> reply("I only send Saathi alerts. Send /stop to stop them.")
        }
    }

    /** Runs until cancelled. A failed poll waits 5 seconds and tries again. */
    suspend fun run() {
        while (true) {
            try {
                // A real poll waits up to 25 seconds; if it came back empty at once, pause briefly rather than spin.
                if (pollOnce() == 0) delay(300)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log("telegram poll: ${e.message}")
                delay(5_000)
            }
        }
    }
}

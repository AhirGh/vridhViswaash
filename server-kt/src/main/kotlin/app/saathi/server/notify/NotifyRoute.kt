package app.saathi.server.notify

import app.saathi.server.AuthUserKey
import app.saathi.server.Medicine
import app.saathi.server.SaathiJson
import app.saathi.server.Store
import app.saathi.server.UserStores
import app.saathi.server.istTime
import app.saathi.server.newId
import app.saathi.server.obj
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopping
import io.ktor.server.application.call
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.routing.post
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import java.nio.file.Path
import java.time.Duration
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Family alerts module, part 4: starts the bot listener and the missed-dose watch, and adds the routes.
 * It is separate on purpose: if it is off or fails, the rest of the server is untouched.
 *
 * Settings: TELEGRAM_BOT_TOKEN, TELEGRAM_BOT_USERNAME (from @BotFather); N8N_WEBHOOK_URL (optional);
 * SAATHI_MISSED_SECONDS (how late a dose may be before the family is told; default 900, demo 30);
 * SAATHI_DEMO=true (short waits and the /api/demo/dose button).
 *
 * Routes (all need the login when login is on): POST /api/telegram/link, GET /api/telegram/status,
 * POST /api/telegram/test, POST /api/telegram/unlink, POST /api/medicines/{id}/stock, POST /api/demo/dose (demo only).
 */
fun Application.notifyModule(
    stores: UserStores,
    env: Map<String, String>,
    telegram: TelegramApi? = null,
    links: LinkStore? = null,
) {
    fun setting(key: String) = env[key]?.trim()?.takeIf { it.isNotEmpty() }
    val token = setting("TELEGRAM_BOT_TOKEN")
    val bot = setting("TELEGRAM_BOT_USERNAME")?.removePrefix("@")
    val api = telegram ?: token?.let { TelegramHttp(it) }
    val linkStore = links ?: FileLinkStore(Path.of("data", "telegram-links.json"))
    val demo = setting("SAATHI_DEMO").equals("true", ignoreCase = true)
    val graceSeconds = setting("SAATHI_MISSED_SECONDS")?.toLongOrNull() ?: if (demo) 30L else 900L
    val tickSeconds = if (graceSeconds <= 60) 5L else 30L

    fun ownerOf(store: Store): String? = stores.all().entries.firstOrNull { it.value === store }?.key
    fun elderNameOf(owner: String): String? = stores.all()[owner]?.read()?.elder?.name?.substringBefore(' ')

    val notifier = Notifier(linkStore, api, setting("N8N_WEBHOOK_URL")?.let { N8nSink(it) }, ::ownerOf, this)
    AlertHub.sink = { store, event -> notifier.handle(store, event) }
    monitor.subscribe(ApplicationStopping) { AlertHub.sink = null }

    if (api != null) launch { TelegramPoller(api, linkStore, ::elderNameOf).run() }
    val watcher = DoseWatcher({ stores.all() }, AlertHub::emit, Duration.ofSeconds(graceSeconds))
    launch {
        watcher.prime()
        while (isActive) {
            delay(tickSeconds * 1000)
            runCatching { watcher.tick() }
        }
    }
    println(
        "[saathi] family alerts: telegram ${if (api == null) "off (no bot token)" else "on" + (bot?.let { " as @$it" } ?: "")}, " +
            "missed dose after ${graceSeconds}s${if (demo) ", DEMO mode" else ""}",
    )

    routing {
        post("/api/telegram/link") {
            if (api == null) return@post call.respond(HttpStatusCode.ServiceUnavailable, obj("error" to "Telegram is not set up on the server (no bot token)."))
            val owner = call.attributes.getOrNull(AuthUserKey)?.uid ?: "default"
            val code = linkStore.newCode(owner)
            call.respond(obj("code" to code, "link" to bot?.let { "https://t.me/$it?start=$code" }, "botUsername" to bot, "expiresInMinutes" to 15))
        }

        get("/api/telegram/status") {
            val owner = call.attributes.getOrNull(AuthUserKey)?.uid ?: "default"
            call.respond(obj("configured" to (api != null), "botUsername" to bot, "linkedChats" to linkStore.chatsOf(owner).size))
        }

        post("/api/telegram/test") {
            val user = call.attributes.getOrNull(AuthUserKey)
            val store = user?.let { stores.forUser(it.uid) } ?: stores.default
            call.respond(obj("sent" to notifier.sendTest(user?.uid ?: "default", store)))
        }

        post("/api/telegram/unlink") {
            linkStore.unlink(call.attributes.getOrNull(AuthUserKey)?.uid ?: "default")
            call.respond(obj("ok" to true))
        }

        // The family (or she) tells Saathi how many pills she has, e.g. after buying more.
        post("/api/medicines/{id}/stock") {
            val user = call.attributes.getOrNull(AuthUserKey)
            val store = user?.let { stores.forUser(it.uid) } ?: stores.default
            val body = runCatching { SaathiJson.parseToJsonElement(call.receiveText()) as? JsonObject }.getOrNull()
            val pills = body?.get("pills")?.jsonPrimitive?.intOrNull
            if (pills == null || pills < 0 || pills > 1000) return@post call.respond(HttpStatusCode.BadRequest, obj("error" to "Send {\"pills\": 0 to 1000}."))
            val id = call.parameters["id"].orEmpty()
            val found = store.update { db ->
                val i = db.medicines.indexOfFirst { it.id == id }
                if (i < 0) false else {
                    val m = db.medicines[i]
                    db.medicines[i] = m.copy(pills = pills, stockDays = (pills + m.times.size.coerceAtLeast(1) - 1) / m.times.size.coerceAtLeast(1))
                    true
                }
            }
            if (found) call.respond(obj("ok" to true, "pills" to pills)) else call.respond(HttpStatusCode.NotFound, obj("error" to "No medicine with that id."))
        }

        // For the 3-minute demo: a tablet that is due about [minutes] from now, so it rings and can be missed on cue.
        post("/api/demo/dose") {
            if (!demo) return@post call.respond(HttpStatusCode.NotFound, obj("error" to "Demo mode is off (SAATHI_DEMO=true)."))
            val user = call.attributes.getOrNull(AuthUserKey)
            val store = user?.let { stores.forUser(it.uid) } ?: stores.default
            val minutes = (runCatching { SaathiJson.parseToJsonElement(call.receiveText()) as? JsonObject }.getOrNull()
                ?.get("minutes")?.jsonPrimitive?.intOrNull ?: 1).coerceIn(1, 30)
            val time = istTime(store.now().plusSeconds(minutes * 60L))
            store.update { db ->
                db.medicines.removeAll { it.id.startsWith("demo_") }
                db.medicines.add(Medicine("demo_" + newId("m").takeLast(6), "Demo tablet", "demo", "1 tablet", listOf(time), "with water", 10, "", pills = 10))
            }
            call.respond(obj("ok" to true, "dueAt" to time))
        }
    }
}

package app.saathi.server.notify

import app.saathi.server.Agent
import app.saathi.server.NOW
import app.saathi.server.SaathiJson
import app.saathi.server.Store
import app.saathi.server.UserStores
import app.saathi.server.confirmPending
import app.saathi.server.ConfirmBy
import app.saathi.server.markDose
import app.saathi.server.newStore
import app.saathi.server.obj
import app.saathi.server.raiseSos
import app.saathi.server.runTool
import app.saathi.server.ToolCtx
import app.saathi.server.saathiModule
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import java.time.Duration
import java.time.Instant
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** A Telegram that remembers what it was asked to send. */
class FakeTelegram : TelegramApi {
    val sent = mutableListOf<Pair<Long, String>>()
    val queue = mutableListOf<TgUpdate>()
    val failFor = mutableSetOf<Long>()

    override suspend fun sendMessage(chatId: Long, text: String) {
        if (chatId in failFor) error("chat blocked")
        sent += chatId to text
    }

    override suspend fun updates(offset: Long, timeoutSeconds: Int): List<TgUpdate> =
        queue.filter { it.id >= offset }.also { queue.removeAll(it) }
}

class LinkStoreTest {
    private var clock: Instant = NOW
    private fun store() = FileLinkStore(null, { clock })

    @Test
    fun `a code links a chat once, then it is used up`() {
        val s = store()
        val code = s.newCode("uid_a")
        assertEquals("uid_a", s.redeem(code, 111))
        assertNull(s.redeem(code, 222))
        assertEquals(listOf(111L), s.chatsOf("uid_a"))
    }

    @Test
    fun `codes are lower and upper case friendly and 6 easy characters`() {
        val s = store()
        val code = s.newCode("uid_a")
        assertEquals(6, code.length)
        assertTrue(code.none { it in "01OIL" })
        assertEquals("uid_a", s.redeem(" ${code.lowercase()} ", 5))
    }

    @Test
    fun `a code expires after 15 minutes`() {
        val s = store()
        val code = s.newCode("uid_a")
        clock = NOW.plus(Duration.ofMinutes(16))
        assertNull(s.redeem(code, 1))
        assertTrue(s.chatsOf("uid_a").isEmpty())
    }

    @Test
    fun `a wrong code links nothing`() {
        assertNull(store().redeem("ZZZZZZ", 1))
    }

    @Test
    fun `two family members can link, and each person is separate`() {
        val s = store()
        s.redeem(s.newCode("a"), 1)
        s.redeem(s.newCode("a"), 2)
        s.redeem(s.newCode("b"), 3)
        assertEquals(listOf(1L, 2L), s.chatsOf("a"))
        assertEquals(listOf(3L), s.chatsOf("b"))
    }

    @Test
    fun `stop removes one chat, unlink removes all for a person`() {
        val s = store()
        s.redeem(s.newCode("a"), 1)
        s.redeem(s.newCode("a"), 2)
        s.removeChat(1)
        assertEquals(listOf(2L), s.chatsOf("a"))
        s.unlink("a")
        assertTrue(s.chatsOf("a").isEmpty())
    }

    @Test
    fun `links survive a restart when kept in a file`() {
        val file = java.nio.file.Files.createTempDirectory("saathi-").resolve("links.json")
        val a = FileLinkStore(file, { clock })
        a.redeem(a.newCode("a"), 42)
        assertEquals(listOf(42L), FileLinkStore(file, { clock }).chatsOf("a"))
    }
}

class TelegramParseTest {
    @Test
    fun `reads a start message with its code`() {
        val body = """{"ok":true,"result":[{"update_id":7,"message":{"chat":{"id":99},"from":{"first_name":"Arjun"},"text":"/start ABC234"}}]}"""
        val u = parseUpdates(body).single()
        assertEquals(TgUpdate(7, 99, "/start ABC234", "Arjun"), u)
    }

    @Test
    fun `skips things that are not messages and fails loudly when Telegram says not ok`() {
        assertTrue(parseUpdates("""{"ok":true,"result":[{"update_id":1,"edited_message":{}}]}""").isEmpty())
        val e = runCatching { parseUpdates("""{"ok":false,"description":"Unauthorized"}""") }.exceptionOrNull()
        assertTrue(e!!.message!!.contains("Unauthorized"))
    }
}

class PollerTest {
    private val links = FileLinkStore(null)
    private val tg = FakeTelegram()
    private val poller = TelegramPoller(tg, links, { "Kamala" }, {})

    @Test
    fun `start with a good code links the chat and says who`() = runBlocking {
        val code = links.newCode("a")
        tg.queue += TgUpdate(1, 50, "/start $code", "Arjun")
        poller.pollOnce(0)
        assertEquals(listOf(50L), links.chatsOf("a"))
        assertTrue(tg.sent.single().second.contains("Kamala"))
    }

    @Test
    fun `start with a bad code or no code links nothing and explains`() = runBlocking {
        tg.queue += TgUpdate(1, 50, "/start NOPE12", null)
        tg.queue += TgUpdate(2, 51, "/start", null)
        poller.pollOnce(0)
        assertTrue(links.chatsOf("a").isEmpty())
        assertEquals(2, tg.sent.size)
        assertTrue(tg.sent[0].second.contains("not valid"))
    }

    @Test
    fun `stop unlinks that chat`() = runBlocking {
        links.redeem(links.newCode("a"), 50)
        tg.queue += TgUpdate(1, 50, "/stop", null)
        poller.pollOnce(0)
        assertTrue(links.chatsOf("a").isEmpty())
    }
}

class NotifierTest {
    @AfterTest
    fun reset() { AlertHub.sink = null }

    private fun setup(store: Store = newStore()): Triple<Notifier, FakeTelegram, FileLinkStore> {
        val tg = FakeTelegram()
        val links = FileLinkStore(null).also { it.redeem(it.newCode("default"), 1); it.redeem(it.newCode("default"), 2) }
        val n = Notifier(links, tg, null, { "default" }, CoroutineScope(Dispatchers.Unconfined), {})
        AlertHub.sink = { s, e -> n.handle(s, e) }
        return Triple(n, tg, links)
    }

    @Test
    fun `an SOS reaches every linked chat`() {
        val store = newStore()
        val (_, tg, _) = setup(store)
        raiseSos(store, "fell in the bathroom")
        assertEquals(setOf(1L, 2L), tg.sent.map { it.first }.toSet())
        assertTrue(tg.sent.first().second.contains("SOS from Kamala: fell in the bathroom"))
    }

    @Test
    fun `one blocked chat does not stop the others`() = runBlocking {
        val store = newStore()
        val (n, tg, _) = setup(store)
        tg.failFor += 1
        assertEquals(1, n.send("default", "hello"))
        assertEquals(listOf(2L), tg.sent.map { it.first })
    }

    @Test
    fun `nobody linked means nothing is sent and nothing breaks`() = runBlocking {
        val tg = FakeTelegram()
        val n = Notifier(FileLinkStore(null), tg, null, { "default" }, CoroutineScope(Dispatchers.Unconfined), {})
        assertEquals(0, n.send("default", "hi"))
        assertTrue(tg.sent.isEmpty())
    }

    @Test
    fun `with no Telegram set up an alert is silently dropped`() = runBlocking {
        val n = Notifier(FileLinkStore(null), null, null, { "default" }, CoroutineScope(Dispatchers.Unconfined), {})
        assertEquals(0, n.send("default", "hi"))
    }

    @Test
    fun `a booking and an order tell the family`() {
        val store = newStore()
        val (_, tg, _) = setup(store)
        val doc = store.read().doctors[0]
        runTool("propose_appointment", obj("doctor_id" to doc.id, "slot" to doc.slots[0]), ToolCtx(store, "c", 0))
        confirmPending(store, store.read().pendingActions.single().id, ConfirmBy.Button)
        assertTrue(tg.sent.any { it.second.contains("booked ${doc.name}") })
    }

    @Test
    fun `an alert is not sent when the module is off`() {
        AlertHub.sink = null
        raiseSos(newStore(), "test") // must not throw
    }
}

class DoseWatcherTest {
    private fun watcher(store: Store, events: MutableList<AlertEvent>, grace: Duration = Duration.ofMinutes(15)) =
        DoseWatcher({ mapOf("default" to store) }, { _, e -> events += e }, grace)

    @Test
    fun `a dose that is late and not taken is told once, and shows on the family page`() {
        val store = Store(null, { NOW }) // 20:00 IST
        val med = store.read().medicines.first()
        store.update { db -> db.medicines[0] = med.copy(times = listOf("19:40")) } // 20 minutes late
        val events = mutableListOf<AlertEvent>()
        val w = watcher(store, events)
        w.tick()
        w.tick()
        assertEquals(1, events.filterIsInstance<AlertEvent.MissedDose>().count { it.medicine == med.name })
        assertTrue(store.read().feed.any { it.title == "Missed ${med.name}" })
    }

    @Test
    fun `a dose that is taken is never told`() {
        val store = Store(null, { NOW })
        val med = store.read().medicines.first()
        store.update { db -> db.medicines[0] = med.copy(times = listOf("19:40")) }
        markDose(store, med.id, "19:40", "taken")
        val events = mutableListOf<AlertEvent>()
        watcher(store, events).tick()
        assertTrue(events.none { it is AlertEvent.MissedDose && it.medicine == med.name })
    }

    @Test
    fun `a dose inside the wait is not told yet`() {
        val store = Store(null, { NOW })
        val med = store.read().medicines.first()
        store.update { db -> db.medicines[0] = med.copy(times = listOf("19:50")) } // 10 minutes late, wait is 15
        val events = mutableListOf<AlertEvent>()
        watcher(store, events).tick()
        assertTrue(events.none { it is AlertEvent.MissedDose && it.medicine == med.name })
    }

    @Test
    fun `later restarts the wait`() {
        var t = NOW
        val store = Store(null, { t })
        val med = store.read().medicines.first()
        store.update { db -> db.medicines[0] = med.copy(times = listOf("19:30")) }
        t = NOW.minus(Duration.ofMinutes(5)) // she says "later" at 19:55
        markDose(store, med.id, "19:30", "snoozed")
        t = NOW // 20:00: 30 minutes after the dose but only 5 after "later"
        val events = mutableListOf<AlertEvent>()
        val w = watcher(store, events)
        w.tick()
        assertTrue(events.none { it is AlertEvent.MissedDose && it.medicine == med.name })
        t = NOW.plus(Duration.ofMinutes(11)) // now 16 minutes after "later"
        w.tick()
        assertEquals(1, events.filterIsInstance<AlertEvent.MissedDose>().count { it.medicine == med.name })
    }

    @Test
    fun `doses already overdue when the watch starts are not announced`() {
        val store = Store(null, { NOW })
        val med = store.read().medicines.first()
        store.update { db -> db.medicines[0] = med.copy(times = listOf("19:00")) }
        val events = mutableListOf<AlertEvent>()
        val w = watcher(store, events)
        w.prime()
        w.tick()
        assertTrue(events.isEmpty())
    }

    @Test
    fun `a dose from many hours ago is not announced`() {
        val store = Store(null, { NOW })
        val med = store.read().medicines.first()
        store.update { db -> db.medicines[0] = med.copy(times = listOf("08:00")) } // 12 hours late
        val events = mutableListOf<AlertEvent>()
        watcher(store, events).tick()
        assertTrue(events.none { it is AlertEvent.MissedDose && it.medicine == med.name })
    }

    @Test
    fun `demo mode wait of 30 seconds`() {
        val store = Store(null, { NOW })
        val med = store.read().medicines.first()
        store.update { db -> db.medicines[0] = med.copy(times = listOf("19:59")) } // 1 minute late
        val events = mutableListOf<AlertEvent>()
        watcher(store, events, Duration.ofSeconds(30)).tick()
        assertTrue(events.any { it is AlertEvent.MissedDose && it.medicine == med.name })
    }
}

class PillCountTest {
    @AfterTest
    fun reset() { AlertHub.sink = null }

    @Test
    fun `taking a dose lowers the pill count and the days left`() {
        val store = newStore()
        val med = store.read().medicines.first()
        store.update { db -> db.medicines[0] = med.copy(pills = 20, times = listOf("08:00", "20:00"), stockDays = 10) }
        markDose(store, med.id, "20:00", "taken")
        val after = store.read().medicines[0]
        assertEquals(19, after.pills)
        assertEquals(10, after.stockDays) // 19 pills at 2 a day is 10 days
    }

    @Test
    fun `a medicine with no pill count is left alone`() {
        val store = newStore()
        val med = store.read().medicines.first()
        markDose(store, med.id, med.times.first(), "taken")
        assertNull(store.read().medicines[0].pills)
    }

    @Test
    fun `when about five days are left the family is told, once a day`() = runBlocking {
        val store = newStore()
        val tg = FakeTelegram()
        val links = FileLinkStore(null).also { it.redeem(it.newCode("default"), 1) }
        val n = Notifier(links, tg, null, { "default" }, CoroutineScope(Dispatchers.Unconfined), {})
        AlertHub.sink = { s, e -> n.handle(s, e) }
        val med = store.read().medicines.first()
        store.update { db -> db.medicines[0] = med.copy(pills = 12, times = listOf("08:00", "20:00")) }
        markDose(store, med.id, "08:00", "taken") // 11 pills: 6 days, no alert
        assertTrue(tg.sent.isEmpty())
        markDose(store, med.id, "20:00", "taken") // 10 pills: 5 days, alert
        assertEquals(1, tg.sent.size)
        assertTrue(tg.sent.single().second.contains("running low"))
        store.update { db -> db.doseLogs.clear() }
        markDose(store, med.id, "08:00", "taken") // 9 pills, still low, same day: no second alert
        assertEquals(1, tg.sent.size)
    }

    @Test
    fun `a pill count of zero says it has run out`() {
        assertTrue(familyText("Kamala", AlertEvent.LowStock("Amlodipine", 0, 0)).contains("run out"))
    }
}

class NotifyRoutesTest {
    @AfterTest
    fun reset() { AlertHub.sink = null }

    private fun app(env: Map<String, String>, tg: FakeTelegram? = FakeTelegram(), block: suspend io.ktor.server.testing.ApplicationTestBuilder.(FileLinkStore, FakeTelegram?) -> Unit) = runBlocking {
        val store = newStore()
        val links = FileLinkStore(null)
        testApplication {
            application {
                saathiModule(store, Agent("offline", null))
                notifyModule(UserStores.single(store), env, tg, links)
            }
            block(links, tg)
        }
    }

    private suspend fun io.ktor.server.testing.ApplicationTestBuilder.postJson(path: String, body: String = "{}") =
        client.post(path) { contentType(ContentType.Application.Json); setBody(body) }

    @Test
    fun `link makes a code and a bot link, and the code works`() = app(mapOf("TELEGRAM_BOT_USERNAME" to "@SaathiBot")) { links, _ ->
        val r = postJson("/api/telegram/link")
        assertEquals(HttpStatusCode.OK, r.status)
        val j = SaathiJson.parseToJsonElement(r.bodyAsText()).jsonObject
        val code = j["code"]!!.jsonPrimitive.content
        assertEquals("https://t.me/SaathiBot?start=$code", j["link"]!!.jsonPrimitive.content)
        assertEquals("default", links.redeem(code, 9))
    }

    @Test
    fun `status says how many chats are linked`() = app(emptyMap()) { links, _ ->
        links.redeem(links.newCode("default"), 1)
        val j = SaathiJson.parseToJsonElement(client.get("/api/telegram/status").bodyAsText()).jsonObject
        assertEquals("1", j["linkedChats"]!!.jsonPrimitive.content)
        assertEquals("true", j["configured"]!!.jsonPrimitive.content)
    }

    @Test
    fun `test message goes to linked chats`() = app(emptyMap()) { links, tg ->
        links.redeem(links.newCode("default"), 7)
        val j = SaathiJson.parseToJsonElement(postJson("/api/telegram/test").bodyAsText()).jsonObject
        assertEquals("1", j["sent"]!!.jsonPrimitive.content)
        assertEquals(7L, tg!!.sent.single().first)
    }

    @Test
    fun `without a bot token link says so and the rest still works`() = app(emptyMap(), tg = null) { _, _ ->
        assertEquals(HttpStatusCode.ServiceUnavailable, postJson("/api/telegram/link").status)
        assertEquals(HttpStatusCode.OK, client.get("/api/state").status)
    }

    @Test
    fun `setting the pill count updates days left, and rejects nonsense`() = app(emptyMap()) { _, _ ->
        val state = SaathiJson.parseToJsonElement(client.get("/api/state").bodyAsText()).jsonObject
        val id = (state["medicinesToday"] as kotlinx.serialization.json.JsonArray).first().jsonObject["id"]!!.jsonPrimitive.content
        assertEquals(HttpStatusCode.OK, postJson("/api/medicines/$id/stock", """{"pills": 14}""").status)
        assertEquals(HttpStatusCode.BadRequest, postJson("/api/medicines/$id/stock", """{"pills": -3}""").status)
        assertEquals(HttpStatusCode.NotFound, postJson("/api/medicines/nope/stock", """{"pills": 3}""").status)
    }

    @Test
    fun `the demo dose button works only in demo mode`() {
        app(emptyMap()) { _, _ -> assertEquals(HttpStatusCode.NotFound, postJson("/api/demo/dose").status) }
        app(mapOf("SAATHI_DEMO" to "true")) { _, _ ->
            val r = postJson("/api/demo/dose", """{"minutes": 2}""")
            assertEquals(HttpStatusCode.OK, r.status)
            assertNotNull(SaathiJson.parseToJsonElement(r.bodyAsText()).jsonObject["dueAt"])
            val state = SaathiJson.parseToJsonElement(client.get("/api/state").bodyAsText()).jsonObject
            assertTrue(state["medicinesToday"].toString().contains("Demo tablet"))
        }
    }

    @Test
    fun `family text is plain and names the person`() {
        assertEquals("Kamala has not taken Amlodipine 5 mg. It was due at 9:00 pm.", familyText("Kamala", AlertEvent.MissedDose("Amlodipine", "5 mg", "21:00")))
        assertFalse(familyText("Kamala", AlertEvent.Test).isBlank())
    }
}

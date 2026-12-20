package app.saathi.server

import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.html.respondHtml
import io.ktor.server.http.content.staticResources
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.request.header
import io.ktor.server.request.path
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.response.respondRedirect
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class StateView(
    val mode: String,
    val today: String,
    val now: String,
    val elder: Elder,
    val contacts: List<Contact>,
    val medicinesToday: List<MedicineToday>,
    val appointments: List<Appointment>,
    val orders: List<Order>,
    val feed: List<FeedEvent>,
    val alerts: List<Alert>,
    val checkins: List<Checkin>,
    val pending: List<PendingAction>,
    val settings: UserSettings = UserSettings(),
    val prescriptions: List<PrescriptionRecord> = emptyList(),
    val medicineHistory: List<MedicineHistoryEntry> = emptyList(),
    val healthMetrics: List<HealthMetricEntry> = emptyList(),
    val medicineDiscipline: MedicineDisciplineStats = MedicineDisciplineStats(),
    val weeklyMetrics: List<WeeklyMetricStats> = emptyList(),
)

@Serializable
data class TalkResponse(val conversationId: String, val reply: String, val actions: List<ClientAction>, val mode: String)

@Serializable
data class SosResponse(val alert: Alert, val contacts: List<Contact>)

fun buildState(store: Store, mode: String): StateView {
    val db = store.read()
    val now = store.now()
    return StateView(
        mode = mode,
        today = istDateKey(now),
        now = now.toString(),
        elder = db.elder,
        contacts = db.contacts.toList(),
        medicinesToday = medicinesToday(db, now),
        appointments = upcomingAppointments(db, now),
        orders = db.orders.take(10),
        feed = db.feed.take(40),
        alerts = db.alerts.take(10),
        checkins = db.checkins.take(7),
        pending = db.pendingActions.filter { it.status == "awaiting" },
        settings = db.settings,
        prescriptions = db.prescriptions.take(30),
        medicineHistory = effectiveMedicineHistory(db, now.toString()),
        healthMetrics = db.healthMetrics.take(50),
        medicineDiscipline = computeMedicineDiscipline(db, now),
        weeklyMetrics = computeWeeklyHealthMetrics(db, now),
    )
}

private suspend fun ApplicationCall.jsonBody(): JsonObject =
    try {
        SaathiJson.parseToJsonElement(receiveText()) as? JsonObject ?: JsonObject(emptyMap())
    } catch (_: Exception) {
        JsonObject(emptyMap())
    }

private fun resolveAlert(store: Store, id: String): Boolean = store.update { db ->
    val a = db.alerts.firstOrNull { it.id == id } ?: return@update false
    a.status = "resolved"
    a.steps.add(AlertStep(store.now().toString(), "Marked safe by family"))
    true
}

/** Login off: one shared store (how the tests and the first demos work). */
fun Application.saathiModule(store: Store, agent: Agent, allowReset: Boolean = true) =
    saathiModule(UserStores.single(store), agent, allowReset)

/**
 * The whole server: phone API, family dashboard, static files.
 * With a [verifier], every /api call (except /api/auth/config) needs "Authorization: Bearer <Firebase ID token>"
 * and works on that user's own store. [familyUid] picks whose data the family web page shows (it has no login yet).
 */
fun Application.saathiModule(
    stores: UserStores,
    agent: Agent,
    allowReset: Boolean = true,
    verifier: TokenVerifier? = null,
    familyUid: String? = null,
) {
    install(ContentNegotiation) { json(SaathiJson) }
    // The Android app calls from its own origin, so allow cross-origin calls.
    install(CORS) {
        anyHost()
        allowMethod(HttpMethod.Post)
        allowHeader(HttpHeaders.ContentType)
        allowHeader(HttpHeaders.Authorization)
    }

    if (verifier != null) {
        intercept(ApplicationCallPipeline.Plugins) {
            val path = call.request.path()
            if (!path.startsWith("/api/") || path == "/api/auth/config") return@intercept
            val token = call.request.header(HttpHeaders.Authorization)?.removePrefix("Bearer ")?.trim().orEmpty()
            val user = if (token.isEmpty()) null else verifier.verify(token)
            if (user == null) {
                call.respond(HttpStatusCode.Unauthorized, obj("error" to "sign in required"))
                finish()
            } else {
                call.attributes.put(AuthUserKey, user)
            }
        }
    }

    /** The caller's own store (the shared one when login is off). */
    fun storeOf(call: ApplicationCall): Store {
        val user = call.attributes.getOrNull(AuthUserKey) ?: return stores.default
        return stores.forUser(user.uid).also { personalise(it, user) }
    }

    fun familyStore(): Store = familyUid?.let { stores.forUser(it) } ?: stores.default

    routing {
        staticResources("/static", "static")

        // Public: the app asks this first to know whether to show the sign-in screen.
        get("/api/auth/config") { call.respond(obj("loginRequired" to (verifier != null))) }

        get("/api/me") {
            val u = call.attributes.getOrNull(AuthUserKey)
            call.respond(obj("uid" to u?.uid, "email" to u?.email, "name" to u?.name))
        }

        get("/api/state") { call.respond(buildState(storeOf(call), agent.provider)) }

        post("/api/settings") {
            val store = storeOf(call)
            val b = call.jsonBody()
            val langCode = b.str("language").ifBlank { null }
            val lang = langCode?.let { Lang.fromCode(it) }
            // The language (English, Hindi or Bangla) is saved with the account, so it follows her to a new phone.
            if (langCode != null && lang == null) return@post call.respond(HttpStatusCode.BadRequest, obj("error" to "language must be en, hi or bn"))
            fun boolField(key: String): Boolean? =
                (b[key] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toBooleanStrictOrNull()

            val nowStr = store.now().toString()
            val updated = store.update { db ->
                val cur = db.settings
                val consent = boolField("consentAccepted") ?: cur.consentAccepted
                val next = cur.copy(
                    language = lang ?: cur.language,
                    speakSlower = boolField("speakSlower") ?: cur.speakSlower,
                    voiceMode = b.str("voiceMode").ifBlank { cur.voiceMode },
                    confirmReadBack = boolField("confirmReadBack") ?: cur.confirmReadBack,
                    addressStyle = b.str("addressStyle").ifBlank { cur.addressStyle },
                    shareMedicinesWithFamily = boolField("shareMedicinesWithFamily") ?: cur.shareMedicinesWithFamily,
                    shareAppointmentsWithFamily = boolField("shareAppointmentsWithFamily") ?: cur.shareAppointmentsWithFamily,
                    shareCheckinMoodWithFamily = boolField("shareCheckinMoodWithFamily") ?: cur.shareCheckinMoodWithFamily,
                    shareLocationOnSos = boolField("shareLocationOnSos") ?: cur.shareLocationOnSos,
                    consentAccepted = consent,
                    consentAt = if (consent && cur.consentAt == null) nowStr else cur.consentAt,
                    updatedAt = nowStr,
                )
                db.settings = next
                if (lang != null) db.elder = db.elder.copy(language = lang)
                next
            }
            call.respond(updated)
        }

        /** Updates elder profile, medical ID metadata, and marks onboarding setup complete. */
        post("/api/profile") {
            val store = storeOf(call)
            val b = call.jsonBody()
            val hasName = b.containsKey("name")
            val rawName = b.str("name").trim().take(60)
            if (hasName && rawName.isEmpty()) {
                return@post call.respond(HttpStatusCode.BadRequest, obj("error" to "name cannot be blank"))
            }
            val langCode = b.str("language").ifBlank { null }
            val lang = langCode?.let { Lang.fromCode(it) }
            if (langCode != null && lang == null) {
                return@post call.respond(HttpStatusCode.BadRequest, obj("error" to "language must be en, hi or bn"))
            }
            val ageVal = b.int("age")?.coerceIn(1, 130)
            val onboardingDone = (b["onboardingCompleted"] as? kotlinx.serialization.json.JsonPrimitive)
                ?.content?.toBooleanStrictOrNull()

            val nowStr = store.now().toString()
            val updatedElder = store.update { db ->
                val cur = db.elder
                val nextElder = cur.copy(
                    name = if (hasName) rawName else cur.name,
                    age = ageVal ?: cur.age,
                    language = lang ?: cur.language,
                    area = if (b.containsKey("area")) b.str("area").trim().take(60) else cur.area,
                    city = if (b.containsKey("city")) b.str("city").trim().take(60) else cur.city,
                    phone = if (b.containsKey("phone")) b.str("phone").trim().take(24) else cur.phone,
                    bloodGroup = if (b.containsKey("bloodGroup")) b.str("bloodGroup").trim().take(16) else cur.bloodGroup,
                    conditions = if (b.containsKey("conditions")) b.str("conditions").trim().take(240) else cur.conditions,
                    allergies = if (b.containsKey("allergies")) b.str("allergies").trim().take(240) else cur.allergies,
                    emergencyNotes = if (b.containsKey("emergencyNotes")) b.str("emergencyNotes").trim().take(280) else cur.emergencyNotes,
                    onboardingCompleted = onboardingDone ?: cur.onboardingCompleted,
                )
                db.elder = nextElder
                if (lang != null) db.settings = db.settings.copy(language = lang, updatedAt = nowStr)
                if (onboardingDone == true && !cur.onboardingCompleted) {
                    db.feed.add(
                        0,
                        FeedEvent(
                            id = newId("f"),
                            at = nowStr,
                            kind = "system",
                            title = "Profile setup completed: ${nextElder.name}",
                            detail = listOfNotNull(
                                "Age ${nextElder.age}".takeIf { nextElder.age > 0 },
                                nextElder.area.takeIf { it.isNotBlank() },
                                nextElder.bloodGroup.takeIf { it.isNotBlank() }?.let { "Blood $it" },
                            ).joinToString(" · "),
                            severity = "info",
                        ),
                    )
                }
                nextElder
            }
            call.respond(HttpStatusCode.OK, updatedElder)
        }

        post("/api/talk") {
            val store = storeOf(call)
            val owner = call.attributes.getOrNull(AuthUserKey)?.uid.orEmpty()
            val b = call.jsonBody()
            val text = b.str("text").trim().take(500)
            if (text.isEmpty()) return@post call.respond(HttpStatusCode.BadRequest, obj("error" to "text is required"))
            val lang = Lang.fromCode(b.str("lang")) ?: store.read().elder.language
            Lang.fromCode(b.str("lang"))?.let { rememberLanguage(store, it) } // the account remembers the language she is using
            val conv = getConversation(b.str("conversationId").ifBlank { null }, owner)
            val reply = shortcutAnswer(conv, text, lang, store) ?: agent.turn?.invoke(store, conv, text, lang) ?: run {
                conv.turn += 1
                offlineTurn(text, lang, ToolCtx(store, conv.id, conv.turn, lang))
            }
            call.respond(TalkResponse(conv.id, reply.reply, reply.actions, reply.mode))
        }

        post("/api/actions/{id}/confirm") {
            val out = confirmPending(storeOf(call), call.parameters["id"].orEmpty(), ConfirmBy.Button)
            call.respond(if (out.isError) HttpStatusCode.Conflict else HttpStatusCode.OK, out)
        }
        post("/api/actions/{id}/cancel") {
            val out = cancelPending(storeOf(call), call.parameters["id"].orEmpty())
            call.respond(if (out.isError) HttpStatusCode.Conflict else HttpStatusCode.OK, out)
        }

        post("/api/medicines/{id}/taken") {
            val out = markDose(storeOf(call), call.parameters["id"].orEmpty(), call.jsonBody().str("time"), "taken")
            call.respond(if (out.isError) HttpStatusCode.BadRequest else HttpStatusCode.OK, out)
        }
        post("/api/medicines/{id}/later") {
            val out = markDose(storeOf(call), call.parameters["id"].orEmpty(), call.jsonBody().str("time"), "snoozed")
            call.respond(if (out.isError) HttpStatusCode.BadRequest else HttpStatusCode.OK, out)
        }

        post("/api/medicines/{id}/order") {
            val store = storeOf(call)
            val medId = call.parameters["id"].orEmpty()
            val now = store.now().toString()
            val placed = store.update { db ->
                val med = db.medicines.firstOrNull { it.id == medId } ?: return@update null
                val perDay = med.times.size.coerceAtLeast(1)
                val qtyPacks = ((perDay * 30) + 14) / 15
                val prod = db.products.firstOrNull { it.id == med.productId }
                val item = OrderItem(
                    productId = prod?.id ?: med.productId.ifBlank { med.id },
                    name = prod?.name ?: med.name,
                    pack = prod?.pack ?: "30-day refill",
                    qty = qtyPacks.coerceIn(1, 10),
                    price = prod?.price ?: 0,
                )
                val order = Order(
                    id = newId("o"),
                    items = listOf(item),
                    total = item.price * item.qty,
                    pharmacy = db.pharmacy,
                    status = "placed",
                    eta = "tomorrow by 7 pm",
                    createdAt = now,
                )
                db.orders.add(0, order)
                db.feed.add(0, FeedEvent(newId("f"), now, "order", "Refill ordered: ${med.name}", "${item.qty} × ${item.name}. Arrives ${order.eta}.", "info"))
                order
            }
            if (placed == null) call.respond(HttpStatusCode.NotFound, obj("error" to "No medicine with that id."))
            else call.respond(HttpStatusCode.OK, placed)
        }

        post("/api/orders/{id}/received") {
            val store = storeOf(call)
            val orderId = call.parameters["id"].orEmpty()
            val medIdHint = call.jsonBody().str("medicineId").ifBlank { null }
            val now = store.now().toString()
            val updated = store.update { db ->
                val oIdx = db.orders.indexOfFirst { it.id == orderId }
                if (oIdx < 0) return@update false
                val ord = db.orders[oIdx]
                db.orders[oIdx] = ord.copy(status = "delivered")
                val targetIndices = db.medicines.indices.filter { i ->
                    val m = db.medicines[i]
                    (medIdHint != null && m.id == medIdHint) ||
                        ord.items.any { item ->
                            (m.productId.isNotBlank() && item.productId == m.productId) ||
                                item.name.contains(m.name.substringBefore(' '), ignoreCase = true)
                        }
                }
                targetIndices.forEach { i ->
                    val m = db.medicines[i]
                    val perDay = m.times.size.coerceAtLeast(1)
                    val curPills = m.pills ?: (m.stockDays * perDay)
                    val nextPills = curPills + (perDay * 30)
                    val nextDays = (nextPills + perDay - 1) / perDay
                    db.medicines[i] = m.copy(pills = nextPills, stockDays = nextDays)
                }
                db.feed.add(0, FeedEvent(newId("f"), now, "order", "Refill delivered", ord.items.joinToString(", ") { it.name }, "info"))
                true
            }
            if (!updated) call.respond(HttpStatusCode.NotFound, obj("error" to "No order with that id."))
            else call.respond(HttpStatusCode.OK, obj("ok" to true))
        }

        post("/api/contacts") {
            val store = storeOf(call)
            val b = call.jsonBody()
            val name = b.str("name").trim().take(60)
            val relation = b.str("relation").trim().take(40).ifEmpty { "family" }
            val phone = b.str("phone").trim().take(24)
            val role = b.str("role").trim().take(24).ifEmpty { "family" }
            if (name.isEmpty() || phone.isEmpty()) {
                return@post call.respond(HttpStatusCode.BadRequest, obj("error" to "name and phone are required"))
            }
            val now = store.now().toString()
            val added = store.update { db ->
                val nextOrder = (db.contacts.maxOfOrNull { it.notifyOrder } ?: 0) + 1
                val contact = Contact(newId("c"), name, relation, phone, role, nextOrder)
                db.contacts.add(contact)
                db.feed.add(0, FeedEvent(newId("f"), now, "system", "Added contact: $name", "$relation · $phone", "info"))
                contact
            }
            call.respond(HttpStatusCode.OK, added)
        }

        // The SOS button never waits for the AI.
        post("/api/sos") {
            val store = storeOf(call)
            val reason = call.jsonBody().str("reason").ifBlank { "SOS button held" }.take(120)
            val alert = raiseSos(store, reason)
            call.respond(SosResponse(alert, store.read().contacts.sortedBy { it.notifyOrder }))
        }

        post("/api/alerts/{id}/resolve") {
            val ok = resolveAlert(storeOf(call), call.parameters["id"].orEmpty())
            call.respond(if (ok) HttpStatusCode.OK else HttpStatusCode.NotFound, obj("ok" to ok))
        }

        post("/api/reset") {
            if (!allowReset) {
                return@post call.respond(HttpStatusCode.Forbidden, obj("error" to "reset is switched off for this data store (set SAATHI_ALLOW_RESET=true)"))
            }
            storeOf(call).reset()
            call.respond(obj("ok" to true))
        }

        // Family dashboard (server-rendered; refreshes itself every few seconds). No login yet: see familyUid.
        get("/") { call.respondRedirect("/family") }
        get("/family") { call.respondHtml { familyPage(buildState(familyStore(), agent.provider)) } }
        post("/family/alerts/{id}/resolve") {
            resolveAlert(familyStore(), call.parameters["id"].orEmpty())
            call.respondRedirect("/family")
        }
    }
}

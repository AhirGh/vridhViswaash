package app.saathi.server

import app.saathi.server.notify.AlertEvent
import app.saathi.server.notify.AlertHub
import app.saathi.server.notify.REFILL_DAYS
import java.time.Instant
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** [lang] is the language the elder is using: the text on her yes cards is written in it. */
data class ToolCtx(val store: Store, val conversationId: String, val turn: Int, val lang: Lang = Lang.EN)

/** How a prepared action is being confirmed: the big Yes button, or the model in a later turn. */
sealed class ConfirmBy {
    data object Button : ConfirmBy()
    data class Voice(val conversationId: String, val turn: Int) : ConfirmBy()
}

/** A tool the assistant may call. [schema] is standard JSON Schema; each AI provider adapts it. */
data class ToolDef(val name: String, val description: String, val schema: JsonObject)

private fun str(description: String) = obj("type" to "string", "description" to description)

private fun schema(vararg props: Pair<String, JsonObject>): JsonObject = obj(
    "type" to "object",
    "properties" to props.toMap(),
    "required" to props.map { it.first },
    "additionalProperties" to false,
)

val TOOL_DEFS: List<ToolDef> = listOf(
    ToolDef(
        "get_today",
        "Today's picture for the elder: her medicines with each dose's status (taken, due, upcoming, snoozed), medicines running low, upcoming appointments, actions waiting for her yes, and her care circle. Call this first whenever the request touches medicines, appointments or family.",
        schema(),
    ),
    ToolDef(
        "find_doctors",
        "Find doctors near the elder and their free slots. Query in English with words for the speciality or name, e.g. 'knee pain', 'heart', 'eyes', 'Dr. Sen'. An empty string lists all doctors.",
        schema("query" to str("English words to match against name or speciality, or an empty string")),
    ),
    ToolDef(
        "propose_appointment",
        "Prepare a booking for one free slot. This does NOT book it: it returns a summary that you must read to the elder, then ask yes or no. Only after she says yes in her next reply, call confirm_pending_action.",
        schema("doctor_id" to str("doctor_id from find_doctors"), "slot" to str("The exact slot string from find_doctors next_slots")),
    ),
    ToolDef(
        "search_medicines",
        "Search the partner pharmacy's catalogue. Query in English, e.g. 'bp tablets', 'paracetamol', 'pain gel'. Results mark which products are her own regular medicines.",
        schema("query" to str("English words for the medicine or product")),
    ),
    ToolDef(
        "propose_medicine_order",
        "Prepare a medicine order. This does NOT order: it returns the items and total that you must read to the elder, then ask yes or no. Only after she says yes in her next reply, call confirm_pending_action. Quantity is number of packs, 1 to 10.",
        schema(
            "items" to obj(
                "type" to "array",
                "description" to "Products to order",
                "items" to schema(
                    "product_id" to str("product_id from search_medicines or get_today"),
                    "quantity" to obj("type" to "integer", "description" to "Number of packs, 1 to 10"),
                ),
            ),
        ),
    ),
    ToolDef(
        "confirm_pending_action",
        "Carry out a prepared booking or order. Call ONLY when the elder clearly said yes to that exact summary in her latest reply.",
        schema("pending_action_id" to str("pending_action_id from the propose tool")),
    ),
    ToolDef(
        "cancel_pending_action",
        "Drop a prepared booking or order when the elder says no or changes her mind.",
        schema("pending_action_id" to str("pending_action_id from the propose tool")),
    ),
    ToolDef(
        "mark_medicine_taken",
        "Record that the elder has taken one scheduled dose today.",
        schema("medicine_id" to str("medicine_id from get_today"), "time" to str("The dose time 'HH:MM' from get_today")),
    ),
    ToolDef(
        "call_contact",
        "Start a phone call from her phone to someone in her care circle. Use their name or relation, e.g. 'Arjun', 'son', 'neighbour'.",
        schema("name" to str("Name or relation of the person to call")),
    ),
    ToolDef(
        "send_sos",
        "Raise an emergency alert to everyone in her care circle. Use at once, without asking first, if she mentions a fall, chest pain, trouble breathing, bleeding, fainting, confusion, or asks for help urgently.",
        schema("reason" to str("Short reason in English, e.g. 'fell in the bathroom'")),
    ),
    ToolDef(
        "save_checkin",
        "Save the daily check-in for the family after you have asked how she slept, any pain, and how she feels. Use English words; 'not asked' for anything she did not answer.",
        schema(
            "sleep" to str("e.g. 'good', 'poor', 'woke up at night'"),
            "pain" to str("e.g. 'none', 'knee', 'headache'"),
            "mood" to str("e.g. 'cheerful', 'a little low', 'lonely'"),
            "notes" to str("Anything else the family should know, or an empty string"),
        ),
    ),
    ToolDef(
        "open_prescription_scan",
        "Open the camera screen so she (or her family) can photograph a doctor's prescription. The app reads it and shows the medicines on a yes/no card before anything is added. Use when she says she has a new prescription or wants her medicines read from paper.",
        schema(),
    ),
    ToolDef(
        "snooze_medicine",
        "She says 'later' for a scheduled dose: record it so the family can see, and remind her again soon.",
        schema("medicine_id" to str("medicine_id from get_today"), "time" to str("The dose time 'HH:MM' from get_today")),
    ),
    ToolDef(
        "cancel_appointment",
        "Cancel one of her booked appointments. Only when she clearly asks to cancel it; say which appointment you are cancelling first.",
        schema("appointment_id" to str("appointment_id from get_today upcoming_appointments")),
    ),
    ToolDef(
        "message_family",
        "Send a short message from the elder to her family's Saathi app, e.g. 'I am fine, don't worry'.",
        schema("text" to str("The message, in her words, translated to English")),
    ),
)

private fun addFeed(db: Db, now: Instant, kind: String, title: String, detail: String, severity: String) {
    db.feed.add(0, FeedEvent(newId("f"), now.toString(), kind, title, detail, severity))
    while (db.feed.size > 200) db.feed.removeAt(db.feed.size - 1)
}

private fun err(message: String) = ToolOutcome(obj("error" to message), emptyList(), isError = true)

private fun words(q: String): List<String> =
    q.lowercase().split(Regex("[^a-z0-9.]+")).filter { it.length >= 2 }

private val ALIASES: Map<String, List<String>> = mapOf(
    "bp" to listOf("blood", "pressure", "amlodipine"),
    "pressure" to listOf("amlodipine"),
    "sugar" to listOf("diabetes", "metformin"),
    "diabetes" to listOf("metformin"),
    "cholesterol" to listOf("atorvastatin"),
    "calcium" to listOf("calcium"),
    "bones" to listOf("calcium", "orthopaedic"),
    "pain" to listOf("paracetamol", "gel", "diclofenac"),
    "fever" to listOf("paracetamol"),
    "knee" to listOf("orthopaedic", "joints", "gel"),
    "heart" to listOf("cardiologist"),
    "eye" to listOf("eye"),
    "eyes" to listOf("eye"),
)

private fun expand(q: String): List<String> = words(q).flatMap { listOf(it) + (ALIASES[it] ?: emptyList()) }.distinct()

private fun score(haystack: String, terms: List<String>): Int {
    val h = haystack.lowercase()
    return terms.count { h.contains(it) }
}

private fun matchContact(db: Db, query: String): Contact? {
    val q = query.lowercase()
    if (q.isBlank()) return null
    return db.contacts.firstOrNull { q.contains(it.name.lowercase()) || it.name.lowercase().contains(q.trim()) }
        ?: db.contacts.firstOrNull { q.contains(it.relation.lowercase()) }
        ?: if (Regex("(son|beta|chele|ছেলে|बेटा)", RegexOption.IGNORE_CASE).containsMatchIn(query)) db.contacts.firstOrNull { it.relation == "son" } else null
}

fun raiseSos(store: Store, reason: String): Alert {
    val now = store.now()
    val created = store.update { db ->
        val circle = db.contacts.sortedBy { it.notifyOrder }
        val alert = Alert(
            id = newId("a"), kind = "sos", reason = reason, at = now.toString(), status = "open",
            steps = mutableListOf(
                AlertStep(now.toString(), "SOS raised: $reason"),
                AlertStep(now.toString(), "Alert sent to ${circle.joinToString(", ") { it.name }}"),
            ),
        )
        db.alerts.add(0, alert)
        addFeed(db, now, "sos", "SOS: $reason", "${circle.firstOrNull()?.name ?: "Family"} is being called first.", "urgent")
        alert
    }
    AlertHub.emit(store, AlertEvent.Sos(reason, created.id))
    return created
}

fun markDose(store: Store, medicineId: String, time: String, status: String): ToolOutcome {
    val now = store.now()
    var low: AlertEvent? = null
    val out = store.update { db ->
        val med = db.medicines.firstOrNull { it.id == medicineId } ?: return@update err("No medicine with id $medicineId.")
        if (time !in med.times) return@update err("${med.name} is scheduled at ${med.times.joinToString(", ")}, not $time.")
        val date = istDateKey(now)
        val existing = db.doseLogs.filter { it.medicineId == med.id && it.date == date && it.time == time }
        if (existing.any { it.status == "taken" }) {
            return@update ToolOutcome(obj("already_taken" to true, "medicine" to med.name, "time" to time))
        }
        if (status == "taken") {
            db.doseLogs = db.doseLogs.filterNot { it.medicineId == med.id && it.date == date && it.time == time }.toMutableList()
        }
        db.doseLogs.add(DoseLog(newId("dl"), med.id, date, time, status, now.toString()))
        if (status == "taken") {
            recordMedicineUsage(
                db = db,
                name = med.name,
                dose = med.dose,
                times = med.times,
                instructions = med.instructions,
                durationDays = med.stockDays,
                source = "taken",
                nowIso = now.toString(),
                incrementTaken = true,
            )
        }
        pruneOldDoseLogs(db, now)
        addFeed(
            db, now, "medicine",
            if (status == "taken") "Took ${med.name}" else "Said \"later\" to ${med.name}",
            "${formatClock(time)} dose",
            if (status == "taken") "info" else "attention",
        )
        // Pills go down when a dose is taken; when only a few days are left the family hears about it.
        if (status == "taken" && med.pills != null) {
            val left = (med.pills - 1).coerceAtLeast(0)
            val perDay = med.times.size.coerceAtLeast(1)
            val days = (left + perDay - 1) / perDay
            db.medicines[db.medicines.indexOfFirst { it.id == med.id }] = med.copy(pills = left, stockDays = days)
            if (days <= REFILL_DAYS) low = AlertEvent.LowStock(med.name, days, left)
        }
        ToolOutcome(obj("recorded" to status, "medicine" to med.name, "time" to time))
    }
    low?.let { AlertHub.emit(store, it) }
    return out
}

fun confirmPending(store: Store, id: String, by: ConfirmBy): ToolOutcome {
    val now = store.now()
    var event: AlertEvent? = null
    val out = store.update { db ->
        val p = db.pendingActions.firstOrNull { it.id == id } ?: return@update err("No prepared action with id $id.")
        if (p.status != "awaiting") return@update err("This action is already ${p.status}.")
        if (by is ConfirmBy.Voice) {
            if (by.conversationId != p.conversationId) return@update err("This action belongs to another conversation.")
            if (by.turn <= p.createdTurn) {
                return@update err("She has not answered yet. Read the summary to her and ask yes or no. Confirm only after she says yes in her next reply.")
            }
        }
        when (p) {
            is BookAppointmentAction -> {
                val doc = db.doctors.firstOrNull { it.id == p.payload.doctorId }
                if (doc == null || p.payload.slot !in doc.slots || !Instant.parse(p.payload.slot).isAfter(now)) {
                    p.status = "cancelled"
                    return@update err("That slot is no longer free. Find another slot with find_doctors.")
                }
                doc.slots = doc.slots.filter { it != p.payload.slot }.toMutableList()
                val appt = Appointment(newId("ap"), doc.id, doc.name, doc.specialty, doc.clinic, p.payload.slot, "booked", now.toString())
                db.appointments.add(appt)
                p.status = "confirmed"
                addFeed(db, now, "appointment", "Appointment booked with ${doc.name}", "${formatSlot(appt.time)} at ${doc.clinic}. Fee ₹${doc.fee}.", "info")
                event = AlertEvent.Booked(doc.name, formatSlot(appt.time))
                ToolOutcome(
                    obj("booked" to true, "doctor" to doc.name, "when" to formatSlot(appt.time), "clinic" to doc.clinic),
                    listOf(ClientAction.Done("Booked: ${doc.name}, ${formatSlot(appt.time)}")),
                )
            }
            is AddMedicinesAction -> {
                val added = mutableListOf<String>()
                val skipped = mutableListOf<String>()
                for (m in p.payload.medicines) {
                    val dup = db.medicines.any { it.name.equals(m.name, ignoreCase = true) && it.dose.equals(m.dose, ignoreCase = true) }
                    if (dup) { skipped += m.name; continue }
                    db.medicines.add(
                        Medicine(
                            newId("m"), m.name, "", m.dose, m.times, m.instructions, m.durationDays ?: 30, "",
                            pills = m.durationDays?.let { it * m.times.size.coerceAtLeast(1) },
                        ),
                    )
                    added += m.name
                    recordMedicineUsage(
                        db = db,
                        name = m.name,
                        dose = m.dose,
                        times = m.times,
                        instructions = m.instructions,
                        durationDays = m.durationDays ?: 30,
                        source = "scan",
                        nowIso = now.toString(),
                        incrementPrescription = true,
                    )
                }
                p.status = "confirmed"
                addFeed(db, now, "medicine", "${added.size} medicine(s) added from a prescription", added.joinToString(", ").ifBlank { "nothing new" }, "info")
                ToolOutcome(
                    obj("added" to added, "already_had" to skipped),
                    listOf(ClientAction.Done(if (added.isEmpty()) "Nothing new to add" else "Added: ${added.joinToString(", ")}")),
                )
            }
            is OrderMedicinesAction -> {
                val order = Order(newId("o"), p.payload.items, p.payload.total, db.pharmacy, "placed", "tomorrow by 7 pm", now.toString())
                db.orders.add(0, order)
                event = AlertEvent.Ordered(order.total, order.eta)
                p.status = "confirmed"
                addFeed(
                    db, now, "order", "Medicines ordered (₹${order.total})",
                    order.items.joinToString(", ") { "${it.qty} × ${it.name}" } + ". Arrives ${order.eta}.", "info",
                )
                ToolOutcome(
                    obj("ordered" to true, "total_rupees" to order.total, "arrives" to order.eta),
                    listOf(ClientAction.Done("Ordered: ₹${order.total}, arrives ${order.eta}")),
                )
            }
        }
    }
    event?.let { AlertHub.emit(store, it) }
    return out
}

fun cancelPending(store: Store, id: String): ToolOutcome = store.update { db ->
    val p = db.pendingActions.firstOrNull { it.id == id } ?: return@update err("No prepared action with id $id.")
    if (p.status != "awaiting") return@update err("This action is already ${p.status}.")
    p.status = "cancelled"
    ToolOutcome(obj("cancelled" to true))
}

private fun addPending(db: Db, p: PendingAction): ToolOutcome {
    // A new proposal replaces any older one of the same kind that is still waiting.
    for (old in db.pendingActions) if (old::class == p::class && old.status == "awaiting") old.status = "cancelled"
    db.pendingActions.add(p)
    val fields = mutableMapOf<String, Any?>(
        "pending_action_id" to p.id,
        "summary" to p.summary,
        "next_step" to "Read this summary to her in her language and ask yes or no. Do not confirm in this turn.",
    )
    if (p is OrderMedicinesAction) fields["total_rupees"] = p.payload.total
    return ToolOutcome(JsonObject(fields.mapValues { toJson(it.value) }), listOf(ClientAction.Confirm(p)))
}

fun runTool(name: String, input: JsonObject, ctx: ToolCtx): ToolOutcome {
    val store = ctx.store
    val now = store.now()

    return when (name) {
        "get_today" -> {
            val db = store.read()
            val meds = medicinesToday(db, now)
            ToolOutcome(
                obj(
                    "elder" to "${db.elder.name}, ${db.elder.age}, ${db.elder.area}, ${db.elder.city}",
                    "medicines" to meds.map { m ->
                        obj(
                            "medicine_id" to m.id, "name" to m.name, "for" to m.purpose, "dose" to m.dose,
                            "instructions" to m.instructions, "product_id" to m.productId, "stock_days_left" to m.stockDays,
                            "doses" to m.doses.map { d -> obj("time" to d.time, "label" to formatClock(d.time), "status" to d.status) },
                        )
                    },
                    "running_low" to meds.filter { it.stockDays <= 5 }.map { "${it.name} (${it.stockDays} days left)" },
                    "upcoming_appointments" to upcomingAppointments(db, now).map {
                        obj("appointment_id" to it.id, "doctor" to it.doctorName, "specialty" to it.specialty, "clinic" to it.clinic, "when" to formatSlot(it.time))
                    },
                    "waiting_for_her_yes" to db.pendingActions.filter { it.status == "awaiting" }
                        .map { obj("pending_action_id" to it.id, "summary" to it.summary) },
                    "care_circle" to db.contacts.map { "${it.name} (${it.relation})" },
                    "open_alerts" to db.alerts.count { it.status == "open" },
                ),
            )
        }

        "find_doctors" -> {
            val db = store.read()
            val terms = expand(input.str("query"))
            val ranked = db.doctors.map { it to score("${it.name} ${it.specialty} ${it.clinic} ${it.area}", terms) }.sortedByDescending { it.second }
            val hasHit = (ranked.firstOrNull()?.second ?: 0) > 0
            val matched = if (terms.isNotEmpty() && hasHit) ranked.filter { it.second > 0 } else ranked
            val fields = mutableMapOf<String, Any?>()
            if (terms.isNotEmpty() && !hasHit) fields["note"] = "No exact match, listing all doctors."
            fields["doctors"] = matched.map { (d, _) ->
                obj(
                    "doctor_id" to d.id, "name" to d.name, "specialty" to d.specialty, "clinic" to "${d.clinic}, ${d.area}",
                    "fee_rupees" to d.fee,
                    "next_slots" to d.slots.filter { Instant.parse(it).isAfter(now) }.take(4).map { obj("slot" to it, "label" to formatSlot(it)) },
                )
            }
            ToolOutcome(JsonObject(fields.mapValues { toJson(it.value) }))
        }

        "propose_appointment" -> store.update { db ->
            val doc = db.doctors.firstOrNull { it.id == input.str("doctor_id") }
                ?: return@update err("No doctor with id ${input.str("doctor_id")}. Use find_doctors.")
            val slot = input.str("slot")
            if (slot !in doc.slots || !Instant.parse(slot).isAfter(now)) {
                return@update err("That slot is not free with ${doc.name}. Use a slot from find_doctors next_slots.")
            }
            addPending(
                db,
                BookAppointmentAction(
                    id = newId("pa"),
                    summary = bookingSummary(ctx.lang, doc.name, doc.specialty, slot, doc.clinic, doc.area, doc.fee),
                    payload = BookPayload(doc.id, slot, doc.name, doc.specialty, "${doc.clinic}, ${doc.area}", doc.fee),
                    conversationId = ctx.conversationId, createdTurn = ctx.turn, status = "awaiting", createdAt = now.toString(),
                ),
            )
        }

        "search_medicines" -> {
            val db = store.read()
            val terms = expand(input.str("query"))
            val own = db.medicines.map { it.productId }.toSet()
            val ranked = db.products
                .map { p ->
                    val med = db.medicines.firstOrNull { it.productId == p.id }
                    p to (score("${p.name} ${med?.purpose ?: ""}", terms) + if (p.id in own) 0.5 else 0.0)
                }
                .filter { it.second >= 1.0 }
                .sortedByDescending { it.second }
            ToolOutcome(
                obj(
                    "pharmacy" to db.pharmacy,
                    "products" to ranked.map { (p, _) ->
                        obj("product_id" to p.id, "name" to p.name, "pack" to p.pack, "price_rupees" to p.price, "her_regular_medicine" to (p.id in own))
                    },
                ),
            )
        }

        "propose_medicine_order" -> {
            val rawItems = (input["items"] as? JsonArray) ?: JsonArray(emptyList())
            store.update { db ->
                if (rawItems.isEmpty()) return@update err("No items given.")
                val items = mutableListOf<OrderItem>()
                for (it in rawItems) {
                    val o = it as? JsonObject ?: JsonObject(emptyMap())
                    val pid = o.str("product_id")
                    val qty = (o["quantity"] as? JsonPrimitive)?.content?.toDoubleOrNull()?.let { q -> Math.round(q).toInt() } ?: 0
                    val p = db.products.firstOrNull { x -> x.id == pid } ?: return@update err("No product with id $pid. Use search_medicines.")
                    if (qty < 1 || qty > 10) return@update err("Quantity for ${p.name} must be 1 to 10 packs.")
                    items += OrderItem(p.id, p.name, p.pack, qty, p.price)
                }
                val total = items.sumOf { it.price * it.qty }
                addPending(
                    db,
                    OrderMedicinesAction(
                        id = newId("pa"),
                        summary = orderSummary(ctx.lang, items.joinToString(", ") { "${it.qty} × ${it.name} (${it.pack})" }, db.pharmacy, total),
                        payload = OrderPayload(items, total),
                        conversationId = ctx.conversationId, createdTurn = ctx.turn, status = "awaiting", createdAt = now.toString(),
                    ),
                )
            }
        }

        "confirm_pending_action" -> confirmPending(store, input.str("pending_action_id"), ConfirmBy.Voice(ctx.conversationId, ctx.turn))
        "cancel_pending_action" -> cancelPending(store, input.str("pending_action_id"))
        "mark_medicine_taken" -> markDose(store, input.str("medicine_id"), input.str("time"), "taken")
        "snooze_medicine" -> markDose(store, input.str("medicine_id"), input.str("time"), "snoozed")

        "open_prescription_scan" -> ToolOutcome(
            obj("opened" to true, "say" to "Tell her the camera is opening: lay the paper flat in good light and take one clear photo."),
            listOf(ClientAction.OpenScan),
        )

        "cancel_appointment" -> store.update { db ->
            val idx = db.appointments.indexOfFirst { it.id == input.str("appointment_id") && it.status == "booked" }
            if (idx < 0) return@update err("No booked appointment with id ${input.str("appointment_id")}. Use get_today.")
            val a = db.appointments[idx]
            db.appointments[idx] = a.copy(status = "cancelled")
            db.doctors.firstOrNull { it.id == a.doctorId }?.let { d ->
                if (a.time !in d.slots && Instant.parse(a.time).isAfter(now)) d.slots = (d.slots + a.time).sorted().toMutableList()
            }
            addFeed(db, now, "appointment", "Appointment with ${a.doctorName} cancelled", formatSlot(a.time), "attention")
            ToolOutcome(obj("cancelled" to true, "doctor" to a.doctorName, "when" to formatSlot(a.time)))
        }

        "call_contact" -> store.update { db ->
            val c = matchContact(db, input.str("name"))
                ?: return@update err("No one called \"${input.str("name")}\" in her circle: ${db.contacts.joinToString(", ") { it.name }}.")
            addFeed(db, now, "call", "${db.elder.name.substringBefore(' ')} called ${c.name}", "Started from Saathi", "info")
            ToolOutcome(obj("calling" to c.name, "relation" to c.relation), listOf(ClientAction.Call(c.name, c.phone)))
        }

        "send_sos" -> {
            val alert = raiseSos(store, input.str("reason").ifBlank { "asked for help" })
            ToolOutcome(
                obj(
                    "sos_sent" to true,
                    "told" to store.read().contacts.map { it.name },
                    "say" to "Tell her calmly that help is coming, that her family and neighbour have been told, and to stay where she is.",
                ),
                listOf(ClientAction.Sos(alert.id)),
            )
        }

        "save_checkin" -> store.update { db ->
            val date = istDateKey(now)
            val c = Checkin(newId("ck"), date, input.str("sleep"), input.str("pain"), input.str("mood"), input.str("notes"), now.toString())
            db.checkins = db.checkins.filter { it.date != date }.toMutableList()
            db.checkins.add(0, c)
            val pain = c.pain.isNotBlank() && !Regex("^(none|no|nil|not asked)$", RegexOption.IGNORE_CASE).matches(c.pain)
            addFeed(
                db, now, "checkin", "Daily check-in done",
                "Sleep: ${c.sleep}. Pain: ${c.pain}. Mood: ${c.mood}.${if (c.notes.isNotBlank()) " " + c.notes else ""}",
                if (pain) "attention" else "info",
            )
            ToolOutcome(obj("saved" to true))
        }

        "message_family" -> store.update { db ->
            addFeed(db, now, "message", "Message from ${db.elder.name.substringBefore(' ')}", input.str("text"), "info")
            ToolOutcome(obj("sent" to true))
        }

        else -> err("Unknown tool $name.")
    }
}

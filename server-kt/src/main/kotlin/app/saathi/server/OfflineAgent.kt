package app.saathi.server

/**
 * Keyword assistant used when no AI key is set or the AI call fails.
 * It covers the core tasks so a demo (or a bad network day) still works.
 */

private class Msg(val en: String, val hi: String, val bn: String) {
    fun get(lang: Lang) = when (lang) { Lang.EN -> en; Lang.HI -> hi; Lang.BN -> bn }
}

private fun fill(t: String, vars: Map<String, Any>): String =
    Regex("\\{(\\w+)\\}").replace(t) { vars[it.groupValues[1]]?.toString() ?: "" }

private val HELP = Msg(
    "I can book a doctor, order your medicines, tell you today's medicines, call {family}, or send help. What would you like?",
    "मैं डॉक्टर की बुकिंग कर सकती हूँ, दवाइयाँ मँगा सकती हूँ, आज की दवाइयाँ बता सकती हूँ, {family} को फ़ोन कर सकती हूँ, या मदद बुला सकती हूँ। आप क्या चाहेंगी?",
    "আমি ডাক্তার বুক করতে পারি, ওষুধ আনিয়ে দিতে পারি, আজকের ওষুধ বলে দিতে পারি, {family}-কে ফোন করতে পারি, বা সাহায্য ডাকতে পারি। কী করব বলুন?",
)
private val CALLING = Msg("Calling {name} now.", "{name} को फ़ोन लगा रही हूँ।", "{name}-কে ফোন করছি।")
private val SOS_MSG = Msg(
    "I have sent an alert to {names}. Help is coming. Please stay where you are.",
    "मैंने {names} को खबर कर दी है। मदद आ रही है। आप वहीं रहिए।",
    "আমি {names}-কে খবর দিয়েছি। সাহায্য আসছে। আপনি যেখানে আছেন সেখানেই থাকুন।",
)
private val PROPOSE_DOCTOR = Msg(
    "{doctor}, {specialty}, is free on {when} at {clinic}. The fee is ₹{fee}. Shall I book it? Please say yes or no.",
    "{doctor} ({specialty}) {when} को {clinic} में खाली हैं। फ़ीस ₹{fee} है। क्या मैं बुक कर दूँ? हाँ या ना बोलिए।",
    "{doctor} ({specialty}) {when}-এ {clinic}-এ ফাঁকা আছেন। ফি ₹{fee}। বুক করে দেব? হ্যাঁ বা না বলুন।",
)
private val PROPOSE_ORDER = Msg(
    "I will order {items}. Total ₹{total}, it arrives tomorrow by 7 pm. Shall I order? Please say yes or no.",
    "मैं {items} मँगा दूँगी। कुल ₹{total}, कल शाम 7 बजे तक आ जाएगी। मँगा दूँ? हाँ या ना बोलिए।",
    "আমি {items} আনিয়ে দেব। মোট ₹{total}, কাল সন্ধ্যা ৭টার মধ্যে আসবে। অর্ডার করব? হ্যাঁ বা না বলুন।",
)
private val BOOKED = Msg(
    "Done. Your appointment with {doctor} is booked for {when}. I have told your family.",
    "हो गया। {doctor} के साथ {when} की बुकिंग हो गई है। मैंने परिवार को बता दिया है।",
    "হয়ে গেছে। {doctor}-এর সঙ্গে {when}-এ অ্যাপয়েন্টমেন্ট বুক হয়েছে। পরিবারকে জানিয়ে দিয়েছি।",
)
private val ORDERED = Msg(
    "Done. Your medicines are ordered and will arrive tomorrow by 7 pm.",
    "हो गया। आपकी दवाइयाँ मँगा दी हैं, कल शाम 7 बजे तक आ जाएँगी।",
    "হয়ে গেছে। ওষুধ অর্ডার করা হয়েছে, কাল সন্ধ্যা ৭টার মধ্যে আসবে।",
)
private val CANCELLED = Msg("Okay, I have not done it.", "ठीक है, मैंने रद्द कर दिया।", "ঠিক আছে, বাতিল করে দিলাম।")
private val FAILED = Msg("Sorry, that could not be done. {why}", "माफ़ कीजिए, यह नहीं हो पाया। {why}", "দুঃখিত, এটা করা গেল না। {why}")
private val MEDS_TODAY = Msg("Your medicines today: {list}.", "आज की दवाइयाँ: {list}।", "আজকের ওষুধ: {list}।")
private val TAKEN_MSG = Msg("Good. I have noted {names} as taken.", "अच्छा। मैंने {names} लेना दर्ज कर लिया।", "ভালো। {names} খাওয়া হয়েছে বলে লিখে রাখলাম।")
private val NONE_DUE = Msg("There is no medicine due right now.", "अभी कोई दवा बाकी नहीं है।", "এখন কোনো ওষুধ বাকি নেই।")
private val FINE_MSG = Msg("I have told your family that you are fine.", "मैंने आपके परिवार को बता दिया कि आप ठीक हैं।", "আপনার পরিবারকে জানিয়ে দিলাম যে আপনি ভালো আছেন।")

private val STATUS = mapOf(
    "taken" to Msg("taken", "ले ली", "খাওয়া হয়েছে"),
    "due" to Msg("not taken yet", "अभी लेनी है", "এখনও খাওয়া হয়নি"),
    "upcoming" to Msg("later today", "बाद में", "পরে"),
    "snoozed" to Msg("reminding again soon", "फिर याद दिलाऊँगी", "আবার মনে করাব"),
)

private val SOS_STRONG = listOf("bachao", "bachaao", "emergency", "fell", "fall down", "chest pain", "can't breathe", "cannot breathe",
    "বাঁচাও", "পড়ে গেছি", "বুকে ব্যথা", "বুকে ব্যাথা", "बचाओ", "गिर गई", "गिर गया", "सीने में दर्द")
private val SOS_WEAK = listOf("help", "সাহায্য", "मदद")
private val CALL = listOf("call", "phone", "ring", "ফোন", "কল", "फ़ोन", "फोन", "कॉल")
private val TAKEN = listOf("taken", "took", "kha li", "kha liya", "le li", "খেয়েছি", "খেয়ে নিয়েছি", "खा ली", "ले ली", "खा लिया")
private val ORDER = listOf("order", "mangao", "manga", "mangwa", "buy", "অর্ডার", "আনিয়ে", "আনাও", "মঙ্গা", "मंगा", "मँगा", "ऑर्डर")
private val DOCTOR = listOf("doctor", "dr ", "dr.", "appointment", "daktar", "ডাক্তার", "অ্যাপয়েন্টমেন্ট", "डॉक्टर", "डाक्टर", "अपॉइंटमेंट")
private val MEDS = listOf("medicine", "tablet", "dawai", "dawa", "goli", "ওষুধ", "ঔষধ", "दवा", "दवाई", "गोली")
private val FINE = listOf("i am fine", "i'm fine", "i am ok", "theek hoon", "thik hu", "ভালো আছি", "ঠিক আছি", "ठीक हूँ", "ठीक हूं")

private val SPECIALTY_HINTS: List<Pair<List<String>, String>> = listOf(
    listOf("knee", "joint", "bone", "হাঁটু", "হাড়", "घुटन", "हड्डी") to "knee",
    listOf("heart", "pressure", "bp", "হার্ট", "প্রেশার", "दिल", "प्रेशर") to "heart",
    listOf("eye", "চোখ", "आँख", "आंख") to "eye",
)
private val PAIN_WORDS = listOf("pain", "ব্যথা", "দেখা", "दर्द", "दिखा")

private fun has(text: String, list: List<String>) = list.any { text.contains(it) }

/** Carries out her yes or no for a prepared booking or order, and says what happened in her language. */
fun resolvePending(pending: PendingAction, answer: Answer, lang: Lang, ctx: ToolCtx): AgentReply {
    fun say(t: Msg, vars: Map<String, Any> = emptyMap()) = fill(t.get(lang), vars)
    if (answer == Answer.NO) {
        cancelPending(ctx.store, pending.id)
        return AgentReply(say(CANCELLED), emptyList(), "offline")
    }
    val out = confirmPending(ctx.store, pending.id, ConfirmBy.Voice(ctx.conversationId, ctx.turn))
    if (out.isError) {
        val why = (out.result["error"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: ""
        return AgentReply(say(FAILED, mapOf("why" to why)), emptyList(), "offline")
    }
    return when (pending) {
        is BookAppointmentAction ->
            AgentReply(say(BOOKED, mapOf("doctor" to pending.payload.doctorName, "when" to formatSlot(pending.payload.slot, lang))), out.actions, "offline")
        is OrderMedicinesAction -> AgentReply(say(ORDERED), out.actions, "offline")
        is AddMedicinesAction -> AgentReply("Done. I added the medicines to your list.", out.actions, "offline")
    }
}

fun offlineTurn(rawText: String, lang: Lang, ctx: ToolCtx): AgentReply {
    val text = rawText.lowercase().trim()
    val db = ctx.store.read()
    val family = db.contacts.firstOrNull { it.role == "family" } ?: db.contacts.firstOrNull()
    fun say(t: Msg, vars: Map<String, Any> = emptyMap()) = fill(t.get(lang), vars)
    fun reply(r: String, actions: List<ClientAction> = emptyList()) = AgentReply(r, actions, "offline")
    fun why(o: ToolOutcome) = (o.result["error"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: ""

    // 1. Answer to a prepared booking or order
    val pending = db.pendingActions.firstOrNull { it.status == "awaiting" && it.conversationId == ctx.conversationId }
    if (pending != null) {
        val answer = interpretAnswer(text)
        if (answer != Answer.UNCLEAR) return resolvePending(pending, answer, lang, ctx)
    }

    fun sos(): AgentReply {
        val out = runTool("send_sos", obj("reason" to (rawText.take(80).ifBlank { "asked for help" })), ctx)
        return reply(say(SOS_MSG, mapOf("names" to db.contacts.joinToString(", ") { it.name })), out.actions)
    }

    // 2. Emergency first
    if (has(text, SOS_STRONG)) return sos()

    // 3. Call someone
    if (has(text, CALL)) {
        var out = runTool("call_contact", obj("name" to text), ctx)
        if (out.isError && family != null) out = runTool("call_contact", obj("name" to family.name), ctx)
        val a = out.actions.firstOrNull()
        if (a is ClientAction.Call) return reply(say(CALLING, mapOf("name" to a.name)), out.actions)
    }

    // 4. "I took my medicine"
    if (has(text, TAKEN)) {
        val due = medicinesToday(db, ctx.store.now()).flatMap { m ->
            m.doses.filter { it.status == "due" || it.status == "snoozed" }.map { m to it }
        }
        if (due.isEmpty()) return reply(say(NONE_DUE))
        for ((m, d) in due) runTool("mark_medicine_taken", obj("medicine_id" to m.id, "time" to d.time), ctx)
        return reply(say(TAKEN_MSG, mapOf("names" to due.map { it.first.name }.distinct().joinToString(", "))))
    }

    // 5. Order medicines
    if (has(text, ORDER)) {
        val found = (runTool("search_medicines", obj("query" to text), ctx).result["products"] as? kotlinx.serialization.json.JsonArray) ?: kotlinx.serialization.json.JsonArray(emptyList())
        var productIds = found.take(1).map { (it as kotlinx.serialization.json.JsonObject).str("product_id") }
        if (productIds.isEmpty()) productIds = db.medicines.filter { it.stockDays <= 5 && it.productId.isNotBlank() }.map { it.productId }
        if (productIds.isEmpty()) productIds = db.medicines.filter { it.productId.isNotBlank() }.take(1).map { it.productId }
        val out = runTool("propose_medicine_order", obj("items" to productIds.map { obj("product_id" to it, "quantity" to 2) }), ctx)
        if (out.isError) return reply(say(FAILED, mapOf("why" to why(out))))
        val a = out.actions.firstOrNull()
        if (a is ClientAction.Confirm) {
            val p = a.pending
            if (p is OrderMedicinesAction) {
                val items = p.payload.items.joinToString(", ") { "${it.qty} × ${it.name}" }
                return reply(say(PROPOSE_ORDER, mapOf("items" to items, "total" to p.payload.total)), out.actions)
            }
        }
    }

    // 6. Doctor
    if (has(text, DOCTOR) || SPECIALTY_HINTS.any { (k, _) -> has(text, k) && has(text, PAIN_WORDS) }) {
        val hint = SPECIALTY_HINTS.firstOrNull { (k, _) -> has(text, k) }?.second ?: ""
        val docs = (runTool("find_doctors", obj("query" to hint), ctx).result["doctors"] as? kotlinx.serialization.json.JsonArray) ?: kotlinx.serialization.json.JsonArray(emptyList())
        val pick = docs.map { it as kotlinx.serialization.json.JsonObject }.firstOrNull { (it["next_slots"] as? kotlinx.serialization.json.JsonArray)?.isNotEmpty() == true }
        if (pick != null) {
            val slot = ((pick["next_slots"] as kotlinx.serialization.json.JsonArray)[0] as kotlinx.serialization.json.JsonObject).str("slot")
            val out = runTool("propose_appointment", obj("doctor_id" to pick.str("doctor_id"), "slot" to slot), ctx)
            val doc = db.doctors.first { it.id == pick.str("doctor_id") }
            return reply(
                say(PROPOSE_DOCTOR, mapOf("doctor" to doc.name, "specialty" to doc.specialty, "when" to formatSlot(slot, lang), "clinic" to doc.clinic, "fee" to doc.fee)),
                out.actions,
            )
        }
    }

    // 7. Today's medicines
    if (has(text, MEDS)) {
        val sep = if (lang == Lang.EN) ". " else "। "
        val list = medicinesToday(db, ctx.store.now())
            .flatMap { m -> m.doses.map { d -> "${m.name}, ${formatClock(d.time, lang)}: ${STATUS.getValue(d.status).get(lang)}" } }
            .joinToString(sep)
        return reply(say(MEDS_TODAY, mapOf("list" to list)))
    }

    // 8. "I am fine"
    if (has(text, FINE)) {
        runTool("message_family", obj("text" to "I am fine."), ctx)
        return reply(say(FINE_MSG))
    }

    // 9. A bare "help" with nothing else matched
    if (has(text, SOS_WEAK)) return sos()

    return reply(say(HELP, mapOf("family" to (family?.name ?: ""))))
}

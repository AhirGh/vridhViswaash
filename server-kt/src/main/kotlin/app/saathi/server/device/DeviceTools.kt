package app.saathi.server.device

import app.saathi.server.ClientAction
import app.saathi.server.GFunctionDeclaration
import app.saathi.server.ToolCtx
import app.saathi.server.ToolDef
import app.saathi.server.ToolOutcome
import app.saathi.server.int
import app.saathi.server.obj
import app.saathi.server.str
import app.saathi.server.toGeminiSchema
import java.util.concurrent.ConcurrentHashMap
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/*
 * Device control module (live voice only). The elder can say "open YouTube", "torch on", "call Rahul", "open the camera",
 * and the phone does it. The server only decides; the phone does the work (see the app's device/DeviceControl.kt).
 * Everything here is new and separate: the typed assistant never sees these tools, because only the live call
 * lists them (LiveRoute) and runs them (LiveSession). Phone actions travel as ClientAction.Device(command, arg).
 */

private fun fn(vararg props: Pair<String, JsonObject>): JsonObject = obj(
    "type" to "object",
    "properties" to props.toMap(),
    "required" to props.map { it.first },
    "additionalProperties" to false,
)

private fun text(description: String) = obj("type" to "string", "description" to description)

val DEVICE_TOOL_DEFS: List<ToolDef> = listOf(
    ToolDef(
        "open_app",
        "Open an app on her phone, e.g. WhatsApp, YouTube, Photos, Messages, Settings, Gallery, Maps. Say the app's name as she said it, in English letters if you can. After calling, say in one short sentence that you are opening it.",
        fn("app_name" to text("Name of the app, e.g. 'WhatsApp', 'YouTube', 'Gallery'")),
    ),
    ToolDef(
        "set_torch",
        "Turn the phone's torch (flashlight) on or off.",
        fn("state" to text("Exactly 'on' or 'off'")),
    ),
    ToolDef(
        "open_camera",
        "Open the phone's normal camera app so she can take a photo. For reading a doctor's prescription use open_prescription_scan instead.",
        fn(),
    ),
    ToolDef(
        "call_saved_contact",
        "Call someone saved in the contacts of HER PHONE (a friend, neighbour, shopkeeper). For her family and care circle use call_contact instead. Say who you are calling in one short sentence.",
        fn("name" to text("The name she said, as written in her contacts if you can")),
    ),
    ToolDef(
        "call_number",
        "Call a phone number she says out loud. It takes TWO steps. Step 1: call with confirmed=false; you get the number back, read it to her digit by digit and ask 'Shall I call this number?'. Step 2: ONLY after she says yes in her NEXT reply, call again with the same number and confirmed=true. Never use confirmed=true on the first call.",
        fn(
            "number" to text("The digits she said, e.g. '9830012345' or '+919830012345'"),
            "confirmed" to obj("type" to "boolean", "description" to "false for the first call, true only after her yes in a later reply"),
        ),
    ),
    // Batch 2
    ToolDef(
        "set_volume",
        "Change the phone's volume (what she hears from you and from other apps). 'up' for louder, 'down' for quieter, 'max' for as loud as possible.",
        fn("direction" to text("Exactly 'up', 'down' or 'max'")),
    ),
    ToolDef(
        "set_alarm",
        "Set an alarm in the phone's own clock app (not a medicine reminder: medicines are handled by Saathi already). Use the 24-hour clock: 6 in the morning is '06:00', 5 in the evening is '17:00'. If you are not sure whether she means morning or evening, ask.",
        fn("time" to text("24-hour time 'HH:MM', e.g. '06:30'"), "label" to text("What the alarm is for in a few words, or an empty string")),
    ),
    ToolDef(
        "set_timer",
        "Start a countdown timer in the phone's clock app, e.g. 'tell me when 10 minutes are over'.",
        fn("minutes" to obj("type" to "integer", "description" to "Minutes, 1 to 720")),
    ),
    ToolDef(
        "send_whatsapp",
        "Get a WhatsApp message ready for someone: WhatsApp opens with her words typed in, and SHE taps Send herself. You never send it. Works for her family and care circle and for anyone saved in her phone. Tell her to look at the message and press the green Send button.",
        fn("name" to text("Who the message is for, e.g. 'Arjun', 'son', 'Sharma uncle'"), "message" to text("The message in her words, in the language she spoke")),
    ),
    ToolDef(
        "open_notification_bar",
        "Pull down the phone's notification bar, or the quick settings (Wi-Fi, torch, brightness tiles). If this phone has not been set up for it, tell her the family needs to switch it on once.",
        fn("panel" to text("Exactly 'notifications' or 'quick_settings'")),
    ),
)

/** Extra rules for the live call, added to the prompt next to the normal ones. */
val DEVICE_ADDENDUM = """
You can also work her phone: open_app, set_torch, open_camera, call_saved_contact, call_number, set_volume, set_alarm, set_timer, send_whatsapp, open_notification_bar.
- Use them only when she clearly asks. Do the thing, then say in one short sentence what you did.
- Family and care circle: call_contact. Someone else in her phone's contacts: call_saved_contact. A number she says: call_number, with the read-back and her yes.
- send_whatsapp only gets the message ready: tell her to check it and press the green Send button herself. Never say it has been sent.
- For alarms, always repeat the time back in words ("six thirty in the morning") when you set it.
- You can only do what these tools do. If she asks for something else on the phone, say kindly that you cannot do that yet.
""".trimIndent()

/** The same tools in the shape Gemini Live wants (no-argument tools leave out `parameters`). */
fun deviceDeclarations(): List<GFunctionDeclaration> = DEVICE_TOOL_DEFS.map { t ->
    val props = t.schema["properties"] as? JsonObject
    GFunctionDeclaration(t.name, t.description, if (props == null || props.isEmpty()) null else toGeminiSchema(t.schema) as JsonObject)
}

/** Numbers short enough to be an emergency line. They need no read-back: in an emergency nothing may slow her down. */
private val EMERGENCY = setOf("100", "101", "102", "108", "112")

/**
 * Cleans a spoken phone number. Only digits and one leading plus survive; anything that could be a USSD or
 * dial-code trick (* or #) is refused. Returns null when it is not a believable number.
 */
fun cleanNumber(raw: String): String? {
    val t = raw.trim()
    if (t.any { it == '*' || it == '#' }) return null
    val plus = t.startsWith("+")
    val digits = t.filter { it.isDigit() }
    if (digits.length == 3 && !plus && digits in EMERGENCY) return digits
    if (digits.length !in 6..15) return null
    return (if (plus) "+" else "") + digits
}

/** What number was read back to her, and in which turn. Calling needs her yes in a LATER turn. */
private val offered = ConcurrentHashMap<String, Pair<String, Int>>()

/** For tests. */
internal fun resetDeviceGate() = offered.clear()

private fun err(message: String) = ToolOutcome(obj("error" to message), emptyList(), isError = true)

private fun device(command: String, arg: String = "", phone: String = "", text: String = "") =
    listOf<ClientAction>(ClientAction.Device(command, arg, phone, text))

private val TIME = Regex("^([01]?\\d|2[0-3]):([0-5]\\d)$")

/** Her care circle member that [name] means, as (display name, phone), matched on whole words so "Sonia" is not "son". */
internal fun circleMatch(ctx: ToolCtx, name: String): Pair<String, String>? {
    val qw = name.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
    if (qw.isEmpty()) return null
    val c = ctx.store.read().contacts.firstOrNull { c ->
        val nw = c.name.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }
        (nw.isNotEmpty() && nw.all { it in qw }) || c.relation.lowercase() in qw
    } ?: return null
    return c.name to c.phone
}

private fun spaced(number: String) = number.map { it.toString() }.joinToString(" ")

/** Runs one device tool. Returns null when [name] is not a device tool, so the caller can try the normal tools. */
fun runDeviceTool(name: String, input: JsonObject, ctx: ToolCtx): ToolOutcome? = when (name) {
    "open_app" -> {
        val app = input.str("app_name").trim().take(60)
        if (app.isEmpty()) err("Which app? Ask her.")
        else ToolOutcome(obj("opening" to app, "say" to "Tell her you are opening $app."), device("open_app", app))
    }

    "set_torch" -> when (input.str("state").trim().lowercase()) {
        "on" -> ToolOutcome(obj("torch" to "on"), device("torch", "on"))
        "off" -> ToolOutcome(obj("torch" to "off"), device("torch", "off"))
        else -> err("state must be exactly 'on' or 'off'.")
    }

    "open_camera" -> ToolOutcome(obj("opened" to true, "say" to "Tell her the camera is opening."), device("camera"))

    "call_saved_contact" -> {
        val who = input.str("name").trim().take(60)
        if (who.isEmpty()) err("Whom should I call? Ask her.")
        else ToolOutcome(
            obj("calling" to who, "say" to "Tell her you are calling $who. If the phone cannot find the name it will tell you."),
            device("call_contact", who),
        )
    }

    "call_number" -> {
        val number = cleanNumber(input.str("number"))
        val confirmed = (input["confirmed"] as? JsonPrimitive)?.content == "true"
        when {
            number == null -> err("That does not sound like a phone number. Ask her to say the digits again.")
            number in EMERGENCY -> ToolOutcome(obj("calling" to number), device("call_number", number))
            !confirmed -> {
                offered[ctx.conversationId] = number to ctx.turn
                ToolOutcome(obj("number" to spaced(number), "say" to "Read these digits to her one by one and ask: shall I call this number? Wait for her answer."))
            }
            else -> {
                val o = offered[ctx.conversationId]
                if (o == null || o.first != number) err("Read this number back to her first (confirmed=false) and wait for her yes.")
                else if (ctx.turn <= o.second) err("She has not answered yet. Ask her, then wait for her yes in her next reply.")
                else {
                    offered.remove(ctx.conversationId)
                    ToolOutcome(obj("calling" to spaced(number)), device("call_number", number))
                }
            }
        }
    }

    "set_volume" -> when (val d = input.str("direction").trim().lowercase()) {
        "up", "down", "max" -> ToolOutcome(obj("volume" to d), device("volume", d))
        else -> err("direction must be exactly 'up', 'down' or 'max'.")
    }

    "set_alarm" -> {
        val m = TIME.matchEntire(input.str("time").trim())
        if (m == null) err("time must be 24-hour HH:MM, like 06:30. Ask her what time she means.")
        else {
            val hhmm = m.groupValues[1].padStart(2, '0') + ":" + m.groupValues[2]
            ToolOutcome(
                obj("alarm" to hhmm, "say" to "Tell her the alarm is set, saying the time in words."),
                device("alarm", hhmm, text = input.str("label").trim().take(40)),
            )
        }
    }

    "set_timer" -> {
        val minutes = input.int("minutes")
        if (minutes == null || minutes !in 1..720) err("minutes must be a whole number from 1 to 720.")
        else ToolOutcome(obj("timer_minutes" to minutes), device("timer", minutes.toString()))
    }

    "send_whatsapp" -> {
        val who = input.str("name").trim().take(60)
        val message = input.str("message").trim().take(500)
        when {
            who.isEmpty() -> err("Who is the message for? Ask her.")
            message.isEmpty() -> err("What should the message say? Ask her.")
            else -> {
                val circle = circleMatch(ctx, who)
                ToolOutcome(
                    obj(
                        "to" to (circle?.first ?: who),
                        "say" to "WhatsApp is opening with her message typed in. It is NOT sent. Tell her to read it and press the green Send button herself. If the phone cannot find the person or WhatsApp, you will be told.",
                    ),
                    device("whatsapp", circle?.first ?: who, phone = circle?.second.orEmpty(), text = message),
                )
            }
        }
    }

    "open_notification_bar" -> when (val p = input.str("panel").trim().lowercase()) {
        "notifications", "quick_settings" -> ToolOutcome(obj("opened" to p), device("notifications", p))
        else -> err("panel must be exactly 'notifications' or 'quick_settings'.")
    }

    else -> null
}

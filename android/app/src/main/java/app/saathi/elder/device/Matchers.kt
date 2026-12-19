package app.saathi.elder.device

/*
 * Device control, part 1: working out WHICH app or WHICH contact she meant. Pure Kotlin (no Android classes)
 * so it is unit tested on the laptop. The Android side lives in DeviceControl.kt.
 */

data class AppEntry(val label: String, val packageName: String)

private fun norm(s: String) = s.lowercase().filter { it.isLetterOrDigit() }

/** Other names people use for the same app. Both sides are compared after [norm]. */
private val APP_ALIASES: Map<String, List<String>> = mapOf(
    "gallery" to listOf("gallery", "photos", "googlephotos"),
    "photos" to listOf("photos", "gallery", "googlephotos"),
    "photo" to listOf("photos", "gallery"),
    "pictures" to listOf("gallery", "photos"),
    "message" to listOf("messages", "message"),
    "messages" to listOf("messages", "message"),
    "sms" to listOf("messages", "message"),
    "phone" to listOf("phone", "dialer", "call"),
    "dialer" to listOf("phone", "dialer"),
    "call" to listOf("phone", "dialer"),
    "camera" to listOf("camera"),
    "whatsapp" to listOf("whatsapp"),
    "youtube" to listOf("youtube"),
    "maps" to listOf("maps", "googlemaps"),
    "map" to listOf("maps", "googlemaps"),
    "settings" to listOf("settings"),
    "clock" to listOf("clock"),
    "alarm" to listOf("clock"),
    "calculator" to listOf("calculator"),
    "contacts" to listOf("contacts"),
    "browser" to listOf("chrome", "internet", "browser"),
    "internet" to listOf("internet", "chrome", "browser"),
    "chrome" to listOf("chrome"),
)

/** The installed app that best fits what she said, or null. Never picks Saathi itself unless she asked for it. */
fun matchApp(query: String, apps: List<AppEntry>): AppEntry? {
    val q = norm(query)
    if (q.length < 2) return null
    val wanted = (listOf(q) + (APP_ALIASES[q] ?: emptyList())).distinct()
    var best: AppEntry? = null
    var bestScore = 0
    for (a in apps) {
        val l = norm(a.label)
        if (l.isEmpty()) continue
        var s = 0
        for ((i, w) in wanted.withIndex()) {
            val bonus = if (i == 0) 0 else -5 // the exact word beats its aliases
            val v = when {
                l == w -> 100
                l.startsWith(w) -> 80
                l.contains(w) -> 60
                w.contains(l) && l.length >= 4 -> 50
                else -> 0
            }
            if (v > 0) s = maxOf(s, v + bonus)
        }
        // Prefer the shorter label on a tie ("Camera" over "Camera Assistant").
        if (s > bestScore || (s == bestScore && s > 0 && best != null && l.length < norm(best.label).length)) {
            best = a
            bestScore = s
        }
    }
    return if (bestScore >= 50) best else null
}

/**
 * The number in the form wa.me wants: country code, digits only. A 10-digit Indian number gets 91 in front,
 * and a leading 0 is dropped. Returns null when it does not look like a phone number.
 */
fun whatsappNumber(raw: String): String? {
    val t = raw.trim()
    val digits = t.filter { it.isDigit() }
    return when {
        digits.length == 10 && !t.startsWith("+") -> "91$digits"
        digits.length == 11 && digits.startsWith("0") && !t.startsWith("+") -> "91" + digits.drop(1)
        digits.length in 11..15 -> digits
        else -> null
    }
}

data class PhoneEntry(val name: String, val number: String)

sealed interface ContactPick {
    data object None : ContactPick
    data class One(val name: String, val number: String) : ContactPick
    /** Two or more different people fit: ask her which one instead of guessing. */
    data class Many(val names: List<String>) : ContactPick
}

private fun words(s: String) = s.lowercase().split(Regex("[^\\p{L}\\p{N}]+")).filter { it.isNotEmpty() }

/** Finds one person in her phone contacts. A guess between two different people is never made. */
fun pickContact(query: String, entries: List<PhoneEntry>): ContactPick {
    val qw = words(query)
    if (qw.isEmpty()) return ContactPick.None
    val q = qw.joinToString(" ")
    val byName = entries.filter { it.number.isNotBlank() }.groupBy { words(it.name).joinToString(" ") }
    byName[q]?.let { return ContactPick.One(it.first().name, it.first().number) } // exact name wins
    val hits = byName.filterKeys { name ->
        val nw = words(name)
        qw.all { w -> nw.any { it.startsWith(w) } }
    }
    return when (hits.size) {
        0 -> ContactPick.None
        1 -> hits.values.first().first().let { ContactPick.One(it.name, it.number) }
        else -> ContactPick.Many(hits.values.map { it.first().name }.take(4))
    }
}

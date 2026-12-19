package app.saathi.elder.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/** Matches the Saathi server contract (docs/superpowers/plans/2026-12-19-saathi-master-plan.md, section 8). */
val SaathiJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    explicitNulls = false
}

enum class Lang(val code: String, val speechTag: String, val label: String) {
    EN("en", "en-IN", "English"),
    HI("hi", "hi-IN", "हिन्दी"),
    BN("bn", "bn-IN", "বাংলা");

    companion object {
        fun from(code: String?): Lang = entries.firstOrNull { it.code == code } ?: BN
    }
}

@Serializable
data class Elder(val name: String, val age: Int = 0, val language: String = "bn", val area: String = "", val city: String = "")

@Serializable
data class Contact(
    val id: String,
    val name: String,
    val relation: String,
    val phone: String,
    val role: String,
    val notifyOrder: Int,
)

@Serializable
data class Dose(val time: String, val status: String)

@Serializable
data class MedicineToday(
    val id: String,
    val name: String,
    val purpose: String = "",
    val dose: String = "",
    val times: List<String> = emptyList(),
    val instructions: String = "",
    val stockDays: Int = 0,
    val doses: List<Dose> = emptyList(),
)

@Serializable
data class Appointment(val id: String, val doctorName: String, val specialty: String = "", val clinic: String = "", val time: String)

@Serializable
data class PendingAction(
    val id: String,
    val kind: String,
    val summary: String,
    val payload: JsonObject = JsonObject(emptyMap()),
)

@Serializable
data class AppState(
    val mode: String = "offline",
    val today: String = "",
    val elder: Elder,
    val contacts: List<Contact> = emptyList(),
    val medicinesToday: List<MedicineToday> = emptyList(),
    val appointments: List<Appointment> = emptyList(),
    val pending: List<PendingAction> = emptyList(),
)

@Serializable
data class ClientAction(
    val type: String,
    val name: String? = null,
    val phone: String? = null,
    val text: String? = null,
    val alertId: String? = null,
    val pending: PendingAction? = null,
    /** For type "device": what the phone should do (open_app, torch, camera, call_contact, call_number) and its argument. */
    val command: String? = null,
    val arg: String? = null,
)

@Serializable
data class ScanRequest(val image: String, val mime: String = "image/jpeg")

@Serializable
data class ScanMed(
    val name: String,
    val dose: String = "",
    val times: List<String> = emptyList(),
    val instructions: String = "",
    val confidence: String = "medium",
)

@Serializable
data class ScanRecord(val doctor: String = "", val medicines: List<ScanMed> = emptyList())

@Serializable
data class ScanReply(val prescription: ScanRecord, val pending: PendingAction)

@Serializable
data class TalkRequest(val text: String, val lang: String, val conversationId: String? = null)

@Serializable
data class TalkReply(
    val conversationId: String,
    val reply: String,
    val actions: List<ClientAction> = emptyList(),
    val mode: String = "offline",
)

@Serializable
data class DoseRequest(val time: String)

@Serializable
data class SosRequest(val reason: String)

@Serializable
data class SosResponse(val contacts: List<Contact> = emptyList())

/** A dose that is due now or snoozed, or else the next one later today (matches the web app's rule). */
data class NextDose(val time: String, val isDue: Boolean, val items: List<Pair<MedicineToday, Dose>>)

fun AppState.nextDose(): NextDose? {
    val all = medicinesToday.flatMap { m -> m.doses.map { d -> m to d } }
    val due = all.filter { it.second.status == "due" || it.second.status == "snoozed" }.sortedBy { it.second.time }
    val upcoming = all.filter { it.second.status == "upcoming" }.sortedBy { it.second.time }
    val pick = due.firstOrNull() ?: upcoming.firstOrNull() ?: return null
    val group = (if (due.isNotEmpty()) due else upcoming).filter { it.second.time == pick.second.time }
    return NextDose(pick.second.time, due.isNotEmpty(), group)
}

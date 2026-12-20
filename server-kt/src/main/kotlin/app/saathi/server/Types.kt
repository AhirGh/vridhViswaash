package app.saathi.server

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonClassDiscriminator
import kotlinx.serialization.json.JsonObject

/** One Json setup for the file store, the HTTP API and the tests. ClientAction uses "type"; PendingAction uses "kind". */
val SaathiJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
    classDiscriminator = "type"
    prettyPrint = false
}

@Serializable
enum class Lang(val code: String, val locale: String) {
    @SerialName("en") EN("en", "en-IN"),
    @SerialName("hi") HI("hi", "hi-IN"),
    @SerialName("bn") BN("bn", "bn-IN");

    companion object {
        fun fromCode(code: String?): Lang? = entries.firstOrNull { it.code == code }
    }
}

@Serializable
data class Elder(
    val id: String,
    var name: String,
    val age: Int,
    val language: Lang,
    val area: String,
    val city: String,
    val phone: String = "",
    val bloodGroup: String = "",
    val conditions: String = "",
    val allergies: String = "",
    val emergencyNotes: String = "",
    val onboardingCompleted: Boolean = false,
)

@Serializable
data class UserSettings(
    val language: Lang = Lang.BN,
    val voiceMode: String = "auto",
    val speakSlower: Boolean = false,
    val confirmReadBack: Boolean = true,
    val addressStyle: String = "respectful",
    val escalationMinutes: Int = 2,
    val shareMedicinesWithFamily: Boolean = true,
    val shareAppointmentsWithFamily: Boolean = true,
    val shareCheckinMoodWithFamily: Boolean = true,
    val shareLocationOnSos: Boolean = true,
    val consentAccepted: Boolean = false,
    val consentAt: String? = null,
    val updatedAt: String = "",
)

@Serializable
data class ChatMessage(
    val id: String,
    val role: String,
    val text: String,
    val lang: Lang = Lang.BN,
    val mode: String = "offline",
    val at: String,
)

@Serializable
data class ConversationSummary(
    val id: String,
    val turn: Int,
    val updatedAt: String,
    val messageCount: Int,
    val lastText: String = "",
)

@Serializable
data class PersistedConversation(
    val id: String,
    val turn: Int = 0,
    val createdAt: String = "",
    val updatedAt: String = "",
    val messages: List<ChatMessage> = emptyList(),
    val geminiContents: List<GContent> = emptyList(),
    val claudeMessages: List<ClaudeMsg> = emptyList(),
)

@Serializable
data class Contact(
    val id: String,
    val name: String,
    val relation: String,
    val phone: String,
    /** family, neighbour or responder */
    val role: String,
    /** 1 = first to be called in an alert */
    val notifyOrder: Int,
)

@Serializable
data class Doctor(
    val id: String,
    val name: String,
    val specialty: String,
    val clinic: String,
    val area: String,
    val fee: Int,
    /** Free slots as ISO instants */
    var slots: MutableList<String>,
)

@Serializable
data class Appointment(
    val id: String,
    val doctorId: String,
    val doctorName: String,
    val specialty: String,
    val clinic: String,
    val time: String,
    val status: String,
    val createdAt: String,
)

@Serializable
data class Medicine(
    val id: String,
    val name: String,
    val purpose: String,
    val dose: String,
    /** Local (IST) times "HH:MM" */
    val times: List<String>,
    val instructions: String,
    val stockDays: Int,
    val productId: String,
    /** Pills left, when known (a scan with a duration, or told by the family). Goes down when a dose is taken. */
    val pills: Int? = null,
)

@Serializable
data class DoseLog(
    val id: String,
    val medicineId: String,
    /** IST date "YYYY-MM-DD" */
    val date: String,
    /** Scheduled time "HH:MM" */
    val time: String,
    /** taken or snoozed */
    val status: String,
    val at: String,
)

@Serializable
data class Product(val id: String, val name: String, val pack: String, val price: Int)

@Serializable
data class OrderItem(val productId: String, val name: String, val pack: String, val qty: Int, val price: Int)

@Serializable
data class Order(
    val id: String,
    val items: List<OrderItem>,
    val total: Int,
    val pharmacy: String,
    val status: String,
    val eta: String,
    val createdAt: String,
)

@Serializable
data class BookPayload(
    val doctorId: String,
    val slot: String,
    val doctorName: String,
    val specialty: String,
    val clinic: String,
    val fee: Int,
)

@Serializable
data class OrderPayload(val items: List<OrderItem>, val total: Int)

/** One medicine read from a photo of a prescription. [times] are local "HH:MM". [confidence] is high, medium or low. */
@Serializable
data class ScannedMedicine(
    val name: String,
    val dose: String = "",
    val times: List<String> = emptyList(),
    val instructions: String = "",
    val durationDays: Int? = null,
    val confidence: String = "medium",
    val timesPerDay: Int = times.size,
    val confidenceScore: Int = 60,
    val confidenceReason: String = "",
)

/** What the scan or manual entry saved, kept as a record of the prescription. */
@Serializable
data class PrescriptionRecord(
    val id: String,
    val at: String,
    val doctor: String = "",
    val issuedOn: String = "",
    val medicines: List<ScannedMedicine> = emptyList(),
    val notes: String = "",
    val title: String = "",
    val overallConfidence: String = "manual",
    val confidenceScore: Int = 100,
    val cautionNote: String = "",
    val requiresConfirmation: Boolean = false,
    val userVerified: Boolean = false,
)

@Serializable
data class AddMedicinesPayload(val prescriptionId: String, val medicines: List<ScannedMedicine>)

/** A booking or order that is prepared and waits for her yes. */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@JsonClassDiscriminator("kind")
sealed class PendingAction {
    abstract val id: String
    abstract val summary: String
    abstract val conversationId: String
    abstract val createdTurn: Int
    abstract val createdAt: String
    /** awaiting, confirmed or cancelled */
    abstract var status: String
}

@Serializable
@SerialName("book_appointment")
data class BookAppointmentAction(
    override val id: String,
    override val summary: String,
    val payload: BookPayload,
    override val conversationId: String,
    override val createdTurn: Int,
    override var status: String,
    override val createdAt: String,
) : PendingAction()

@Serializable
@SerialName("order_medicines")
data class OrderMedicinesAction(
    override val id: String,
    override val summary: String,
    val payload: OrderPayload,
    override val conversationId: String,
    override val createdTurn: Int,
    override var status: String,
    override val createdAt: String,
) : PendingAction()

@Serializable
@SerialName("add_medicines")
data class AddMedicinesAction(
    override val id: String,
    override val summary: String,
    val payload: AddMedicinesPayload,
    override val conversationId: String,
    override val createdTurn: Int,
    override var status: String,
    override val createdAt: String,
) : PendingAction()

@Serializable
data class Checkin(
    val id: String,
    val date: String,
    val sleep: String,
    val pain: String,
    val mood: String,
    val notes: String,
    val at: String,
)

@Serializable
data class FeedEvent(
    val id: String,
    val at: String,
    val kind: String,
    val title: String,
    val detail: String,
    /** info, attention or urgent */
    val severity: String,
)

@Serializable
data class AlertStep(val at: String, val text: String)

@Serializable
data class Alert(
    val id: String,
    val kind: String,
    val reason: String,
    val at: String,
    var status: String,
    val steps: MutableList<AlertStep>,
)

@Serializable
data class MedicineHistoryEntry(
    val id: String,
    val name: String,
    val dose: String = "",
    val lastTimes: List<String> = emptyList(),
    val lastInstructions: String = "",
    val lastDurationDays: Int = 30,
    /** manual, scan, taken or seed */
    val source: String = "manual",
    val firstSeenAt: String,
    val lastUsedAt: String,
    val prescriptionCount: Int = 1,
    val totalDosesTaken: Int = 0,
)

@Serializable
data class HealthMetricEntry(
    val id: String,
    /** IST date "YYYY-MM-DD" */
    val date: String,
    val at: String,
    /** bp, blood_sugar, heart_rate, spo2, weight, temperature, hba1c or custom */
    val kind: String,
    val label: String,
    val value: Double,
    val secondaryValue: Double? = null,
    val unit: String = "",
    val context: String = "",
    /** manual or report_scan */
    val source: String = "manual",
    /** manual, high, medium or low */
    val confidence: String = "manual",
    val confidenceScore: Int = 100,
    val notes: String = "",
)

@Serializable
class Db(
    var elder: Elder,
    var pharmacy: String,
    val contacts: MutableList<Contact>,
    val doctors: MutableList<Doctor>,
    val appointments: MutableList<Appointment>,
    val medicines: MutableList<Medicine>,
    var doseLogs: MutableList<DoseLog>,
    val products: MutableList<Product>,
    val orders: MutableList<Order>,
    val pendingActions: MutableList<PendingAction>,
    var checkins: MutableList<Checkin>,
    val feed: MutableList<FeedEvent>,
    val alerts: MutableList<Alert>,
    var settings: UserSettings = UserSettings(),
    /** What was said in live voice calls, newest first (kept so the family and Saathi can look back). */
    val voiceLog: MutableList<ChatMessage> = mutableListOf(),
    val prescriptions: MutableList<PrescriptionRecord> = mutableListOf(),
    /** Every medicine & dosage ever prescribed, scanned, or taken — even once — for instant quick-add & audit. */
    val medicineHistory: MutableList<MedicineHistoryEntry> = mutableListOf(),
    /** Optional manual or report-scanned health checkup measurements (BP, sugar, etc.). */
    val healthMetrics: MutableList<HealthMetricEntry> = mutableListOf(),
)

/** What the phone does after a turn. Serialized with "type": call, confirm, sos or done. */
@Serializable
sealed class ClientAction {
    @Serializable
    @SerialName("call")
    data class Call(val name: String, val phone: String) : ClientAction()

    @Serializable
    @SerialName("confirm")
    data class Confirm(val pending: PendingAction) : ClientAction()

    @Serializable
    @SerialName("sos")
    data class Sos(val alertId: String) : ClientAction()

    @Serializable
    @SerialName("done")
    data class Done(val text: String) : ClientAction()

    /** Open the prescription camera screen on the phone. */
    @Serializable
    @SerialName("scan")
    data object OpenScan : ClientAction()

    /**
     * Work the phone itself (see device/DeviceTools.kt). [command] says what; [arg] is its main argument;
     * [phone] and [text] are extra (a resolved phone number, a message or an alarm label).
     */
    @Serializable
    @SerialName("device")
    data class Device(val command: String, val arg: String = "", val phone: String = "", val text: String = "") : ClientAction()
}

@Serializable
data class AgentReply(val reply: String, val actions: List<ClientAction>, val mode: String)

@Serializable
data class ToolOutcome(
    val result: JsonObject,
    val actions: List<ClientAction> = emptyList(),
    val isError: Boolean = false,
)

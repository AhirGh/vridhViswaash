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
data class Elder(val id: String, var name: String, val age: Int, val language: Lang, val area: String, val city: String)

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
}

@Serializable
data class AgentReply(val reply: String, val actions: List<ClientAction>, val mode: String)

@Serializable
data class ToolOutcome(
    val result: JsonObject,
    val actions: List<ClientAction> = emptyList(),
    val isError: Boolean = false,
)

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
data class Elder(
    val name: String,
    val age: Int = 0,
    val language: String = "bn",
    val area: String = "",
    val city: String = "",
    val phone: String = "",
    val bloodGroup: String = "",
    val conditions: String = "",
    val allergies: String = "",
    val emergencyNotes: String = "",
    val onboardingCompleted: Boolean = false,
)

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
    val productId: String = "",
    val pills: Int? = null,
    val doses: List<Dose> = emptyList(),
)

@Serializable
data class OrderItemDto(
    val productId: String = "",
    val name: String = "",
    val pack: String = "",
    val qty: Int = 1,
    val price: Int = 0,
)

@Serializable
data class OrderDto(
    val id: String = "",
    val items: List<OrderItemDto> = emptyList(),
    val total: Int = 0,
    val pharmacy: String = "",
    val status: String = "placed",
    val eta: String = "",
    val createdAt: String = "",
)

@Serializable
data class AddContactRequest(
    val name: String,
    val relation: String,
    val phone: String,
    val role: String = "family",
)

@Serializable
data class UpdateStockRequest(val pills: Int)

@Serializable
data class OrderReceivedRequest(val medicineId: String? = null)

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
data class UserSettingsDto(
    val language: String = "bn",
    val voiceMode: String = "auto",
    val speakSlower: Boolean = false,
    val confirmReadBack: Boolean = true,
    val addressStyle: String = "respectful",
    val shareMedicinesWithFamily: Boolean = true,
    val shareAppointmentsWithFamily: Boolean = true,
    val shareCheckinMoodWithFamily: Boolean = true,
    val shareLocationOnSos: Boolean = true,
    val consentAccepted: Boolean = false,
)

@Serializable
data class MedicineHistoryEntry(
    val id: String = "",
    val name: String,
    val dose: String = "",
    val lastTimes: List<String> = emptyList(),
    val lastInstructions: String = "",
    val lastDurationDays: Int = 30,
    val source: String = "manual",
    val firstSeenAt: String = "",
    val lastUsedAt: String = "",
    val prescriptionCount: Int = 1,
    val totalDosesTaken: Int = 0,
)

@Serializable
data class HealthMetricEntry(
    val id: String = "",
    val date: String = "",
    val at: String = "",
    val kind: String = "other",
    val label: String,
    val value: Double,
    val secondaryValue: Double? = null,
    val unit: String = "",
    val context: String = "",
    val source: String = "manual",
    val confidence: String = "manual",
    val confidenceScore: Int = 100,
    val notes: String = "",
)

@Serializable
data class DailyDisciplinePoint(
    val date: String = "",
    val dayLabel: String = "",
    val taken: Int = 0,
    val scheduled: Int = 0,
    val percent: Int = 100,
)

@Serializable
data class SlotDiscipline(
    val slot: String = "",
    val taken: Int = 0,
    val scheduled: Int = 0,
    val percent: Int = 100,
)

@Serializable
data class MedicineDisciplineStats(
    val adherencePercent: Int = 100,
    val takenDoses: Int = 0,
    val scheduledDoses: Int = 0,
    val snoozedDoses: Int = 0,
    val missedDoses: Int = 0,
    val streakDays: Int = 0,
    val gradeLabel: String = "No due doses yet",
    val dailyBreakdown: List<DailyDisciplinePoint> = emptyList(),
    val slotBreakdown: List<SlotDiscipline> = emptyList(),
    val distinctMedicinesEver: Int = 0,
    val savedPrescriptionsCount: Int = 0,
    val totalDosesEverTaken: Int = 0,
)

@Serializable
data class MetricDayPoint(
    val date: String = "",
    val dayLabel: String = "",
    val avgValue: Double? = null,
    val avgSecondary: Double? = null,
    val count: Int = 0,
)

@Serializable
data class WeeklyMetricStats(
    val kind: String = "",
    val label: String = "",
    val unit: String = "",
    val readingCount: Int = 0,
    val avgValue: Double = 0.0,
    val minValue: Double = 0.0,
    val maxValue: Double = 0.0,
    val latestValue: Double = 0.0,
    val latestDate: String = "",
    val latestContext: String = "",
    val avgSecondary: Double? = null,
    val minSecondary: Double? = null,
    val maxSecondary: Double? = null,
    val latestSecondary: Double? = null,
    val deltaFromLastWeek: Double? = null,
    val trend: String = "new",
    val points: List<MetricDayPoint> = emptyList(),
)

@Serializable
data class AppState(
    val mode: String = "offline",
    val today: String = "",
    val elder: Elder,
    val contacts: List<Contact> = emptyList(),
    val medicinesToday: List<MedicineToday> = emptyList(),
    val appointments: List<Appointment> = emptyList(),
    val orders: List<OrderDto> = emptyList(),
    val pending: List<PendingAction> = emptyList(),
    val settings: UserSettingsDto = UserSettingsDto(),
    val prescriptions: List<ScanRecord> = emptyList(),
    val medicineHistory: List<MedicineHistoryEntry> = emptyList(),
    val healthMetrics: List<HealthMetricEntry> = emptyList(),
    val medicineDiscipline: MedicineDisciplineStats = MedicineDisciplineStats(),
    val weeklyMetrics: List<WeeklyMetricStats> = emptyList(),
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
    val durationDays: Int? = null,
    val confidence: String = "medium",
    val timesPerDay: Int = times.size,
    val confidenceScore: Int = 60,
    val confidenceReason: String = "",
)

@Serializable
data class ScanRecord(
    val id: String = "",
    val doctor: String = "",
    val issuedOn: String = "",
    val notes: String = "",
    val title: String = "",
    val overallConfidence: String = "medium",
    val confidenceScore: Int = 60,
    val cautionNote: String = "",
    val requiresConfirmation: Boolean = true,
    val medicines: List<ScanMed> = emptyList(),
)

@Serializable
data class ScanReply(
    val prescription: ScanRecord,
    val pending: PendingAction,
    val overallConfidence: String = prescription.overallConfidence,
    val overallConfidenceScore: Int = prescription.confidenceScore,
    val cautionNote: String = prescription.cautionNote,
    val requiresConfirmation: Boolean = prescription.requiresConfirmation,
)

@Serializable
data class SavePrescriptionMed(
    val name: String,
    val dose: String = "",
    val timesPerDay: Int = 1,
    val times: List<String> = emptyList(),
    val instructions: String = "",
    val durationDays: Int? = 30,
    val confidence: String = "manual",
    val confidenceScore: Int? = null,
)

@Serializable
data class SavePrescriptionRequest(
    val prescriptionName: String = "",
    val doctor: String = "",
    val notes: String = "",
    val pendingActionId: String? = null,
    val scanConfidence: String = "manual",
    val scanConfidenceScore: Int? = null,
    val userVerified: Boolean = false,
    val medicines: List<SavePrescriptionMed>,
)

@Serializable
data class SavePrescriptionResponse(
    val prescription: ScanRecord,
    val added: List<String> = emptyList(),
    val updated: List<String> = emptyList(),
    val totalMedicines: Int = 0,
)

@Serializable
data class ScannedHealthMetric(
    val kind: String = "other",
    val label: String,
    val value: Double,
    val secondaryValue: Double? = null,
    val unit: String = "",
    val context: String = "",
    val confidence: String = "medium",
    val confidenceScore: Int = 60,
    val confidenceReason: String = "",
)

@Serializable
data class ReportScanResponse(
    val metrics: List<ScannedHealthMetric> = emptyList(),
    val overallConfidence: String = "medium",
    val overallConfidenceScore: Int = 60,
    val cautionNote: String = "",
    val requiresConfirmation: Boolean = true,
    val notes: String = "",
)

@Serializable
data class SaveMetricItem(
    val kind: String = "other",
    val label: String,
    val value: Double,
    val secondaryValue: Double? = null,
    val unit: String = "",
    val context: String = "",
    val date: String = "",
    val notes: String = "",
    val confidence: String = "manual",
    val confidenceScore: Int? = null,
)

@Serializable
data class SaveMetricsRequest(
    val source: String = "manual",
    val scanConfidence: String = "manual",
    val scanConfidenceScore: Int? = null,
    val userVerified: Boolean = false,
    val metrics: List<SaveMetricItem>,
)

@Serializable
data class SaveMetricsResponse(
    val saved: List<HealthMetricEntry> = emptyList(),
    val totalMetrics: Int = 0,
)

@Serializable
data class UpdateSettingsRequest(
    val language: String? = null,
    val speakSlower: Boolean? = null,
    val addressStyle: String? = null,
    val shareMedicinesWithFamily: Boolean? = null,
    val shareAppointmentsWithFamily: Boolean? = null,
    val shareCheckinMoodWithFamily: Boolean? = null,
    val shareLocationOnSos: Boolean? = null,
    val consentAccepted: Boolean? = null,
)

@Serializable
data class UpdateProfileRequest(
    val name: String? = null,
    val age: Int? = null,
    val language: String? = null,
    val area: String? = null,
    val city: String? = null,
    val phone: String? = null,
    val bloodGroup: String? = null,
    val conditions: String? = null,
    val allergies: String? = null,
    val emergencyNotes: String? = null,
    val onboardingCompleted: Boolean? = null,
)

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

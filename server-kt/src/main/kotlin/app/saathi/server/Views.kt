package app.saathi.server

import java.time.Instant
import kotlinx.serialization.Serializable

@Serializable
data class DoseView(val time: String, val status: String)

/** A medicine with today's dose status: taken, snoozed, due or upcoming. */
@Serializable
data class MedicineToday(
    val id: String,
    val name: String,
    val purpose: String,
    val dose: String,
    val times: List<String>,
    val instructions: String,
    val stockDays: Int,
    val productId: String,
    val doses: List<DoseView>,
    val pills: Int? = null,
)

fun medicinesToday(db: Db, now: Instant): List<MedicineToday> {
    val today = istDateKey(now)
    val clock = istTime(now)
    return db.medicines.map { m ->
        MedicineToday(
            m.id, m.name, m.purpose, m.dose, m.times, m.instructions, m.stockDays, m.productId,
            m.times.map { time ->
                val logs = db.doseLogs.filter { it.medicineId == m.id && it.date == today && it.time == time }
                val status = when {
                    logs.any { it.status == "taken" } -> "taken"
                    logs.any { it.status == "snoozed" } -> "snoozed"
                    time <= clock -> "due"
                    else -> "upcoming"
                }
                DoseView(time, status)
            },
            pills = m.pills,
        )
    }
}

fun upcomingAppointments(db: Db, now: Instant): List<Appointment> =
    db.appointments.filter { it.status == "booked" && Instant.parse(it.time).isAfter(now) }.sortedBy { it.time }

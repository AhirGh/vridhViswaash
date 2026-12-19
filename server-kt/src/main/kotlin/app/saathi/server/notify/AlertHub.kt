package app.saathi.server.notify

import app.saathi.server.Store
import app.saathi.server.formatClock

/*
 * Family alerts module, part 1: what can be told to the family, and the one switch that carries it there.
 * The rest of the server only calls AlertHub.emit(...); it never knows about Telegram or n8n.
 */

/** A medicine with this many days or fewer of pills left counts as "time to refill". */
const val REFILL_DAYS = 5

/** Something the family should hear about. */
sealed interface AlertEvent {
    data class Sos(val reason: String, val alertId: String) : AlertEvent
    data class MissedDose(val medicine: String, val dose: String, val time: String) : AlertEvent
    data class LowStock(val medicine: String, val daysLeft: Int, val pillsLeft: Int) : AlertEvent
    data class Booked(val doctor: String, val whenText: String) : AlertEvent
    data class Ordered(val totalRupees: Int, val eta: String) : AlertEvent
    data object Test : AlertEvent
}

/** The sentence the family reads. [name] is the elder's first name. */
fun familyText(name: String, e: AlertEvent): String = when (e) {
    is AlertEvent.Sos -> "SOS from $name: ${e.reason}. Please call $name now."
    is AlertEvent.MissedDose -> "$name has not taken ${e.medicine}${if (e.dose.isNotBlank()) " " + e.dose else ""}. It was due at ${formatClock(e.time)}."
    is AlertEvent.LowStock ->
        if (e.pillsLeft <= 0) "${e.medicine} for $name has run out. Time to refill."
        else "${e.medicine} for $name is running low: about ${e.daysLeft} day${if (e.daysLeft == 1) "" else "s"} left (${e.pillsLeft} pills). Time to refill."
    is AlertEvent.Booked -> "$name booked ${e.doctor}, ${e.whenText}."
    is AlertEvent.Ordered -> "$name ordered medicines (Rs ${e.totalRupees}). Arrives ${e.eta}."
    AlertEvent.Test -> "This is a test message from Saathi. You are connected for $name."
}

/**
 * The single point the rest of the server calls. [sink] is set when the alerts module starts and is null otherwise,
 * so with the module off (or broken) emitting does nothing and never throws.
 */
object AlertHub {
    @Volatile var sink: ((Store, AlertEvent) -> Unit)? = null

    fun emit(store: Store, event: AlertEvent) {
        runCatching { sink?.invoke(store, event) }
    }
}

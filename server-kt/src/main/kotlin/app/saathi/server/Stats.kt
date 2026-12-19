package app.saathi.server

import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

private val DAY_LABEL_FMT = DateTimeFormatter.ofPattern("EEE", Locale.forLanguageTag("en-IN"))

@Serializable
data class DailyDisciplinePoint(
    val date: String,
    val dayLabel: String,
    val taken: Int,
    val scheduled: Int,
    val percent: Int,
)

@Serializable
data class SlotDiscipline(
    val slot: String,
    val taken: Int,
    val scheduled: Int,
    val percent: Int,
)

@Serializable
data class MedicineDisciplineStats(
    val adherencePercent: Int = 100,
    val takenDoses: Int = 0,
    val scheduledDoses: Int = 0,
    val snoozedDoses: Int = 0,
    val missedDoses: Int = 0,
    val streakDays: Int = 0,
    val gradeLabel: String = "No doses logged yet",
    val dailyBreakdown: List<DailyDisciplinePoint> = emptyList(),
    val slotBreakdown: List<SlotDiscipline> = emptyList(),
    val distinctMedicinesEver: Int = 0,
    val savedPrescriptionsCount: Int = 0,
    val totalDosesEverTaken: Int = 0,
)

@Serializable
data class MetricDayPoint(
    val date: String,
    val dayLabel: String,
    val avgValue: Double? = null,
    val avgSecondary: Double? = null,
    val count: Int = 0,
)

@Serializable
data class WeeklyMetricStats(
    val kind: String,
    val label: String,
    val unit: String,
    val readingCount: Int,
    val avgValue: Double,
    val minValue: Double,
    val maxValue: Double,
    val latestValue: Double,
    val latestDate: String,
    val latestContext: String = "",
    val avgSecondary: Double? = null,
    val minSecondary: Double? = null,
    val maxSecondary: Double? = null,
    val latestSecondary: Double? = null,
    val deltaFromLastWeek: Double? = null,
    /** up, down, stable or new */
    val trend: String = "new",
    val points: List<MetricDayPoint> = emptyList(),
)

private fun round1(v: Double): Double = (v * 10.0).roundToInt() / 10.0

private fun slotBucketOf(hhmm: String): String {
    val hour = hhmm.substringBefore(':').toIntOrNull() ?: 8
    return when (hour) {
        in 5..11 -> "Morning"
        in 12..16 -> "Afternoon"
        in 17..19 -> "Evening"
        else -> "Night"
    }
}

/**
 * Computes 7-day medication discipline across active schedules and recorded [DoseLog]s in India time,
 * counting today's doses only once due (or already acted on) so upcoming evening doses never count as missed.
 */
fun computeMedicineDiscipline(db: Db, now: Instant): MedicineDisciplineStats {
    val todayDate = LocalDate.parse(istDateKey(now))
    val currentClock = istTime(now)
    val history = effectiveMedicineHistory(db, now.toString())

    val daily = mutableListOf<DailyDisciplinePoint>()
    var totalScheduled = 0
    var totalTaken = 0
    var totalSnoozed = 0

    val slotScheduled = linkedMapOf("Morning" to 0, "Afternoon" to 0, "Evening" to 0, "Night" to 0)
    val slotTaken = linkedMapOf("Morning" to 0, "Afternoon" to 0, "Evening" to 0, "Night" to 0)

    for (offset in -6..0) {
        val d = todayDate.plusDays(offset.toLong())
        val key = d.toString()
        val isToday = offset == 0
        val dayLogs = db.doseLogs.filter { it.date == key }

        var daySched = 0
        var dayTaken = 0
        var daySnoozed = 0

        // Count scheduled & matched doses from current regimen
        for (med in db.medicines) {
            for (time in med.times) {
                val matchingLogs = dayLogs.filter { it.medicineId == med.id && it.time == time }
                val hasTaken = matchingLogs.any { it.status == "taken" }
                val hasSnoozed = !hasTaken && matchingLogs.any { it.status == "snoozed" }
                val dueOrActed = !isToday || time <= currentClock || hasTaken || hasSnoozed
                if (dueOrActed) {
                    daySched++
                    val bucket = slotBucketOf(time)
                    slotScheduled[bucket] = slotScheduled.getValue(bucket) + 1
                    if (hasTaken) {
                        dayTaken++
                        slotTaken[bucket] = slotTaken.getValue(bucket) + 1
                    } else if (hasSnoozed) {
                        daySnoozed++
                    }
                }
            }
        }

        // Also credit any taken logs for medicines that may have ended/been replaced during the week
        val extraTaken = dayLogs
            .filter { log ->
                log.status == "taken" && db.medicines.none { it.id == log.medicineId && log.time in it.times }
            }
            .distinctBy { "${it.medicineId}|${it.time}" }
        for (extra in extraTaken) {
            daySched++
            dayTaken++
            val bucket = slotBucketOf(extra.time)
            slotScheduled[bucket] = slotScheduled.getValue(bucket) + 1
            slotTaken[bucket] = slotTaken.getValue(bucket) + 1
        }

        val pct = if (daySched == 0) 100 else ((dayTaken * 100.0) / daySched).roundToInt().coerceIn(0, 100)
        daily += DailyDisciplinePoint(
            date = key,
            dayLabel = d.format(DAY_LABEL_FMT),
            taken = dayTaken,
            scheduled = daySched,
            percent = pct,
        )
        totalScheduled += daySched
        totalTaken += dayTaken
        totalSnoozed += daySnoozed
    }

    val totalMissed = (totalScheduled - totalTaken - totalSnoozed).coerceAtLeast(0)
    val overallPercent = if (totalScheduled == 0) 100 else ((totalTaken * 100.0) / totalScheduled).roundToInt().coerceIn(0, 100)

    // Streak: consecutive trailing days with full completion (skipping today only if 0 scheduled/0 taken so far)
    var streak = 0
    val reversedDays = daily.reversed()
    for ((idx, pt) in reversedDays.withIndex()) {
        if (idx == 0 && pt.scheduled > 0 && pt.taken == 0) continue
        if (pt.scheduled > 0 && pt.taken >= pt.scheduled) {
            streak++
        } else if (pt.scheduled > 0) {
            break
        }
    }

    val grade = when {
        totalScheduled == 0 -> "No due doses yet"
        overallPercent >= 90 -> "Strong · $overallPercent%"
        overallPercent >= 75 -> "Steady · $overallPercent%"
        else -> "Needs attention · $overallPercent%"
    }

    val slots = slotScheduled.keys.mapNotNull { slotName ->
        val sched = slotScheduled.getValue(slotName)
        if (sched == 0) null
        else {
            val taken = slotTaken.getValue(slotName)
            SlotDiscipline(
                slot = slotName,
                taken = taken,
                scheduled = sched,
                percent = ((taken * 100.0) / sched).roundToInt().coerceIn(0, 100),
            )
        }
    }

    return MedicineDisciplineStats(
        adherencePercent = overallPercent,
        takenDoses = totalTaken,
        scheduledDoses = totalScheduled,
        snoozedDoses = totalSnoozed,
        missedDoses = totalMissed,
        streakDays = streak,
        gradeLabel = grade,
        dailyBreakdown = daily,
        slotBreakdown = slots,
        distinctMedicinesEver = history.size,
        savedPrescriptionsCount = db.prescriptions.size,
        totalDosesEverTaken = history.sumOf { it.totalDosesTaken },
    )
}

/**
 * Aggregates logged [Db.healthMetrics] into weekly statistics (Average, Min, Max, Count, 7-day daily curve,
 * and comparison delta vs the prior 7-day window).
 */
fun computeWeeklyHealthMetrics(db: Db, now: Instant): List<WeeklyMetricStats> {
    if (db.healthMetrics.isEmpty()) return emptyList()
    val todayDate = LocalDate.parse(istDateKey(now))
    val weekDates = (-6..0).map { todayDate.plusDays(it.toLong()) }
    val currStart = weekDates.first().toString()
    val currEnd = weekDates.last().toString()
    val prevStart = todayDate.plusDays(-13).toString()
    val prevEnd = todayDate.plusDays(-7).toString()

    val groupedByKind = db.healthMetrics.groupBy { it.kind }
    val out = mutableListOf<WeeklyMetricStats>()

    for ((kind, entries) in groupedByKind) {
        val currentEntries = entries.filter { it.date in currStart..currEnd }.sortedByDescending { it.at }
        if (currentEntries.isEmpty()) continue
        val prevEntries = entries.filter { it.date in prevStart..prevEnd }

        val latest = currentEntries.first()
        val avgVal = round1(currentEntries.map { it.value }.average())
        val minVal = round1(currentEntries.minOf { it.value })
        val maxVal = round1(currentEntries.maxOf { it.value })

        val secondaryVals = currentEntries.mapNotNull { it.secondaryValue }
        val avgSec = if (secondaryVals.isNotEmpty()) round1(secondaryVals.average()) else null
        val minSec = if (secondaryVals.isNotEmpty()) round1(secondaryVals.min()) else null
        val maxSec = if (secondaryVals.isNotEmpty()) round1(secondaryVals.max()) else null

        val prevAvg = if (prevEntries.isNotEmpty()) round1(prevEntries.map { it.value }.average()) else null
        val delta = if (prevAvg != null) round1(avgVal - prevAvg) else null
        val trend = when {
            delta == null -> "new"
            abs(delta) < 1.0 -> "stable"
            delta > 0 -> "up"
            else -> "down"
        }

        val points = weekDates.map { d ->
            val key = d.toString()
            val dayEntries = currentEntries.filter { it.date == key }
            val daySec = dayEntries.mapNotNull { it.secondaryValue }
            MetricDayPoint(
                date = key,
                dayLabel = d.format(DAY_LABEL_FMT),
                avgValue = if (dayEntries.isNotEmpty()) round1(dayEntries.map { it.value }.average()) else null,
                avgSecondary = if (daySec.isNotEmpty()) round1(daySec.average()) else null,
                count = dayEntries.size,
            )
        }

        out += WeeklyMetricStats(
            kind = kind,
            label = latest.label,
            unit = latest.unit,
            readingCount = currentEntries.size,
            avgValue = avgVal,
            minValue = minVal,
            maxValue = maxVal,
            latestValue = round1(latest.value),
            latestDate = latest.date,
            latestContext = latest.context,
            avgSecondary = avgSec,
            minSecondary = minSec,
            maxSecondary = maxSec,
            latestSecondary = latest.secondaryValue?.let(::round1),
            deltaFromLastWeek = delta,
            trend = trend,
            points = points,
        )
    }

    val order = listOf("bp", "blood_sugar", "heart_rate", "spo2", "weight", "temperature", "hba1c")
    return out.sortedWith(compareBy<WeeklyMetricStats> { stat ->
        val idx = order.indexOf(stat.kind)
        if (idx >= 0) idx else order.size
    }.thenBy { it.label })
}

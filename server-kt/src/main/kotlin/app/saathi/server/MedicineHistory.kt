package app.saathi.server

import java.time.Instant

private const val MAX_HISTORY_ENTRIES = 200
private const val DOSE_LOG_RETENTION_DAYS = 90L

/**
 * Records or updates one medicine & dosage in [Db.medicineHistory], keeping track of every medicine
 * the elder has ever been prescribed, scanned, or taken — even once — so forms can quick-add them again
 * and the dashboard retains lifetime counts after older granular dose logs expire.
 */
fun recordMedicineUsage(
    db: Db,
    name: String,
    dose: String,
    times: List<String>,
    instructions: String,
    durationDays: Int,
    source: String,
    nowIso: String,
    incrementPrescription: Boolean = false,
    incrementTaken: Boolean = false,
) {
    val cleanName = name.trim().take(80)
    if (cleanName.isEmpty()) return
    val cleanDose = dose.trim().take(40)
    val cleanTimes = times.distinct().sorted()
    val cleanInstructions = instructions.trim().take(120)
    val cleanDays = durationDays.coerceIn(1, 365)

    val existingIdx = db.medicineHistory.indexOfFirst {
        it.name.equals(cleanName, ignoreCase = true) &&
            (it.dose.equals(cleanDose, ignoreCase = true) || cleanDose.isEmpty() || it.dose.isEmpty())
    }
    if (existingIdx >= 0) {
        val prev = db.medicineHistory[existingIdx]
        val updated = prev.copy(
            dose = cleanDose.ifEmpty { prev.dose },
            lastTimes = cleanTimes.ifEmpty { prev.lastTimes },
            lastInstructions = cleanInstructions.ifEmpty { prev.lastInstructions },
            lastDurationDays = cleanDays,
            source = if (incrementPrescription) source else prev.source,
            lastUsedAt = nowIso,
            prescriptionCount = prev.prescriptionCount + if (incrementPrescription) 1 else 0,
            totalDosesTaken = prev.totalDosesTaken + if (incrementTaken) 1 else 0,
        )
        db.medicineHistory.removeAt(existingIdx)
        db.medicineHistory.add(0, updated)
    } else {
        db.medicineHistory.add(
            0,
            MedicineHistoryEntry(
                id = newId("mh"),
                name = cleanName,
                dose = cleanDose,
                lastTimes = cleanTimes,
                lastInstructions = cleanInstructions,
                lastDurationDays = cleanDays,
                source = source,
                firstSeenAt = nowIso,
                lastUsedAt = nowIso,
                prescriptionCount = if (incrementPrescription) 1 else 0,
                totalDosesTaken = if (incrementTaken) 1 else 0,
            ),
        )
        while (db.medicineHistory.size > MAX_HISTORY_ENTRIES) {
            db.medicineHistory.removeAt(db.medicineHistory.size - 1)
        }
    }
}

/**
 * Returns the persistent [Db.medicineHistory], seamlessly synthesizing entries for any legacy
 * [Db.medicines] or [Db.prescriptions] not yet recorded in [Db.medicineHistory].
 */
fun effectiveMedicineHistory(db: Db, fallbackNowIso: String): List<MedicineHistoryEntry> {
    if (db.medicineHistory.isNotEmpty() && db.medicines.all { m ->
            db.medicineHistory.any { it.name.equals(m.name, ignoreCase = true) }
        }
    ) {
        return db.medicineHistory.sortedByDescending { it.lastUsedAt }
    }
    val seen = db.medicineHistory.toMutableList()
    for (m in db.medicines) {
        val exists = seen.any {
            it.name.equals(m.name, ignoreCase = true) && (it.dose.equals(m.dose, ignoreCase = true) || m.dose.isEmpty() || it.dose.isEmpty())
        }
        if (!exists) {
            val takenCount = db.doseLogs.count { it.medicineId == m.id && it.status == "taken" }
            seen += MedicineHistoryEntry(
                id = "mh_${m.id}",
                name = m.name,
                dose = m.dose,
                lastTimes = m.times,
                lastInstructions = m.instructions,
                lastDurationDays = m.stockDays.coerceIn(1, 365),
                source = "seed",
                firstSeenAt = fallbackNowIso,
                lastUsedAt = fallbackNowIso,
                prescriptionCount = 1,
                totalDosesTaken = takenCount,
            )
        }
    }
    return seen.sortedByDescending { it.lastUsedAt }
}

/** Keeps granular doseLogs bounded to a rolling 90-day IST window so Firestore stays well below 1 MiB. */
fun pruneOldDoseLogs(db: Db, now: Instant) {
    val cutoffDate = addDaysKey(now, -DOSE_LOG_RETENTION_DAYS.toInt())
    if (db.doseLogs.any { it.date < cutoffDate }) {
        db.doseLogs = db.doseLogs.filter { it.date >= cutoffDate }.toMutableList()
    }
}

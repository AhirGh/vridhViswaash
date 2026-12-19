package app.saathi.elder

import app.saathi.elder.data.MedicineHistoryEntry
import app.saathi.elder.data.ReportScanResponse
import app.saathi.elder.data.ScanMed
import app.saathi.elder.data.ScanRecord
import app.saathi.elder.data.ScannedHealthMetric
import app.saathi.elder.ui.HealthMetricDraft
import app.saathi.elder.ui.HealthMetricsLogic
import app.saathi.elder.ui.PrescriptionFormLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthMetricsLogicTest {
    @Test
    fun manualBloodPressureRequiresSystolicAndDiastolicAndFormatsCleanly() {
        val missingDiastolic = listOf(HealthMetricDraft(id = 1, kind = "bp", label = "Blood Pressure", valueText = "124", secondaryValueText = ""))
        assertNotNull(HealthMetricsLogic.validateDrafts(missingDiastolic, source = "manual", scanConfidence = "manual", userDoubleChecked = false))

        val valid = listOf(HealthMetricDraft(id = 1, kind = "bp", label = "Blood Pressure", valueText = "124", secondaryValueText = "80", unit = "mmHg"))
        assertNull(HealthMetricsLogic.validateDrafts(valid, source = "manual", scanConfidence = "manual", userDoubleChecked = false))
        assertEquals("124/80 mmHg", HealthMetricsLogic.formatValue(124.0, 80.0, "mmHg"))
        assertEquals("108.5 mg/dL", HealthMetricsLogic.formatValue(108.5, null, "mg/dL"))
    }

    @Test
    fun reportScanWithMediumConfidenceRequiresExplicitConfirmation() {
        val scan = ReportScanResponse(
            metrics = listOf(
                ScannedHealthMetric("blood_sugar", "Blood Sugar", 118.0, null, "mg/dL", "Fasting", "medium", 66, "Handwritten"),
            ),
            overallConfidence = "medium",
            overallConfidenceScore = 66,
            requiresConfirmation = true,
        )
        var seq = 1
        val drafts = HealthMetricsLogic.draftsFromReportScan(scan) { seq++ }
        assertEquals(1, drafts.size)
        assertEquals("118", drafts[0].valueText)
        assertEquals("Fasting", drafts[0].context)

        assertNotNull(HealthMetricsLogic.validateDrafts(drafts, "report_scan", "medium", userDoubleChecked = false))
        assertNull(HealthMetricsLogic.validateDrafts(drafts, "report_scan", "medium", userDoubleChecked = true))
    }

    @Test
    fun quickAddFromHistoryAndSavedPrescriptionPreservesMedicinesAndDosages() {
        val hist = MedicineHistoryEntry(
            id = "mh_1",
            name = "Metformin",
            dose = "500 mg",
            lastTimes = listOf("08:00", "20:00"),
            lastInstructions = "after food",
            lastDurationDays = 30,
        )
        var seq = 10
        val draft = PrescriptionFormLogic.draftFromHistoryEntry(hist) { seq++ }
        assertEquals("Metformin", draft.name)
        assertEquals("500 mg", draft.dose)
        assertEquals(listOf("08:00", "20:00"), draft.times)
        assertEquals("manual", draft.confidence)

        val savedRx = ScanRecord(
            id = "rx_9",
            title = "Heart Check",
            medicines = listOf(
                ScanMed("Amlodipine", "5 mg", listOf("08:00"), "after breakfast", durationDays = 30, timesPerDay = 1),
            ),
        )
        val rxDrafts = PrescriptionFormLogic.draftsFromSavedPrescription(savedRx) { seq++ }
        assertEquals(1, rxDrafts.size)
        assertEquals("Amlodipine", rxDrafts[0].name)
        assertEquals("5 mg", rxDrafts[0].dose)
    }
}

package app.saathi.elder

import app.saathi.elder.data.PendingAction
import app.saathi.elder.data.ScanMed
import app.saathi.elder.data.ScanRecord
import app.saathi.elder.data.ScanReply
import app.saathi.elder.ui.MedicationDraft
import app.saathi.elder.ui.PrescriptionFormLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrescriptionFormLogicTest {
    @Test
    fun syncTimeSlotCountPreservesExistingAndExpandsCleanly() {
        val initial = listOf("07:30")
        val two = PrescriptionFormLogic.syncTimeSlotCount(initial, 2)
        assertEquals(2, two.size)
        assertEquals("07:30", two[0])
        assertEquals("08:00", two[1])

        val four = PrescriptionFormLogic.syncTimeSlotCount(listOf("08:00", "21:00"), 4)
        assertEquals(listOf("08:00", "21:00", "14:00", "18:00"), four)

        val trimmed = PrescriptionFormLogic.syncTimeSlotCount(four, 2)
        assertEquals(listOf("08:00", "21:00"), trimmed)

        val zero = PrescriptionFormLogic.syncTimeSlotCount(four, 0)
        assertTrue(zero.isEmpty())
    }

    @Test
    fun normalizeAndFormatClockTime() {
        assertEquals("08:00", PrescriptionFormLogic.normalizeClockTime("8:00"))
        assertEquals("21:30", PrescriptionFormLogic.normalizeClockTime(" 21:30 "))
        assertNull(PrescriptionFormLogic.normalizeClockTime("24:00"))
        assertNull(PrescriptionFormLogic.normalizeClockTime("08:99"))
        assertEquals("8:00 AM", PrescriptionFormLogic.formatTime12h("08:00"))
        assertEquals("9:30 PM", PrescriptionFormLogic.formatTime12h("21:30"))
    }

    @Test
    fun mediumAndLowConfidenceForceUserDoubleCheck() {
        assertTrue(PrescriptionFormLogic.requiresForcedDoubleCheck("medium"))
        assertTrue(PrescriptionFormLogic.requiresForcedDoubleCheck("low"))
        assertFalse(PrescriptionFormLogic.requiresForcedDoubleCheck("high"))
        assertFalse(PrescriptionFormLogic.requiresForcedDoubleCheck("manual"))

        val draft = listOf(MedicationDraft(id = 1, name = "Metformin", dose = "500 mg", timesPerDayText = "2", times = listOf("08:00", "20:00")))
        assertNotNull(PrescriptionFormLogic.validateDrafts(draft, scanConfidence = "medium", userDoubleChecked = false))
        assertNotNull(PrescriptionFormLogic.validateDrafts(draft, scanConfidence = "low", userDoubleChecked = false))
        assertNull(PrescriptionFormLogic.validateDrafts(draft, scanConfidence = "medium", userDoubleChecked = true))
        assertNull(PrescriptionFormLogic.validateDrafts(draft, scanConfidence = "manual", userDoubleChecked = false))
    }

    @Test
    fun buildSaveRequestNormalizesTimesAndPreservesMultiDoseSchedule() {
        val draft = listOf(
            MedicationDraft(
                id = 1,
                name = " Dolo ",
                dose = "650 mg ",
                timesPerDayText = "3",
                times = listOf("21:00", "8:00", "14:00", "8:00"),
                instructions = " after food ",
                durationDaysText = "5",
                confidence = "medium",
                confidenceScore = 62,
            ),
        )
        val req = PrescriptionFormLogic.buildSaveRequest(
            prescriptionName = "Fever Rx",
            doctorNotes = "Dr. Sen",
            pendingActionId = "pa_123",
            scanConfidence = "medium",
            scanConfidenceScore = 62,
            userDoubleChecked = true,
            meds = draft,
        )
        assertEquals("Fever Rx", req.prescriptionName)
        assertTrue(req.userVerified)
        assertEquals(listOf("08:00", "14:00", "21:00"), req.medicines[0].times)
        assertEquals(5, req.medicines[0].durationDays)
    }

    @Test
    fun draftsFromScanHydrateMultiTimeFields() {
        val reply = ScanReply(
            prescription = ScanRecord(
                id = "rx_1",
                doctor = "Dr. Sen",
                title = "Cardiac Rx",
                overallConfidence = "medium",
                confidenceScore = 64,
                cautionNote = "Handwritten",
                requiresConfirmation = true,
                medicines = listOf(
                    ScanMed(
                        name = "Amlodipine",
                        dose = "5 mg",
                        times = listOf("08:00", "20:00"),
                        instructions = "after food",
                        durationDays = 30,
                        confidence = "medium",
                        timesPerDay = 2,
                        confidenceScore = 64,
                    ),
                ),
            ),
            pending = PendingAction(id = "pa_1", kind = "add_medicines", summary = "Add Amlodipine"),
        )
        var seq = 1
        val drafts = PrescriptionFormLogic.draftsFromScan(reply) { seq++ }
        assertEquals(1, drafts.size)
        assertEquals("Amlodipine", drafts[0].name)
        assertEquals("2", drafts[0].timesPerDayText)
        assertEquals(listOf("08:00", "20:00"), drafts[0].times)
    }
}

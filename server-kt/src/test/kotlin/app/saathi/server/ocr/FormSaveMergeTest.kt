package app.saathi.server.ocr

import app.saathi.server.newStore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** The prescription form (saveCustomPrescription) and the refill alerts must work together. */
class FormSaveMergeTest {
    private fun req(vararg meds: SavePrescriptionMed) = SavePrescriptionRequest(prescriptionName = "Test", medicines = meds.toList())

    @Test
    fun `a medicine typed in the form gets a pill count`() {
        val store = newStore()
        val res = saveCustomPrescription(store, req(SavePrescriptionMed("Vitamin D", "60000 IU", times = listOf("09:00"), durationDays = 10)), "2026-12-20T05:00:00Z")
        assertEquals(listOf("Vitamin D"), res.added)
        val med = store.read().medicines.first { it.name == "Vitamin D" }
        assertEquals(10, med.pills)
        assertEquals(10, med.stockDays)
    }

    @Test
    fun `pill count is days times doses a day`() {
        val store = newStore()
        saveCustomPrescription(store, req(SavePrescriptionMed("Cough syrup", times = listOf("08:00", "14:00", "20:00"), durationDays = 5)), "2026-12-20T05:00:00Z")
        assertEquals(15, store.read().medicines.first { it.name == "Cough syrup" }.pills)
    }

    @Test
    fun `saving again for an existing medicine restarts its pill count`() {
        val store = newStore()
        val existing = store.read().medicines.first()
        val res = saveCustomPrescription(
            store,
            req(SavePrescriptionMed(existing.name, existing.dose, times = listOf("08:00", "20:00"), durationDays = 7)),
            "2026-12-20T05:00:00Z",
        )
        assertTrue(existing.name in res.updated)
        val after = store.read().medicines.first { it.id == existing.id }
        assertEquals(14, after.pills)
        assertEquals(listOf("08:00", "20:00"), after.times)
        assertNotNull(store.read().prescriptions.firstOrNull())
    }
}

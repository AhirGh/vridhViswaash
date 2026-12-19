package app.saathi.server

import app.saathi.server.metrics.ReportOcrTransport
import app.saathi.server.metrics.metricsModule
import app.saathi.server.metrics.parseReportScan
import app.saathi.server.ocr.SavePrescriptionMed
import app.saathi.server.ocr.SavePrescriptionRequest
import app.saathi.server.ocr.saveCustomPrescription
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class StatsAndMetricsTest {
    @Test
    fun `medicine taken once and saved prescriptions persist in medicineHistory across Firestore round-trip`() {
        val store = newStore()
        // Save a one-off prescription manually
        saveCustomPrescription(
            store,
            SavePrescriptionRequest(
                prescriptionName = "Dental Rx",
                scanConfidence = "manual",
                medicines = listOf(SavePrescriptionMed("Amoxicillin", "500 mg", 2, listOf("09:00", "21:00"), "after food", 5)),
            ),
            NOW.toString(),
        )
        // Mark an antibiotic dose taken once
        val amox = store.read().medicines.first { it.name == "Amoxicillin" }
        markDose(store, amox.id, "09:00", "taken")

        // Even if active medicine list later removes Amoxicillin, history still retains it
        store.update { db -> db.medicines.removeIf { it.id == amox.id } }

        val reloaded = dbFromFirestoreMap(dbToFirestoreMap(store.read()))
        val histEntry = reloaded.medicineHistory.firstOrNull { it.name == "Amoxicillin" }
        assertNotNull(histEntry)
        assertEquals("500 mg", histEntry.dose)
        assertEquals(1, histEntry.prescriptionCount)
        assertEquals(1, histEntry.totalDosesTaken)
        assertEquals(listOf("09:00", "21:00"), histEntry.lastTimes)
        assertTrue(reloaded.prescriptions.any { it.title == "Dental Rx" })
    }

    @Test
    fun `medicine discipline computes 7-day adherence and ignores future upcoming slots today`() {
        val store = newStore() // NOW = 2026-12-18T14:30:00Z = 20:00 IST
        val db = store.read()
        // Clear existing logs and log both doses of Metformin for today (2026-12-18) + yesterday (2026-12-17)
        val today = istDateKey(NOW)
        val yesterday = addDaysKey(NOW, -1)
        markDose(store, "m_metf", "08:00", "taken")
        markDose(store, "m_metf", "20:00", "taken")
        store.update {
            it.doseLogs.add(DoseLog("dl_y1", "m_amlo", yesterday, "08:00", "taken", NOW.toString()))
        }

        val stats = computeMedicineDiscipline(db, NOW)
        assertTrue(stats.takenDoses >= 3)
        assertTrue(stats.scheduledDoses >= stats.takenDoses)
        assertEquals(7, stats.dailyBreakdown.size)
        assertEquals(today, stats.dailyBreakdown.last().date)
        assertTrue(stats.slotBreakdown.any { it.slot == "Morning" })
        assertTrue(stats.distinctMedicinesEver >= 4)
    }

    @Test
    fun `report OCR scan enforces cautious confidence and metrics save feeds weekly statistics`() = runBlocking {
        val store = newStore()
        // Add a prior-week BP reading so week-over-week trend computes
        store.update { db ->
            val priorDate = addDaysKey(NOW, -9)
            db.healthMetrics.add(
                HealthMetricEntry("hm_prev", priorDate, NOW.minusSeconds(9 * 86400).toString(), "bp", "Blood Pressure", 140.0, 90.0, "mmHg", "Resting", "manual"),
            )
        }

        // Glare on meter screen forces cautious medium confidence even if model said high
        val meterScan = parseReportScan(
            """{"legibility":"digital_screen","metrics":[{"kind":"bp","label":"Blood Pressure","value":126,"secondaryValue":82,"unit":"mmHg","confidence":"high","confidenceScore":94}]}""",
        )!!
        assertEquals("medium", meterScan.overallConfidence)
        assertTrue(meterScan.requiresConfirmation)

        testApplication {
            application {
                saathiModule(store, Agent("offline", null))
                metricsModule(
                    UserStores.single(store),
                    emptyMap(),
                    ReportOcrTransport { _, _, _ ->
                        """{"legibility":"digital_screen","metrics":[{"kind":"bp","label":"Blood Pressure","value":126,"secondaryValue":82,"unit":"mmHg","confidence":"high"}]}"""
                    },
                )
            }

            // 1. Report scan returns cautious medium confidence + requiresConfirmation=true
            val scanRes = client.post("/api/metrics/scan") {
                contentType(ContentType.Application.Json)
                setBody("""{"image":"AAAA","mime":"image/jpeg"}""")
            }
            assertEquals(HttpStatusCode.OK, scanRes.status)
            assertTrue(SaathiJson.parseToJsonElement(scanRes.bodyAsText()).jsonObject["requiresConfirmation"]!!.jsonPrimitive.content.toBoolean())

            // 2. Saving report_scan with medium confidence without userVerified is blocked (400)
            val blocked = client.post("/api/metrics/save") {
                contentType(ContentType.Application.Json)
                setBody("""{"source":"report_scan","scanConfidence":"medium","userVerified":false,"metrics":[{"kind":"bp","label":"Blood Pressure","value":126,"secondaryValue":82,"unit":"mmHg"}]}""")
            }
            assertEquals(HttpStatusCode.BadRequest, blocked.status)

            // 3. Confirmed report_scan save + manual blood pressure + manual sugar readings succeed
            val verifiedSave = client.post("/api/metrics/save") {
                contentType(ContentType.Application.Json)
                setBody("""{"source":"report_scan","scanConfidence":"medium","scanConfidenceScore":74,"userVerified":true,"metrics":[{"kind":"bp","label":"Blood Pressure","value":126,"secondaryValue":82,"unit":"mmHg"}]}""")
            }
            assertEquals(HttpStatusCode.OK, verifiedSave.status)

            val manualSave = client.post("/api/metrics/save") {
                contentType(ContentType.Application.Json)
                setBody("""{"source":"manual","metrics":[{"kind":"bp","label":"Blood Pressure","value":118,"secondaryValue":76,"unit":"mmHg"},{"kind":"blood_sugar","label":"Blood Sugar","value":108,"unit":"mg/dL","context":"Fasting"}]}""")
            }
            assertEquals(HttpStatusCode.OK, manualSave.status)

            // 4. Settings update persists online and returns in GET /api/state
            val setRes = client.post("/api/settings") {
                contentType(ContentType.Application.Json)
                setBody("""{"language":"hi","speakSlower":true}""")
            }
            assertEquals(HttpStatusCode.OK, setRes.status)

            val stateJson = SaathiJson.parseToJsonElement(client.get("/api/state").bodyAsText()).jsonObject
            assertEquals("hi", stateJson["settings"]!!.jsonObject["language"]!!.jsonPrimitive.content)
            assertEquals(true, stateJson["settings"]!!.jsonObject["speakSlower"]!!.jsonPrimitive.content.toBoolean())

            val weekly = stateJson["weeklyMetrics"]!!.jsonArray
            val bpStat = weekly.first { it.jsonObject["kind"]!!.jsonPrimitive.content == "bp" }.jsonObject
            assertEquals("2", bpStat["readingCount"]!!.jsonPrimitive.content)
            assertEquals("122.0", bpStat["avgValue"]!!.jsonPrimitive.content)
            assertEquals("79.0", bpStat["avgSecondary"]!!.jsonPrimitive.content)
            assertEquals("-18.0", bpStat["deltaFromLastWeek"]!!.jsonPrimitive.content)
            assertEquals("down", bpStat["trend"]!!.jsonPrimitive.content)

            // 5. Family dashboard HTML renders medicine discipline & weekly health statistics
            val familyHtml = client.get("/family").bodyAsText()
            assertTrue(familyHtml.contains("Medicine discipline (7-day)"))
            assertTrue(familyHtml.contains("Weekly statistical health metrics"))
            assertTrue(familyHtml.contains("Avg 122/79"))
            assertTrue(familyHtml.contains("Medicine history"))
        }

        // Firestore serialization still works cleanly with new healthMetrics & medicineHistory collections
        val roundTrip = dbFromFirestoreMap(dbToFirestoreMap(store.read()))
        assertFalse(roundTrip.healthMetrics.isEmpty())
        assertFalse(roundTrip.medicineHistory.isEmpty())
    }
}

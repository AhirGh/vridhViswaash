package app.saathi.server

import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

class AppTest {
    private fun withApp(
        store: Store = newStore(),
        allowReset: Boolean = true,
        block: suspend ApplicationTestBuilder.() -> Unit,
    ) = runBlocking {
        testApplication {
            application { saathiModule(store, Agent("offline", null), allowReset) }
            block()
        }
    }

    @Test
    fun `reset is refused with 403 when resetting is switched off`() {
        val store = newStore()
        store.update { it.contacts.clear() }
        withApp(store, allowReset = false) {
            assertEquals(HttpStatusCode.Forbidden, post("/api/reset").status)
        }
        assertEquals(0, store.read().contacts.size)
    }

    private suspend fun ApplicationTestBuilder.post(path: String, body: String = "{}") =
        client.post(path) { contentType(ContentType.Application.Json); setBody(body) }

    private suspend fun io.ktor.client.statement.HttpResponse.json(): JsonObject =
        SaathiJson.parseToJsonElement(bodyAsText()).jsonObject

    @Test
    fun `talk in offline mode returns a reply and a conversation id that carries over`() {
        val store = newStore()
        withApp(store) {
            val r1 = post("/api/talk", """{"text":"doctor","lang":"en"}""")
            assertEquals(HttpStatusCode.OK, r1.status)
            val b1 = r1.json()
            assertEquals("offline", b1.str("mode"))
            assertTrue(b1.str("conversationId").isNotEmpty())
            assertEquals("confirm", (b1["actions"] as JsonArray)[0].jsonObject.str("type"))

            val r2 = post("/api/talk", """{"conversationId":"${b1.str("conversationId")}","text":"yes","lang":"en"}""")
            val b2 = r2.json()
            assertTrue((b2["actions"] as JsonArray).any { it.jsonObject.str("type") == "done" })
        }
        assertEquals(1, store.read().appointments.size)
    }

    @Test
    fun `empty text is rejected`() = withApp {
        assertEquals(HttpStatusCode.BadRequest, post("/api/talk", """{"text":"   ","lang":"en"}""").status)
    }

    @Test
    fun `sos creates an open alert visible in state and resolve closes it`() = withApp {
        post("/api/sos", """{"reason":"SOS button"}""")
        val s1 = client.get("/api/state").json()
        val alert = (s1["alerts"] as JsonArray)[0].jsonObject
        assertEquals("open", alert.str("status"))
        post("/api/alerts/${alert.str("id")}/resolve")
        val s2 = client.get("/api/state").json()
        assertEquals("resolved", ((s2["alerts"] as JsonArray)[0] as JsonObject).str("status"))
    }

    @Test
    fun `medicine taken shows as taken in state`() = withApp {
        post("/api/medicines/m_metf/taken", """{"time":"20:00"}""")
        val s = client.get("/api/state").json()
        val metf = (s["medicinesToday"] as JsonArray).map { it.jsonObject }.first { it.str("id") == "m_metf" }
        val d = (metf["doses"] as JsonArray).map { it.jsonObject }.first { it.str("time") == "20:00" }
        assertEquals("taken", d.str("status"))
    }

    @Test
    fun `the confirm button books a proposed appointment`() {
        val store = newStore()
        withApp(store) {
            val b = post("/api/talk", """{"text":"doctor","lang":"en"}""").json()
            val id = (((b["actions"] as JsonArray)[0].jsonObject)["pending"] as JsonObject).str("id")
            assertEquals(HttpStatusCode.OK, post("/api/actions/$id/confirm").status)
        }
        assertEquals(1, store.read().appointments.size)
    }

    @Test
    fun `the family dashboard renders Kamala's day`() = withApp {
        val html = client.get("/family").bodyAsText()
        assertTrue(html.contains("Kamala's day"))
        assertTrue(html.contains("Medicines today"))
    }

    @Test
    fun `refill order and received endpoints update orders and stock`() {
        val store = newStore()
        withApp(store) {
            val orderRes = post("/api/medicines/m_amlo/order")
            assertEquals(HttpStatusCode.OK, orderRes.status)
            val orderId = orderRes.json().str("id")
            val stateAfterOrder = client.get("/api/state").json()
            assertEquals(1, (stateAfterOrder["orders"] as JsonArray).size)

            val prevDays = store.read().medicines.first { it.id == "m_amlo" }.stockDays
            assertEquals(HttpStatusCode.OK, post("/api/orders/$orderId/received", """{"medicineId":"m_amlo"}""").status)
            val newDays = store.read().medicines.first { it.id == "m_amlo" }.stockDays
            assertTrue(newDays > prevDays)
        }
    }

    @Test
    fun `adding a contact makes it visible in state`() {
        val store = newStore()
        withApp(store) {
            val res = post("/api/contacts", """{"name":"Dr. Sen","relation":"doctor","phone":"+919876543210"}""")
            assertEquals(HttpStatusCode.OK, res.status)
            val s = client.get("/api/state").json()
            val names = (s["contacts"] as JsonArray).map { it.jsonObject.str("name") }
            assertTrue("Dr. Sen" in names)
        }
    }

    @Test
    fun `profile update persists elder registration medical metadata and onboarding status`() {
        val store = newStore()
        withApp(store) {
            val bad = post("/api/profile", """{"name":"   "}""")
            assertEquals(HttpStatusCode.BadRequest, bad.status)

            val ok = post(
                "/api/profile",
                """{"name":"Asha Devi","age":74,"language":"hi","area":"Jadavpur","city":"Kolkata","phone":"+919830011223","bloodGroup":"O+","conditions":"Hypertension, Arthritis","allergies":"Sulfa","emergencyNotes":"Prefers tea after walk","onboardingCompleted":true}""",
            )
            assertEquals(HttpStatusCode.OK, ok.status)
            val body = ok.json()
            assertEquals("Asha Devi", body.str("name"))
            assertEquals("O+", body.str("bloodGroup"))
            assertEquals("true", body["onboardingCompleted"]?.toString())

            val s = client.get("/api/state").json()
            val elder = s["elder"]!!.jsonObject
            assertEquals("Asha Devi", elder.str("name"))
            assertEquals("Sulfa", elder.str("allergies"))
            assertEquals("hi", elder.str("language"))
        }
        val roundTripped = dbFromFirestoreMap(dbToFirestoreMap(store.read()))
        assertTrue(roundTripped.elder.onboardingCompleted)
        assertEquals("O+", roundTripped.elder.bloodGroup)
    }

    @Test
    fun `settings endpoint persists privacy sharing flags and consent timestamp`() {
        val store = newStore()
        withApp(store) {
            val res = post(
                "/api/settings",
                """{"language":"en","speakSlower":true,"shareMedicinesWithFamily":true,"shareCheckinMoodWithFamily":false,"shareLocationOnSos":true,"consentAccepted":true}""",
            )
            assertEquals(HttpStatusCode.OK, res.status)
            val b = res.json()
            assertEquals("true", b["speakSlower"]?.toString())
            assertEquals("false", b["shareCheckinMoodWithFamily"]?.toString())
            assertEquals("true", b["consentAccepted"]?.toString())
            assertTrue(b.str("consentAt").isNotEmpty())
        }
    }
}

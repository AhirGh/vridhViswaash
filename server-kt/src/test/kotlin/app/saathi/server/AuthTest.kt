package app.saathi.server

import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

class AuthTest {
    private val verifier = TokenVerifier { token ->
        when (token) {
            "tok-a" -> AuthUser("uid_a", "a@example.com", "Asha")
            "tok-b" -> AuthUser("uid_b", "b@example.com", "Bimal")
            else -> null
        }
    }

    private fun withLogin(block: suspend ApplicationTestBuilder.() -> Unit) = runBlocking {
        val stores = UserStores({ newStore() }, newStore())
        testApplication {
            application { saathiModule(stores, Agent("offline", null), true, verifier, null) }
            block()
        }
    }

    private suspend fun HttpResponse.json(): JsonObject = SaathiJson.parseToJsonElement(bodyAsText()).jsonObject

    private suspend fun ApplicationTestBuilder.getAs(path: String, token: String?) =
        client.get(path) { if (token != null) header(HttpHeaders.Authorization, "Bearer $token") }

    private suspend fun ApplicationTestBuilder.postAs(path: String, token: String?, body: String = "{}") =
        client.post(path) {
            contentType(ContentType.Application.Json)
            setBody(body)
            if (token != null) header(HttpHeaders.Authorization, "Bearer $token")
        }

    @Test
    fun `api calls without a valid token are refused`() = withLogin {
        assertEquals(HttpStatusCode.Unauthorized, getAs("/api/state", null).status)
        assertEquals(HttpStatusCode.Unauthorized, getAs("/api/state", "fake").status)
        assertEquals(HttpStatusCode.Unauthorized, postAs("/api/sos", "fake").status)
    }

    @Test
    fun `the sign-in check endpoint is public and says login is required`() = withLogin {
        val r = getAs("/api/auth/config", null)
        assertEquals(HttpStatusCode.OK, r.status)
        assertEquals("true", r.json()["loginRequired"].toString())
    }

    @Test
    fun `me returns the Google account behind the token`() = withLogin {
        val me = getAs("/api/me", "tok-a").json()
        assertEquals("uid_a", me.str("uid"))
        assertEquals("a@example.com", me.str("email"))
    }

    @Test
    fun `each user has their own data`() = withLogin {
        postAs("/api/sos", "tok-a", """{"reason":"test"}""")
        val a = (getAs("/api/state", "tok-a").json()["alerts"] as JsonArray).size
        val b = (getAs("/api/state", "tok-b").json()["alerts"] as JsonArray).size
        assertEquals(1, a)
        assertEquals(0, b)
    }

    @Test
    fun `a new user sees their own Google name, not the demo name`() = withLogin {
        val elder = getAs("/api/state", "tok-a").json()["elder"]!!.jsonObject
        assertEquals("Asha", elder.str("name"))
        assertEquals("Bimal", getAs("/api/state", "tok-b").json()["elder"]!!.jsonObject.str("name"))
    }

    @Test
    fun `with login off the sign-in check says so and no token is needed`() = runBlocking {
        testApplication {
            application { saathiModule(newStore(), Agent("offline", null)) }
            val r = client.get("/api/auth/config")
            assertEquals("false", SaathiJson.parseToJsonElement(r.bodyAsText()).jsonObject["loginRequired"].toString())
            assertEquals(HttpStatusCode.OK, client.get("/api/state").status)
        }
    }
}

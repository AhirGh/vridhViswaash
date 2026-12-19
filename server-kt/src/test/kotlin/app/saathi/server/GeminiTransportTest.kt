package app.saathi.server

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking

class GeminiTransportTest {
    private val ok = """{"candidates":[{"content":{"role":"model","parts":[{"text":"hi"}]},"finishReason":"STOP"}]}"""
    private val request = GenerateRequest(
        contents = listOf(GContent("user", listOf(GPart(text = "hello")))),
        systemInstruction = GContent(parts = listOf(GPart(text = "sys"))),
        tools = emptyList(),
        generationConfig = GGenerationConfig(16),
    )
    private val json = headersOf(HttpHeaders.ContentType, "application/json")


    private fun run(handler: suspend (Int) -> Pair<HttpStatusCode, String>, onCall: () -> Unit = {}): Pair<Int, Result<GenerateResponse>> {
        var n = 0
        val engine = MockEngine { req ->
            n++
            assertEquals("test-key", req.headers["x-goog-api-key"])
            onCall()
            val (status, body) = handler(n)
            respond(body, status, json)
        }
        val t = GeminiHttpTransport("test-key", HttpClient(engine), retryDelayMs = 1)
        val r = runCatching { runBlocking { t.generate("m", request) } }
        return n to r
    }

    @Test
    fun `a good answer is returned after one call`() {
        val (calls, r) = run({ HttpStatusCode.OK to ok })
        assertEquals(1, calls)
        assertEquals("hi", r.getOrThrow().candidates[0].content!!.parts[0].text)
    }

    @Test
    fun `a rate limit or server error is retried once and can succeed`() {
        for (code in listOf(HttpStatusCode.TooManyRequests, HttpStatusCode.ServiceUnavailable)) {
            val (calls, r) = run({ n -> if (n == 1) code to "busy" else HttpStatusCode.OK to ok })
            assertEquals(2, calls, code.toString())
            assertTrue(r.isSuccess, code.toString())
        }
    }

    @Test
    fun `a dropped connection is retried once`() {
        var first = true
        val engine = MockEngine { _ ->
            if (first) { first = false; throw IOException("Connection reset") }
            respond(ok, HttpStatusCode.OK, json)
        }
        val t = GeminiHttpTransport("k", HttpClient(engine), retryDelayMs = 1)
        assertEquals("hi", runBlocking { t.generate("m", request) }.candidates[0].content!!.parts[0].text)
    }

    @Test
    fun `an unknown model or bad key is not retried`() {
        val (calls, r) = run({ HttpStatusCode.NotFound to """{"error":{"message":"model gone"}}""" })
        assertEquals(1, calls)
        val e = assertFailsWith<GeminiHttpException> { r.getOrThrow() }
        assertEquals(404, e.code)
        assertTrue(e.message!!.contains("model gone"))
    }

    @Test
    fun `two failures in a row give up with the last error`() {
        val (calls, r) = run({ HttpStatusCode.ServiceUnavailable to "down" })
        assertEquals(2, calls)
        assertTrue(r.isFailure)
    }
}

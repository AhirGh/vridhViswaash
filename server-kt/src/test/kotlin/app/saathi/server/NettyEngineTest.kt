package app.saathi.server

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import java.net.ServerSocket
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.runBlocking

/**
 * The other tests use Ktor's test engine, which never loads Netty. This one starts the real web server,
 * so a Netty version clash from a library (firebase-admin once pulled Netty 4.2 next to Ktor's 4.1)
 * fails here instead of showing up as "empty reply from server" on the phone.
 */
class NettyEngineTest {
    @Test
    fun `the real Netty web server answers a request`() {
        val port = ServerSocket(0).use { it.localPort }
        val server = embeddedServer(Netty, port = port, host = "127.0.0.1") {
            saathiModule(newStore(), Agent("offline", null))
        }
        server.start(wait = false)
        try {
            val status = runBlocking { HttpClient(CIO).use { it.get("http://127.0.0.1:$port/api/state").status } }
            assertEquals(HttpStatusCode.OK, status)
        } finally {
            server.stop(100, 500)
        }
    }
}

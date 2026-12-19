package app.saathi.server

import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import java.nio.file.Files
import java.nio.file.Path

/** Reads KEY=value lines from a .env file, if there is one. Real environment variables win. */
private fun loadEnv(path: Path): Map<String, String> {
    val fromFile = if (Files.exists(path)) {
        Files.readAllLines(path)
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("#") && it.contains("=") }
            .associate { line -> line.substringBefore("=").trim() to line.substringAfter("=").trim().trim('"') }
    } else emptyMap()
    return fromFile + System.getenv()
}

fun main() {
    val env = loadEnv(Path.of(".env"))
    val store = Store(Path.of("data", "db.json"))
    val agent = createAgent(store, env)
    val port = env["PORT"]?.toIntOrNull() ?: 8787
    println("[saathi] server on http://localhost:$port  mode=${agent.provider}")
    embeddedServer(Netty, port = port, host = "0.0.0.0") { saathiModule(store, agent) }.start(wait = true)
}

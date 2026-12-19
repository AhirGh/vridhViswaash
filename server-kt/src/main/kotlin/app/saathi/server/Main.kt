package app.saathi.server

import app.saathi.server.live.liveModule
import app.saathi.server.notify.notifyModule
import app.saathi.server.metrics.metricsModule
import app.saathi.server.ocr.ocrModule
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import java.nio.file.Files
import java.nio.file.Path
import kotlin.system.exitProcess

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
    val setup = try {
        createStore(env)
    } catch (e: StoreConfigException) {
        System.err.println("[saathi] ${e.message}")
        exitProcess(1)
    }
    // Login: SAATHI_REQUIRE_LOGIN=true makes every /api call need a Google (Firebase) token, and each user gets own data.
    val requireLogin = env["SAATHI_REQUIRE_LOGIN"]?.trim().equals("true", ignoreCase = true)
    val verifier = try {
        if (requireLogin) createTokenVerifier(env) else null
    } catch (e: StoreConfigException) {
        System.err.println("[saathi] ${e.message}")
        exitProcess(1)
    }
    val stores = UserStores(openUserStore(env), setup.store)
    // Give the background writers a moment to finish before the program exits.
    Runtime.getRuntime().addShutdownHook(Thread { stores.flushAll() })
    // Wiping the data is a demo convenience: off by default when the data lives in Firestore.
    val allowReset = !setup.isRemote || env["SAATHI_ALLOW_RESET"]?.trim().equals("true", ignoreCase = true)
    val familyUid = env["SAATHI_FAMILY_UID"]?.trim()?.takeIf { it.isNotEmpty() }
    val agent = createAgent(env)
    val port = env["PORT"]?.toIntOrNull() ?: 8787
    println("[saathi] store: ${setup.description}${if (allowReset) "" else "  (reset disabled)"}")
    println("[saathi] login: ${if (verifier != null) "REQUIRED (Google via Firebase); data per user" else "off (one shared elder)"}")
    if (verifier != null) println("[saathi] family page shows: ${familyUid ?: "the shared demo elder (set SAATHI_FAMILY_UID to show a user)"}")
    println("[saathi] server on http://localhost:$port  mode=${agent.provider}")
    embeddedServer(Netty, port = port, host = "0.0.0.0") {
        saathiModule(stores, agent, allowReset, verifier, familyUid)
        // Live voice is a separate module: if it fails to start, everything else keeps working.
        try {
            liveModule(stores, env)
        } catch (e: Exception) {
            System.err.println("[saathi] live voice could not start (the rest works): ${e.message}")
        }
        // Family alerts (Telegram, missed doses, refills) are a separate module too.
        try {
            notifyModule(stores, env)
        } catch (e: Exception) {
            System.err.println("[saathi] family alerts could not start (the rest works): ${e.message}")
        }
        // Prescription scan is a separate module too.
        try {
            ocrModule(stores, env)
        } catch (e: Exception) {
            System.err.println("[saathi] prescription scan could not start (the rest works): ${e.message}")
        }
        // Health checkup metrics & report scan module.
        try {
            metricsModule(stores, env)
        } catch (e: Exception) {
            System.err.println("[saathi] health metrics could not start (the rest works): ${e.message}")
        }
    }.start(wait = true)
}

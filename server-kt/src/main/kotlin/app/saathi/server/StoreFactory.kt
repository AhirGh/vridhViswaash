package app.saathi.server

import com.google.auth.oauth2.GoogleCredentials
import com.google.auth.oauth2.ServiceAccountCredentials
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.cloud.FirestoreClient
import java.io.File
import java.io.FileInputStream
import java.nio.file.Path

class StoreConfigException(message: String, cause: Throwable? = null) : IllegalStateException(message, cause)

data class FirestoreSettings(
    val credentialsPath: String,
    val projectId: String?,
    val databaseId: String,
    val elderId: String,
)

sealed class StorageChoice {
    data object Json : StorageChoice()
    data class Firestore(val settings: FirestoreSettings) : StorageChoice()
}

/** The store that was built, a line to print at startup, and whether the data lives outside this machine. */
data class StoreSetup(val store: Store, val description: String, val isRemote: Boolean)

private const val DEFAULT_KEY_FILE = "firebase-service-account.json"
private const val DEFAULT_ELDER_ID = "elder_kamala"
private val SAFE_ELDER_ID = Regex("[A-Za-z0-9_-]{1,64}")

/** Where the Firebase service-account key file is expected. */
fun keyPathOf(env: Map<String, String>): String =
    env["FIREBASE_SERVICE_ACCOUNT_PATH"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: env["GOOGLE_APPLICATION_CREDENTIALS"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: DEFAULT_KEY_FILE

private val SAFE_UID = Regex("[A-Za-z0-9_-]{1,128}")

/**
 * SAATHI_STORE: empty/auto = Firestore if the key file exists, otherwise the local file;
 * json = always the local file; firestore = Firestore or stop with a clear message.
 */
fun resolveStorage(env: Map<String, String>, fileExists: (String) -> Boolean): StorageChoice {
    fun get(key: String): String? = env[key]?.trim()?.takeIf { it.isNotEmpty() }

    val mode = get("SAATHI_STORE")?.lowercase() ?: "auto"
    if (mode !in setOf("auto", "json", "firestore")) {
        throw StoreConfigException("SAATHI_STORE must be json, firestore or empty, but it is '$mode'.")
    }
    if (mode == "json") return StorageChoice.Json

    val keyPath = keyPathOf(env)
    if (!fileExists(keyPath)) {
        if (mode == "auto") return StorageChoice.Json
        throw StoreConfigException(
            "SAATHI_STORE=firestore, but the key file '$keyPath' was not found. Download it in the Firebase console " +
                "(Project settings > Service accounts > Generate new private key) and save it there, or set SAATHI_STORE=json.",
        )
    }

    val elderId = get("SAATHI_ELDER_ID") ?: DEFAULT_ELDER_ID
    if (!SAFE_ELDER_ID.matches(elderId)) {
        throw StoreConfigException("SAATHI_ELDER_ID '$elderId' is not allowed. Use 1 to 64 letters, digits, '_' or '-'.")
    }
    return StorageChoice.Firestore(
        FirestoreSettings(keyPath, get("FIREBASE_PROJECT_ID"), get("FIREBASE_DATABASE_ID") ?: "(default)", elderId),
    )
}

fun createStore(
    env: Map<String, String>,
    dataFile: Path = Path.of("data", "db.json"),
    fileExists: (String) -> Boolean = { File(it).isFile },
    connect: (FirestoreSettings) -> DbStorage = ::connectFirestore,
): StoreSetup = when (val choice = resolveStorage(env, fileExists)) {
    StorageChoice.Json -> StoreSetup(Store(JsonFileStorage(dataFile)), "json file $dataFile", false)
    is StorageChoice.Firestore -> {
        val s = choice.settings
        val where = "firestore project=${s.projectId ?: "(from key file)"} database=${s.databaseId} doc=elders/${s.elderId}"
        val store = try {
            Store(connect(s))
        } catch (e: Exception) {
            throw StoreConfigException(
                "Could not read Firestore (${e.message}). Check the key file, FIREBASE_PROJECT_ID, and that the Firestore " +
                    "database is created. To use the local file instead, set SAATHI_STORE=json.",
                e,
            )
        }
        StoreSetup(store, where, true)
    }
}

/** Starts the Firebase Admin app once (shared by Firestore and login). Needs the real key file. */
fun firebaseApp(credentialsPath: String, projectId: String?): FirebaseApp {
    FirebaseApp.getApps().firstOrNull()?.let { return it }
    val credentials = FileInputStream(credentialsPath).use { GoogleCredentials.fromStream(it) }
    val id = projectId ?: (credentials as? ServiceAccountCredentials)?.projectId
    val options = FirebaseOptions.builder().setCredentials(credentials).apply { id?.let { setProjectId(it) } }.build()
    return FirebaseApp.initializeApp(options)
}

/** The only code that talks to Firestore. Needs the real key file, so it is checked by hand, not in unit tests. */
fun connectFirestore(s: FirestoreSettings): DbStorage {
    val app = firebaseApp(s.credentialsPath, s.projectId)
    val firestore = FirestoreClient.getFirestore(app, s.databaseId)
    return FirestoreStorage(FirestoreElderDoc(firestore.collection("elders").document(s.elderId)))
}

/**
 * How to open one user's store, keyed by the Firebase user id: Firestore document elders/{uid},
 * or data/users/{uid}.json when the data is kept in local files.
 */
fun openUserStore(
    env: Map<String, String>,
    fileExists: (String) -> Boolean = { File(it).isFile },
    dataDir: Path = Path.of("data", "users"),
    connect: (FirestoreSettings) -> DbStorage = ::connectFirestore,
): (String) -> Store {
    val choice = resolveStorage(env, fileExists)
    return { uid ->
        require(SAFE_UID.matches(uid)) { "unexpected user id" }
        when (choice) {
            StorageChoice.Json -> Store(JsonFileStorage(dataDir.resolve("$uid.json")))
            is StorageChoice.Firestore -> Store(connect(choice.settings.copy(elderId = uid)))
        }
    }
}

/** Login needs the Firebase key file (the server checks Google's tokens with it). Stops with a clear message if missing. */
fun createTokenVerifier(env: Map<String, String>, fileExists: (String) -> Boolean = { File(it).isFile }): TokenVerifier {
    val key = keyPathOf(env)
    if (!fileExists(key)) {
        throw StoreConfigException(
            "SAATHI_REQUIRE_LOGIN=true needs the Firebase key file '$key'. Download it in the Firebase console " +
                "(Project settings > Service accounts > Generate new private key), or remove SAATHI_REQUIRE_LOGIN.",
        )
    }
    val app = firebaseApp(key, env["FIREBASE_PROJECT_ID"]?.trim()?.takeIf { it.isNotEmpty() })
    return FirebaseTokenVerifier(com.google.firebase.auth.FirebaseAuth.getInstance(app))
}

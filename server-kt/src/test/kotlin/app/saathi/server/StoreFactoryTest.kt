package app.saathi.server

import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class StoreFactoryTest {
    private val keyFile = "firebase-service-account.json"

    private fun choose(env: Map<String, String>, existing: Set<String> = emptySet()) =
        resolveStorage(env) { it in existing }

    @Test
    fun `local json file is the default when there is no key file`() {
        assertEquals(StorageChoice.Json, choose(emptyMap()))
    }

    @Test
    fun `auto mode picks Firestore when the default key file exists`() {
        val c = assertIs<StorageChoice.Firestore>(choose(emptyMap(), setOf(keyFile)))
        assertEquals(keyFile, c.settings.credentialsPath)
        assertEquals("(default)", c.settings.databaseId)
        assertEquals("elder_kamala", c.settings.elderId)
        assertEquals(null, c.settings.projectId)
    }

    @Test
    fun `SAATHI_STORE json forces the local file even when a key file exists`() {
        assertEquals(StorageChoice.Json, choose(mapOf("SAATHI_STORE" to "json"), setOf(keyFile)))
    }

    @Test
    fun `SAATHI_STORE firestore without a key file says what is missing`() {
        val e = assertFailsWith<StoreConfigException> { choose(mapOf("SAATHI_STORE" to "firestore")) }
        assertTrue(e.message!!.contains(keyFile))
    }

    @Test
    fun `an unknown SAATHI_STORE value is rejected`() {
        assertFailsWith<StoreConfigException> { choose(mapOf("SAATHI_STORE" to "mongo")) }
    }

    @Test
    fun `custom key path, project, database and elder id are used`() {
        val env = mapOf(
            "SAATHI_STORE" to "firestore",
            "FIREBASE_SERVICE_ACCOUNT_PATH" to "keys/mine.json",
            "FIREBASE_PROJECT_ID" to "saathi-demo",
            "FIREBASE_DATABASE_ID" to "elders-db",
            "SAATHI_ELDER_ID" to "elder_7",
        )
        val c = assertIs<StorageChoice.Firestore>(choose(env, setOf("keys/mine.json")))
        assertEquals("keys/mine.json", c.settings.credentialsPath)
        assertEquals("saathi-demo", c.settings.projectId)
        assertEquals("elders-db", c.settings.databaseId)
        assertEquals("elder_7", c.settings.elderId)
    }

    @Test
    fun `GOOGLE_APPLICATION_CREDENTIALS is used when no path is set`() {
        val c = assertIs<StorageChoice.Firestore>(
            choose(mapOf("GOOGLE_APPLICATION_CREDENTIALS" to "C:/keys/x.json"), setOf("C:/keys/x.json")),
        )
        assertEquals("C:/keys/x.json", c.settings.credentialsPath)
    }

    @Test
    fun `blank values count as not set`() {
        val env = mapOf("SAATHI_STORE" to "", "FIREBASE_PROJECT_ID" to "  ", "FIREBASE_DATABASE_ID" to "", "SAATHI_ELDER_ID" to "")
        val c = assertIs<StorageChoice.Firestore>(choose(env, setOf(keyFile)))
        assertEquals(null, c.settings.projectId)
        assertEquals("(default)", c.settings.databaseId)
        assertEquals("elder_kamala", c.settings.elderId)
    }

    @Test
    fun `an elder id that is not a safe document name is rejected`() {
        for (bad in listOf("a/b", "elder one", "..", "x".repeat(200))) {
            assertFailsWith<StoreConfigException>("id: $bad") {
                choose(mapOf("SAATHI_ELDER_ID" to bad), setOf(keyFile))
            }
        }
    }

    @Test
    fun `createStore without Firestore builds the local json store and says so`() {
        val file = Files.createTempDirectory("saathi-").resolve("db.json")
        val setup = createStore(emptyMap(), file, fileExists = { false })
        assertTrue(Files.exists(file))
        assertFalse(setup.isRemote)
        assertTrue(setup.description.contains("json"))
        assertEquals("Kamala Roy", setup.store.read().elder.name)
    }

    @Test
    fun `createStore builds a Firestore store through the connector and marks it remote`() {
        var seen: FirestoreSettings? = null
        val memory = MemoryStorage()
        val setup = createStore(mapOf("SAATHI_STORE" to "firestore", "FIREBASE_PROJECT_ID" to "p1"), Files.createTempFile("x", ".json"), { true }) {
            seen = it
            memory
        }
        assertTrue(setup.isRemote)
        assertEquals("p1", assertNotNull(seen).projectId)
        assertNotNull(memory.saved)
        assertTrue(setup.description.contains("firestore"))
    }

    @Test
    fun `createStore fails loudly, naming the way out, when Firestore cannot be read`() {
        val broken = object : DbStorage {
            override fun load(): Db? = throw RuntimeException("boom")
            override fun save(db: Db) = error("must not save after a failed read")
        }
        val e = assertFailsWith<StoreConfigException> {
            createStore(mapOf("SAATHI_STORE" to "firestore"), Files.createTempFile("x", ".json"), { true }) { broken }
        }
        assertTrue(e.message!!.contains("boom"))
        assertTrue(e.message!!.contains("SAATHI_STORE=json"))
    }
}

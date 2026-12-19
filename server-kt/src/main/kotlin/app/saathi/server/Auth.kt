package app.saathi.server

import com.google.firebase.auth.FirebaseAuth
import io.ktor.util.AttributeKey
import java.util.concurrent.ConcurrentHashMap

/** Who is calling. [uid] is the Firebase user id of the Google account: the key for all of that person's data. */
data class AuthUser(val uid: String, val email: String?, val name: String?)

/** Checks the login token the app sends. Returns null when the token is missing, expired or fake. */
fun interface TokenVerifier {
    fun verify(token: String): AuthUser?
}

class FirebaseTokenVerifier(private val auth: FirebaseAuth) : TokenVerifier {
    override fun verify(token: String): AuthUser? = try {
        val t = auth.verifyIdToken(token)
        AuthUser(t.uid, t.email, t.name)
    } catch (_: Exception) {
        null
    }
}

val AuthUserKey = AttributeKey<AuthUser>("saathi.authUser")

/** A new person starts with the demo data. Show their own Google name instead of the demo name, once. */
fun personalise(store: Store, user: AuthUser) {
    val name = user.name?.trim()?.takeIf { it.isNotEmpty() } ?: return
    if (store.read().elder.name == "Kamala Roy" && name != "Kamala Roy") store.update { it.elder.name = name.take(60) }
}

/**
 * One [Store] per signed-in user, opened on first use. [default] is used when login is off,
 * and by the family web page when no user is chosen for it.
 */
class UserStores(private val open: (String) -> Store, val default: Store) {
    private val cache = ConcurrentHashMap<String, Store>()

    fun forUser(uid: String): Store = cache.computeIfAbsent(uid) { open(it) }

    /** Every store opened so far, by owner key ("default" is the shared one). Used by the alerts module. */
    fun all(): Map<String, Store> = cache.toMap() + ("default" to default)

    /** Waits for pending writes of every store (used on shutdown). */
    fun flushAll() {
        default.flush()
        cache.values.forEach { it.flush() }
    }

    companion object {
        /** Login off, one store for everybody (the old behaviour, and the tests). */
        fun single(store: Store) = UserStores({ store }, store)
    }
}

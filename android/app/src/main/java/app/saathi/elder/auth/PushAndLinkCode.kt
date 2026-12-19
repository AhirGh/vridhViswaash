package app.saathi.elder.auth

/**
 * Abstraction for FCM device push tokens (Phase 2 D7 emergency alerts).
 *
 * At merge time—once `google-services.json` and `firebase-messaging` are added to
 * `android/app/build.gradle.kts`—provide an implementation calling
 * `FirebaseMessaging.getInstance().token` without changing any UI screens.
 */
interface PushTokenProvider {
    suspend fun currentToken(): Result<String>
}

class NoOpPushTokenProvider : PushTokenProvider {
    override suspend fun currentToken(): Result<String> =
        Result.failure(IllegalStateException("Firebase Messaging is not configured yet."))
}

/**
 * Pure 6-digit family pairing code generator & validator (features F3 / H19).
 */
object FamilyLinkCode {
    fun normalize(raw: String): String = raw.filter { it.isDigit() }.take(6)

    fun isValid(raw: String): Boolean {
        val digits = raw.trim().filter { !it.isWhitespace() && it != '-' }
        return digits.length == 6 && digits.all { it.isDigit() }
    }

    fun formatSpaced(code: String): String {
        val digits = normalize(code)
        return if (digits.length == 6) "${digits.substring(0, 3)} ${digits.substring(3, 6)}" else digits
    }

    fun generate(seedMillis: Long = System.currentTimeMillis()): String {
        val n = ((seedMillis xor (seedMillis ushr 16)) % 900_000L + 900_000L) % 900_000L + 100_000L
        return n.toString()
    }
}

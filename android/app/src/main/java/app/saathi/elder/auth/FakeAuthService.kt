package app.saathi.elder.auth

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pure phone & OTP normalization + validation helpers used by both [FakeAuthService]
 * and future [FirebaseAuthService] wiring.
 */
object PhoneAuthValidator {
    fun normalizeIndianPhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.length == 10 -> "+91$digits"
            digits.length == 12 && digits.startsWith("91") -> "+$digits"
            raw.trim().startsWith("+") && digits.length in 10..15 -> "+$digits"
            else -> raw.trim()
        }
    }

    fun isValidPhone(raw: String): Boolean {
        val normalized = normalizeIndianPhone(raw)
        val digits = normalized.removePrefix("+")
        return normalized.startsWith("+") && digits.length in 10..15 && digits.all { it.isDigit() }
    }

    fun isValidOtp(raw: String): Boolean {
        val trimmed = raw.trim()
        return trimmed.length == 6 && trimmed.all { it.isDigit() }
    }
}

/**
 * Testable, offline-capable [AuthService] implementation for Compose Previews, unit tests,
 * and local hackathon demos before `google-services.json` is added.
 */
class FakeAuthService(
    private val store: KeyValueStore? = null,
    private val expectedOtp: String = DEMO_OTP,
    initialUser: AccountUser? = null,
) : AuthService {

    private val _authState = MutableStateFlow<AuthState>(
        (initialUser ?: loadSavedUser())?.let { AuthState.SignedIn(it) } ?: AuthState.SignedOut,
    )
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private var activeRole: UserRole = UserRole.ELDER
    private var lastRequestedPhone: String? = null

    override val currentUser: AccountUser?
        get() = (_authState.value as? AuthState.SignedIn)?.user

    fun setPendingRole(role: UserRole) {
        activeRole = role
    }

    /** Simulates requesting an SMS OTP; validates the phone number first. */
    fun requestOtp(phone: String): Result<String> {
        val normalized = PhoneAuthValidator.normalizeIndianPhone(phone)
        if (!PhoneAuthValidator.isValidPhone(normalized)) {
            val msg = "Please enter a valid 10-digit mobile number."
            _authState.value = AuthState.Error(msg)
            return Result.failure(IllegalArgumentException(msg))
        }
        lastRequestedPhone = normalized
        if (_authState.value is AuthState.Error) _authState.value = AuthState.SignedOut
        return Result.success(normalized)
    }

    override suspend fun signInWithOtp(phone: String, code: String): Result<AccountUser> {
        _authState.value = AuthState.SigningIn
        val normalized = PhoneAuthValidator.normalizeIndianPhone(phone)
        if (!PhoneAuthValidator.isValidPhone(normalized)) {
            val msg = "Invalid phone number."
            _authState.value = AuthState.Error(msg)
            return Result.failure(IllegalArgumentException(msg))
        }
        val cleanCode = code.trim()
        if (!PhoneAuthValidator.isValidOtp(cleanCode) || cleanCode != expectedOtp) {
            val msg = "Incorrect 6-digit code. Try $expectedOtp for demo mode."
            _authState.value = AuthState.Error(msg)
            return Result.failure(IllegalArgumentException(msg))
        }
        val user = AccountUser(
            uid = "fake_${normalized.filter { it.isDigit() }.takeLast(6)}",
            displayName = if (activeRole == UserRole.ELDER) "Kamala Roy" else "Arjun Roy",
            phoneOrEmail = normalized,
            role = activeRole.wireValue,
        )
        saveUser(user)
        _authState.value = AuthState.SignedIn(user)
        return Result.success(user)
    }

    override suspend fun signInWithGoogle(idToken: String): Result<AccountUser> {
        _authState.value = AuthState.SigningIn
        if (idToken.isBlank()) {
            val msg = "Google sign-in token was empty."
            _authState.value = AuthState.Error(msg)
            return Result.failure(IllegalArgumentException(msg))
        }
        val user = AccountUser(
            uid = "fake_google_${idToken.hashCode().toUInt()}",
            displayName = if (activeRole == UserRole.ELDER) "Kamala Roy" else "Arjun Roy",
            phoneOrEmail = "family.arjun@example.com",
            role = activeRole.wireValue,
        )
        saveUser(user)
        _authState.value = AuthState.SignedIn(user)
        return Result.success(user)
    }

    override suspend fun signOut() {
        store?.remove(KEY_UID)
        store?.remove(KEY_NAME)
        store?.remove(KEY_CONTACT)
        store?.remove(KEY_ROLE)
        lastRequestedPhone = null
        _authState.value = AuthState.SignedOut
    }

    private fun saveUser(user: AccountUser) {
        store?.putString(KEY_UID, user.uid)
        store?.putString(KEY_NAME, user.displayName)
        store?.putString(KEY_CONTACT, user.phoneOrEmail)
        store?.putString(KEY_ROLE, user.role)
    }

    private fun loadSavedUser(): AccountUser? {
        val uid = store?.getString(KEY_UID, null) ?: return null
        val name = store.getString(KEY_NAME, null) ?: return null
        val contact = store.getString(KEY_CONTACT, null) ?: return null
        val role = store.getString(KEY_ROLE, UserRole.ELDER.wireValue) ?: UserRole.ELDER.wireValue
        return AccountUser(uid, name, contact, role)
    }

    companion object {
        const val DEMO_OTP = "123456"
        private const val KEY_UID = "auth_uid"
        private const val KEY_NAME = "auth_name"
        private const val KEY_CONTACT = "auth_contact"
        private const val KEY_ROLE = "auth_role"
    }
}

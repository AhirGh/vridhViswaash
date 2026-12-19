package app.saathi.elder.auth

import androidx.compose.runtime.Composable

/**
 * Frozen integration contract between the isolated Auth/Pages coworker modules
 * and the core team's [app.saathi.elder.ui.AppViewModel] / MainActivity.
 */
data class AccountUser(
    val uid: String,
    val displayName: String,
    val phoneOrEmail: String,
    /** "elder" or "family" */
    val role: String,
)

data class PrivacyPreferences(
    val consentAccepted: Boolean = false,
    val familyAssistedConsent: Boolean = false,
    val shareMedicinesWithFamily: Boolean = true,
    val shareAppointmentsWithFamily: Boolean = true,
    val shareCheckinMoodWithFamily: Boolean = true,
    val shareLocationOnSos: Boolean = true,
)

enum class UserRole(val wireValue: String) {
    ELDER("elder"),
    FAMILY("family"),
}

sealed class AuthState {
    data object SignedOut : AuthState()
    data object SigningIn : AuthState()
    data class SignedIn(val user: AccountUser) : AuthState()
    data class Error(val message: String) : AuthState()
}

interface AuthService {
    val currentUser: AccountUser?
    suspend fun signInWithOtp(phone: String, code: String): Result<AccountUser>
    suspend fun signInWithGoogle(idToken: String): Result<AccountUser>
    suspend fun signOut()
}

/** Read-only contact snapshot displayed in AppSettingsScreen and MedicalIdScreen. */
data class CareCircleSummary(
    val name: String,
    val relation: String,
    val phone: String,
    val telegramLinked: Boolean = false,
)

data class SettingsCallbacks(
    val serverUrl: String,
    val onSaveServerUrl: (String) -> Unit,
    val onTestConnection: suspend () -> String,
    val onRearmAlarms: () -> String,
    val elderName: String = "Kamala Roy",
    val elderLocation: String = "Salt Lake, Kolkata",
    val careCircle: List<CareCircleSummary> = emptyList(),
    /** Slot where the core team plugs in VoiceMode + last-5 latency rows. */
    val voiceModeContent: @Composable () -> Unit = {},
)

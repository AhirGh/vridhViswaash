package app.saathi.elder.ui

import android.app.Activity
import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.saathi.elder.alarms.Alarms
import app.saathi.elder.auth.Auth
import app.saathi.elder.data.AddContactRequest
import app.saathi.elder.data.AppState
import app.saathi.elder.data.Contact
import app.saathi.elder.data.Elder
import app.saathi.elder.data.Lang
import app.saathi.elder.data.SaathiApi
import app.saathi.elder.data.SaathiJson
import app.saathi.elder.data.ScanReply
import app.saathi.elder.data.ServerSettings
import app.saathi.elder.data.UnauthorizedException
import app.saathi.elder.data.UpdateProfileRequest
import app.saathi.elder.data.UpdateSettingsRequest
import app.saathi.elder.data.UserSettingsDto
import app.saathi.elder.data.nextDose
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Serializable
data class OnboardingSubmission(
    val name: String,
    val age: Int,
    val phone: String,
    val area: String,
    val city: String,
    val lang: Lang,
    val speakSlower: Boolean,
    val bloodGroup: String,
    val conditions: String,
    val allergies: String,
    val emergencyNotes: String,
    val emergencyContactName: String,
    val emergencyContactRelation: String,
    val emergencyContactPhone: String,
    val shareMedicinesWithFamily: Boolean,
    val shareAppointmentsWithFamily: Boolean,
    val shareCheckinMoodWithFamily: Boolean,
    val shareLocationOnSos: Boolean,
    val consentAccepted: Boolean,
)

/**
 * Pure routing helpers for Launch -> Loading -> Onboarding / Direct Home decision.
 * Tested independently from Android framework dependencies.
 */
object OnboardingFlowLogic {
    fun isReturningUser(
        firebaseAvailable: Boolean,
        firebaseSignedIn: Boolean,
        registeredLocally: Boolean,
        onboardingDone: Boolean,
        serverOnboarded: Boolean,
    ): Boolean = if (firebaseAvailable) {
        firebaseSignedIn && (onboardingDone || serverOnboarded)
    } else {
        registeredLocally && onboardingDone
    }

    fun initialStage(): AppViewModel.Stage = AppViewModel.Stage.LOADING
}

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val settings = ServerSettings(app)
    val api = SaathiApi(settings) { Auth.idToken(app) }

    var state by mutableStateOf<AppState?>(null); private set
    var serverError by mutableStateOf(false); private set
    var lang by mutableStateOf(Lang.from(settings.langCode)); private set
    var screen by mutableStateOf(Screen.HOME)
    var previousScreen by mutableStateOf(Screen.HOME); private set
    /** Set by the home screen to start the talk screen with a request already asked. */
    var autoAsk by mutableStateOf<String?>(null)
    /** Set by ScanScreen when the user chooses to edit scanned items in the full Prescription Form. */
    var pendingScanForForm by mutableStateOf<ScanReply?>(null)

    enum class Screen {
        HOME,
        MEDICINES,
        PEOPLE,
        SETTINGS,
        TALK,
        LIVE,
        SCAN,
        PRESCRIPTION_FORM,
        HEALTH_METRICS,
        PROFILE,
    }

    /**
     * Launch lifecycle:
     * - LOADING: brand splash screen (Logo + Hero placeholder + Continue button at bottom)
     * - ONBOARDING: login / restore or new user registration + setup wizard
     * - APP: main elder screens behind persistent top nav bar & user profile hub
     */
    enum class Stage { LOADING, ONBOARDING, APP }

    var stage by mutableStateOf(OnboardingFlowLogic.initialStage())
        private set
    var signingIn by mutableStateOf(false); private set
    var onboardingBusy by mutableStateOf(false); private set
    var loginError by mutableStateOf<String?>(null); private set
    var accountEmail by mutableStateOf(Auth.email(app)); private set
    var accountName by mutableStateOf(Auth.name(app) ?: settings.localProfileName); private set

    /** True once this phone's language choice has been compared with the account's saved one (once per sign-in). */
    private var languageChecked = false

    init {
        // Hydrate cached offline snapshot immediately so returning users restore fast.
        settings.cachedStateJson?.let { raw ->
            runCatching { SaathiJson.decodeFromString<AppState>(raw) }.getOrNull()?.let { cached ->
                state = cached
                if (cached.elder.onboardingCompleted && (Auth.signedIn(app) || settings.registeredLocally)) {
                    settings.onboardingDone = true
                }
                if (settings.langCode == null) {
                    val restored = Lang.from(cached.settings.language.ifBlank { cached.elder.language })
                    lang = restored
                    settings.langCode = restored.code
                }
                runCatching { Alarms.schedule(getApplication(), cached.medicinesToday) }
            }
        }
        viewModelScope.launch {
            while (true) {
                if (stage == Stage.APP || isReturningUser()) {
                    refresh(silentAuthRedirect = stage != Stage.APP)
                }
                delay(15_000)
            }
        }
    }

    fun isReturningUser(): Boolean {
        val app = getApplication<Application>()
        return OnboardingFlowLogic.isReturningUser(
            firebaseAvailable = Auth.available(app),
            firebaseSignedIn = Auth.signedIn(app),
            registeredLocally = settings.registeredLocally,
            onboardingDone = settings.onboardingDone,
            serverOnboarded = state?.elder?.onboardingCompleted == true,
        )
    }

    fun navigateTo(target: Screen) {
        if (target != Screen.PROFILE) {
            previousScreen = screen
        }
        screen = target
    }

    fun toggleProfile() {
        if (screen == Screen.PROFILE) {
            screen = if (previousScreen == Screen.PROFILE) Screen.HOME else previousScreen
        } else {
            previousScreen = screen
            screen = Screen.PROFILE
        }
    }

    fun continueFromLoading() {
        loginError = null
        if (isReturningUser()) {
            screen = Screen.HOME
            stage = Stage.APP
            refresh()
        } else {
            stage = Stage.ONBOARDING
        }
    }

    fun backToLoading() {
        loginError = null
        stage = Stage.LOADING
    }

    private suspend fun syncOnboardingToServer(data: OnboardingSubmission): Result<Elder> {
        val profileReq = UpdateProfileRequest(
            name = data.name.trim(),
            age = data.age,
            language = data.lang.code,
            area = data.area.trim(),
            city = data.city.trim(),
            phone = data.phone.trim(),
            bloodGroup = data.bloodGroup.trim(),
            conditions = data.conditions.trim(),
            allergies = data.allergies.trim(),
            emergencyNotes = data.emergencyNotes.trim(),
            onboardingCompleted = true,
        )
        val settingsReq = UpdateSettingsRequest(
            language = data.lang.code,
            speakSlower = data.speakSlower,
            shareMedicinesWithFamily = data.shareMedicinesWithFamily,
            shareAppointmentsWithFamily = data.shareAppointmentsWithFamily,
            shareCheckinMoodWithFamily = data.shareCheckinMoodWithFamily,
            shareLocationOnSos = data.shareLocationOnSos,
            consentAccepted = data.consentAccepted,
        )
        return runCatching {
            val elder = api.saveProfile(profileReq)
            api.saveSettings(settingsReq)
            if (data.emergencyContactName.isNotBlank() && data.emergencyContactPhone.isNotBlank()) {
                val existing = runCatching { api.state() }.getOrNull()?.contacts.orEmpty()
                val cleanPhone = data.emergencyContactPhone.trim()
                if (existing.none { it.phone == cleanPhone }) {
                    api.addContact(
                        AddContactRequest(
                            name = data.emergencyContactName.trim(),
                            relation = data.emergencyContactRelation.trim().ifEmpty { "family" },
                            phone = cleanPhone,
                        ),
                    )
                }
            }
            elder
        }
    }

    fun refresh(silentAuthRedirect: Boolean = false) {
        if (stage != Stage.APP && !silentAuthRedirect) return
        viewModelScope.launch {
            settings.pendingOnboardingJson?.let { raw ->
                runCatching { SaathiJson.decodeFromString<OnboardingSubmission>(raw) }.getOrNull()?.let { pending ->
                    if (syncOnboardingToServer(pending).isSuccess) {
                        settings.pendingOnboardingJson = null
                    }
                }
            }
            runCatching { api.state() }
                .onSuccess {
                    state = it
                    serverError = false
                    if (it.elder.name.isNotBlank() && Auth.name(getApplication()) == null) {
                        accountName = it.elder.name
                        settings.localProfileName = it.elder.name
                    }
                    if (it.elder.onboardingCompleted && (Auth.signedIn(getApplication()) || settings.registeredLocally)) {
                        settings.onboardingDone = true
                    }
                    runCatching { settings.cachedStateJson = SaathiJson.encodeToString(it) }
                    if (!languageChecked) {
                        languageChecked = true
                        if (settings.langCode == null) {
                            val serverLang = Lang.from(it.settings.language.ifBlank { it.elder.language })
                            lang = serverLang
                            settings.langCode = serverLang.code
                        } else if (it.elder.language != lang.code && stage == Stage.APP) saveLanguage(lang)
                    }
                    runCatching { Alarms.schedule(getApplication(), it.medicinesToday) }
                }
                .onFailure {
                    if (it is UnauthorizedException) {
                        if (!silentAuthRedirect) {
                            loginError = null
                            stage = Stage.ONBOARDING
                        }
                    } else {
                        serverError = true
                    }
                }
        }
    }

    fun signInWithGoogle(activity: Activity, onNeedsOnboarding: () -> Unit = {}) {
        if (signingIn) return
        signingIn = true
        loginError = null
        viewModelScope.launch {
            Auth.signInWithGoogle(activity)
                .onSuccess {
                    accountEmail = Auth.email(getApplication())
                    accountName = Auth.name(getApplication())
                    settings.registeredLocally = true
                    runCatching { api.state() }
                        .onSuccess { st ->
                            state = st
                            serverError = false
                            if (st.elder.onboardingCompleted) {
                                settings.onboardingDone = true
                                screen = Screen.HOME
                                languageChecked = false
                                stage = Stage.APP
                            } else {
                                onNeedsOnboarding()
                            }
                        }
                        .onFailure {
                            if (settings.onboardingDone) {
                                screen = Screen.HOME
                                stage = Stage.APP
                            } else {
                                onNeedsOnboarding()
                            }
                        }
                }
                .onFailure { loginError = it.message ?: "Sign-in failed. Try again." }
            signingIn = false
        }
    }

    /** Existing-user restore flow when Firebase is not bundled on local/LAN builds. */
    fun restoreExistingAccount(onResult: (Result<Boolean>) -> Unit) {
        if (signingIn) return
        signingIn = true
        loginError = null
        viewModelScope.launch {
            val res = runCatching { api.state() }
            res.onSuccess { st ->
                state = st
                serverError = false
                settings.registeredLocally = true
                settings.localProfileName = st.elder.name.ifBlank { settings.localProfileName }
                accountName = st.elder.name
                runCatching { settings.cachedStateJson = SaathiJson.encodeToString(st) }
                val restoredLang = Lang.from(st.settings.language.ifBlank { st.elder.language })
                lang = restoredLang
                settings.langCode = restoredLang.code
                settings.onboardingDone = true
                screen = Screen.HOME
                stage = Stage.APP
                runCatching { Alarms.schedule(getApplication(), st.medicinesToday) }
                onResult(Result.success(st.elder.onboardingCompleted))
            }.onFailure { err ->
                loginError = "Could not connect to server at ${settings.baseUrl}. Check server setup or register as a new user."
                onResult(Result.failure(err))
            }
            signingIn = false
        }
    }

    fun submitOnboarding(
        data: OnboardingSubmission,
        allowOfflineFallback: Boolean = false,
        onError: (String) -> Unit,
    ) {
        if (onboardingBusy) return
        onboardingBusy = true
        loginError = null
        viewModelScope.launch {
            val syncResult = syncOnboardingToServer(data)

            if (syncResult.isSuccess || allowOfflineFallback) {
                if (syncResult.isSuccess) {
                    settings.pendingOnboardingJson = null
                } else {
                    settings.pendingOnboardingJson = runCatching { SaathiJson.encodeToString(data) }.getOrNull()
                }
                settings.langCode = data.lang.code
                lang = data.lang
                settings.registeredLocally = true
                settings.onboardingDone = true
                settings.localProfileName = data.name.trim()
                accountName = data.name.trim()
                val baseElder = Elder(
                    name = data.name.trim(),
                    age = data.age,
                    language = data.lang.code,
                    area = data.area.trim(),
                    city = data.city.trim(),
                    phone = data.phone.trim(),
                    bloodGroup = data.bloodGroup.trim(),
                    conditions = data.conditions.trim(),
                    allergies = data.allergies.trim(),
                    emergencyNotes = data.emergencyNotes.trim(),
                    onboardingCompleted = true,
                )
                val baseSettings = UserSettingsDto(
                    language = data.lang.code,
                    speakSlower = data.speakSlower,
                    shareMedicinesWithFamily = data.shareMedicinesWithFamily,
                    shareAppointmentsWithFamily = data.shareAppointmentsWithFamily,
                    shareCheckinMoodWithFamily = data.shareCheckinMoodWithFamily,
                    shareLocationOnSos = data.shareLocationOnSos,
                    consentAccepted = data.consentAccepted,
                )
                val existingContacts = state?.contacts.orEmpty()
                val offlineContacts = if (data.emergencyContactName.isNotBlank() && data.emergencyContactPhone.isNotBlank() &&
                    existingContacts.none { it.phone == data.emergencyContactPhone.trim() }
                ) {
                    existingContacts + Contact(
                        id = "c_local_1",
                        name = data.emergencyContactName.trim(),
                        relation = data.emergencyContactRelation.trim().ifEmpty { "family" },
                        phone = data.emergencyContactPhone.trim(),
                        role = "family",
                        notifyOrder = existingContacts.size + 1,
                    )
                } else {
                    existingContacts
                }
                state = (state ?: AppState(elder = baseElder, settings = baseSettings)).copy(
                    elder = baseElder,
                    settings = baseSettings,
                    contacts = offlineContacts,
                )
                runCatching { settings.cachedStateJson = SaathiJson.encodeToString(state!!) }
                screen = Screen.HOME
                stage = Stage.APP
                refresh()
            } else {
                onError("Could not reach server (${settings.baseUrl}). Check Server setup or continue offline.")
            }
            onboardingBusy = false
        }
    }

    fun updateProfile(req: UpdateProfileRequest, onDone: (Result<Elder>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching { api.saveProfile(req) }
            res.onSuccess { updatedElder ->
                settings.localProfileName = updatedElder.name
                accountName = updatedElder.name
                state = state?.copy(elder = updatedElder)
                runCatching { state?.let { settings.cachedStateJson = SaathiJson.encodeToString(it) } }
                refresh()
            }
            onDone(res)
        }
    }

    fun updatePrivacySettings(req: UpdateSettingsRequest, onDone: (Result<UserSettingsDto>) -> Unit = {}) {
        viewModelScope.launch {
            val res = runCatching { api.saveSettings(req) }
            res.onSuccess { updated ->
                state = state?.copy(settings = updated)
                runCatching { state?.let { settings.cachedStateJson = SaathiJson.encodeToString(it) } }
                refresh()
            }
            onDone(res)
        }
    }

    fun signOut() {
        Auth.signOut(getApplication())
        accountEmail = null
        accountName = null
        state = null
        settings.clearSession()
        previousScreen = Screen.HOME
        screen = Screen.HOME
        languageChecked = false
        stage = Stage.LOADING
    }

    fun updateSpeakSlower(slower: Boolean) {
        if (stage == Stage.APP) {
            viewModelScope.launch {
                runCatching { api.saveSettings(UpdateSettingsRequest(speakSlower = slower)) }
                refresh()
            }
        }
    }

    fun chooseLang(l: Lang) {
        settings.langCode = l.code
        lang = l
        if (stage == Stage.APP) saveLanguage(l)
    }

    private fun saveLanguage(l: Lang) {
        viewModelScope.launch {
            runCatching { api.saveSettings(UpdateSettingsRequest(language = l.code)) }
            refresh()
        }
    }

    fun markDose(taken: Boolean) {
        val next = state?.nextDose() ?: return
        viewModelScope.launch {
            next.items.forEach { (m, d) -> runCatching { if (taken) api.taken(m.id, d.time) else api.later(m.id, d.time) } }
            refresh()
        }
    }

    fun markSlotTaken(time: String) {
        val meds = state?.medicinesToday.orEmpty().filter { m -> m.doses.any { it.time == time && it.status != "taken" } }
        if (meds.isEmpty()) return
        viewModelScope.launch {
            meds.forEach { m -> runCatching { api.taken(m.id, time) } }
            refresh()
        }
    }

    fun updateMedicineStock(medicineId: String, pills: Int, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching { api.updateStock(medicineId, pills) }
            if (res.isSuccess) refresh()
            onDone(res)
        }
    }

    fun orderMedicineRefill(medicineId: String, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching { api.orderMedicine(medicineId) }
            if (res.isSuccess) refresh()
            onDone(res)
        }
    }

    fun markOrderReceived(orderId: String, medicineId: String? = null, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching { api.markOrderReceived(orderId, medicineId) }
            if (res.isSuccess) refresh()
            onDone(res)
        }
    }

    fun addPerson(name: String, relation: String, phone: String, onDone: (Result<Unit>) -> Unit) {
        viewModelScope.launch {
            val res = runCatching { api.addContact(AddContactRequest(name.trim(), relation.trim(), phone.trim())) }.map { }
            if (res.isSuccess) refresh()
            onDone(res)
        }
    }

    fun verifyFamilyPin(pin: String): Boolean = pin == settings.familyPin
}

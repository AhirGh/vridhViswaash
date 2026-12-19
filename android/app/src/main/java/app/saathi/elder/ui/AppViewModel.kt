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
import app.saathi.elder.data.Lang
import app.saathi.elder.data.SaathiApi
import app.saathi.elder.data.SaathiJson
import app.saathi.elder.data.ScanReply
import app.saathi.elder.data.UnauthorizedException
import app.saathi.elder.data.UpdateSettingsRequest
import app.saathi.elder.data.nextDose
import app.saathi.elder.data.ServerSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.encodeToString

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val settings = ServerSettings(app)
    val api = SaathiApi(settings) { Auth.idToken(app) }

    var state by mutableStateOf<AppState?>(null); private set
    var serverError by mutableStateOf(false); private set
    var lang by mutableStateOf(Lang.from(settings.langCode)); private set
    var screen by mutableStateOf(Screen.HOME)
    /** Set by the home screen to start the talk screen with a request already asked. */
    var autoAsk by mutableStateOf<String?>(null)
    /** Set by ScanScreen when the user chooses to edit scanned items in the full Prescription Form. */
    var pendingScanForForm by mutableStateOf<ScanReply?>(null)

    enum class Screen { HOME, MEDICINES, PEOPLE, SETTINGS, TALK, LIVE, SCAN, PRESCRIPTION_FORM, HEALTH_METRICS }

    /**
     * Where the person is in the journey. Signed-in people go straight to the dashboard.
     * A build without Firebase (no google-services.json) also goes straight in, so the app can still be tried.
     */
    enum class Stage { WELCOME, LOGIN, APP }

    var stage by mutableStateOf(if (Auth.signedIn(app) || !Auth.available(app)) Stage.APP else Stage.WELCOME)
        private set
    var signingIn by mutableStateOf(false); private set
    var loginError by mutableStateOf<String?>(null); private set
    var accountEmail by mutableStateOf(Auth.email(app)); private set
    var accountName by mutableStateOf(Auth.name(app)); private set

    /** True once this phone's language choice has been compared with the account's saved one (once per sign-in). */
    private var languageChecked = false

    init {
        // Hydrate cached offline snapshot if signed in (reinstall clears prefs, then refresh() restores from cloud).
        if (stage == Stage.APP) {
            settings.cachedStateJson?.let { raw ->
                runCatching { SaathiJson.decodeFromString<AppState>(raw) }.getOrNull()?.let { cached ->
                    state = cached
                    if (settings.langCode == null) {
                        val restored = Lang.from(cached.settings.language.ifBlank { cached.elder.language })
                        lang = restored
                        settings.langCode = restored.code
                    }
                    runCatching { Alarms.schedule(getApplication(), cached.medicinesToday) }
                }
            }
        }
        viewModelScope.launch {
            while (true) {
                refresh()
                delay(15_000)
            }
        }
    }

    fun refresh() {
        if (stage != Stage.APP) return
        viewModelScope.launch {
            runCatching { api.state() }
                .onSuccess {
                    state = it
                    serverError = false
                    runCatching { settings.cachedStateJson = SaathiJson.encodeToString(it) }
                    // The account remembers her language. A phone with no choice of its own takes the account's
                    // (also after a reinstall); a phone where she chose one saves it to the account. Once per sign-in.
                    if (!languageChecked) {
                        languageChecked = true
                        if (settings.langCode == null) {
                            val serverLang = Lang.from(it.settings.language.ifBlank { it.elder.language })
                            lang = serverLang
                            settings.langCode = serverLang.code
                        } else if (it.elder.language != lang.code) saveLanguage(lang)
                    }
                    runCatching { Alarms.schedule(getApplication(), it.medicinesToday) }
                }
                .onFailure {
                    if (it is UnauthorizedException) {
                        // The server wants a login this phone does not have (or did not accept).
                        loginError = null
                        stage = Stage.LOGIN
                    } else {
                        serverError = true
                    }
                }
        }
    }

    fun continueToLogin() { loginError = null; stage = Stage.LOGIN }

    fun backToWelcome() { loginError = null; stage = Stage.WELCOME }

    fun signIn(activity: Activity) {
        if (signingIn) return
        signingIn = true
        loginError = null
        viewModelScope.launch {
            Auth.signInWithGoogle(activity)
                .onSuccess {
                    accountEmail = Auth.email(getApplication())
                    accountName = Auth.name(getApplication())
                    state = null
                    screen = Screen.HOME
                    languageChecked = false
                    stage = Stage.APP
                    refresh()
                }
                .onFailure { loginError = it.message ?: "Sign-in failed. Try again." }
            signingIn = false
        }
    }

    fun signOut() {
        Auth.signOut(getApplication())
        accountEmail = null
        accountName = null
        state = null
        settings.cachedStateJson = null
        settings.langCode = null
        screen = Screen.HOME
        languageChecked = false
        stage = if (Auth.available(getApplication())) Stage.WELCOME else Stage.APP
    }

    fun updateSpeakSlower(slower: Boolean) {
        if (stage == Stage.APP) {
            viewModelScope.launch {
                runCatching { api.saveSettings(UpdateSettingsRequest(speakSlower = slower)) }
            }
        }
    }

    fun chooseLang(l: Lang) {
        settings.langCode = l.code
        lang = l
        if (stage == Stage.APP) saveLanguage(l) // before sign-in it is saved on the first state load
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

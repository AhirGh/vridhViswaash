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
import app.saathi.elder.data.AppState
import app.saathi.elder.data.Lang
import app.saathi.elder.data.SaathiApi
import app.saathi.elder.data.UnauthorizedException
import app.saathi.elder.data.nextDose
import app.saathi.elder.data.ServerSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val settings = ServerSettings(app)
    val api = SaathiApi(settings) { Auth.idToken(app) }

    var state by mutableStateOf<AppState?>(null); private set
    var serverError by mutableStateOf(false); private set
    var lang by mutableStateOf(Lang.from(settings.langCode)); private set
    var screen by mutableStateOf(Screen.HOME)
    /** Set by the home screen to start the talk screen with a request already asked. */
    var autoAsk by mutableStateOf<String?>(null)

    /** True when the server answered "sign in required" (HTTP 401). The sign-in screen shows. */
    var needsLogin by mutableStateOf(false); private set
    var signingIn by mutableStateOf(false); private set
    var loginError by mutableStateOf<String?>(null); private set
    var accountEmail by mutableStateOf(Auth.email(app)); private set

    enum class Screen { HOME, TALK, SETTINGS, LIVE, SCAN }

    init {
        viewModelScope.launch {
            while (true) {
                refresh()
                delay(15_000)
            }
        }
    }

    fun refresh() {
        if (needsLogin) return
        viewModelScope.launch {
            runCatching { api.state() }
                .onSuccess {
                    state = it
                    serverError = false
                    if (settings.langCode == null) lang = Lang.from(it.elder.language)
                    runCatching { Alarms.schedule(getApplication(), it.medicinesToday) }
                }
                .onFailure {
                    if (it is UnauthorizedException) needsLogin = true else serverError = true
                }
        }
    }

    fun signIn(activity: Activity) {
        if (signingIn) return
        signingIn = true
        loginError = null
        viewModelScope.launch {
            Auth.signInWithGoogle(activity)
                .onSuccess {
                    accountEmail = Auth.email(getApplication())
                    needsLogin = false
                    refresh()
                }
                .onFailure { loginError = it.message ?: "Sign-in failed. Try again." }
            signingIn = false
        }
    }

    fun signOut() {
        Auth.signOut(getApplication())
        accountEmail = null
        state = null
        refresh()
    }

    fun chooseLang(l: Lang) {
        settings.langCode = l.code
        lang = l
    }

    fun markDose(taken: Boolean) {
        val next = state?.nextDose() ?: return
        viewModelScope.launch {
            next.items.forEach { (m, d) -> runCatching { if (taken) api.taken(m.id, d.time) else api.later(m.id, d.time) } }
            refresh()
        }
    }
}

package app.saathi.elder.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.saathi.elder.alarms.Alarms
import app.saathi.elder.data.AppState
import app.saathi.elder.data.Lang
import app.saathi.elder.data.SaathiApi
import app.saathi.elder.data.nextDose
import app.saathi.elder.data.ServerSettings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val settings = ServerSettings(app)
    val api = SaathiApi(settings)

    var state by mutableStateOf<AppState?>(null); private set
    var serverError by mutableStateOf(false); private set
    var lang by mutableStateOf(Lang.from(settings.langCode)); private set
    var screen by mutableStateOf(Screen.HOME)
    /** Set by the home screen to start the talk screen with a request already asked. */
    var autoAsk by mutableStateOf<String?>(null)

    enum class Screen { HOME, TALK, SETTINGS }

    init {
        viewModelScope.launch {
            while (true) {
                refresh()
                delay(15_000)
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            runCatching { api.state() }
                .onSuccess {
                    state = it
                    serverError = false
                    if (settings.langCode == null) lang = Lang.from(it.elder.language)
                    runCatching { Alarms.schedule(getApplication(), it.medicinesToday) }
                }
                .onFailure { serverError = true }
        }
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

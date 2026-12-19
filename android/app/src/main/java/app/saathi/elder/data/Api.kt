package app.saathi.elder.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Where the Saathi server is. The emulator sees the laptop at 10.0.2.2. */
class ServerSettings(context: Context) {
    private val prefs = context.getSharedPreferences("saathi", Context.MODE_PRIVATE)
    var baseUrl: String
        get() = (prefs.getString("server", null) ?: DEFAULT_URL).trimEnd('/')
        set(value) = prefs.edit().putString("server", value.trim()).apply()
    var langCode: String?
        get() = prefs.getString("lang", null)
        set(value) = prefs.edit().putString("lang", value).apply()

    companion object {
        const val DEFAULT_URL = "http://10.0.2.2:8787"
    }
}

class ApiException(message: String) : IOException(message)

/** The server wants a login (HTTP 401): the sign-in screen should show. */
class UnauthorizedException : IOException("sign in required")

/** [tokenProvider] gives the Google/Firebase login token to send, or null when signed out or login is not set up. */
class SaathiApi(
    private val settings: ServerSettings,
    private val tokenProvider: suspend () -> String? = { null },
) {
    private val http = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS) // the assistant can take a few seconds
        .build()
    private val json = "application/json; charset=utf-8".toMediaType()

    private suspend fun call(request: Request): String {
        val token = tokenProvider()
        val signed = if (token == null) request else request.newBuilder().header("Authorization", "Bearer $token").build()
        return withContext(Dispatchers.IO) {
            http.newCall(signed).execute().use { res ->
                val text = res.body?.string().orEmpty()
                if (res.code == 401) throw UnauthorizedException()
                if (!res.isSuccessful) throw ApiException("HTTP ${res.code}: ${text.take(200)}")
                text
            }
        }
    }

    private fun url(path: String) = settings.baseUrl + path
    private fun post(path: String, body: String = "{}") =
        Request.Builder().url(url(path)).post(body.toRequestBody(json)).build()

    suspend fun state(): AppState =
        SaathiJson.decodeFromString(call(Request.Builder().url(url("/api/state")).build()))

    suspend fun talk(text: String, lang: Lang, conversationId: String?): TalkReply =
        SaathiJson.decodeFromString(call(post("/api/talk", SaathiJson.encodeToString(TalkRequest(text, lang.code, conversationId)))))

    /** Sends a photo of a prescription (jpeg as base64). The server reads it and returns the medicines plus a yes/no card. */
    suspend fun scanPrescription(base64: String): ScanReply =
        SaathiJson.decodeFromString(call(post("/api/prescription/scan", SaathiJson.encodeToString(ScanRequest(base64)))))

    /** Saves the language (en, hi or bn) with her account, so it follows her to a new phone. */
    suspend fun setLanguage(code: String) { call(post("/api/settings/language", """{"lang":"$code"}""")) }

    suspend fun confirm(id: String) { call(post("/api/actions/$id/confirm")) }
    suspend fun cancel(id: String) { call(post("/api/actions/$id/cancel")) }
    suspend fun taken(medicineId: String, time: String) { call(post("/api/medicines/$medicineId/taken", SaathiJson.encodeToString(DoseRequest(time)))) }
    suspend fun later(medicineId: String, time: String) { call(post("/api/medicines/$medicineId/later", SaathiJson.encodeToString(DoseRequest(time)))) }
    suspend fun sos(reason: String): SosResponse =
        SaathiJson.decodeFromString(call(post("/api/sos", SaathiJson.encodeToString(SosRequest(reason)))))
}

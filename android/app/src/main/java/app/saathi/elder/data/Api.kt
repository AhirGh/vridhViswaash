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
    var cachedStateJson: String?
        get() = prefs.getString("cached_state", null)
        set(value) = prefs.edit().putString("cached_state", value).apply()
    var familyPin: String
        get() = prefs.getString("family_pin", null) ?: "1234"
        set(value) = prefs.edit().putString("family_pin", value).apply()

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

    /** Saves a manual or reviewed/edited prescription & multi-time medication routine, re-arming reminders on refresh. */
    suspend fun savePrescription(req: SavePrescriptionRequest): SavePrescriptionResponse =
        SaathiJson.decodeFromString(call(post("/api/prescription/save", SaathiJson.encodeToString(req))))

    suspend fun scanHealthReport(base64: String): ReportScanResponse =
        SaathiJson.decodeFromString(call(post("/api/metrics/scan", SaathiJson.encodeToString(ScanRequest(base64)))))

    suspend fun saveHealthMetrics(req: SaveMetricsRequest): SaveMetricsResponse =
        SaathiJson.decodeFromString(call(post("/api/metrics/save", SaathiJson.encodeToString(req))))

    suspend fun saveSettings(req: UpdateSettingsRequest): UserSettingsDto =
        SaathiJson.decodeFromString(call(post("/api/settings", SaathiJson.encodeToString(req))))

    suspend fun confirm(id: String) { call(post("/api/actions/$id/confirm")) }
    suspend fun cancel(id: String) { call(post("/api/actions/$id/cancel")) }
    suspend fun taken(medicineId: String, time: String) { call(post("/api/medicines/$medicineId/taken", SaathiJson.encodeToString(DoseRequest(time)))) }
    suspend fun later(medicineId: String, time: String) { call(post("/api/medicines/$medicineId/later", SaathiJson.encodeToString(DoseRequest(time)))) }
    suspend fun updateStock(medicineId: String, pills: Int) { call(post("/api/medicines/$medicineId/stock", SaathiJson.encodeToString(UpdateStockRequest(pills)))) }
    suspend fun orderMedicine(medicineId: String) { call(post("/api/medicines/$medicineId/order")) }
    suspend fun markOrderReceived(orderId: String, medicineId: String? = null) {
        call(post("/api/orders/$orderId/received", SaathiJson.encodeToString(OrderReceivedRequest(medicineId))))
    }
    suspend fun addContact(req: AddContactRequest): Contact =
        SaathiJson.decodeFromString(call(post("/api/contacts", SaathiJson.encodeToString(req))))
    suspend fun sos(reason: String): SosResponse =
        SaathiJson.decodeFromString(call(post("/api/sos", SaathiJson.encodeToString(SosRequest(reason)))))
}

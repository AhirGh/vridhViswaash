package app.saathi.server.ocr

import app.saathi.server.AuthUserKey
import app.saathi.server.PendingAction
import app.saathi.server.PrescriptionRecord
import app.saathi.server.SaathiJson
import app.saathi.server.UserStores
import app.saathi.server.defaultGeminiClient
import app.saathi.server.obj
import io.ktor.client.HttpClient
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.server.application.Application
import io.ktor.server.application.call
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Prescription scan module, part 2: POST /api/prescription/scan  {"image": "<base64 jpeg>", "mime": "image/jpeg"}.
 * Gemini reads the photo. The answer becomes a record plus a yes/no card ("add these medicines"); the existing
 * /api/actions/{id}/confirm adds them. Separate on purpose: if it is off or fails, nothing else is affected.
 * Settings: GEMINI_OCR_MODEL (default: GEMINI_MODEL, else gemini-3.5-flash-lite).
 */

/** Reads one image and returns the model's JSON text. Replaced by a fake in tests. */
fun interface OcrTransport {
    suspend fun read(model: String, mime: String, base64: String): String
}

class GeminiOcrTransport(private val apiKey: String, private val http: HttpClient = defaultGeminiClient()) : OcrTransport {
    override suspend fun read(model: String, mime: String, base64: String): String {
        val body = obj(
            "contents" to listOf(
                obj("role" to "user", "parts" to listOf(obj("text" to SCAN_PROMPT), obj("inlineData" to obj("mimeType" to mime, "data" to base64)))),
            ),
            "generationConfig" to obj("responseMimeType" to "application/json", "responseSchema" to SCAN_SCHEMA, "maxOutputTokens" to 3000),
        )
        val res = http.post("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent") {
            header("x-goog-api-key", apiKey)
            contentType(ContentType.Application.Json)
            setBody(body.toString())
        }
        val text = res.bodyAsText()
        check(res.status.isSuccess()) { "Gemini HTTP ${res.status.value}" }
        val parts = SaathiJson.parseToJsonElement(text).jsonObject["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
            ?.get("content")?.jsonObject?.get("parts")?.jsonArray
        return parts?.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }?.joinToString("").orEmpty()
    }
}

@Serializable
data class ScanResponse(
    val prescription: PrescriptionRecord,
    val pending: PendingAction,
    val overallConfidence: String = prescription.overallConfidence,
    val overallConfidenceScore: Int = prescription.confidenceScore,
    val cautionNote: String = prescription.cautionNote,
    val requiresConfirmation: Boolean = prescription.requiresConfirmation,
)

private const val MAX_IMAGE_CHARS = 8_000_000 // about 6 MB of picture
private val MIMES = setOf("image/jpeg", "image/png", "image/webp")

fun Application.ocrModule(stores: UserStores, env: Map<String, String>, transport: OcrTransport? = null) {
    val key = (env["GEMINI_API_KEY"] ?: env["GOOGLE_API_KEY"])?.trim()?.takeIf { it.isNotEmpty() }
    val reader = transport ?: key?.let { GeminiOcrTransport(it) }
    val model = env["GEMINI_OCR_MODEL"]?.trim()?.takeIf { it.isNotEmpty() }
        ?: env["GEMINI_MODEL"]?.trim()?.takeIf { it.isNotEmpty() } ?: "gemini-3.5-flash-lite"
    println("[saathi] prescription scan: ${if (reader == null) "off (no Gemini key)" else "on  model=$model"}")

    routing {
        post("/api/prescription/scan") {
            val user = call.attributes.getOrNull(AuthUserKey)
            val store = user?.let { stores.forUser(it.uid) } ?: stores.default
            if (reader == null) return@post call.respond(HttpStatusCode.ServiceUnavailable, obj("error" to "Prescription scan needs a Gemini key on the server."))

            val body = runCatching { SaathiJson.parseToJsonElement(call.receiveText()) as? JsonObject }.getOrNull()
            val image = (body?.get("image") as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull.orEmpty()
            val mime = (body?.get("mime") as? kotlinx.serialization.json.JsonPrimitive)?.contentOrNull ?: "image/jpeg"
            if (image.isBlank() || mime !in MIMES) return@post call.respond(HttpStatusCode.BadRequest, obj("error" to "Send a jpeg, png or webp picture as base64 in \"image\"."))
            if (image.length > MAX_IMAGE_CHARS) return@post call.respond(HttpStatusCode.PayloadTooLarge, obj("error" to "That picture is too large."))

            val raw = try {
                reader.read(model, mime, image)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                println("[saathi][scan] reading failed: ${e.message?.take(120)}")
                return@post call.respond(HttpStatusCode.BadGateway, obj("error" to "Could not read the picture right now. Please try again."))
            }
            val result = parseScan(raw)
            if (result == null || result.medicines.isEmpty()) {
                return@post call.respond(HttpStatusCode.UnprocessableEntity, obj("error" to "I could not find medicines in this picture. Lay the paper flat in good light and try again."))
            }
            val out = recordScan(store, result, store.now().toString(), store.read().elder.language)
            println("[saathi][scan] read ${result.medicines.size} medicines (confidence=${result.overallConfidence}/${result.overallConfidenceScore})")
            call.respond(ScanResponse(out.record, out.pending))
        }

        post("/api/prescription/save") {
            val user = call.attributes.getOrNull(AuthUserKey)
            val store = user?.let { stores.forUser(it.uid) } ?: stores.default
            val raw = call.receiveText()
            val req = runCatching { SaathiJson.decodeFromString<SavePrescriptionRequest>(raw) }.getOrNull()
                ?: return@post call.respond(HttpStatusCode.BadRequest, obj("error" to "Invalid prescription form payload."))
            try {
                val res = saveCustomPrescription(store, req, store.now().toString())
                call.respond(HttpStatusCode.OK, res)
            } catch (e: SavePrescriptionException) {
                call.respond(HttpStatusCode.fromValue(e.statusCode), obj("error" to (e.message ?: "Could not save prescription.")))
            }
        }
    }
}

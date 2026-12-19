package app.saathi.server

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/* Gemini REST shapes (generateContent). Only the fields we use. */

@Serializable
data class GFunctionCall(val name: String? = null, val args: JsonObject? = null, val id: String? = null)

@Serializable
data class GFunctionResponse(val name: String, val response: JsonObject, val id: String? = null)

@Serializable
data class GPart(
    val text: String? = null,
    val functionCall: GFunctionCall? = null,
    val functionResponse: GFunctionResponse? = null,
    val thought: Boolean? = null,
    val thoughtSignature: String? = null,
)

@Serializable
data class GContent(val role: String? = null, val parts: List<GPart> = emptyList())

@Serializable
data class GFunctionDeclaration(val name: String, val description: String, val parameters: JsonObject? = null)

@Serializable
data class GTool(val functionDeclarations: List<GFunctionDeclaration>)

@Serializable
data class GGenerationConfig(val maxOutputTokens: Int)

@Serializable
data class GenerateRequest(
    val contents: List<GContent>,
    val systemInstruction: GContent,
    val tools: List<GTool>,
    val generationConfig: GGenerationConfig,
)

@Serializable
data class GCandidate(val content: GContent? = null, val finishReason: String? = null)

@Serializable
data class GenerateResponse(val candidates: List<GCandidate> = emptyList())

/** Sends one request to Gemini. Replaced by a fake in tests. */
fun interface GeminiTransport {
    suspend fun generate(model: String, request: GenerateRequest): GenerateResponse
}

private val GeminiJson = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = false }

/** A Gemini answer that retrying will not fix (bad key, unknown model, bad request). */
class GeminiHttpException(val code: Int, message: String) : Exception(message)

fun defaultGeminiClient(): HttpClient = HttpClient(CIO) {
    install(HttpTimeout) {
        connectTimeoutMillis = 10_000
        requestTimeoutMillis = 40_000
    }
}

/** Calls Gemini over HTTPS. Tries twice on a dropped connection, a timeout, HTTP 429 or a 5xx. */
class GeminiHttpTransport(
    private val apiKey: String,
    private val http: HttpClient = defaultGeminiClient(),
    private val retryDelayMs: Long = 600,
) : GeminiTransport {

    override suspend fun generate(model: String, request: GenerateRequest): GenerateResponse {
        var last: Exception? = null
        repeat(2) { attempt ->
            try {
                val res = http.post("https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent") {
                    header("x-goog-api-key", apiKey)
                    contentType(ContentType.Application.Json)
                    setBody(GeminiJson.encodeToString(request))
                }
                val body = res.bodyAsText()
                val code = res.status.value
                if (res.status.isSuccess()) return GeminiJson.decodeFromString(body)
                if (code != 429 && code < 500) throw GeminiHttpException(code, "Gemini HTTP $code: ${body.take(300)}")
                last = IllegalStateException("Gemini HTTP $code: ${body.take(300)}")
            } catch (e: GeminiHttpException) {
                throw e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                last = e
            }
            if (attempt == 0) delay(retryDelayMs)
        }
        throw last ?: IllegalStateException("Gemini request failed")
    }
}

/** Standard JSON Schema -> Gemini's schema: uppercase type names, no additionalProperties. */
fun toGeminiSchema(e: JsonElement): JsonElement = when (e) {
    is JsonObject -> JsonObject(
        e.filterKeys { it != "additionalProperties" }.mapValues { (k, v) ->
            when {
                k == "type" && v is JsonPrimitive && v.isString -> JsonPrimitive(v.content.uppercase())
                k == "properties" && v is JsonObject -> JsonObject(v.mapValues { toGeminiSchema(it.value) })
                k == "items" -> toGeminiSchema(v)
                else -> v
            }
        },
    )
    is JsonArray -> JsonArray(e.map { toGeminiSchema(it) })
    else -> e
}

fun geminiDeclarations(): List<GFunctionDeclaration> = TOOL_DEFS.map { t ->
    val props = t.schema["properties"] as? JsonObject
    // Gemini rejects an object schema with no properties, so no-argument tools omit it.
    GFunctionDeclaration(t.name, t.description, if (props == null || props.isEmpty()) null else toGeminiSchema(t.schema) as JsonObject)
}

private const val MAX_ROUNDS = 6

/**
 * One spoken turn through Gemini: her words in, Saathi's reply and phone actions out.
 * Same tools, same safety gate, same fallback as the Claude path.
 */
suspend fun geminiTurn(conv: Conversation, text: String, lang: Lang, store: Store, transport: GeminiTransport, model: String): AgentReply {
    conv.turn += 1
    val ctx = ToolCtx(store, conv.id, conv.turn, lang)
    val historyLength = conv.contents.size
    val actions = mutableListOf<ClientAction>()
    val callMs = mutableListOf<Long>()
    val toolNames = mutableListOf<String>()
    val turnStart = System.nanoTime()
    fun logTurn() = println(
        "[saathi] gemini turn: model_calls=${callMs.size} model_ms=$callMs tools=$toolNames total_ms=${(System.nanoTime() - turnStart) / 1_000_000}",
    )
    conv.contents += GContent("user", listOf(GPart(text = text)))

    try {
        repeat(MAX_ROUNDS) {
            val callStart = System.nanoTime()
            val res = transport.generate(
                model,
                GenerateRequest(
                    contents = conv.contents.toList(),
                    systemInstruction = GContent(parts = listOf(GPart(text = "$SYSTEM_PROMPT\n\n${contextNote(store.now(), lang)}"))),
                    tools = listOf(GTool(geminiDeclarations())),
                    generationConfig = GGenerationConfig(1024),
                ),
            )
            callMs += (System.nanoTime() - callStart) / 1_000_000
            val candidate = res.candidates.firstOrNull()
            if (candidate == null || candidate.finishReason == "SAFETY" || candidate.finishReason == "PROHIBITED_CONTENT") {
                return AgentReply(SAFE_REPLY.getValue(lang), actions, "gemini")
            }
            candidate.content?.let { conv.contents += it }

            val calls = candidate.content?.parts?.mapNotNull { it.functionCall } ?: emptyList()
            if (calls.isNotEmpty()) {
                val parts = calls.map { c ->
                    toolNames += c.name ?: ""
                    val out = runTool(c.name ?: "", c.args ?: JsonObject(emptyMap()), ctx)
                    actions += out.actions
                    GPart(
                        functionResponse = GFunctionResponse(
                            name = c.name ?: "",
                            response = if (out.isError) obj("error" to out.result["error"]) else obj("output" to out.result),
                            id = c.id,
                        ),
                    )
                }
                conv.contents += GContent("user", parts)
                return@repeat
            }

            val spoken = (candidate.content?.parts ?: emptyList()).filter { it.thought != true }.mapNotNull { it.text }.joinToString("").trim()
            logTurn()
            return AgentReply(spoken.ifBlank { SAFE_REPLY.getValue(lang) }, actions, "gemini")
        }
        return AgentReply(SAFE_REPLY.getValue(lang), actions, "gemini")
    } catch (e: Exception) {
        System.err.println("[saathi] Gemini call failed, using offline agent: ${e.message}")
        // Drop this turn's partial history so the next request starts from a valid conversation.
        while (conv.contents.size > historyLength) conv.contents.removeAt(conv.contents.size - 1)
        return offlineTurn(text, lang, ctx)
    }
}

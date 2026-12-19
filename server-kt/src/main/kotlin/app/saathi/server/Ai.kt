package app.saathi.server

import com.anthropic.client.okhttp.AnthropicOkHttpClient

/**
 * The assistant behind /api/talk. [turn] is null when running offline (the keyword assistant answers).
 * It gets the caller's own [Store], so each signed-in user's data stays separate.
 */
class Agent(val provider: String, val turn: (suspend (Store, Conversation, String, Lang) -> AgentReply)?)

/**
 * Picks the AI provider from the environment.
 * Gemini first (GEMINI_API_KEY), then Claude (ANTHROPIC_API_KEY or SAATHI_USE_CLAUDE=1 for a CLI sign-in), else offline.
 * SAATHI_OFFLINE=1 forces offline; SAATHI_PROVIDER=gemini|claude forces one.
 * GEMINI_MODEL overrides the model (default gemini-3.5-flash-lite; confirm the current name in Google AI Studio).
 */
fun createAgent(env: Map<String, String>): Agent {
    if (env["SAATHI_OFFLINE"] == "1") return Agent("offline", null)

    val forced = env["SAATHI_PROVIDER"]?.takeIf { it.isNotBlank() }
    val geminiKey = (env["GEMINI_API_KEY"] ?: env["GOOGLE_API_KEY"])?.takeIf { it.isNotBlank() }
    val claudeKey = env["ANTHROPIC_API_KEY"]?.takeIf { it.isNotBlank() }
    val hasClaude = claudeKey != null || !env["ANTHROPIC_AUTH_TOKEN"].isNullOrBlank() || env["SAATHI_USE_CLAUDE"] == "1"

    if ((forced == null || forced == "gemini") && geminiKey != null) {
        val transport = GeminiHttpTransport(geminiKey)
        val model = env["GEMINI_MODEL"]?.takeIf { it.isNotBlank() } ?: "gemini-3.5-flash-lite"
        return Agent("gemini") { store, conv, text, lang -> geminiTurn(conv, text, lang, store, transport, model) }
    }

    if ((forced == null || forced == "claude") && hasClaude) {
        val client = if (claudeKey != null) AnthropicOkHttpClient.builder().apiKey(claudeKey).build() else AnthropicOkHttpClient.fromEnv()
        val transport = AnthropicSdkTransport(client)
        return Agent("claude") { store, conv, text, lang -> claudeTurn(conv, text, lang, store, transport) }
    }

    return Agent("offline", null)
}

package app.saathi.server

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/* A small, SDK-independent model of a Claude conversation, so the loop can be tested with a fake. */

@Serializable
sealed class ClaudeBlock {
    @Serializable
    @SerialName("text")
    data class Text(val text: String) : ClaudeBlock()

    @Serializable
    @SerialName("tool_use")
    data class ToolUse(val id: String, val name: String, val input: JsonObject) : ClaudeBlock()

    @Serializable
    @SerialName("tool_result")
    data class ToolResult(val toolUseId: String, val content: String, val isError: Boolean) : ClaudeBlock()
}

@Serializable
data class ClaudeMsg(val role: String, val blocks: List<ClaudeBlock>)

data class ClaudeResponse(val stopReason: String, val blocks: List<ClaudeBlock>)

/** Sends one request to Claude. The real one uses the official Java SDK (ClaudeSdk.kt). */
fun interface ClaudeTransport {
    fun send(system: String, messages: List<ClaudeMsg>): ClaudeResponse
}

private const val MAX_ROUNDS = 6

/**
 * One spoken turn through Claude: her words in, Saathi's reply and phone actions out.
 * Increments conv.turn. On any Claude failure the offline agent answers instead.
 */
suspend fun claudeTurn(conv: Conversation, text: String, lang: Lang, store: Store, transport: ClaudeTransport): AgentReply {
    conv.turn += 1
    val ctx = ToolCtx(store, conv.id, conv.turn, lang)
    val historyLength = conv.claude.size
    val actions = mutableListOf<ClientAction>()
    conv.claude += ClaudeMsg("user", listOf(ClaudeBlock.Text(text)))

    try {
        repeat(MAX_ROUNDS) {
            val system = "$SYSTEM_PROMPT\n\n${contextNote(store.now(), lang)}"
            val snapshot = conv.claude.toList()
            val res = withContext(Dispatchers.IO) { transport.send(system, snapshot) }
            conv.claude += ClaudeMsg("assistant", res.blocks)

            if (res.stopReason == "refusal") return AgentReply(SAFE_REPLY.getValue(lang), actions, "claude")

            val toolUses = res.blocks.filterIsInstance<ClaudeBlock.ToolUse>()
            if (res.stopReason == "tool_use" && toolUses.isNotEmpty()) {
                val results = toolUses.map { tu ->
                    val out = runTool(tu.name, tu.input, ctx)
                    actions += out.actions
                    ClaudeBlock.ToolResult(tu.id, SaathiJson.encodeToString(JsonObject.serializer(), out.result), out.isError)
                }
                conv.claude += ClaudeMsg("user", results)
                return@repeat
            }
            if (res.stopReason == "pause_turn") return@repeat

            val spoken = res.blocks.filterIsInstance<ClaudeBlock.Text>().joinToString(" ") { it.text }.trim()
            return AgentReply(spoken.ifBlank { SAFE_REPLY.getValue(lang) }, actions, "claude")
        }
        return AgentReply(SAFE_REPLY.getValue(lang), actions, "claude")
    } catch (e: Exception) {
        System.err.println("[saathi] Claude call failed, using offline agent: ${e.message}")
        // Drop this turn's partial history so the next request starts from a valid conversation.
        while (conv.claude.size > historyLength) conv.claude.removeAt(conv.claude.size - 1)
        return offlineTurn(text, lang, ctx)
    }
}

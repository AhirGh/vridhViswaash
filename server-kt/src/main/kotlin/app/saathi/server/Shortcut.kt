package app.saathi.server

/**
 * Instant answer to a waiting booking or order card.
 * When she gives a clear, short yes or no, it is carried out right here with no AI call (saves 2 to 4 seconds).
 * Returns null when there is no card waiting in this conversation or the reply is not clearly yes or no;
 * the caller then asks the AI as usual.
 */
fun shortcutAnswer(conv: Conversation, text: String, lang: Lang, store: Store): AgentReply? {
    val pending = store.read().pendingActions.firstOrNull { it.status == "awaiting" && it.conversationId == conv.id } ?: return null
    val answer = interpretAnswer(text)
    if (answer == Answer.UNCLEAR) return null

    conv.turn += 1
    val reply = resolvePending(pending, answer, lang, ToolCtx(store, conv.id, conv.turn, lang)).copy(mode = "shortcut")

    // Keep the AI's memory of the conversation complete, so its next turn knows what was decided.
    if (conv.contents.lastOrNull()?.role != "user") {
        conv.contents += GContent("user", listOf(GPart(text = text)))
        conv.contents += GContent("model", listOf(GPart(text = reply.reply)))
    }
    if (conv.claude.lastOrNull()?.role != "user") {
        conv.claude += ClaudeMsg("user", listOf(ClaudeBlock.Text(text)))
        conv.claude += ClaudeMsg("assistant", listOf(ClaudeBlock.Text(reply.reply)))
    }
    return reply
}

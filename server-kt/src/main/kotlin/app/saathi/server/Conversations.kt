package app.saathi.server

class Conversation(var id: String) {
    var turn: Int = 0
    /** History in Gemini's format. */
    val contents: MutableList<GContent> = mutableListOf()
    /** History in Claude's format. */
    val claude: MutableList<ClaudeMsg> = mutableListOf()
}

fun newConversation(): Conversation = Conversation(newId("conv"))

private const val MAX_CONVERSATIONS = 200
/** A long chat starts afresh so requests stay small and fast; the store keeps everything that matters. */
private const val MAX_MESSAGES = 120

private val conversations = LinkedHashMap<String, Conversation>()

/** [owner] is the signed-in user id (or "" with login off), so one user can never reach another's chat by guessing its id. */
@Synchronized
fun getConversation(id: String?, owner: String = ""): Conversation {
    if (id != null) {
        conversations["$owner|$id"]?.let {
            if (it.claude.size > MAX_MESSAGES) it.claude.clear()
            if (it.contents.size > MAX_MESSAGES) it.contents.clear()
            return it
        }
    }
    val conv = newConversation()
    if (id != null) conv.id = id
    conversations["$owner|${conv.id}"] = conv
    if (conversations.size > MAX_CONVERSATIONS) conversations.remove(conversations.keys.first())
    return conv
}

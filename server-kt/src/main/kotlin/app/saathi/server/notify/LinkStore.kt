package app.saathi.server.notify

import app.saathi.server.SaathiJson
import java.nio.file.Files
import java.nio.file.Path
import java.security.SecureRandom
import java.time.Duration
import java.time.Instant
import kotlinx.serialization.Serializable

/** Which Telegram chats hear about which person. [owner] is the user id (or "default" when login is off). */
interface LinkStore {
    /** A short single-use code, valid for 15 minutes, that a family member sends to the bot as /start CODE. */
    fun newCode(owner: String): String

    /** Links [chatId] to whoever made [code]. Returns that owner, or null when the code is wrong, used or expired. */
    fun redeem(code: String, chatId: Long): String?

    fun chatsOf(owner: String): List<Long>
    fun unlink(owner: String)
    fun removeChat(chatId: Long)
}

@Serializable
data class PendingCode(val owner: String, val expires: String)

@Serializable
data class LinkData(val links: Map<String, List<Long>> = emptyMap(), val codes: Map<String, PendingCode> = emptyMap())

private const val ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789" // no 0/O, 1/I/L: easy to read out loud

/**
 * Keeps the links in a small JSON file ([file] null = memory only, for tests). It is its own file on purpose, so this
 * module does not depend on the database design: the database owner can move it into the database later.
 */
class FileLinkStore(
    private val file: Path?,
    private val now: () -> Instant = { Instant.now() },
    private val random: SecureRandom = SecureRandom(),
) : LinkStore {
    private var data: LinkData = load()

    private fun load(): LinkData =
        if (file != null && Files.exists(file)) runCatching { SaathiJson.decodeFromString(LinkData.serializer(), Files.readString(file)) }.getOrDefault(LinkData())
        else LinkData()

    private fun save() {
        val f = file ?: return
        f.parent?.let { Files.createDirectories(it) }
        Files.writeString(f, SaathiJson.encodeToString(LinkData.serializer(), data))
    }

    @Synchronized
    override fun newCode(owner: String): String {
        val live = data.codes.filterValues { Instant.parse(it.expires).isAfter(now()) }
        var code: String
        do {
            code = (1..6).map { ALPHABET[random.nextInt(ALPHABET.length)] }.joinToString("")
        } while (code in live)
        data = data.copy(codes = live + (code to PendingCode(owner, now().plus(Duration.ofMinutes(15)).toString())))
        save()
        return code
    }

    @Synchronized
    override fun redeem(code: String, chatId: Long): String? {
        val key = code.trim().uppercase()
        val pending = data.codes[key] ?: return null
        val rest = data.codes - key
        if (!Instant.parse(pending.expires).isAfter(now())) {
            data = data.copy(codes = rest)
            save()
            return null
        }
        val chats = (data.links[pending.owner].orEmpty() + chatId).distinct()
        data = data.copy(links = data.links + (pending.owner to chats), codes = rest)
        save()
        return pending.owner
    }

    @Synchronized
    override fun chatsOf(owner: String): List<Long> = data.links[owner].orEmpty()

    @Synchronized
    override fun unlink(owner: String) {
        data = data.copy(links = data.links - owner)
        save()
    }

    @Synchronized
    override fun removeChat(chatId: Long) {
        data = data.copy(links = data.links.mapValues { (_, chats) -> chats - chatId }.filterValues { it.isNotEmpty() })
        save()
    }
}

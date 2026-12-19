package app.saathi.server

import java.time.Instant
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/** Friday 8:00 pm IST */
val NOW: Instant = Instant.parse("2026-12-18T14:30:00Z")

fun newStore() = Store(null) { NOW }

fun ctx(store: Store, turn: Int, conversationId: String = "c1") = ToolCtx(store, conversationId, turn)

fun JsonObject.arr(key: String): List<JsonObject> = (this[key] as JsonArray).map { it as JsonObject }

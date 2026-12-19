package app.saathi.server

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** Converts plain Kotlin values (String, numbers, Boolean, lists, maps, JsonElement) into JSON. */
fun toJson(x: Any?): JsonElement = when (x) {
    null -> JsonNull
    is JsonElement -> x
    is String -> JsonPrimitive(x)
    is Boolean -> JsonPrimitive(x)
    is Number -> JsonPrimitive(x)
    is Map<*, *> -> JsonObject(x.entries.associate { (k, v) -> k.toString() to toJson(v) })
    is Iterable<*> -> JsonArray(x.map { toJson(it) })
    else -> JsonPrimitive(x.toString())
}

fun obj(vararg pairs: Pair<String, Any?>): JsonObject = JsonObject(pairs.associate { (k, v) -> k to toJson(v) })

/** Converts JSON back to plain Kotlin values (used to hand tool schemas to SDKs). */
fun fromJson(e: JsonElement): Any? = when (e) {
    is JsonNull -> null
    is JsonPrimitive -> when {
        e.isString -> e.content
        e.content == "true" -> true
        e.content == "false" -> false
        e.content.toLongOrNull() != null -> e.content.toLong()
        e.content.toDoubleOrNull() != null -> e.content.toDouble()
        else -> e.content
    }
    is JsonArray -> e.map { fromJson(it) }
    is JsonObject -> e.mapValues { fromJson(it.value) }
}

fun JsonObject.str(key: String): String = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: ""
fun JsonObject.int(key: String): Int? = (this[key] as? JsonPrimitive)?.content?.toDoubleOrNull()?.toInt()

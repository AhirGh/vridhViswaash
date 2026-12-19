package app.saathi.server

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Turns the Db into plain maps, lists, strings, longs, doubles and booleans: the only types Firestore
 * takes. The field names and shapes are exactly the JSON the file store writes, so the two stores agree.
 */
fun jsonToFirestore(e: JsonElement): Any? = when (e) {
    is JsonNull -> null
    is JsonObject -> e.mapValues { jsonToFirestore(it.value) }
    is JsonArray -> e.map { jsonToFirestore(it) }
    is JsonPrimitive -> when {
        e.isString -> e.content
        e.booleanOrNull != null -> e.booleanOrNull
        else -> e.longOrNull ?: e.doubleOrNull ?: throw IllegalArgumentException("not a number: ${e.content}")
    }
}

/** The way back. Firestore hands numbers back as Long or Double, and we accept Int too. */
fun firestoreToJson(v: Any?): JsonElement = when (v) {
    null -> JsonNull
    is String -> JsonPrimitive(v)
    is Boolean -> JsonPrimitive(v)
    is Double, is Float -> JsonPrimitive((v as Number).toDouble())
    is Long, is Int, is Short, is Byte -> JsonPrimitive((v as Number).toLong())
    is Map<*, *> -> JsonObject(v.entries.associate { (k, x) -> (k as String) to firestoreToJson(x) })
    is List<*> -> JsonArray(v.map { firestoreToJson(it) })
    else -> throw IllegalArgumentException("Firestore value of type ${v::class.qualifiedName} is not supported")
}

@Suppress("UNCHECKED_CAST")
fun dbToFirestoreMap(db: Db): Map<String, Any?> =
    jsonToFirestore(SaathiJson.encodeToJsonElement(Db.serializer(), db)) as Map<String, Any?>

fun dbFromFirestoreMap(data: Map<String, Any?>): Db =
    SaathiJson.decodeFromJsonElement(Db.serializer(), firestoreToJson(data))

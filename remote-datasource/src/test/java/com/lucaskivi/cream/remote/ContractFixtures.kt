package com.lucaskivi.cream.remote

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

/**
 * Loads the shared response fixture for [callable] from the repo's top-level `contracts/`
 * directory, as the plain maps, lists, and primitives a callable response deserializes to.
 *
 * The server's contract tests check the same file against the callable's real output, so a test
 * built on it fails when the client and server disagree on a key.
 *
 * @param callable Callable name, which is also the fixture's file name without `.json`.
 */
internal fun contractFixture(
    callable: String,
): Map<String, Any?> {
    val resource = Thread
        .currentThread()
        .contextClassLoader
        .getResource("$callable.json")
    val text = checkNotNull(resource) { "No contract fixture for $callable" }.readText()
    return Json
        .parseToJsonElement(text)
        .jsonObject
        .mapValues { (_, value) -> value.toPlain() }
}

/**
 * Converts a parsed JSON value to the plain type a callable response holds in its place: [Map],
 * [List], [String], [Boolean], [Long] for whole numbers, [Double] otherwise, or null.
 */
private fun JsonElement.toPlain(): Any? =
    when (this) {
        JsonNull -> null
        is JsonArray -> this.map { it.toPlain() }
        is JsonObject -> this.mapValues { (_, value) -> value.toPlain() }
        is JsonPrimitive -> if (this.isString) this.content else this.booleanOrNull ?: this.longOrNull ?: this.double
    }

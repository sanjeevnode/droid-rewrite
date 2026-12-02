package com.sanjeevnode.droid_rewrite.data.local.json

import org.json.JSONArray
import org.json.JSONObject

/*
 * Lenient readers used by the mappers: a missing field, a JSON null or a value of the wrong type all
 * read as "absent", so the caller falls back to its default.
 */

internal fun JSONObject.stringOrNull(name: String): String? = opt(name) as? String

internal fun JSONObject.string(name: String, default: String): String = stringOrNull(name) ?: default

internal fun JSONObject.boolean(name: String, default: Boolean): Boolean = opt(name) as? Boolean ?: default

internal fun JSONObject.int(name: String, default: Int): Int = (opt(name) as? Number)?.toInt() ?: default

internal fun JSONObject.long(name: String, default: Long): Long = (opt(name) as? Number)?.toLong() ?: default

internal fun JSONObject.objectOrNull(name: String): JSONObject? = opt(name) as? JSONObject

internal fun JSONObject.arrayOrNull(name: String): JSONArray? = opt(name) as? JSONArray

/** The object's keys, as a list (org.json exposes them as an iterator). */
internal fun JSONObject.keyList(): List<String> = keys().asSequence().toList()

/** The array's elements that are JSON objects; other elements are skipped. */
internal fun JSONArray.objects(): List<JSONObject> = (0 until length()).mapNotNull { optJSONObject(it) }

/** The array's elements that are strings; other elements are skipped. */
internal fun JSONArray.strings(): List<String> = (0 until length()).mapNotNull { opt(it) as? String }

internal fun Iterable<String>.toJsonArray(): JSONArray = JSONArray().also { array -> forEach { array.put(it) } }

/** The enum constant named [name], or null for a missing or unknown name (for example one added by a newer version). */
internal inline fun <reified E : Enum<E>> enumOrNull(name: String?): E? =
    name?.let { wanted -> enumValues<E>().firstOrNull { it.name == wanted } }

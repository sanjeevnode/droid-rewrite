package com.sanjeevnode.droid_rewrite.data.remote

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** The string at [key], or null when it is missing or JSON null (org.json's optString would return "null"). */
internal fun JSONObject.stringOrNull(key: String): String? = if (isNull(key)) null else optString(key)

/** The objects in this array, skipping elements that are not objects. */
internal fun JSONArray?.objects(): List<JSONObject> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

/** The strings in this array, skipping elements that are not strings. */
internal fun JSONArray?.strings(): List<String> =
    if (this == null) emptyList() else (0 until length()).mapNotNull { opt(it) as? String }

/** Parses [text] as a JSON object, or returns null when it is not one. */
internal fun parseJsonObject(text: String?): JSONObject? {
    if (text.isNullOrBlank()) return null
    return try {
        JSONObject(text)
    } catch (_: JSONException) {
        null
    }
}

package com.sanjeevnode.droid_rewrite.data.local.datastore

import org.json.JSONObject

/**
 * Converts a stored value to and from a JSON object.
 *
 * [fromJson] must be forward compatible: it ignores unknown fields, uses defaults for missing or
 * mistyped fields and for unknown enum names, so data written by a newer or older app version still loads.
 */
interface JsonMapper<T> {
    fun toJson(value: T): JSONObject

    fun fromJson(json: JSONObject): T
}

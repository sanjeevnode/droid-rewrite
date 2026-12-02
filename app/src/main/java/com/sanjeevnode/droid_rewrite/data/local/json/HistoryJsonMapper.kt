package com.sanjeevnode.droid_rewrite.data.local.json

import com.sanjeevnode.droid_rewrite.data.local.datastore.JsonMapper
import com.sanjeevnode.droid_rewrite.domain.model.HistoryEntry
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import org.json.JSONArray
import org.json.JSONObject

/**
 * Stores the history list, newest first, as `{"items": [...]}`.
 * Items without an id are dropped; an unknown provider reads as the first provider.
 */
object HistoryJsonMapper : JsonMapper<List<HistoryEntry>> {
    private const val ITEMS = "items"
    private const val ID = "id"
    private const val ORIGINAL = "original"
    private const val RESULT = "result"
    private const val PERSONALITY_NAME = "personalityName"
    private const val PERSONALITY_ICON = "personalityIcon"
    private const val PROVIDER = "provider"
    private const val MODEL = "model"
    private const val TIMESTAMP_MILLIS = "timestampMillis"

    override fun toJson(value: List<HistoryEntry>): JSONObject =
        JSONObject().put(ITEMS, JSONArray().also { array -> value.forEach { array.put(itemToJson(it)) } })

    override fun fromJson(json: JSONObject): List<HistoryEntry> =
        json.arrayOrNull(ITEMS)?.objects()?.mapNotNull(::itemFromJson).orEmpty()

    private fun itemToJson(entry: HistoryEntry): JSONObject = JSONObject()
        .put(ID, entry.id)
        .put(ORIGINAL, entry.original)
        .put(RESULT, entry.result)
        .put(PERSONALITY_NAME, entry.personalityName)
        .put(PERSONALITY_ICON, entry.personalityIcon)
        .put(PROVIDER, entry.provider.name)
        .put(MODEL, entry.model)
        .put(TIMESTAMP_MILLIS, entry.timestampMillis)

    private fun itemFromJson(json: JSONObject): HistoryEntry? {
        val id = json.stringOrNull(ID)?.takeIf { it.isNotBlank() } ?: return null
        return HistoryEntry(
            id = id,
            original = json.string(ORIGINAL, ""),
            result = json.string(RESULT, ""),
            personalityName = json.string(PERSONALITY_NAME, ""),
            personalityIcon = iconOrDefault(json.stringOrNull(PERSONALITY_ICON)),
            provider = enumOrNull<Provider>(json.stringOrNull(PROVIDER)) ?: Provider.entries.first(),
            model = json.string(MODEL, ""),
            timestampMillis = json.long(TIMESTAMP_MILLIS, 0L),
        )
    }
}

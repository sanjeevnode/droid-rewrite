package com.sanjeevnode.droid_rewrite.data.local.json

import com.sanjeevnode.droid_rewrite.data.local.datastore.JsonMapper
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.model.PersonalityIcons
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import org.json.JSONArray
import org.json.JSONObject

/**
 * Stores the ordered personality list as `{"items": [...]}`.
 *
 * Items without an id are dropped; unknown icons read as [PersonalityIcons.DEFAULT]. An unknown provider
 * override reads as "no override" for both the provider and its model. A document without an `items` array
 * reads as [DefaultPersonalities.initial].
 */
object PersonalitiesJsonMapper : JsonMapper<List<Personality>> {
    private const val ITEMS = "items"
    private const val ID = "id"
    private const val NAME = "name"
    private const val ICON = "icon"
    private const val PROMPT = "prompt"
    private const val PROVIDER_OVERRIDE = "providerOverride"
    private const val MODEL_OVERRIDE = "modelOverride"
    private const val BUILT_IN = "builtIn"

    override fun toJson(value: List<Personality>): JSONObject =
        JSONObject().put(ITEMS, JSONArray().also { array -> value.forEach { array.put(itemToJson(it)) } })

    override fun fromJson(json: JSONObject): List<Personality> {
        val items = json.arrayOrNull(ITEMS) ?: return DefaultPersonalities.initial
        return items.objects().mapNotNull(::itemFromJson)
    }

    private fun itemToJson(personality: Personality): JSONObject = JSONObject()
        .put(ID, personality.id)
        .put(NAME, personality.name)
        .put(ICON, personality.icon)
        .put(PROMPT, personality.prompt)
        .put(BUILT_IN, personality.builtIn)
        .also { json ->
            personality.providerOverride?.let { json.put(PROVIDER_OVERRIDE, it.name) }
            personality.modelOverride?.let { json.put(MODEL_OVERRIDE, it) }
        }

    private fun itemFromJson(json: JSONObject): Personality? {
        val id = json.stringOrNull(ID)?.takeIf { it.isNotBlank() } ?: return null
        val providerOverride = enumOrNull<Provider>(json.stringOrNull(PROVIDER_OVERRIDE))
        // A model picked for a provider this version does not know must not be sent to the global provider.
        val unknownProvider = providerOverride == null && !json.isNull(PROVIDER_OVERRIDE)
        return Personality(
            id = id,
            name = json.string(NAME, ""),
            icon = iconOrDefault(json.stringOrNull(ICON)),
            prompt = json.string(PROMPT, ""),
            providerOverride = providerOverride,
            modelOverride = json.stringOrNull(MODEL_OVERRIDE)?.takeIf { it.isNotBlank() && !unknownProvider },
            builtIn = json.boolean(BUILT_IN, false),
        )
    }
}

/** [icon] if it is in the curated set, else the default icon (an icon added by a newer version, or garbage). */
internal fun iconOrDefault(icon: String?): String = icon?.takeIf { it in PersonalityIcons.ALL } ?: PersonalityIcons.DEFAULT

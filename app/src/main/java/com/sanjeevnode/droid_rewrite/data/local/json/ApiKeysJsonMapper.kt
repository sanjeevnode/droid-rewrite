package com.sanjeevnode.droid_rewrite.data.local.json

import com.sanjeevnode.droid_rewrite.data.local.datastore.JsonMapper
import com.sanjeevnode.droid_rewrite.data.local.model.ApiKeys
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import org.json.JSONObject

/** Stores [ApiKeys] as `{"keys": {"GEMINI": "..."}}`. Unknown providers and blank or mistyped keys are dropped. */
object ApiKeysJsonMapper : JsonMapper<ApiKeys> {
    private const val KEYS = "keys"

    override fun toJson(value: ApiKeys): JSONObject =
        JSONObject().put(KEYS, JSONObject().also { keys -> value.byProvider.forEach { (p, key) -> keys.put(p.name, key) } })

    override fun fromJson(json: JSONObject): ApiKeys {
        val keys = json.objectOrNull(KEYS) ?: return ApiKeys()
        return ApiKeys(
            buildMap {
                for (name in keys.keyList()) {
                    val provider = enumOrNull<Provider>(name) ?: continue
                    val key = keys.stringOrNull(name)?.trim()?.takeIf { it.isNotEmpty() } ?: continue
                    put(provider, key)
                }
            },
        )
    }
}

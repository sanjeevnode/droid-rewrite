package com.sanjeevnode.droid_rewrite.data.local.json

import com.sanjeevnode.droid_rewrite.data.local.datastore.JsonMapper
import com.sanjeevnode.droid_rewrite.data.local.model.ModelCache
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import org.json.JSONObject

/** Stores [ModelCache] as `{"models": {"GEMINI": ["..."]}}`. Unknown providers and non-string ids are dropped. */
object ModelCacheJsonMapper : JsonMapper<ModelCache> {
    private const val MODELS = "models"

    override fun toJson(value: ModelCache): JSONObject = JSONObject().put(
        MODELS,
        JSONObject().also { models -> value.byProvider.forEach { (p, ids) -> models.put(p.name, ids.toJsonArray()) } },
    )

    override fun fromJson(json: JSONObject): ModelCache {
        val models = json.objectOrNull(MODELS) ?: return ModelCache()
        return ModelCache(
            buildMap {
                for (name in models.keyList()) {
                    val provider = enumOrNull<Provider>(name) ?: continue
                    val ids = models.arrayOrNull(name)?.strings()?.filter { it.isNotBlank() } ?: continue
                    put(provider, ids)
                }
            },
        )
    }
}

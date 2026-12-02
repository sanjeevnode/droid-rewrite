package com.sanjeevnode.droid_rewrite.data.local.json

import com.sanjeevnode.droid_rewrite.data.local.datastore.JsonMapper
import com.sanjeevnode.droid_rewrite.data.local.model.ModelQuirks
import org.json.JSONObject

/** Stores [ModelQuirks] as `{"rejectsThinkingBudget": ["model", ...]}`, sorted for a stable file. */
object ModelQuirksJsonMapper : JsonMapper<ModelQuirks> {
    private const val REJECTS_THINKING_BUDGET = "rejectsThinkingBudget"

    override fun toJson(value: ModelQuirks): JSONObject =
        JSONObject().put(REJECTS_THINKING_BUDGET, value.rejectsThinkingBudget.sorted().toJsonArray())

    override fun fromJson(json: JSONObject): ModelQuirks = ModelQuirks(
        json.arrayOrNull(REJECTS_THINKING_BUDGET)?.strings()?.filter { it.isNotBlank() }?.toSet().orEmpty(),
    )
}

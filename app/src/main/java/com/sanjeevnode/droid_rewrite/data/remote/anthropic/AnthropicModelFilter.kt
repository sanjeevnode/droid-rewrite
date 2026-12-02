package com.sanjeevnode.droid_rewrite.data.remote.anthropic

/** One entry of Anthropic's `GET /v1/models`: its `type` and `id`. */
data class AnthropicModelInfo(val type: String?, val id: String)

/** Which Anthropic models to offer: every entry of type `model` (they all support the Messages API). */
object AnthropicModelFilter {
    private const val MODEL_TYPE = "model"

    /** Keeps ids of entries whose type is `model`. Returns ids sorted and without duplicates. */
    fun filter(models: List<AnthropicModelInfo>): List<String> =
        models.asSequence()
            .filter { it.type == MODEL_TYPE }
            .map { it.id.trim() }
            .filter(String::isNotEmpty)
            .distinct()
            .sorted()
            .toList()
}

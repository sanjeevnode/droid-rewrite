package com.sanjeevnode.droid_rewrite.data.remote.gemini

import com.sanjeevnode.droid_rewrite.data.remote.modelIdWordsRegex

/** One entry of Gemini's `models.list`: `name` (`models/…`) and `supportedGenerationMethods`. */
data class GeminiModelInfo(val name: String, val supportedGenerationMethods: List<String>)

/** Which Gemini models can rewrite text. */
object GeminiModelFilter {
    private const val NAME_PREFIX = "models/"
    private const val GENERATE_CONTENT = "generateContent"
    private val FAMILIES = listOf("gemini-", "gemma-")
    private val NOT_TEXT = modelIdWordsRegex("tts", "image", "banana", "transcribe", "robotics", "computer-use", "customtools")

    /**
     * Keeps models that support `generateContent` and whose id (the name without `models/`) starts with
     * `gemini-` or `gemma-`, minus speech, image, transcription, robotics, computer-use and custom-tools
     * variants. Returns ids sorted and without duplicates.
     */
    fun filter(models: List<GeminiModelInfo>): List<String> =
        models.asSequence()
            .filter { GENERATE_CONTENT in it.supportedGenerationMethods }
            .map { it.name.trim().removePrefix(NAME_PREFIX) }
            .filter { id -> FAMILIES.any(id::startsWith) && !NOT_TEXT.containsMatchIn(id) }
            .distinct()
            .sorted()
            .toList()
}

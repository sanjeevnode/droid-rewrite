package com.sanjeevnode.droid_rewrite.data.remote.openai

import com.sanjeevnode.droid_rewrite.data.remote.modelIdWordsRegex

/** Which OpenAI models can rewrite text through Chat Completions. */
object OpenAiModelFilter {
    private val FAMILY = Regex("""^(?:gpt-|o\d)""")

    /** Not text chat: speech, realtime, images, embeddings, search, moderation. */
    private val NOT_TEXT = modelIdWordsRegex(
        "audio", "realtime", "tts", "transcribe", "image", "embedding", "search", "moderation",
    )

    /** Families served only by the Responses API, which Rewrite does not use. */
    private val RESPONSES_ONLY = modelIdWordsRegex("pro", "codex", "deep-research", "computer-use")

    /**
     * Keeps `gpt-*` and `o<digit>*` ids, minus non-text and Responses-only models.
     * Returns ids sorted and without duplicates.
     */
    fun filter(ids: List<String>): List<String> =
        ids.asSequence()
            .map(String::trim)
            .filter { FAMILY.containsMatchIn(it) && !NOT_TEXT.containsMatchIn(it) && !RESPONSES_ONLY.containsMatchIn(it) }
            .distinct()
            .sorted()
            .toList()
}

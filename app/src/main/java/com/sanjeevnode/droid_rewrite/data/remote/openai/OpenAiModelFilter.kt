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

    /** Legacy models served only by the Completions API (`gpt-3.5-turbo-instruct`), not Chat Completions. */
    private val COMPLETIONS_ONLY = modelIdWordsRegex("instruct")

    /**
     * Keeps `gpt-*` and `o<digit>*` ids, minus non-text, Responses-only and Completions-only models.
     * Returns ids sorted and without duplicates.
     */
    fun filter(ids: List<String>): List<String> =
        ids.asSequence()
            .map(String::trim)
            .filter { FAMILY.containsMatchIn(it) }
            .filterNot { NOT_TEXT.containsMatchIn(it) || RESPONSES_ONLY.containsMatchIn(it) || COMPLETIONS_ONLY.containsMatchIn(it) }
            .distinct()
            .sorted()
            .toList()
}

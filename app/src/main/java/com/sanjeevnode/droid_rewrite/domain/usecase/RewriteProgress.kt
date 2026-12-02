package com.sanjeevnode.droid_rewrite.domain.usecase

import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.model.Provider

/** What [RewriteTextUseCase] reports while a rewrite runs: one [Started], any number of [Streaming], one [Completed]. */
sealed interface RewriteProgress {
    /** The request is about to be sent with this [provider], [model] and [personality]. */
    data class Started(
        val provider: Provider,
        val model: String,
        /** A human name for [model] for the status line, such as "Gemini 3.5 Flash". */
        val modelDisplayName: String,
        val personality: Personality,
    ) : RewriteProgress

    /** All text received so far, lightly cleaned for display (a leading code fence is hidden). */
    data class Streaming(val text: String) : RewriteProgress

    /** The finished rewrite, fully cleaned. Never blank. */
    data class Completed(val text: String) : RewriteProgress
}

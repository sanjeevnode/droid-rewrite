package com.sanjeevnode.droid_rewrite.domain.repository

import com.sanjeevnode.droid_rewrite.domain.model.Provider
import kotlinx.coroutines.flow.Flow

interface RewriteRepository {
    /**
     * Streams the rewrite of [text] as text deltas (concatenate them in order). [systemPrompt] goes in the
     * provider's system slot (Gemini systemInstruction, OpenAI system message, Anthropic system); [text] is the
     * user message. Cancelling the collector cancels the HTTP request. Throws
     * [com.sanjeevnode.droid_rewrite.domain.model.RewriteError]; a stall longer than [timeoutSeconds] is RewriteError.Timeout.
     */
    fun rewrite(
        provider: Provider,
        apiKey: String,
        model: String,
        systemPrompt: String,
        text: String,
        timeoutSeconds: Int,
    ): Flow<String>
}

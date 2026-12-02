package com.sanjeevnode.droid_rewrite.data.remote

import kotlinx.coroutines.flow.Flow

/**
 * One implementation per provider (Gemini, OpenAI, Anthropic), built on HttpURLConnection + org.json
 * and one shared SSE reader. Failures are thrown as domain RewriteError values.
 */
interface LlmClient {
    /** Live list of text-generation model ids the key can use, filtered and sorted. */
    suspend fun listModels(apiKey: String): List<String>

    /** Streams text deltas of the rewrite. [system] is the personality prompt; [text] is the user message. */
    fun rewrite(apiKey: String, model: String, system: String, text: String, timeoutMillis: Int): Flow<String>
}

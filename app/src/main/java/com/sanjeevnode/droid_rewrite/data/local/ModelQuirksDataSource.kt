package com.sanjeevnode.droid_rewrite.data.local

/**
 * Remembers Gemini models that reject `generationConfig.thinkingConfig.thinkingBudget: 0` with HTTP 400,
 * so later requests skip it. Persisted, because the rewrite activity's process is short-lived.
 *
 * A hint only: both calls throw at once (they never wait) when the store cannot be read or written, for example
 * while the Keystore fails, and callers go on as if the model were not remembered.
 */
interface ModelQuirksDataSource {
    suspend fun rejectsThinkingBudget(model: String): Boolean
    suspend fun markRejectsThinkingBudget(model: String)
}

package com.sanjeevnode.droid_rewrite.data.local

/**
 * Remembers Gemini models that reject `generationConfig.thinkingConfig.thinkingBudget: 0` with HTTP 400,
 * so later requests skip it. Persisted, because the rewrite activity's process is short-lived.
 */
interface ModelQuirksDataSource {
    suspend fun rejectsThinkingBudget(model: String): Boolean
    suspend fun markRejectsThinkingBudget(model: String)
}

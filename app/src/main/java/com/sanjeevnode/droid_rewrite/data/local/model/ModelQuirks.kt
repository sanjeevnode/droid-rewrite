package com.sanjeevnode.droid_rewrite.data.local.model

/** Gemini models that answered HTTP 400 to `thinkingBudget: 0` and must be called without `generationConfig`. */
data class ModelQuirks(val rejectsThinkingBudget: Set<String> = emptySet())

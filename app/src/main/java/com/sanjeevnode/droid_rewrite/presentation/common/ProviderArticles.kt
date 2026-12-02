package com.sanjeevnode.droid_rewrite.presentation.common

import androidx.annotation.StringRes
import com.sanjeevnode.droid_rewrite.domain.model.Provider

/**
 * Picks the string written for "a" ([a]) or for "an" ([an]) before [provider]'s name, so copy reads
 * "a Gemini model" and "an OpenAI model". The article follows how the name sounds. Separate strings (rather than
 * an article argument) let a translation word each case its own way.
 */
@StringRes
fun withArticle(provider: Provider, @StringRes a: Int, @StringRes an: Int): Int = when (provider) {
    Provider.GEMINI -> a
    Provider.OPENAI, Provider.ANTHROPIC -> an
}

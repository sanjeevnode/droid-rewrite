package com.sanjeevnode.droid_rewrite.domain.text

import com.sanjeevnode.droid_rewrite.domain.model.Provider

/**
 * Human names for model ids, used in the status line ("Rewriting with Gemini 3.5 Flash").
 * The raw id is still shown wherever the exact model matters. Ids that do not have a known shape for
 * their provider are returned unchanged.
 *
 * Examples: `gemini-3.5-flash` is "Gemini 3.5 Flash", `gpt-5-mini` is "GPT-5 Mini", `o4-mini` stays "o4-mini",
 * `claude-sonnet-4-5-20250929` is "Claude Sonnet 4.5" and `claude-3-7-sonnet-20250219` is "Claude 3.7 Sonnet".
 */
object ModelNames {
    private val token = Regex("[a-z0-9.]+")
    private val number = Regex("""\d+(?:\.\d+)*""")
    private val modelSize = Regex("""[a-z]?\d+(?:\.\d+)?[bmk]""")
    private val isoDate = Regex("""-\d{4}-\d{2}-\d{2}$""")
    private val compactDate = Regex("""-\d{8}$""")
    private val oSeries = Regex("""o\d[a-z0-9-]*""")
    private val gptId = Regex("""gpt-(\d+(?:\.\d+)?[a-z]?)((?:-[a-z0-9.]+)*)""")
    private val claudeNew = Regex("""claude-([a-z]+)-(\d{1,2})(?:-(\d{1,2}))?((?:-[a-z]+)*)""")
    private val claudeOld = Regex("""claude-(\d{1,2})(?:-(\d{1,2}))?-([a-z]+)((?:-[a-z]+)*)""")
    private val acronyms = setOf("it", "pt")

    /** The display name of [modelId] for [provider], or [modelId] itself when its shape is unknown. */
    fun display(provider: Provider, modelId: String): String {
        val id = modelId.trim()
        val name = when (provider) {
            Provider.GEMINI -> gemini(id)
            Provider.OPENAI -> openAi(id)
            Provider.ANTHROPIC -> anthropic(id)
        }
        return name ?: modelId
    }

    private fun gemini(id: String): String? {
        val tokens = tokensOf(id) ?: return null
        val family = tokens.first()
        if (family != "gemini" && family != "gemma") return null
        return words(tokens)
    }

    private fun openAi(id: String): String? {
        val undated = id.replace(isoDate, "")
        if (oSeries.matches(undated)) return undated
        val match = gptId.matchEntire(undated) ?: return null
        val (version, rest) = match.destructured
        val restTokens = rest.split('-').filter { it.isNotEmpty() }
        return (listOf("GPT-$version") + wordsOf(restTokens)).joinToString(" ")
    }

    private fun anthropic(id: String): String? {
        val undated = id.replace(compactDate, "")
        claudeNew.matchEntire(undated)?.let { match ->
            val (family, major, minor, rest) = match.destructured
            return listOf("Claude", family.capitalized(), version(major, minor)).plus(suffixWords(rest)).joinToString(" ")
        }
        claudeOld.matchEntire(undated)?.let { match ->
            val (major, minor, family, rest) = match.destructured
            return listOf("Claude", version(major, minor), family.capitalized()).plus(suffixWords(rest)).joinToString(" ")
        }
        return null
    }

    /** Claude versions are written with dashes in ids: `4-5` is 4.5. A zero minor is dropped (`4-0` is 4). */
    private fun version(major: String, minor: String): String =
        if (minor.isEmpty() || minor.trimStart('0').isEmpty()) major else "$major.$minor"

    private fun suffixWords(rest: String): List<String> = wordsOf(rest.split('-').filter { it.isNotEmpty() })

    private fun tokensOf(id: String): List<String>? {
        val tokens = id.split('-')
        return tokens.takeIf { parts -> parts.all { token.matches(it) } }
    }

    private fun words(tokens: List<String>): String = wordsOf(tokens).joinToString(" ")

    /** Capitalizes word tokens and joins runs of plain numbers with dashes (`preview-05-20` is "Preview 05-20"). */
    private fun wordsOf(tokens: List<String>): List<String> {
        val result = mutableListOf<String>()
        var previousWasNumber = false
        tokens.forEach { part ->
            val isNumber = number.matches(part)
            if (isNumber && previousWasNumber) {
                result[result.lastIndex] = result.last() + "-" + part
            } else {
                result += word(part)
            }
            previousWasNumber = isNumber
        }
        return result
    }

    private fun word(part: String): String = when {
        part in acronyms || modelSize.matches(part) -> part.uppercase()
        part.first().isDigit() -> part
        else -> part.capitalized()
    }

    private fun String.capitalized(): String = replaceFirstChar { it.uppercaseChar() }
}

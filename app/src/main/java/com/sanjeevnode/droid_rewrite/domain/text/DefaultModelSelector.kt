package com.sanjeevnode.droid_rewrite.domain.text

import com.sanjeevnode.droid_rewrite.domain.model.Provider

/**
 * Picks the model to use when the user has not chosen one: the strongest model the key can use. It never
 * hardcodes an id; it ranks whatever the provider listed, so new releases become the default by themselves.
 *
 * Ranking, in order: stability (stable before aliases before previews, which providers shut down), then the
 * newest generation (major version), then the strongest family of that generation, then the newest version.
 * Comparing generations first means an old top-tier model (such as `gemini-2.5-pro`, which new users can no
 * longer call) never beats a current one from a lighter family.
 *
 * - Gemini: Pro before Flash; Lite only when nothing else exists. Stable ids (`gemini-N-pro`, `gemini-N-flash`
 *   and their numbered builds) before the `gemini-pro-latest` / `gemini-flash-latest` aliases, before previews.
 * - OpenAI: full-size before mini before nano. Within a generation: Astra (the flagship), then the plain model
 *   (`gpt-N[.M]`, omni `gpt-No` before plain at the same version), then Sol, Terra, Luna, then other variants.
 *   An undated alias before its dated snapshots.
 * - Anthropic: Fable, then Opus, then Sonnet, then Haiku, in either naming scheme (`claude-opus-5-5`,
 *   `claude-3-7-sonnet`); an undated alias before its dated snapshots.
 *
 * Versions compare as numbers, so 3.10 is newer than 3.9. When nothing matches, the first listed model is used.
 */
object DefaultModelSelector {

    /** The default model among [models] for [provider], or null when [models] is empty. */
    fun choose(provider: Provider, models: List<String>): String? {
        if (models.isEmpty()) return null
        val candidates = when (provider) {
            Provider.GEMINI -> models.mapNotNull(::geminiCandidate)
            Provider.OPENAI -> models.mapNotNull(::openAiCandidate)
            Provider.ANTHROPIC -> models.mapNotNull(::anthropicCandidate)
        }
        return candidates.minWithOrNull(candidateOrder)?.id ?: models.first()
    }

    /**
     * A model that can be the default. The best candidate has the lowest [tier] (stability or size), then the
     * newest [generation], then the lowest [familyRank], then the newest [version], then the lowest
     * [variantRank], then the lowest [aliasRank] (0 for an undated alias), then the newest [release].
     */
    private class Candidate(
        val id: String,
        val tier: Int,
        val generation: Int,
        val familyRank: Int,
        val version: List<Int>,
        val variantRank: Int = 0,
        val aliasRank: Int = 0,
        val release: String = "",
    )

    private val candidateOrder: Comparator<Candidate> = Comparator<Candidate> { a, b -> a.tier.compareTo(b.tier) }
        .then { a, b -> b.generation.compareTo(a.generation) }
        .then { a, b -> a.familyRank.compareTo(b.familyRank) }
        .then { a, b -> compareVersions(b.version, a.version) }
        .then { a, b -> a.variantRank.compareTo(b.variantRank) }
        .then { a, b -> a.aliasRank.compareTo(b.aliasRank) }
        .then { a, b -> compareNatural(b.release, a.release) }
        .then { a, b -> a.id.compareTo(b.id) }

    // ---- Gemini ----------------------------------------------------------------------------------------------

    private val geminiModel = Regex("""gemini-(\d+(?:\.\d+)*)-(pro|flash)(?:-(.+))?""")
    private val geminiBuild = Regex("""\d+""")
    private val geminiAliases = mapOf(
        "gemini-pro-latest" to Pair(GeminiTier.ALIAS, GEMINI_PRO),
        "gemini-flash-latest" to Pair(GeminiTier.ALIAS, GEMINI_FLASH),
        "gemini-flash-lite-latest" to Pair(GeminiTier.LITE_ALIAS, GEMINI_FLASH),
    )

    private object GeminiTier {
        const val STABLE = 0
        const val ALIAS = 1
        const val PREVIEW = 2
        const val LITE_STABLE = 3
        const val LITE_ALIAS = 4
        const val LITE_PREVIEW = 5
    }

    private const val GEMINI_PRO = 0
    private const val GEMINI_FLASH = 1

    private fun geminiCandidate(id: String): Candidate? {
        geminiAliases[id]?.let { (tier, family) ->
            return Candidate(id, tier = tier, generation = 0, familyRank = family, version = emptyList())
        }
        val match = geminiModel.matchEntire(id) ?: return null
        val family = if (match.groupValues[2] == "pro") GEMINI_PRO else GEMINI_FLASH
        val suffix = match.groupValues[3]
        val lite = family == GEMINI_FLASH && (suffix == "lite" || suffix.startsWith("lite-"))
        val variant = if (lite) suffix.removePrefix("lite").removePrefix("-") else suffix
        val stable = variant.isEmpty() || geminiBuild.matches(variant)
        val preview = variant.startsWith("preview") || variant.startsWith("exp")
        val tier = when {
            stable -> if (lite) GeminiTier.LITE_STABLE else GeminiTier.STABLE
            preview -> if (lite) GeminiTier.LITE_PREVIEW else GeminiTier.PREVIEW
            else -> return null // image, tts, live and other special variants are never a default
        }
        val version = parseVersion(match.groupValues[1])
        return Candidate(
            id = id,
            tier = tier,
            generation = version.firstOrNull() ?: 0,
            familyRank = family,
            version = version,
            aliasRank = if (variant.isEmpty()) 0 else 1,
            release = variant,
        )
    }

    // ---- OpenAI ----------------------------------------------------------------------------------------------

    private val gptModel = Regex("""gpt-(\d+(?:\.\d+)?)(o?)((?:-[a-z0-9]+)*)""")
    private val snapshotDate = Regex("""-(\d{4}-\d{2}-\d{2}|\d{4})$""")

    /** Named variants of a generation, strongest first. The plain model sits between Astra and Sol. */
    private val openAiVariants = listOf("astra", "", "sol", "terra", "luna")

    private fun openAiCandidate(id: String): Candidate? {
        val match = gptModel.matchEntire(id) ?: return null
        val omni = match.groupValues[2].isNotEmpty()
        val rest = match.groupValues[3]
        val dateMatch = snapshotDate.find(rest)
        val date = dateMatch?.groupValues?.get(1).orEmpty()
        val words = rest.substring(0, dateMatch?.range?.first ?: rest.length).split('-').filter { it.isNotEmpty() }
        val tier = when {
            "nano" in words -> 2
            "mini" in words -> 1
            else -> 0
        }
        val named = words.filterNot { it == "mini" || it == "nano" }
        val family = when {
            named.isEmpty() -> openAiVariants.indexOf("")
            named.size == 1 && named[0] in openAiVariants -> openAiVariants.indexOf(named[0])
            else -> openAiVariants.size + named.size // turbo, chat-latest and other variants come last
        }
        val version = parseVersion(match.groupValues[1])
        return Candidate(
            id = id,
            tier = tier,
            generation = version.firstOrNull() ?: 0,
            familyRank = family,
            version = version,
            // At the same version the omni model (gpt-4o) is newer than the plain one (gpt-4).
            variantRank = if (omni) 0 else 1,
            aliasRank = if (date.isEmpty()) 0 else 1,
            release = date,
        )
    }

    // ---- Anthropic -------------------------------------------------------------------------------------------

    /** Claude families, strongest first. */
    private val claudeFamilies = listOf("fable", "opus", "sonnet", "haiku")
    private val claudeFamily = claudeFamilies.joinToString("|")
    private val claudeNew = Regex("""claude-($claudeFamily)-(\d{1,2})(?:-(\d{1,2}))?(?:-(\d{8}|latest))?""")
    private val claudeOld = Regex("""claude-(\d{1,2})(?:-(\d{1,2}))?-($claudeFamily)(?:-(\d{8}|latest))?""")

    private fun anthropicCandidate(id: String): Candidate? {
        val (family, major, minor, release) = claudeNew.matchEntire(id)?.destructured?.let { (f, a, b, r) -> listOf(f, a, b, r) }
            ?: claudeOld.matchEntire(id)?.destructured?.let { (a, b, f, r) -> listOf(f, a, b, r) }
            ?: return null
        val dated = release.isNotEmpty() && release != "latest"
        val version = parseVersion(listOf(major, minor).filter { it.isNotEmpty() }.joinToString("."))
        return Candidate(
            id = id,
            tier = 0,
            generation = version.firstOrNull() ?: 0,
            familyRank = claudeFamilies.indexOf(family),
            version = version,
            aliasRank = if (dated) 1 else 0,
            release = if (dated) release else "",
        )
    }

    /** "3.10" is [3, 10]. A part too large for an Int counts as the largest Int. */
    internal fun parseVersion(text: String): List<Int> =
        text.split('.').filter { it.isNotEmpty() }.map { it.toIntOrNull() ?: Int.MAX_VALUE }

    /** Compares versions part by part as numbers. A missing part counts as 0: 3 equals 3.0, and 3.10 is newer than 3.9. */
    internal fun compareVersions(a: List<Int>, b: List<Int>): Int {
        for (index in 0 until maxOf(a.size, b.size)) {
            val difference = a.getOrElse(index) { 0 }.compareTo(b.getOrElse(index) { 0 })
            if (difference != 0) return difference
        }
        return 0
    }

    private val naturalChunk = Regex("""\d+|\D+""")

    /** Compares strings with runs of digits compared as numbers: "preview-09-2025" is newer than "preview-05-20". */
    internal fun compareNatural(a: String, b: String): Int {
        val left = naturalChunk.findAll(a).map { it.value }.toList()
        val right = naturalChunk.findAll(b).map { it.value }.toList()
        for (index in 0 until minOf(left.size, right.size)) {
            val x = left[index]
            val y = right[index]
            val difference = if (x[0].isDigit() && y[0].isDigit()) compareDigits(x, y) else x.compareTo(y)
            if (difference != 0) return difference
        }
        return left.size.compareTo(right.size)
    }

    private fun compareDigits(x: String, y: String): Int {
        val a = x.trimStart('0')
        val b = y.trimStart('0')
        return if (a.length != b.length) a.length.compareTo(b.length) else a.compareTo(b)
    }
}

package com.sanjeevnode.droid_rewrite.domain.text

import com.sanjeevnode.droid_rewrite.domain.model.Provider

/**
 * Picks the model to use when the user has not chosen one: the newest stable model of the strongest
 * everyday tier. It never hardcodes an id; it ranks whatever the provider listed.
 *
 * - Gemini: the newest stable `gemini-N-flash` (an undated alias before its numbered builds). Only if there is
 *   none: a flash preview or experiment, then the `gemini-flash-latest` alias, then a flash lite model.
 * - OpenAI: the newest main `gpt-N[.M]` (or `gpt-No`), the undated alias before its dated snapshots. Only if
 *   there is none: another full-size `gpt-*` model (such as `gpt-4-turbo`), then a mini model, then a nano model.
 * - Anthropic: the newest `claude-sonnet-*` in either naming scheme (`claude-sonnet-4-5`, `claude-3-7-sonnet`),
 *   the undated alias before its dated snapshots.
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
     * A model that can be the default. The best candidate has the lowest [tier], then the newest [version],
     * then the lowest [variantRank], then the lowest [aliasRank] (0 for an undated alias), then the newest
     * [release] (a date or build number; empty for an alias).
     */
    private class Candidate(
        val id: String,
        val tier: Int,
        val version: List<Int>,
        val variantRank: Int = 0,
        val aliasRank: Int = 0,
        val release: String = "",
    )

    private val candidateOrder: Comparator<Candidate> = Comparator<Candidate> { a, b -> a.tier.compareTo(b.tier) }
        .then { a, b -> compareVersions(b.version, a.version) }
        .then { a, b -> a.variantRank.compareTo(b.variantRank) }
        .then { a, b -> a.aliasRank.compareTo(b.aliasRank) }
        .then { a, b -> compareNatural(b.release, a.release) }
        .then { a, b -> a.id.compareTo(b.id) }

    private val geminiFlash = Regex("""gemini-(\d+(?:\.\d+)*)-flash(?:-(.+))?""")
    private val geminiBuild = Regex("""\d+""")
    private const val GEMINI_FLASH_LATEST = "gemini-flash-latest"
    private const val GEMINI_FLASH_LITE_LATEST = "gemini-flash-lite-latest"

    private fun geminiCandidate(id: String): Candidate? {
        if (id == GEMINI_FLASH_LATEST) return Candidate(id, tier = 2, version = emptyList())
        if (id == GEMINI_FLASH_LITE_LATEST) return Candidate(id, tier = 4, version = emptyList())
        val match = geminiFlash.matchEntire(id) ?: return null
        val suffix = match.groupValues[2]
        val lite = suffix == "lite" || suffix.startsWith("lite-")
        val variant = if (lite) suffix.removePrefix("lite").removePrefix("-") else suffix
        val stable = variant.isEmpty() || geminiBuild.matches(variant)
        val unstable = variant.startsWith("preview") || variant.startsWith("exp")
        val tier = when {
            stable -> if (lite) 3 else 0
            unstable -> if (lite) 5 else 1
            else -> return null
        }
        return Candidate(
            id = id,
            tier = tier,
            version = parseVersion(match.groupValues[1]),
            aliasRank = if (variant.isEmpty()) 0 else 1,
            release = variant,
        )
    }

    private val gptModel = Regex("""gpt-(\d+(?:\.\d+)?)(o?)((?:-[a-z0-9]+)*)""")
    private val snapshotDate = Regex("""-(\d{4}-\d{2}-\d{2}|\d{4})$""")

    private fun openAiCandidate(id: String): Candidate? {
        val match = gptModel.matchEntire(id) ?: return null
        val omni = match.groupValues[2].isNotEmpty()
        val rest = match.groupValues[3]
        val dateMatch = snapshotDate.find(rest)
        val date = dateMatch?.groupValues?.get(1).orEmpty()
        val words = rest.substring(0, dateMatch?.range?.first ?: rest.length).split('-').filter { it.isNotEmpty() }
        val tier = when {
            "nano" in words -> 3
            "mini" in words -> 2
            words.isEmpty() -> 0
            else -> 1
        }
        return Candidate(
            id = id,
            tier = tier,
            version = parseVersion(match.groupValues[1]),
            // Fewer extra words first; at the same version the omni model (gpt-4o) is newer than the plain one (gpt-4).
            variantRank = words.size * 2 + if (omni) 0 else 1,
            aliasRank = if (date.isEmpty()) 0 else 1,
            release = date,
        )
    }

    private val claudeSonnetNew = Regex("""claude-sonnet-(\d{1,2})(?:-(\d{1,2}))?(?:-(\d{8}|latest))?""")
    private val claudeSonnetOld = Regex("""claude-(\d{1,2})(?:-(\d{1,2}))?-sonnet(?:-(\d{8}|latest))?""")

    private fun anthropicCandidate(id: String): Candidate? {
        val match = claudeSonnetNew.matchEntire(id) ?: claudeSonnetOld.matchEntire(id) ?: return null
        val (major, minor, release) = match.destructured
        val dated = release.isNotEmpty() && release != "latest"
        return Candidate(
            id = id,
            tier = 0,
            version = parseVersion(listOf(major, minor).filter { it.isNotEmpty() }.joinToString(".")),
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

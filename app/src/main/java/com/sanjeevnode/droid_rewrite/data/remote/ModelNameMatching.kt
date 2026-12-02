package com.sanjeevnode.droid_rewrite.data.remote

/**
 * A regex that finds any of [words] as whole `-`-separated parts of a model id, so `pro` matches
 * `o3-pro` and `gpt-5-pro-2025-10-06` but not `gpt-4o-mini-preview`. Words may themselves contain `-`
 * (`deep-research`).
 */
internal fun modelIdWordsRegex(vararg words: String): Regex =
    Regex("""(?:^|-)(?:${words.joinToString("|") { Regex.escape(it) }})(?=$|-)""")

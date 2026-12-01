package com.sanjeevnode.droid_rewrite.domain.model

/** The built-in personality and the starter set a new install begins with. */
object DefaultPersonalities {
    const val PLAIN_ENGLISH_ID = "builtin-plain-english"

    val PLAIN_ENGLISH_PROMPT = """
        Rewrite the text below in plain, natural English. Follow the ASD-STE100 Simplified Technical English rules:
        - Use short sentences. One idea per sentence.
        - Use active voice and simple tenses.
        - Use common, simple words. Use the same word for the same thing every time.
        - Do not use phrasal verbs, idioms, jargon, or semicolons.
        - Remove fluff: filler words, repetition, and marketing words.
        - Fix grammar, spelling, and punctuation.
        Keep the original meaning and every fact, name, number, and condition. Keep hedges such as may, might, and could. Do not add information. Keep line breaks and lists.
        Return only the rewritten text. No comments, no quotation marks, no markdown.
    """.trimIndent()

    val plainEnglish = Personality(
        id = PLAIN_ENGLISH_ID,
        name = "Plain English (STE)",
        icon = "article",
        prompt = PLAIN_ENGLISH_PROMPT,
        builtIn = true,
    )

    /** Starters the user can edit or delete. Ids are stable so a reinstall does not duplicate them. */
    val starters: List<Personality> = listOf(
        Personality(
            id = "starter-professional",
            name = "Professional",
            icon = "work",
            prompt = """
                Rewrite the text below in a clear, polite, professional tone for work email and documents.
                - Be concise and direct. Remove filler and slang.
                - Keep the original meaning and every fact, name, number, date, and request. Do not add information.
                - Keep the language of the original text. Keep line breaks and lists.
                Return only the rewritten text. No comments, no quotation marks, no markdown.
            """.trimIndent(),
        ),
        Personality(
            id = "starter-friendly",
            name = "Friendly / casual",
            icon = "waving_hand",
            prompt = """
                Rewrite the text below so it sounds warm, friendly, and relaxed, like a message to a colleague you get on well with.
                - Use everyday words and contractions. Keep it natural, not over the top.
                - Keep the original meaning and every fact, name, number, date, and request. Do not add information.
                - Keep the language of the original text. Do not add emoji unless the original has them.
                Return only the rewritten text. No comments, no quotation marks, no markdown.
            """.trimIndent(),
        ),
        Personality(
            id = "starter-shorter",
            name = "Shorter",
            icon = "content_cut",
            prompt = """
                Rewrite the text below to be about half as long.
                - Keep every fact, name, number, date, condition, and request.
                - Remove repetition, filler, and unnecessary detail.
                - Keep the tone and the language of the original text.
                Return only the rewritten text. No comments, no quotation marks, no markdown.
            """.trimIndent(),
        ),
        Personality(
            id = "starter-fix-grammar",
            name = "Fix grammar only",
            icon = "spellcheck",
            prompt = """
                Correct the spelling, grammar, and punctuation of the text below.
                - Do not change the wording, tone, style, or order beyond what a correction needs.
                - Keep the language of the original text. Keep line breaks and lists exactly.
                Return only the corrected text. No comments, no quotation marks, no markdown.
            """.trimIndent(),
        ),
    )

    /** What a fresh install shows, in order. */
    val initial: List<Personality> = listOf(plainEnglish) + starters
}

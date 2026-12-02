package com.sanjeevnode.droid_rewrite.domain.model

/**
 * A personality is a named system prompt. Its [icon] is a key from [PersonalityIcons].
 * [providerOverride] and [modelOverride] replace the global choice when set.
 */
data class Personality(
    val id: String,
    val name: String,
    val icon: String,
    val prompt: String,
    val providerOverride: Provider? = null,
    val modelOverride: String? = null,
    /** Only the default "Plain English (STE)" is built in: it can be edited and reset, never deleted. */
    val builtIn: Boolean = false,
)

/** The curated icon set for personalities (Material Symbols Sharp names). No emoji. */
object PersonalityIcons {
    const val DEFAULT = "article"
    val ALL: List<String> = listOf(
        "article", "work", "waving_hand", "content_cut", "spellcheck", "edit_note", "translate", "school",
        "gavel", "campaign", "mail", "forum", "lightbulb", "psychology", "summarize", "format_list_bulleted",
        "short_text", "format_quote", "record_voice_over", "bolt", "rocket_launch", "history_edu", "ink_pen", "handshake",
        "verified", "public", "payments", "science", "code", "terminal", "description", "support_agent",
    )
}

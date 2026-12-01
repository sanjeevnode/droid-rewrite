package com.sanjeevnode.droid_rewrite.domain.model

/** The AI providers Rewrite can send text to. Each has its own API key. */
enum class Provider(
    val displayName: String,
    /** Where the user creates an API key. Opened from onboarding and Settings. */
    val keyPageUrl: String,
    /** Company name used in "Sent only to …" privacy copy. */
    val company: String,
) {
    GEMINI("Gemini", "https://aistudio.google.com/apikey", "Google"),
    OPENAI("OpenAI", "https://platform.openai.com/api-keys", "OpenAI"),
    ANTHROPIC("Anthropic", "https://console.anthropic.com/settings/keys", "Anthropic"),
}

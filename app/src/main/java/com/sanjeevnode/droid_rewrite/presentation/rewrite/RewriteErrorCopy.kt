package com.sanjeevnode.droid_rewrite.presentation.rewrite

import androidx.compose.runtime.Immutable
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.presentation.common.withArticle

/**
 * A failure in the sheet's words: a human [title] that says what happened, a one-line [message] that says
 * what to do (naming the provider), and optional [details] for the curious: "HTTP 503 · gemini-3.8-flash"
 * and the provider's own message, shown in monospace under "Details". [fixInSettings] marks a failure only
 * Settings can fix (no key, no model): the sheet then offers "Open settings" alone, since Retry would fail again.
 */
@Immutable
data class ErrorCopy(
    val title: UiText,
    val message: UiText,
    val details: String?,
    val fixInSettings: Boolean = false,
)

/** Turns every [RewriteError] (and any other failure) into [ErrorCopy]. */
object RewriteErrorCopy {
    /** Longest provider message shown under Details. */
    const val MAX_DETAIL_LENGTH = 300

    private const val REDACTED = "[your text]"

    /** Below this length the user's text is too short to be worth hiding from the details. */
    private const val MIN_REDACT_LENGTH = 8

    /**
     * The copy for [error]. [model] is the model the request used, when known; it is shown in the details unless
     * the error names its own. [userText] is removed from the provider's message if the provider echoed it back.
     */
    fun of(error: Throwable, model: String? = null, userText: String? = null): ErrorCopy {
        val rewriteError = error as? RewriteError ?: return ErrorCopy(
            title = UiText.Res(R.string.rewrite_error_unknown_title),
            message = UiText.Res(R.string.rewrite_error_unknown_message),
            details = null,
        )
        val provider = rewriteError.provider?.displayName.orEmpty()
        fun res(id: Int) = UiText.Res(id, listOf(provider))
        val (title, message) = when (rewriteError) {
            is RewriteError.MissingKey -> res(R.string.rewrite_error_missing_key_title) to res(R.string.rewrite_error_missing_key_message)
            is RewriteError.InvalidKey -> res(R.string.rewrite_error_invalid_key_title) to res(R.string.rewrite_error_invalid_key_message)
            is RewriteError.NoModel ->
                res(withArticle(rewriteError.provider, R.string.rewrite_error_no_model_title_a, R.string.rewrite_error_no_model_title_an)) to
                    UiText.Res(R.string.rewrite_error_no_model_message)
            is RewriteError.QuotaExceeded -> res(R.string.rewrite_error_quota_title) to res(R.string.rewrite_error_quota_message)
            is RewriteError.Overloaded -> res(R.string.rewrite_error_overloaded_title) to UiText.Res(R.string.rewrite_error_overloaded_message)
            is RewriteError.ModelUnavailable ->
                res(R.string.rewrite_error_model_unavailable_title) to res(R.string.rewrite_error_model_unavailable_message)
            is RewriteError.BadRequest -> res(R.string.rewrite_error_bad_request_title) to res(R.string.rewrite_error_bad_request_message)
            is RewriteError.Server -> res(R.string.rewrite_error_server_title) to res(R.string.rewrite_error_server_message)
            is RewriteError.Network -> res(R.string.rewrite_error_network_title) to UiText.Res(R.string.rewrite_error_network_message)
            is RewriteError.Timeout -> res(R.string.rewrite_error_timeout_title) to
                UiText.Plural(R.plurals.rewrite_error_timeout_message, rewriteError.seconds, listOf(rewriteError.seconds))
            is RewriteError.EmptyResponse -> res(R.string.rewrite_error_empty_title) to res(R.string.rewrite_error_empty_message)
            is RewriteError.Truncated -> res(R.string.rewrite_error_truncated_title) to res(R.string.rewrite_error_truncated_message)
            RewriteError.StorageReset ->
                UiText.Res(R.string.rewrite_error_storage_reset_title) to UiText.Res(R.string.rewrite_error_storage_reset_message)
        }
        val fixInSettings = rewriteError is RewriteError.MissingKey || rewriteError is RewriteError.NoModel
        return ErrorCopy(title, message, details(rewriteError, model, userText), fixInSettings)
    }

    /** "HTTP 503 · gemini-3.8-flash" on the first line, the provider's message on the second; null when both are empty. */
    private fun details(error: RewriteError, requestModel: String?, userText: String?): String? {
        val model = when (error) {
            is RewriteError.QuotaExceeded -> error.model
            is RewriteError.Overloaded -> error.model
            is RewriteError.ModelUnavailable -> error.model
            is RewriteError.Truncated -> error.model
            else -> null
        } ?: requestModel
        val summary = listOfNotNull(error.httpStatus?.let { "HTTP $it" }, model?.takeIf { it.isNotBlank() }).joinToString(" · ")
        val detail = error.detail?.let { clean(it, userText) }
        return listOf(summary, detail.orEmpty()).filter { it.isNotBlank() }.joinToString("\n").ifBlank { null }
    }

    /**
     * The provider's message without the user's text (if it was echoed back), trimmed to [MAX_DETAIL_LENGTH].
     * Whitespace is collapsed on both sides first: the data layer already collapses it in the message, so a
     * multi-line selection would otherwise never match its echo.
     */
    private fun clean(detail: String, userText: String?): String {
        var cleaned = detail.collapseWhitespace()
        val echo = userText?.collapseWhitespace()
        if (echo != null && echo.length >= MIN_REDACT_LENGTH) cleaned = cleaned.replace(echo, REDACTED)
        return if (cleaned.length <= MAX_DETAIL_LENGTH) cleaned else cleaned.take(MAX_DETAIL_LENGTH - 1).trimEnd() + "…"
    }

    private fun String.collapseWhitespace(): String = WHITESPACE.replace(this, " ").trim()

    private val WHITESPACE = Regex("""\s+""")
}

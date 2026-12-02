package com.sanjeevnode.droid_rewrite.presentation.personalities

import android.content.res.Resources
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalResources
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.presentation.common.withArticle

/**
 * A failure in the app's voice: [title] says what happened, [message] what to do, and [details] carries the
 * HTTP status and the provider's own message (shown under "Details"), when there are any.
 */
data class ErrorCopy(val title: String, val message: String, val details: String?) {
    /** Title and fix on one line, for compact places such as the model list. */
    val oneLine: String get() = "$title $message"

    /** [oneLine], then [details] (the HTTP status and the provider's own message) below it, when there are any. */
    val withDetails: String get() = details?.let { "$oneLine\n$it" } ?: oneLine
}

/** The [ErrorCopy] for [error]; a null [error] is an unexpected failure. */
@Composable
@ReadOnlyComposable
fun errorCopy(error: RewriteError?): ErrorCopy = LocalResources.current.errorCopy(error)

/** The [ErrorCopy] for [error] from these resources; a null [error] is an unexpected failure. */
fun Resources.errorCopy(error: RewriteError?): ErrorCopy {
    val provider = error?.provider?.displayName.orEmpty()
    val (title, message) = when (error) {
        null -> getString(R.string.personalities_error_unknown_title) to getString(R.string.personalities_error_unknown_message)
        is RewriteError.MissingKey ->
            getString(R.string.personalities_error_missing_key_title, provider) to
                getString(R.string.personalities_error_missing_key_message, provider)
        is RewriteError.InvalidKey ->
            getString(R.string.personalities_error_invalid_key_title, provider) to
                getString(R.string.personalities_error_invalid_key_message)
        is RewriteError.NoModel -> {
            val title = withArticle(error.provider, R.string.personalities_error_no_model_title_a, R.string.personalities_error_no_model_title_an)
            getString(title, provider) to getString(R.string.personalities_error_no_model_message)
        }
        is RewriteError.QuotaExceeded ->
            getString(R.string.personalities_error_quota_title, provider) to
                getString(R.string.personalities_error_quota_message, error.provider.company)
        is RewriteError.Overloaded ->
            getString(R.string.personalities_error_overloaded_title, provider) to
                getString(R.string.personalities_error_overloaded_message)
        is RewriteError.ModelUnavailable ->
            getString(R.string.personalities_error_model_unavailable_title) to
                getString(R.string.personalities_error_model_unavailable_message)
        is RewriteError.BadRequest ->
            getString(R.string.personalities_error_bad_request_title, provider) to
                getString(R.string.personalities_error_bad_request_message)
        is RewriteError.Server ->
            getString(R.string.personalities_error_server_title, provider) to getString(R.string.personalities_error_server_message)
        is RewriteError.Network ->
            getString(R.string.personalities_error_network_title) to getString(R.string.personalities_error_network_message)
        is RewriteError.Timeout ->
            getQuantityString(R.plurals.personalities_error_timeout_title, error.seconds, error.seconds) to
                getString(R.string.personalities_error_timeout_message)
        is RewriteError.EmptyResponse ->
            getString(R.string.personalities_error_empty_title, provider) to getString(R.string.personalities_error_empty_message)
        is RewriteError.Truncated ->
            getString(R.string.personalities_error_truncated_title) to
                getString(R.string.personalities_error_truncated_message, provider)
        RewriteError.StorageReset ->
            getString(R.string.personalities_error_storage_reset_title) to
                getString(R.string.personalities_error_storage_reset_message)
    }
    return ErrorCopy(title, message, error?.let { details(it) })
}

private fun Resources.details(error: RewriteError): String? {
    val lines = listOfNotNull(
        error.httpStatus?.takeIf { it != HTTP_OK }?.let { getString(R.string.personalities_error_details_status, it) },
        error.detail?.trim()?.takeIf { it.isNotEmpty() },
    )
    return lines.takeIf { it.isNotEmpty() }?.joinToString("\n")
}

private const val HTTP_OK = 200

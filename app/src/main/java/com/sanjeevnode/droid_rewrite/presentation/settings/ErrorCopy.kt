package com.sanjeevnode.droid_rewrite.presentation.settings

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.res.stringResource
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.presentation.components.ApiKeyStatus

/**
 * A user-facing message as a string resource and its format arguments, resolved in composition. [providerDetail]
 * is the provider's own message ([RewriteError.detail], already cleaned of keys), shown on a second line as
 * "Gemini said: …" under the plain-English line; [provider] names who said it.
 */
@Immutable
data class ErrorCopy(
    @param:StringRes val resId: Int,
    val formatArgs: List<Any> = emptyList(),
    val providerDetail: String? = null,
    val provider: Provider? = null,
)

/**
 * Turns key-test and model-loading failures into plain copy: what happened, then what to do, with the provider's
 * own message under it whenever the provider sent one. The plain line can only guess (a Gemini 403 reads "did not
 * accept this key" even when the real fix is to enable the API in the project); the provider's words say what
 * actually went wrong. For a request the provider refused for another reason, its message is the main line.
 */
object ErrorCopies {
    /** The message for a failed key test of [provider]. */
    fun keyTest(cause: RewriteError?, provider: Provider): ErrorCopy = when (cause) {
        is RewriteError.MissingKey -> ErrorCopy(R.string.settings_error_missing_key, listOf(provider.displayName))
        else -> common(cause, provider)
    }

    /** The message for a model list that could not be loaded for [provider]. */
    fun models(cause: RewriteError?, provider: Provider): ErrorCopy = when (cause) {
        is RewriteError.MissingKey -> ErrorCopy(R.string.settings_error_models_need_key)
        else -> common(cause, provider)
    }

    private fun common(cause: RewriteError?, provider: Provider): ErrorCopy {
        val name = provider.displayName
        // Only messages that came from the provider: a network failure's detail is the app's own wording.
        fun withDetail(@StringRes resId: Int) =
            ErrorCopy(resId, listOf(name), providerDetail = cause?.detail?.trim()?.takeIf { it.isNotEmpty() }, provider = provider)
        return when (cause) {
            null -> ErrorCopy(R.string.settings_error_unknown)
            is RewriteError.InvalidKey -> withDetail(R.string.settings_error_invalid_key)
            is RewriteError.QuotaExceeded -> withDetail(R.string.settings_error_quota)
            is RewriteError.Overloaded -> withDetail(R.string.settings_error_overloaded)
            is RewriteError.Network -> ErrorCopy(R.string.settings_error_network, listOf(name))
            is RewriteError.Timeout -> ErrorCopy(R.string.settings_error_timeout, listOf(name))
            is RewriteError.Server -> withDetail(R.string.settings_error_server)
            is RewriteError.EmptyResponse, is RewriteError.Truncated -> ErrorCopy(R.string.settings_error_server, listOf(name))
            is RewriteError.BadRequest, is RewriteError.ModelUnavailable ->
                cause.detail?.takeIf { it.isNotBlank() }?.let { ErrorCopy(R.string.settings_error_provider_said, listOf(name, it.trim())) }
                    ?: ErrorCopy(R.string.settings_error_server, listOf(name))
            is RewriteError.StorageReset -> ErrorCopy(R.string.settings_error_storage_reset)
            is RewriteError.MissingKey -> ErrorCopy(R.string.settings_error_missing_key, listOf(name))
            is RewriteError.NoModel -> ErrorCopy(R.string.settings_error_unknown)
        }
    }
}

/** This message as text: the plain line, then the provider's own message on a second line when there is one. */
@Composable
fun ErrorCopy.text(): String {
    val line = stringResource(resId, *formatArgs.toTypedArray())
    val said = providerDetail?.let { stringResource(R.string.settings_error_provider_said, provider?.displayName.orEmpty(), it) }
    return if (said == null) line else "$line\n$said"
}

/** The [ApiKeyStatus] that [ApiKeyField][com.sanjeevnode.droid_rewrite.presentation.components.ApiKeyField] shows for this state. */
@Composable
fun KeyTestState.toApiKeyStatus(provider: Provider): ApiKeyStatus = when (this) {
    KeyTestState.Idle -> ApiKeyStatus.Idle
    KeyTestState.Testing -> ApiKeyStatus.Testing
    is KeyTestState.Valid -> ApiKeyStatus.Valid(modelCount)
    is KeyTestState.Invalid -> ApiKeyStatus.Invalid(ErrorCopies.keyTest(cause, provider).text())
}

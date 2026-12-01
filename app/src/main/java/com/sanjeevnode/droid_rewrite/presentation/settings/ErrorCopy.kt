package com.sanjeevnode.droid_rewrite.presentation.settings

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.res.stringResource
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import com.sanjeevnode.droid_rewrite.presentation.components.ApiKeyStatus

/** A user-facing message as a string resource and its format arguments, resolved in composition. */
@Immutable
data class ErrorCopy(@param:StringRes val resId: Int, val formatArgs: List<Any> = emptyList())

/**
 * Turns key-test and model-loading failures into plain copy: what happened, then what to do. The provider's own
 * message is shown only for a request the provider refused for another reason (it explains that case best).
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
        return when (cause) {
            null -> ErrorCopy(R.string.settings_error_unknown)
            is RewriteError.InvalidKey -> ErrorCopy(R.string.settings_error_invalid_key, listOf(name))
            is RewriteError.QuotaExceeded -> ErrorCopy(R.string.settings_error_quota, listOf(name))
            is RewriteError.Overloaded -> ErrorCopy(R.string.settings_error_overloaded, listOf(name))
            is RewriteError.Network -> ErrorCopy(R.string.settings_error_network, listOf(name))
            is RewriteError.Timeout -> ErrorCopy(R.string.settings_error_timeout, listOf(name))
            is RewriteError.Server, is RewriteError.EmptyResponse, is RewriteError.Truncated ->
                ErrorCopy(R.string.settings_error_server, listOf(name))
            is RewriteError.BadRequest, is RewriteError.ModelUnavailable ->
                cause.detail?.takeIf { it.isNotBlank() }?.let { ErrorCopy(R.string.settings_error_provider_said, listOf(name, it.trim())) }
                    ?: ErrorCopy(R.string.settings_error_server, listOf(name))
            is RewriteError.StorageReset -> ErrorCopy(R.string.settings_error_storage_reset)
            is RewriteError.MissingKey -> ErrorCopy(R.string.settings_error_missing_key, listOf(name))
            is RewriteError.NoModel -> ErrorCopy(R.string.settings_error_unknown)
        }
    }
}

/** This message as text. */
@Composable
fun ErrorCopy.text(): String = stringResource(resId, *formatArgs.toTypedArray())

/** The [ApiKeyStatus] that [ApiKeyField][com.sanjeevnode.droid_rewrite.presentation.components.ApiKeyField] shows for this state. */
@Composable
fun KeyTestState.toApiKeyStatus(provider: Provider): ApiKeyStatus = when (this) {
    KeyTestState.Idle -> ApiKeyStatus.Idle
    KeyTestState.Testing -> ApiKeyStatus.Testing
    is KeyTestState.Valid -> ApiKeyStatus.Valid(modelCount)
    is KeyTestState.Invalid -> ApiKeyStatus.Invalid(ErrorCopies.keyTest(cause, provider).text())
}

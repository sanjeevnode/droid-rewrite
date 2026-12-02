package com.sanjeevnode.droid_rewrite.domain.model

/**
 * Every way a provider call can fail, in domain terms. The data layer maps HTTP and network failures
 * to these; the presentation layer turns them into friendly copy. [detail] is the provider's own
 * `error.message` (shown under "Details", never as the headline). Messages never contain API keys or user text.
 */
sealed class RewriteError(
    open val provider: Provider?,
    open val detail: String?,
    open val httpStatus: Int?,
) : Exception(detail) {
    /** No key saved for the provider. */
    data class MissingKey(override val provider: Provider) : RewriteError(provider, null, null)

    /** The key was rejected (Gemini reports this as HTTP 400 "API key not valid", others as 401/403). */
    data class InvalidKey(override val provider: Provider, override val detail: String?, override val httpStatus: Int?) :
        RewriteError(provider, detail, httpStatus)

    /** The user has not chosen a model for the provider yet. The app suggests one but never chooses for the user. */
    data class NoModel(override val provider: Provider) : RewriteError(provider, null, null)

    /** HTTP 429: quota or rate limit. */
    data class QuotaExceeded(override val provider: Provider, val model: String?, override val detail: String?) :
        RewriteError(provider, detail, 429)

    /** HTTP 503 (Gemini, OpenAI) or 529 (Anthropic): the model is overloaded. */
    data class Overloaded(override val provider: Provider, val model: String?, override val detail: String?, override val httpStatus: Int?) :
        RewriteError(provider, detail, httpStatus)

    /** HTTP 404: the model is listed but not usable (for example "no longer available to new users"). */
    data class ModelUnavailable(override val provider: Provider, val model: String?, override val detail: String?) :
        RewriteError(provider, detail, 404)

    /** Another 4xx with the provider's message. */
    data class BadRequest(override val provider: Provider, override val detail: String?, override val httpStatus: Int?) :
        RewriteError(provider, detail, httpStatus)

    /** A 5xx other than overload. */
    data class Server(override val provider: Provider, override val detail: String?, override val httpStatus: Int?) :
        RewriteError(provider, detail, httpStatus)

    /** No connection, DNS failure, TLS failure, connection reset. */
    data class Network(override val provider: Provider, override val detail: String?) : RewriteError(provider, detail, null)

    /** No answer within the timeout setting. */
    data class Timeout(override val provider: Provider, val seconds: Int) : RewriteError(provider, null, null)

    /** HTTP 200 with no text. */
    data class EmptyResponse(override val provider: Provider) : RewriteError(provider, null, 200)

    /**
     * The model stopped at its output limit before the rewrite was finished. A cut-off rewrite is never offered as
     * a result (Replace would swap the user's whole selection for part of it), so it fails with this instead.
     */
    data class Truncated(override val provider: Provider, val model: String?) : RewriteError(provider, null, null)

    /** The device's encryption key was lost (for example after a restore) and saved data had to be reset. */
    data object StorageReset : RewriteError(null, null, null) {
        private fun readResolve(): Any = StorageReset
    }
}

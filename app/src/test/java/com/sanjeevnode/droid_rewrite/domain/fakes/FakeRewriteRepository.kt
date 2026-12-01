package com.sanjeevnode.droid_rewrite.domain.fakes

import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.repository.RewriteRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/**
 * Scripted [RewriteRepository]: streams [deltas], then throws [failure] if set. Every call is recorded in
 * [requests]. Set [stream] to take full control of the returned flow.
 */
class FakeRewriteRepository(var deltas: List<String> = listOf("Rewritten text.")) : RewriteRepository {

    /** The arguments of one [rewrite] call. */
    data class Request(
        val provider: Provider,
        val apiKey: String,
        val model: String,
        val systemPrompt: String,
        val text: String,
        val timeoutSeconds: Int,
    )

    val requests = mutableListOf<Request>()

    /** Thrown after [deltas] are emitted. */
    var failure: Throwable? = null

    /** When set, replaces the scripted stream. */
    var stream: (() -> Flow<String>)? = null

    override fun rewrite(
        provider: Provider,
        apiKey: String,
        model: String,
        systemPrompt: String,
        text: String,
        timeoutSeconds: Int,
    ): Flow<String> {
        requests += Request(provider, apiKey, model, systemPrompt, text, timeoutSeconds)
        stream?.let { return it() }
        return flow {
            deltas.forEach { emit(it) }
            failure?.let { throw it }
        }
    }
}

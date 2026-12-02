package com.sanjeevnode.droid_rewrite.data.repository

import com.sanjeevnode.droid_rewrite.data.remote.LlmClient
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test

class RewriteRepositoryImplTest {
    private val gemini = FakeRewriteClient(flowOf("Hel", "lo"))
    private val anthropic = FakeRewriteClient(flowOf("Hi"))
    private val repository = RewriteRepositoryImpl(mapOf(Provider.GEMINI to gemini, Provider.ANTHROPIC to anthropic))

    @Test
    fun streamsFromTheProvidersClientWithTheTimeoutInMillis() = runTest {
        val deltas = repository.rewrite(Provider.GEMINI, "key", "gemini-2.5-flash", "Be plain.", "Some text", timeoutSeconds = 30).toList()

        assertEquals(listOf("Hel", "lo"), deltas)
        assertEquals(listOf(Call("key", "gemini-2.5-flash", "Be plain.", "Some text", 30_000)), gemini.calls)
        assertEquals(emptyList<Call>(), anthropic.calls)
    }

    @Test
    fun picksTheClientOfTheRequestedProvider() = runTest {
        val deltas = repository.rewrite(Provider.ANTHROPIC, "k", "claude-sonnet-4-5", "S", "T", timeoutSeconds = 90).toList()

        assertEquals(listOf("Hi"), deltas)
        assertEquals(90_000, anthropic.calls.single().timeoutMillis)
    }

    @Test
    fun errorsFromTheClientReachTheCollector() = runTest {
        val failing = FakeRewriteClient(flow { throw RewriteError.Timeout(Provider.OPENAI, 15) })
        val repository = RewriteRepositoryImpl(mapOf(Provider.OPENAI to failing))

        try {
            repository.rewrite(Provider.OPENAI, "k", "gpt-5", "S", "T", timeoutSeconds = 15).toList()
            fail("Expected Timeout")
        } catch (e: RewriteError.Timeout) {
            assertEquals(15, e.seconds)
        }
    }

    @Test
    fun nonPositiveTimeoutIsRaisedToOneSecond() = runTest {
        repository.rewrite(Provider.GEMINI, "k", "m", "S", "T", timeoutSeconds = 0).toList()
        assertEquals(1_000, gemini.calls.single().timeoutMillis)
    }

    private data class Call(val apiKey: String, val model: String, val system: String, val text: String, val timeoutMillis: Int)

    private class FakeRewriteClient(private val deltas: Flow<String>) : LlmClient {
        val calls = mutableListOf<Call>()

        override suspend fun listModels(apiKey: String): List<String> = emptyList()

        override fun rewrite(apiKey: String, model: String, system: String, text: String, timeoutMillis: Int): Flow<String> {
            calls += Call(apiKey, model, system, text, timeoutMillis)
            return deltas
        }
    }
}

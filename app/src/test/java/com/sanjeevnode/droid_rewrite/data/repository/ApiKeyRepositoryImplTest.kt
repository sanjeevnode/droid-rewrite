package com.sanjeevnode.droid_rewrite.data.repository

import com.sanjeevnode.droid_rewrite.data.local.containsUtf8
import com.sanjeevnode.droid_rewrite.data.local.testStores
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ApiKeyRepositoryImplTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun noKeysOnFirstRun() = runTest {
        val repository = ApiKeyRepositoryImpl(testStores(tmp.newFolder()).apiKeys)
        assertEquals(emptySet<Provider>(), repository.configuredProviders.first())
        Provider.entries.forEach { assertNull(repository.getKey(it)) }
    }

    @Test
    fun savesTrimmedKeysPerProvider() = runTest {
        val repository = ApiKeyRepositoryImpl(testStores(tmp.newFolder()).apiKeys)
        repository.setKey(Provider.ANTHROPIC, "  sk-ant-123\n")
        repository.setKey(Provider.GEMINI, "AIza-456")
        assertEquals("sk-ant-123", repository.getKey(Provider.ANTHROPIC))
        assertEquals("AIza-456", repository.getKey(Provider.GEMINI))
        assertNull(repository.getKey(Provider.OPENAI))
        assertEquals(listOf(Provider.GEMINI, Provider.ANTHROPIC), repository.configuredProviders.first().toList())
    }

    @Test
    fun replacingAKeyKeepsTheOthers() = runTest {
        val repository = ApiKeyRepositoryImpl(testStores(tmp.newFolder()).apiKeys)
        repository.setKey(Provider.OPENAI, "old")
        repository.setKey(Provider.GEMINI, "g")
        repository.setKey(Provider.OPENAI, "new")
        assertEquals("new", repository.getKey(Provider.OPENAI))
        assertEquals("g", repository.getKey(Provider.GEMINI))
    }

    @Test
    fun nullOrBlankRemovesTheKey() = runTest {
        val repository = ApiKeyRepositoryImpl(testStores(tmp.newFolder()).apiKeys)
        repository.setKey(Provider.OPENAI, "sk-1")
        repository.setKey(Provider.GEMINI, "g-1")
        repository.setKey(Provider.OPENAI, null)
        assertNull(repository.getKey(Provider.OPENAI))
        repository.setKey(Provider.GEMINI, "   ")
        assertNull(repository.getKey(Provider.GEMINI))
        assertEquals(emptySet<Provider>(), repository.configuredProviders.first())
    }

    @Test
    fun keyFileHoldsNoPlaintextKey() = runTest {
        val directory = tmp.newFolder()
        ApiKeyRepositoryImpl(testStores(directory).apiKeys).setKey(Provider.OPENAI, "sk-proj-SECRETVALUE")
        val bytes = directory.resolve("keys.enc").readBytes()
        assertFalse(bytes.containsUtf8("SECRETVALUE"))
    }

    @Test
    fun configuredProvidersFollowsChangesAndSkipsRepeats() = runTest {
        val repository = ApiKeyRepositoryImpl(testStores(tmp.newFolder()).apiKeys)
        val seen = mutableListOf<Set<Provider>>()
        backgroundScope.launch { repository.configuredProviders.toList(seen) }
        runCurrent()
        repository.setKey(Provider.OPENAI, "sk-1")
        runCurrent()
        repository.setKey(Provider.OPENAI, "sk-2")
        runCurrent()
        repository.setKey(Provider.GEMINI, "g-1")
        runCurrent()
        repository.setKey(Provider.OPENAI, null)
        runCurrent()
        assertEquals(
            listOf(emptySet(), setOf(Provider.OPENAI), setOf(Provider.GEMINI, Provider.OPENAI), setOf(Provider.GEMINI)),
            seen,
        )
    }
}

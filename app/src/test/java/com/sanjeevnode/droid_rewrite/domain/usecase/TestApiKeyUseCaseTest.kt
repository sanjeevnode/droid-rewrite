package com.sanjeevnode.droid_rewrite.domain.usecase

import com.sanjeevnode.droid_rewrite.domain.fakes.FakeApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TestApiKeyUseCaseTest {

    private val claudeModels = listOf("claude-haiku-5-5", "claude-opus-5-5", "claude-sonnet-5-5", "claude-fable-5-2", "claude-sonnet-4-5-20250929")

    private val settings = FakeSettingsRepository()
    private val keys = FakeApiKeyRepository()
    private val models = FakeModelRepository(remote = mapOf(Provider.ANTHROPIC to claudeModels))
    private val testKey = TestApiKeyUseCase(settings, keys, models)

    @Test
    fun workingKeyIsTrimmedSavedAndReturnsModelCount() = runTest {
        val count = testKey(Provider.ANTHROPIC, "  sk-ant-test \n")

        assertEquals(claudeModels.size, count)
        assertEquals(listOf(Provider.ANTHROPIC to "sk-ant-test"), models.refreshes)
        assertEquals("sk-ant-test", keys.savedKey(Provider.ANTHROPIC))
        assertEquals(claudeModels, models.cachedNow(Provider.ANTHROPIC))
    }

    @Test
    fun workingKeySelectsDefaultModelWhenNoneIsSelected() = runTest {
        testKey(Provider.ANTHROPIC, "sk-ant-test")

        assertEquals(mapOf(Provider.ANTHROPIC to "claude-fable-5-2"), settings.current.selectedModels)
    }

    @Test
    fun workingKeyKeepsSelectedModel() = runTest {
        settings.update { it.copy(selectedModels = mapOf(Provider.ANTHROPIC to "claude-sonnet-5-5")) }

        testKey(Provider.ANTHROPIC, "sk-ant-test")

        assertEquals(mapOf(Provider.ANTHROPIC to "claude-sonnet-5-5"), settings.current.selectedModels)
    }

    @Test
    fun workingKeyWithNoModelsIsSavedWithoutSelection() = runTest {
        models.remote = emptyMap()

        assertEquals(0, testKey(Provider.ANTHROPIC, "sk-ant-test"))
        assertEquals("sk-ant-test", keys.savedKey(Provider.ANTHROPIC))
        assertTrue(settings.current.selectedModels.isEmpty())
    }

    @Test
    fun failingKeyIsNotSavedAndErrorIsRethrown() = runTest {
        val invalid = RewriteError.InvalidKey(Provider.ANTHROPIC, "invalid x-api-key", 401)
        models.failure = invalid

        val error = runCatching { testKey(Provider.ANTHROPIC, "sk-ant-wrong") }.exceptionOrNull()

        assertSame(invalid, error)
        assertTrue(keys.saves.isEmpty())
        assertNull(keys.savedKey(Provider.ANTHROPIC))
        assertTrue(models.cachedNow(Provider.ANTHROPIC).isEmpty())
        assertTrue(settings.current.selectedModels.isEmpty())
    }

    @Test
    fun failingKeyKeepsThePreviousKey() = runTest {
        keys.setKey(Provider.ANTHROPIC, "sk-ant-old")
        models.failure = RewriteError.Network(Provider.ANTHROPIC, "timeout")

        runCatching { testKey(Provider.ANTHROPIC, "sk-ant-new") }

        assertEquals("sk-ant-old", keys.savedKey(Provider.ANTHROPIC))
    }

    @Test
    fun blankKeyFailsWithoutLoading() = runTest {
        val error = runCatching { testKey(Provider.ANTHROPIC, "   ") }.exceptionOrNull()

        assertEquals(RewriteError.MissingKey(Provider.ANTHROPIC), error)
        assertTrue(models.refreshes.isEmpty())
        assertTrue(keys.saves.isEmpty())
    }
}

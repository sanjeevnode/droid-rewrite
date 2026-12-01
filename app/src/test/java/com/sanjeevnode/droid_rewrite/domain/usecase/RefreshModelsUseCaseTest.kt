package com.sanjeevnode.droid_rewrite.domain.usecase

import com.sanjeevnode.droid_rewrite.domain.fakes.FakeApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RefreshModelsUseCaseTest {

    private val openAiModels = listOf("gpt-4.1", "gpt-5", "gpt-5-mini", "o3")

    private val settings = FakeSettingsRepository()
    private val keys = FakeApiKeyRepository(mapOf(Provider.OPENAI to "openai-key"))
    private val models = FakeModelRepository(remote = mapOf(Provider.OPENAI to openAiModels))
    private val refresh = RefreshModelsUseCase(settings, keys, models)

    @Test
    fun loadsWithSavedKeyAndReturnsTheList() = runTest {
        val list = refresh(Provider.OPENAI)

        assertEquals(openAiModels, list)
        assertEquals(listOf(Provider.OPENAI to "openai-key"), models.refreshes)
        assertEquals(openAiModels, models.cachedNow(Provider.OPENAI))
    }

    @Test
    fun selectsDefaultModelWhenNoneIsSelected() = runTest {
        refresh(Provider.OPENAI)

        assertEquals(mapOf(Provider.OPENAI to "gpt-5"), settings.current.selectedModels)
    }

    @Test
    fun keepsSelectedModel() = runTest {
        settings.update { it.copy(selectedModels = mapOf(Provider.OPENAI to "gpt-4.1", Provider.GEMINI to "gemini-3.5-flash")) }

        refresh(Provider.OPENAI)

        assertEquals(mapOf(Provider.OPENAI to "gpt-4.1", Provider.GEMINI to "gemini-3.5-flash"), settings.current.selectedModels)
    }

    @Test
    fun replacesBlankSelectedModel() = runTest {
        settings.update { it.copy(selectedModels = mapOf(Provider.OPENAI to "")) }

        refresh(Provider.OPENAI)

        assertEquals("gpt-5", settings.current.selectedModels[Provider.OPENAI])
    }

    @Test
    fun emptyListSelectsNothing() = runTest {
        models.remote = mapOf(Provider.OPENAI to emptyList())

        assertEquals(emptyList<String>(), refresh(Provider.OPENAI))
        assertTrue(settings.current.selectedModels.isEmpty())
    }

    @Test
    fun missingKeyFailsWithoutLoading() = runTest {
        val error = runCatching { refresh(Provider.GEMINI) }.exceptionOrNull()

        assertEquals(RewriteError.MissingKey(Provider.GEMINI), error)
        assertTrue(models.refreshes.isEmpty())
    }

    @Test
    fun blankSavedKeyCountsAsMissing() = runTest {
        val blankKeys = FakeApiKeyRepository(mapOf(Provider.OPENAI to "  "))

        val error = runCatching { RefreshModelsUseCase(settings, blankKeys, models)(Provider.OPENAI) }.exceptionOrNull()

        assertEquals(RewriteError.MissingKey(Provider.OPENAI), error)
        assertTrue(models.refreshes.isEmpty())
    }

    @Test
    fun loadErrorPropagatesAndChangesNothing() = runTest {
        val failure = RewriteError.Network(Provider.OPENAI, "Unable to resolve host")
        models.setCached(Provider.OPENAI, listOf("gpt-4o"))
        models.failure = failure

        val error = runCatching { refresh(Provider.OPENAI) }.exceptionOrNull()

        assertSame(failure, error)
        assertEquals(listOf("gpt-4o"), models.cachedNow(Provider.OPENAI))
        assertTrue(settings.current.selectedModels.isEmpty())
    }
}

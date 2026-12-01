package com.sanjeevnode.droid_rewrite.domain.usecase

import com.sanjeevnode.droid_rewrite.domain.fakes.FakeApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeHistoryRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakePersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeRewriteRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RewriteWithDraftTest {
    private val settings = FakeSettingsRepository(AppSettings(selectedModels = mapOf(Provider.GEMINI to "gemini-3.5-flash")))
    private val keys = FakeApiKeyRepository()
    private val rewrite = FakeRewriteRepository()
    private val history = FakeHistoryRepository()
    private val useCase = RewriteTextUseCase(settings, FakePersonalityRepository(), keys, FakeModelRepository(), rewrite, history)

    @Test
    fun usesTheDraftPromptAndSavesNoHistory() = runTest {
        keys.setKey(Provider.GEMINI, "test-key")
        rewrite.deltas = listOf("Short.")
        val draft = Personality(id = "draft", name = "Draft", icon = "bolt", prompt = "Be brief.")

        val emissions = useCase.withDraft("A long sentence.", draft).toList()

        assertEquals(RewriteProgress.Completed("Short."), emissions.last())
        assertEquals("Be brief.", rewrite.requests.single().systemPrompt)
        assertTrue(history.entries.value.isEmpty())
    }
}

package com.sanjeevnode.droid_rewrite.domain.usecase

import com.sanjeevnode.droid_rewrite.domain.fakes.FakePersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeletePersonalityUseCaseTest {
    private val personalities = FakePersonalityRepository()
    private val settings = FakeSettingsRepository()
    private val delete = DeletePersonalityUseCase(personalities, settings)

    @Test
    fun deletingTheActivePersonalityMakesTheBuiltInActive() = runTest {
        settings.update { it.copy(activePersonalityId = "starter-shorter") }

        assertTrue(delete("starter-shorter"))

        assertNull(personalities.get("starter-shorter"))
        assertEquals(DefaultPersonalities.PLAIN_ENGLISH_ID, settings.settings.first().activePersonalityId)
    }

    @Test
    fun deletingAnInactivePersonalityKeepsTheActiveOne() = runTest {
        settings.update { it.copy(activePersonalityId = "starter-professional") }

        assertTrue(delete("starter-shorter"))

        assertEquals("starter-professional", settings.settings.first().activePersonalityId)
    }

    @Test
    fun theBuiltInCannotBeDeleted() = runTest {
        assertFalse(delete(DefaultPersonalities.PLAIN_ENGLISH_ID))
        assertEquals(DefaultPersonalities.plainEnglish, personalities.get(DefaultPersonalities.PLAIN_ENGLISH_ID))
    }
}

package com.sanjeevnode.droid_rewrite.domain.usecase

import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.repository.PersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository

/**
 * Deletes a personality and keeps settings consistent: when the deleted one was active, the built-in
 * "Plain English (STE)" becomes active. The built-in itself cannot be deleted (returns false).
 */
class DeletePersonalityUseCase(
    private val personalities: PersonalityRepository,
    private val settings: SettingsRepository,
) {
    suspend operator fun invoke(id: String): Boolean {
        val deleted = personalities.delete(id)
        if (deleted) {
            settings.update { current ->
                if (current.activePersonalityId == id) current.copy(activePersonalityId = DefaultPersonalities.PLAIN_ENGLISH_ID) else current
            }
        }
        return deleted
    }
}

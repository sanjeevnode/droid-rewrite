package com.sanjeevnode.droid_rewrite.presentation.personalities

import com.sanjeevnode.droid_rewrite.domain.fakes.FakePersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.repository.PersonalityRepository
import kotlinx.coroutines.flow.StateFlow
import java.io.IOException

/** A [FakePersonalityRepository] whose writes throw while [failWrites] is true, like a full disk would. */
class FailingPersonalityRepository(private val delegate: FakePersonalityRepository = FakePersonalityRepository()) :
    PersonalityRepository by delegate {

    var failWrites = false

    override val personalities: StateFlow<List<Personality>> get() = delegate.personalities

    private fun failIfAsked() {
        if (failWrites) throw IOException("No space left on device")
    }

    override suspend fun upsert(personality: Personality) {
        failIfAsked()
        delegate.upsert(personality)
    }

    override suspend fun duplicate(id: String) = failIfAsked().let { delegate.duplicate(id) }

    override suspend fun delete(id: String) = failIfAsked().let { delegate.delete(id) }

    override suspend fun reorder(orderedIds: List<String>) {
        failIfAsked()
        delegate.reorder(orderedIds)
    }

    override suspend fun resetBuiltIn() {
        failIfAsked()
        delegate.resetBuiltIn()
    }
}

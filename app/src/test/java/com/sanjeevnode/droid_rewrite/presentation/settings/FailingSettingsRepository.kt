package com.sanjeevnode.droid_rewrite.presentation.settings

import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import java.io.IOException

/** A [SettingsRepository] that reads like [delegate] but fails every write while [failWrites] is true. */
class FailingSettingsRepository(val delegate: FakeSettingsRepository = FakeSettingsRepository()) : SettingsRepository by delegate {
    var failWrites = true

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        if (failWrites) throw IOException("No space left on device")
        delegate.update(transform)
    }
}

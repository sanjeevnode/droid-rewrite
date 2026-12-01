package com.sanjeevnode.droid_rewrite.domain.fakes

import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** In-memory [SettingsRepository]. */
class FakeSettingsRepository(initial: AppSettings = AppSettings()) : SettingsRepository {
    private val state = MutableStateFlow(initial)

    override val settings: StateFlow<AppSettings> = state

    /** The current settings, for assertions. */
    val current: AppSettings get() = state.value

    override suspend fun update(transform: (AppSettings) -> AppSettings) = state.update(transform)
}

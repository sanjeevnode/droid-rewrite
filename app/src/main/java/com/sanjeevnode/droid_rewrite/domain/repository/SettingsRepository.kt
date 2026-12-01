package com.sanjeevnode.droid_rewrite.domain.repository

import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    /** Current settings; emits defaults on first run. */
    val settings: Flow<AppSettings>

    /** Atomically replaces the settings with [transform] applied to the current value. */
    suspend fun update(transform: (AppSettings) -> AppSettings)
}

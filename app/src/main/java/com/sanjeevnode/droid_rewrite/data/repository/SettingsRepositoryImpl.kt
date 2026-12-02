package com.sanjeevnode.droid_rewrite.data.repository

import androidx.datastore.core.DataStore
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow

/** [SettingsRepository] backed by the encrypted settings store. */
class SettingsRepositoryImpl(private val store: DataStore<AppSettings>) : SettingsRepository {

    override val settings: Flow<AppSettings> = store.data

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        store.updateData { current -> transform(current) }
    }
}

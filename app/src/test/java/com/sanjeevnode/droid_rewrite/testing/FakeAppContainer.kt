package com.sanjeevnode.droid_rewrite.testing

import com.sanjeevnode.droid_rewrite.di.AppContainer
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeHistoryRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeModelRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakePersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeRewriteRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeSettingsRepository
import com.sanjeevnode.droid_rewrite.domain.fakes.FakeStorageResetter
import com.sanjeevnode.droid_rewrite.domain.model.StorageStatus
import com.sanjeevnode.droid_rewrite.domain.repository.ApiKeyRepository
import com.sanjeevnode.droid_rewrite.domain.repository.HistoryRepository
import com.sanjeevnode.droid_rewrite.domain.repository.ModelRepository
import com.sanjeevnode.droid_rewrite.domain.repository.PersonalityRepository
import com.sanjeevnode.droid_rewrite.domain.repository.RewriteRepository
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.domain.repository.StorageResetter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * An [AppContainer] on the in-memory domain fakes: no Keystore, no DataStore files, no network. Tests set the
 * fakes up (keys, settings, the scripted rewrite) before they start an activity.
 */
class FakeAppContainer : AppContainer() {
    val settings = FakeSettingsRepository()
    val personalities = FakePersonalityRepository()
    val history = FakeHistoryRepository()
    val apiKeys = FakeApiKeyRepository()
    val models = FakeModelRepository()
    val rewrite = FakeRewriteRepository()

    private val storageResetState = MutableStateFlow(false)

    override val storageReset: StateFlow<Boolean> = storageResetState.asStateFlow()

    override fun acknowledgeStorageReset() {
        storageResetState.value = false
    }

    /** What [storageStatus] reports; tests set it to show the "can't open your data" states. */
    val storageStatusState = MutableStateFlow(StorageStatus.AVAILABLE)

    override val storageStatus: StateFlow<StorageStatus> = storageStatusState.asStateFlow()

    val resetter = FakeStorageResetter()

    override val storageResetter: StorageResetter get() = resetter

    /** When set before an activity starts, replaces [settings]: for example settings that never load. */
    var settingsOverride: SettingsRepository? = null

    override val settingsRepository: SettingsRepository get() = settingsOverride ?: settings
    override val personalityRepository: PersonalityRepository get() = personalities
    override val historyRepository: HistoryRepository get() = history
    override val apiKeyRepository: ApiKeyRepository get() = apiKeys
    override val modelRepository: ModelRepository get() = models
    override val rewriteRepository: RewriteRepository get() = rewrite
}

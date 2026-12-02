package com.sanjeevnode.droid_rewrite.data.repository

import com.sanjeevnode.droid_rewrite.data.local.softwareCipher
import com.sanjeevnode.droid_rewrite.data.local.testStores
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SettingsRepositoryImplTest {
    @get:Rule val tmp = TemporaryFolder()

    @Test
    fun emitsDefaultsOnFirstRun() = runTest {
        val repository = SettingsRepositoryImpl(testStores(tmp.newFolder()).settings)
        assertEquals(AppSettings(), repository.settings.first())
    }

    @Test
    fun updateAppliesTheTransformToTheCurrentValue() = runTest {
        val repository = SettingsRepositoryImpl(testStores(tmp.newFolder()).settings)
        repository.update { it.copy(activeProvider = Provider.OPENAI) }
        repository.update { it.copy(themeMode = ThemeMode.DARK, selectedModels = it.selectedModels + (Provider.OPENAI to "openai-model-a")) }
        assertEquals(
            AppSettings(activeProvider = Provider.OPENAI, themeMode = ThemeMode.DARK, selectedModels = mapOf(Provider.OPENAI to "openai-model-a")),
            repository.settings.first(),
        )
    }

    @Test
    fun concurrentUpdatesAreAtomic() = runTest {
        val repository = SettingsRepositoryImpl(testStores(tmp.newFolder()).settings)
        List(10) { launch { repository.update { it.copy(timeoutSeconds = it.timeoutSeconds + 1) } } }.joinAll()
        assertEquals(AppSettings.DEFAULT_TIMEOUT_SECONDS + 10, repository.settings.first().timeoutSeconds)
    }

    @Test
    fun settingsSurviveReopening() = runTest {
        val directory = tmp.newFolder()
        val cipher = softwareCipher()
        SettingsRepositoryImpl(testStores(directory, cipher).settings).update { it.copy(onboardingCompleted = true) }
        val copy = tmp.newFolder().also { directory.copyRecursively(it, overwrite = true) }
        assertEquals(true, SettingsRepositoryImpl(testStores(copy, cipher).settings).settings.first().onboardingCompleted)
    }
}

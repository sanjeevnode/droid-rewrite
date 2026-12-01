package com.sanjeevnode.droid_rewrite.presentation.rewrite

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.AppSettings
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.StorageStatus
import com.sanjeevnode.droid_rewrite.domain.repository.SettingsRepository
import com.sanjeevnode.droid_rewrite.presentation.main.MainActivity
import com.sanjeevnode.droid_rewrite.presentation.navigation.MainIntentExtras
import com.sanjeevnode.droid_rewrite.testing.TestRewriteApplication
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.IOException

/**
 * The real RewriteActivity on the in-memory fakes, started the way Android starts it from the text-selection
 * menu: the result streams in, Replace hands it back to the source app, and every other way out cancels.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = TestRewriteApplication::class)
class RewriteActivityTest {
    @get:Rule val compose = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val fakes get() = TestRewriteApplication.fakes
    private var scenario: ActivityScenario<RewriteActivity>? = null

    @Before
    fun setUp() = runBlocking {
        fakes.apiKeys.setKey(Provider.GEMINI, "gemini-key")
        fakes.settings.update { it.copy(selectedModels = mapOf(Provider.GEMINI to MODEL)) }
        fakes.rewrite.deltas = listOf("Can you send ", "the report?")
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    private fun launch(readOnly: Boolean): ActivityScenario<RewriteActivity> {
        val intent = Intent(context, RewriteActivity::class.java)
            .setAction(Intent.ACTION_PROCESS_TEXT)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_PROCESS_TEXT, ORIGINAL)
            .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, readOnly)
        return ActivityScenario.launchActivityForResult<RewriteActivity>(intent).also { scenario = it }
    }

    private fun awaitResult() {
        compose.waitUntil(TIMEOUT_MILLIS) { compose.onAllNodes(hasText(RESULT)).fetchSemanticsNodes().isNotEmpty() }
    }

    /**
     * Waits for the sheet to animate away and the activity to finish with its result. (Robolectric keeps a
     * finished activity resumed, so this waits for finishing, not for destroyed.)
     */
    private fun awaitFinishing(scenario: ActivityScenario<RewriteActivity>) {
        compose.waitUntil(TIMEOUT_MILLIS) {
            var finishing = false
            scenario.onActivity { finishing = it.isFinishing }
            finishing
        }
    }

    @Test
    fun openSettingsBringsTheAppsTaskForwardWithoutClearingIt() {
        val intent = RewriteActivity.openSettingsIntent(context)

        assertEquals(MainActivity::class.java.name, intent.component?.className)
        assertEquals(MainIntentExtras.OPEN_SETTINGS, intent.getStringExtra(MainIntentExtras.OPEN))
        val flags = intent.flags
        assertTrue(flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        // The MainActivity already running gets the request in onNewIntent, keeping onboarding or an unsaved edit.
        assertTrue(flags and Intent.FLAG_ACTIVITY_CLEAR_TOP != 0)
        assertTrue(flags and Intent.FLAG_ACTIVITY_SINGLE_TOP != 0)
        assertEquals(0, flags and Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }

    @Test
    fun anEditableSelectionStreamsTheResultAndReplaceSendsItBack() {
        val scenario = launch(readOnly = false)
        awaitResult()

        assertEquals(ORIGINAL, fakes.rewrite.requests.single().text)
        assertEquals(MODEL, fakes.rewrite.requests.single().model)
        compose.onNodeWithTag(RewriteSheetTags.PRIMARY_ACTION).assertTextEquals(context.getString(R.string.rewrite_replace))
        compose.onNodeWithTag(RewriteSheetTags.PRIMARY_ACTION).performClick()
        awaitFinishing(scenario)

        val result = scenario.result
        assertEquals(Activity.RESULT_OK, result.resultCode)
        assertEquals(RESULT, result.resultData?.getStringExtra(Intent.EXTRA_PROCESS_TEXT))
        // The caller is this app (as onboarding's "Try it" is), so the replacement is recorded for it.
        assertEquals(RESULT, fakes.inAppReplacement.value?.text)
    }

    @Test
    fun aReadOnlySelectionHasNoReplace() {
        launch(readOnly = true)
        awaitResult()

        compose.onNodeWithText(context.getString(R.string.rewrite_replace)).assertDoesNotExist()
        compose.onNodeWithText(context.getString(R.string.rewrite_read_only_note)).assertExists()
        compose.onNodeWithTag(RewriteSheetTags.PRIMARY_ACTION).assertTextEquals(context.getString(R.string.rewrite_copy))
    }

    @Test
    fun aCallerThatExpectsNoResultGetsCopyInsteadOfReplace() {
        val intent = Intent(context, RewriteActivity::class.java)
            .setAction(Intent.ACTION_PROCESS_TEXT)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_PROCESS_TEXT, ORIGINAL)
            .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)
        scenario = ActivityScenario.launch(intent)
        awaitResult()

        compose.onNodeWithText(context.getString(R.string.rewrite_replace)).assertDoesNotExist()
        compose.onNodeWithTag(RewriteSheetTags.PRIMARY_ACTION).assertTextEquals(context.getString(R.string.rewrite_copy))
    }

    /** Settings that never load, as while the store waits for a key store that does not answer. */
    private fun lockSettings() {
        fakes.settingsOverride = object : SettingsRepository {
            override val settings: Flow<AppSettings> = flow { awaitCancellation() }
            override suspend fun update(transform: (AppSettings) -> AppSettings) = throw IOException("Store unavailable")
        }
    }

    private fun awaitText(text: String) {
        compose.waitUntil(TIMEOUT_MILLIS) { compose.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun whenSavedDataCannotBeOpenedTheSheetSaysSoAndOpensTheApp() {
        lockSettings()
        fakes.storageStatusState.value = StorageStatus.UNAVAILABLE
        val scenario = launch(readOnly = false)

        awaitText(context.getString(R.string.rewrite_storage_unavailable_title))
        compose.onNodeWithText(context.getString(R.string.rewrite_open_app)).performClick()
        awaitFinishing(scenario)

        assertEquals(Activity.RESULT_CANCELED, scenario.result.resultCode)
        assertTrue(fakes.rewrite.requests.isEmpty())
        val opened = shadowOf(ApplicationProvider.getApplicationContext<Application>()).nextStartedActivity
        assertEquals(MainActivity::class.java.name, opened.component?.className)
        assertTrue(opened.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertNull(opened.getStringExtra(MainIntentExtras.OPEN))
    }

    @Test
    fun aSheetWaitingForItsDataShowsTheNoticeOnceStorageIsUnavailable() {
        lockSettings()
        launch(readOnly = false)
        compose.waitForIdle()
        compose.onNodeWithText(context.getString(R.string.rewrite_storage_unavailable_title)).assertDoesNotExist()

        fakes.storageStatusState.value = StorageStatus.UNAVAILABLE

        awaitText(context.getString(R.string.rewrite_storage_unavailable_title))
    }

    @Test
    fun dismissingTheSheetCancels() {
        val scenario = launch(readOnly = false)
        awaitResult()

        compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss)).performSemanticsAction(SemanticsActions.Dismiss)
        awaitFinishing(scenario)

        assertEquals(Activity.RESULT_CANCELED, scenario.result.resultCode)
        assertNull(scenario.result.resultData?.getStringExtra(Intent.EXTRA_PROCESS_TEXT))
    }

    private companion object {
        const val ORIGINAL = "can u send me the report"
        const val RESULT = "Can you send the report?"
        const val MODEL = "gemini-3.8-flash-lite"
        const val TIMEOUT_MILLIS = 5_000L
    }
}

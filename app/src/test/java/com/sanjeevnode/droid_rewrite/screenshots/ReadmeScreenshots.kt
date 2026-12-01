package com.sanjeevnode.droid_rewrite.screenshots

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.HistoryEntry
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.domain.text.WordDiff
import com.sanjeevnode.droid_rewrite.presentation.main.MainActivity
import com.sanjeevnode.droid_rewrite.presentation.rewrite.RewriteSheetContent
import com.sanjeevnode.droid_rewrite.presentation.rewrite.RewriteSheetEvents
import com.sanjeevnode.droid_rewrite.presentation.rewrite.RewriteUiState
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteAlpha
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import com.sanjeevnode.droid_rewrite.testing.TestRewriteApplication
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the README's screenshots into `docs/screenshots/`, with [ReadmeSheetScreenshots] (the filter matches both).
 * It runs only when a directory is given, so CI skips it:
 *
 * ./gradlew :app:testDebugUnitTest --rerun --tests '*Readme*' -PscreenshotsDir=docs/screenshots
 *
 * `--rerun` matters: the images are not declared task outputs, so an up-to-date or cached test task writes nothing.
 *
 * The main screens are the real [MainActivity] on the in-memory fakes. The sheet is the real [RewriteSheetContent]
 * on its sheet surface over a plain stand-in for another app, since Robolectric cannot draw a second window.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestRewriteApplication::class, qualifiers = "w400dp-h860dp-xhdpi")
class ReadmeScreenshots {

    /** Main-app shots: the activity is launched by the test. */
    @get:Rule val activityRule = createEmptyComposeRule()

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var scenario: ActivityScenario<MainActivity>? = null
    private lateinit var outDir: File

    @Before
    fun setUp() {
        val dir = System.getProperty(DIR_PROPERTY)
        assumeTrue("Pass -PscreenshotsDir to render the README screenshots", !dir.isNullOrBlank())
        outDir = File(dir!!).apply { mkdirs() }
    }

    @After
    fun tearDown() {
        scenario?.close()
    }

    @Test fun homeLight() = mainScreen(ThemeMode.LIGHT, tab = null, name = "home-light")

    @Test fun homeDark() = mainScreen(ThemeMode.DARK, tab = null, name = "home-dark")

    @Test fun personalitiesLight() = mainScreen(ThemeMode.LIGHT, R.string.main_tab_personalities, "personalities-light")

    @Test fun personalitiesDark() = mainScreen(ThemeMode.DARK, R.string.main_tab_personalities, "personalities-dark")

    @Test fun settingsLight() = mainScreen(ThemeMode.LIGHT, R.string.main_tab_settings, "settings-light")

    @Test fun settingsDark() = mainScreen(ThemeMode.DARK, R.string.main_tab_settings, "settings-dark")

    private fun mainScreen(theme: ThemeMode, tab: Int?, name: String) {
        seed(theme)
        scenario = ActivityScenario.launch(Intent(context, MainActivity::class.java))
        awaitText(context.getString(R.string.home_try_it))
        if (tab != null) {
            val label = context.getString(tab)
            activityRule.onAllNodes(hasText(label))[0].performClick()
            activityRule.waitForIdle()
        }
        settle()
        save(activityRule.onRoot().captureToImage().asAndroidBitmap(), name)
    }

    private fun seed(theme: ThemeMode) = runBlocking {
        val fakes = TestRewriteApplication.fakes
        fakes.settings.update {
            it.copy(
                onboardingCompleted = true,
                themeMode = theme,
                activeProvider = Provider.GEMINI,
                selectedModels = mapOf(Provider.GEMINI to GEMINI_MODEL, Provider.ANTHROPIC to "claude-haiku-5-5"),
            )
        }
        fakes.apiKeys.setKey(Provider.GEMINI, "sample-key-for-screenshots")
        fakes.apiKeys.setKey(Provider.ANTHROPIC, "sample-key-for-screenshots")
        fakes.models.setCached(Provider.GEMINI, listOf(GEMINI_MODEL, "gemini-3.8-flash", "gemini-3.8-pro"))
        fakes.models.setCached(Provider.ANTHROPIC, listOf("claude-haiku-5-5", "claude-sonnet-5-5", "claude-opus-5-5"))
        val now = System.currentTimeMillis()
        history(now).reversed().forEach { fakes.history.add(it) }
    }

    private fun history(now: Long) = listOf(
        HistoryEntry(
            id = "1",
            original = ORIGINAL,
            result = RESULT,
            personalityName = DefaultPersonalities.plainEnglish.name,
            personalityIcon = DefaultPersonalities.plainEnglish.icon,
            provider = Provider.GEMINI,
            model = GEMINI_MODEL,
            timestampMillis = now - 4 * MINUTE,
        ),
        HistoryEntry(
            id = "2",
            original = "The meeting has been moved to a later time due to the fact that several people are unable to attend.",
            result = "We moved the meeting to a later time because several people cannot attend.",
            personalityName = "Shorter",
            personalityIcon = "content_cut",
            provider = Provider.ANTHROPIC,
            model = "claude-haiku-5-5",
            timestampMillis = now - 52 * MINUTE,
        ),
        HistoryEntry(
            id = "3",
            original = "thanks so much for helping me move last weekend, you guys are the best",
            result = "Thank you so much for helping me move last weekend. You are the best.",
            personalityName = "Fix grammar only",
            personalityIcon = "spellcheck",
            provider = Provider.GEMINI,
            model = GEMINI_MODEL,
            timestampMillis = now - 26 * HOUR,
        ),
    )

    private fun awaitText(text: String) {
        activityRule.waitUntil(TIMEOUT_MILLIS) { activityRule.onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty() }
    }

    /** Lets enter transitions and the first frames of looping animations finish before the capture. */
    private fun settle() {
        activityRule.waitForIdle()
        activityRule.mainClock.advanceTimeBy(SETTLE_MILLIS)
        activityRule.waitForIdle()
    }

    private fun save(bitmap: Bitmap, name: String) {
        File(outDir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, PNG_QUALITY, it) }
    }

    private companion object {
        const val DIR_PROPERTY = "rewrite.screenshots.dir"
        const val GEMINI_MODEL = "gemini-3.8-flash-lite"
        const val ORIGINAL = "hey can u send me the report by tmrw, need it for the meeting thx"
        const val RESULT = "Hi, can you send me the report by tomorrow? I need it for the meeting. Thanks."
        const val MINUTE = 60_000L
        const val HOUR = 60 * MINUTE
        const val TIMEOUT_MILLIS = 10_000L
        const val SETTLE_MILLIS = 1_500L
        const val PNG_QUALITY = 100
    }
}

/** The rewrite sheet over another app, in light and dark. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w400dp-h860dp-xhdpi")
class ReadmeSheetScreenshots {
    @get:Rule val compose = createComposeRule()

    private lateinit var outDir: File

    @Before
    fun setUp() {
        val dir = System.getProperty("rewrite.screenshots.dir")
        assumeTrue("Pass -PscreenshotsDir to render the README screenshots", !dir.isNullOrBlank())
        outDir = File(dir!!).apply { mkdirs() }
    }

    @Test fun sheetLight() = sheet(ThemeMode.LIGHT, compare = false, name = "sheet-result-light")

    @Test fun sheetDark() = sheet(ThemeMode.DARK, compare = false, name = "sheet-result-dark")

    @Test fun compareLight() = sheet(ThemeMode.LIGHT, compare = true, name = "sheet-compare-light")

    @Test fun compareDark() = sheet(ThemeMode.DARK, compare = true, name = "sheet-compare-dark")

    @OptIn(ExperimentalMaterial3Api::class)
    private fun sheet(theme: ThemeMode, compare: Boolean, name: String) {
        val state = RewriteUiState.Result(
            original = ORIGINAL,
            text = RESULT,
            streaming = false,
            personality = DefaultPersonalities.plainEnglish,
            modelId = "gemini-3.8-flash-lite",
            personalities = DefaultPersonalities.initial,
            editable = true,
            showReadOnlyNote = false,
            compare = compare,
            diff = if (compare) WordDiff.diff(ORIGINAL, RESULT) else null,
        )
        compose.setContent {
            RewriteTheme(themeMode = theme) {
                Box(Modifier.fillMaxSize()) {
                    OtherApp()
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.scrim.copy(alpha = RewriteAlpha.SCRIM)))
                    Surface(
                        modifier = Modifier.align(Alignment.BottomCenter).widthIn(max = RewriteDimens.sheetMaxWidth).fillMaxWidth(),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        shape = RewriteShapes.sheet,
                    ) {
                        Column(Modifier.padding(bottom = 16.dp)) {
                            BottomSheetDefaults.DragHandle(
                                modifier = Modifier.align(Alignment.CenterHorizontally),
                                width = 32.dp,
                                height = 4.dp,
                                shape = RectangleShape,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                            )
                            RewriteSheetContent(state = state, events = NoEvents)
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(1_500L)
        compose.waitForIdle()
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        File(outDir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** A plain, unbranded chat screen with a draft being written: the app Rewrite opens over. */
    @Composable
    private fun OtherApp() {
        val scheme = MaterialTheme.colorScheme
        Column(Modifier.fillMaxSize().background(scheme.surface)) {
            Row(
                Modifier.fillMaxWidth().background(scheme.surfaceContainer).padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.size(36.dp).background(scheme.secondaryContainer, RewriteShapes.sm))
                Spacer(Modifier.size(12.dp))
                Column {
                    Text("Asha", style = MaterialTheme.typography.titleMedium, color = scheme.onSurface)
                    Text("online", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Bubble("Are we still on for the review tomorrow?", mine = false)
                Bubble("Yes. 10 am, room 4.", mine = true)
                Bubble("Great. Could you share the report before then?", mine = false)
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier.fillMaxWidth().padding(12.dp).background(scheme.surfaceContainerHigh, RewriteShapes.md)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
            ) {
                Text(ORIGINAL, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurface)
            }
        }
    }

    @Composable
    private fun Bubble(text: String, mine: Boolean) {
        val scheme = MaterialTheme.colorScheme
        Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (mine) scheme.onSecondaryContainer else scheme.onSurface,
                modifier = Modifier.widthIn(max = 280.dp)
                    .background(if (mine) scheme.secondaryContainer else scheme.surfaceContainerHigh, RewriteShapes.md)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            )
        }
    }

    private object NoEvents : RewriteSheetEvents {
        override fun pick(personalityId: String) = Unit
        override fun retry() = Unit
        override fun switchPersonality(personalityId: String) = Unit
        override fun toggleCompare() = Unit
        override fun replace() = Unit
        override fun copy() = Unit
        override fun share() = Unit
        override fun openSettings() = Unit
        override fun openApp() = Unit
        override fun dismiss() = Unit
    }

    private companion object {
        const val ORIGINAL = "hey can u send me the report by tmrw, need it for the meeting thx"
        const val RESULT = "Hi, can you send me the report by tomorrow? I need it for the meeting. Thanks."
    }
}

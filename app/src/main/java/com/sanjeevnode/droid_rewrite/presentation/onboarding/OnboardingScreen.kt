package com.sanjeevnode.droid_rewrite.presentation.onboarding

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.presentation.common.openUrl
import com.sanjeevnode.droid_rewrite.presentation.common.readClipboardText
import com.sanjeevnode.droid_rewrite.presentation.common.rewriteViewModel
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButton
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButtonSize
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButtonVariant
import com.sanjeevnode.droid_rewrite.presentation.components.effectsSpec
import com.sanjeevnode.droid_rewrite.presentation.components.rememberHaptics
import com.sanjeevnode.droid_rewrite.presentation.components.spatialSpec
import com.sanjeevnode.droid_rewrite.presentation.settings.KeyTestState
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import kotlinx.coroutines.launch

/**
 * First-run onboarding: welcome, provider and key, try it, success. [onFinished] runs once it is marked completed.
 * [setupRequested] asks onboarding to show its provider step (the rewrite sheet's "Open settings" during onboarding);
 * [onSetupRequestHandled] acknowledges it.
 */
@Composable
fun OnboardingScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    setupRequested: Boolean = false,
    onSetupRequestHandled: () -> Unit = {},
) {
    val sample = stringResource(R.string.onboarding_try_sample)
    val viewModel = rewriteViewModel { container ->
        OnboardingViewModel(
            settings = container.settingsRepository,
            testApiKey = container.testApiKey,
            models = container.modelRepository,
            refreshModelsUseCase = container.refreshModels,
            apiKeys = container.apiKeyRepository,
            observeActiveSetup = container.observeActiveSetup,
            inAppReplacement = container.inAppReplacement,
            sampleText = sample,
        )
    }
    OnboardingScreen(
        viewModel = viewModel,
        onFinished = onFinished,
        modifier = modifier,
        setupRequested = setupRequested,
        onSetupRequestHandled = onSetupRequestHandled,
    )
}

/** Onboarding bound to [viewModel]: reads the clipboard, opens links, plays haptics and calls [onFinished]. */
@Composable
internal fun OnboardingScreen(
    viewModel: OnboardingViewModel,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    setupRequested: Boolean = false,
    onSetupRequestHandled: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val currentOnFinished by rememberUpdatedState(onFinished)
    val saveFailedText = stringResource(R.string.onboarding_write_failed)
    LaunchedEffect(viewModel, haptics) {
        viewModel.effects.collect { effect ->
            when (effect) {
                OnboardingEffect.KeyAccepted, OnboardingEffect.Succeeded -> haptics.confirm()
                OnboardingEffect.KeyRejected -> haptics.reject()
                OnboardingEffect.Finished -> currentOnFinished()
                OnboardingEffect.SaveFailed -> {
                    haptics.reject()
                    Toast.makeText(context, saveFailedText, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    val actions = remember(viewModel, context) {
        object : OnboardingActions {
            override fun selectProvider(provider: Provider) = viewModel.selectProvider(provider)
            override fun onKeyChange(value: String) = viewModel.onKeyChange(value)
            override fun pasteKey() = viewModel.pasteKey(context.readClipboardText())
            override fun testKey() = viewModel.testKey()
            override fun selectModel(model: String) = viewModel.selectModel(model)
            override fun refreshModels() = viewModel.refreshModels()
            override fun openUrl(url: String) {
                context.openUrl(url)
            }
            override fun onTryItTextChange(text: String) = viewModel.onTryItTextChange(text)
            override fun fixSetup() = viewModel.fixSetup()
            override fun finish() = viewModel.finish()
        }
    }
    OnboardingContent(
        state = state,
        actions = actions,
        modifier = modifier,
        setupRequested = setupRequested,
        onSetupRequestHandled = onSetupRequestHandled,
    )
}

/**
 * The stateless onboarding: Skip at the top of every step, a pager of three steps, and the page indicator with
 * Next / Done (or Start on the success page) at the bottom, in the thumb zone. It draws edge to edge and pads
 * itself for the system bars and the keyboard. While [setupRequested] is true it moves to the provider step with
 * the provider that needs fixing, then calls [onSetupRequestHandled].
 */
@Composable
fun OnboardingContent(
    state: OnboardingUiState,
    actions: OnboardingActions,
    modifier: Modifier = Modifier,
    initialPage: Int = 0,
    setupRequested: Boolean = false,
    onSetupRequestHandled: () -> Unit = {},
) {
    val pagerState = rememberPagerState(initialPage = initialPage) { STEP_COUNT }
    val scope = rememberCoroutineScope()
    val reducedMotion = RewriteTheme.reducedMotion
    val effects = effectsSpec<Float>()
    val goTo: (Int) -> Unit = { page ->
        scope.launch { if (reducedMotion) pagerState.scrollToPage(page) else pagerState.animateScrollToPage(page) }
    }
    val fixSetup: () -> Unit = {
        actions.fixSetup()
        goTo(STEP_PROVIDER)
    }
    val currentFixSetup by rememberUpdatedState(fixSetup)
    val currentOnSetupRequestHandled by rememberUpdatedState(onSetupRequestHandled)
    LaunchedEffect(setupRequested) {
        if (setupRequested) {
            currentFixSetup()
            currentOnSetupRequestHandled()
        }
    }
    // Back steps through the pages. Once Rewrite worked, back leaves like Start: onboarding is done.
    BackHandler(enabled = !state.succeeded && pagerState.currentPage > 0) { goTo(pagerState.currentPage - 1) }
    BackHandler(enabled = state.succeeded) { actions.finish() }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        AnimatedContent(
            targetState = state.succeeded,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            transitionSpec = { fadeIn(effects) togetherWith fadeOut(effects) },
            label = "onboardingSuccess",
        ) { succeeded ->
            if (succeeded) {
                SuccessPage(rewrittenText = state.tryItText)
            } else {
                Steps(state, actions, pagerState, fixSetup)
            }
        }
        BottomBar(state, pagerState, actions, goTo)
    }
}

@Composable
private fun Steps(state: OnboardingUiState, actions: OnboardingActions, pagerState: PagerState, fixSetup: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = RewriteDimens.space8),
            horizontalArrangement = Arrangement.End,
        ) {
            RewriteButton(
                text = stringResource(R.string.onboarding_skip),
                onClick = actions::finish,
                variant = RewriteButtonVariant.Text,
            )
        }
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalAlignment = Alignment.Top,
        ) { page ->
            when (page) {
                STEP_WELCOME -> WelcomeStep()
                STEP_PROVIDER -> ProviderStep(state, actions)
                else -> TryItStep(state, actions, onFixSetup = fixSetup)
            }
        }
    }
}

@Composable
private fun BottomBar(state: OnboardingUiState, pagerState: PagerState, actions: OnboardingActions, goTo: (Int) -> Unit) {
    val page = if (state.succeeded) STEP_COUNT - 1 else pagerState.currentPage
    val label = when {
        state.succeeded -> R.string.onboarding_start
        page < STEP_COUNT - 1 -> R.string.onboarding_next
        else -> R.string.onboarding_done
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(RewriteDimens.space16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PageIndicator(current = page, count = STEP_COUNT)
        Spacer(Modifier.weight(1f))
        RewriteButton(
            text = stringResource(label),
            onClick = { if (label == R.string.onboarding_next) goTo(page + 1) else actions.finish() },
            size = RewriteButtonSize.Large,
        )
    }
}

/** Square bars: the current step is a wide `primary` bar, the others short `outlineVariant` bars. */
@Composable
private fun PageIndicator(current: Int, count: Int) {
    val description = stringResource(R.string.onboarding_step_of, current + 1, count)
    Row(
        modifier = Modifier
            .heightIn(min = RewriteDimens.touch)
            .clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(INDICATOR_GAP),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            val on = index == current
            val width by animateDpAsState(if (on) INDICATOR_ON else INDICATOR_OFF, spatialSpec(), label = "indicatorWidth")
            Box(
                Modifier
                    .size(width = width, height = INDICATOR_HEIGHT)
                    .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            )
        }
    }
}

private const val STEP_COUNT = 3
private const val STEP_WELCOME = 0
private const val STEP_PROVIDER = 1
private val INDICATOR_ON = 24.dp
private val INDICATOR_OFF = 12.dp
private val INDICATOR_HEIGHT = 4.dp
private val INDICATOR_GAP = 6.dp

private fun previewState(succeeded: Boolean = false) = OnboardingUiState(
    selectedProvider = Provider.GEMINI,
    keyDrafts = mapOf(Provider.GEMINI to "AIzaSyExampleKey000000000004f2Q"),
    keyTests = mapOf(Provider.GEMINI to KeyTestState.Valid(41)),
    modelsByProvider = mapOf(Provider.GEMINI to listOf("gemini-3.8-flash", "gemini-3.8-flash-lite", "gemini-3.8-pro")),
    tryItText = if (succeeded) "Hi all,\nThe office is closed on Monday for the holiday.\nHave a nice weekend." else "",
    succeeded = succeeded,
)

@Preview(name = "Welcome, light", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun WelcomeLightPreview() = RewriteTheme(themeMode = ThemeMode.LIGHT) {
    OnboardingContent(previewState(), OnboardingActions.None)
}

@Preview(name = "Welcome, dark", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun WelcomeDarkPreview() = RewriteTheme(themeMode = ThemeMode.DARK) {
    OnboardingContent(previewState(), OnboardingActions.None)
}

@Preview(name = "Provider, light", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun ProviderLightPreview() = RewriteTheme(themeMode = ThemeMode.LIGHT) {
    OnboardingContent(previewState(), OnboardingActions.None, initialPage = STEP_PROVIDER)
}

@Preview(name = "Provider, dark", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun ProviderDarkPreview() = RewriteTheme(themeMode = ThemeMode.DARK) {
    OnboardingContent(previewState(), OnboardingActions.None, initialPage = STEP_PROVIDER)
}

@Preview(name = "Try it, light", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun TryItLightPreview() = RewriteTheme(themeMode = ThemeMode.LIGHT) {
    OnboardingContent(previewState(), OnboardingActions.None, initialPage = STEP_COUNT - 1)
}

@Preview(name = "Try it, dark", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun TryItDarkPreview() = RewriteTheme(themeMode = ThemeMode.DARK) {
    OnboardingContent(previewState(), OnboardingActions.None, initialPage = STEP_COUNT - 1)
}

@Preview(name = "Success, light", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun SuccessLightPreview() = RewriteTheme(themeMode = ThemeMode.LIGHT) {
    OnboardingContent(previewState(succeeded = true), OnboardingActions.None)
}

@Preview(name = "Success, dark", showBackground = true, widthDp = 360, heightDp = 780)
@Composable
private fun SuccessDarkPreview() = RewriteTheme(themeMode = ThemeMode.DARK) {
    OnboardingContent(previewState(succeeded = true), OnboardingActions.None)
}

@Preview(name = "Welcome, 200% text", showBackground = true, widthDp = 360, heightDp = 780, fontScale = 2f)
@Composable
private fun WelcomeLargeTextPreview() = RewriteTheme(themeMode = ThemeMode.LIGHT) {
    OnboardingContent(previewState(), OnboardingActions.None)
}

@Preview(name = "Provider, 200% text", showBackground = true, widthDp = 360, heightDp = 780, fontScale = 2f)
@Composable
private fun ProviderLargeTextPreview() = RewriteTheme(themeMode = ThemeMode.LIGHT) {
    OnboardingContent(previewState(), OnboardingActions.None, initialPage = STEP_PROVIDER)
}

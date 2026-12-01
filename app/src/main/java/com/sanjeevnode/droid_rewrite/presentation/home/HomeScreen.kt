package com.sanjeevnode.droid_rewrite.presentation.home

import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.presentation.common.PlaygroundTextField
import com.sanjeevnode.droid_rewrite.presentation.common.copyText
import com.sanjeevnode.droid_rewrite.presentation.common.rewriteViewModel
import com.sanjeevnode.droid_rewrite.presentation.components.EmptyState
import com.sanjeevnode.droid_rewrite.presentation.components.HistoryItem
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButton
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButtonVariant
import com.sanjeevnode.droid_rewrite.presentation.components.SetupCard
import com.sanjeevnode.droid_rewrite.presentation.components.SkeletonRow
import com.sanjeevnode.droid_rewrite.presentation.components.rememberHaptics
import com.sanjeevnode.droid_rewrite.presentation.personalities.errorCopy
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme
import kotlinx.coroutines.launch

/**
 * The Home tab: the current setup (tap to change provider, model or personality), a "Try it" field that shows
 * Android's real selection menu, and recent rewrites.
 */
@Composable
fun HomeScreen(onOpenPersonalities: () -> Unit, onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel = rewriteViewModel { c ->
        HomeViewModel(
            settings = c.settingsRepository,
            personalities = c.personalityRepository,
            history = c.historyRepository,
            apiKeys = c.apiKeyRepository,
            models = c.modelRepository,
            observeActiveSetup = c.observeActiveSetup,
            refreshModelsUseCase = c.refreshModels,
        )
    }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val copiedText = stringResource(R.string.home_copied)
    val writeFailedText = stringResource(R.string.home_write_failed)
    val originalLabel = stringResource(R.string.home_clip_original)
    val resultLabel = stringResource(R.string.home_clip_result)
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is HomeEffect.Copy -> {
                    val systemConfirms = context.copyText(effect.text, label = if (effect.isResult) resultLabel else originalLabel)
                    haptics.confirm()
                    if (!systemConfirms) Toast.makeText(context, copiedText, Toast.LENGTH_SHORT).show()
                }
                HomeEffect.WriteFailed -> {
                    haptics.reject()
                    Toast.makeText(context, writeFailedText, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    HomeContent(
        state = state,
        actions = viewModel,
        onOpenPersonalities = onOpenPersonalities,
        onOpenSettings = onOpenSettings,
        modifier = modifier,
    )
}

/** The stateless Home screen, for previews and tests. */
@Composable
fun HomeContent(
    state: HomeUiState,
    actions: HomeActions,
    onOpenPersonalities: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var providerSheetOpen by rememberSaveable { mutableStateOf(false) }
    var personalitySheetOpen by rememberSaveable { mutableStateOf(false) }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    val focusPlayground = rememberPlaygroundFocus()

    Column(modifier.fillMaxSize()) {
        HomeTopBar()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = RewriteDimens.gutter)
                .padding(bottom = RewriteDimens.space24),
            verticalArrangement = Arrangement.spacedBy(RewriteDimens.space16),
        ) {
            SetupSection(
                state = state,
                actions = actions,
                onProviderClick = { providerSheetOpen = true },
                onPersonalityClick = { personalitySheetOpen = true },
                onOpenSettings = onOpenSettings,
            )
            HomeSectionTitle(stringResource(R.string.home_try_it))
            PlaygroundTextField(
                text = state.playgroundText,
                onTextChange = actions::updatePlayground,
                // No content description: on an EditText it would replace the typed text for TalkBack; the hint labels it.
                hint = stringResource(R.string.home_playground_hint),
                modifier = focusPlayground.modifier,
            )
            RecentSection(
                state = state,
                actions = actions,
                onClear = { confirmClear = true },
                onTryIt = focusPlayground.request,
                onOpenSettings = onOpenSettings,
            )
        }
    }

    if (providerSheetOpen) {
        ProviderSheet(state = state, actions = actions, onOpenSettings = onOpenSettings, onDismiss = { providerSheetOpen = false })
    }
    if (personalitySheetOpen) {
        PersonalitySheet(
            personalities = state.personalities,
            activeId = state.activePersonalityId,
            onSelect = { id ->
                actions.selectPersonality(id)
                personalitySheetOpen = false
            },
            onManage = {
                personalitySheetOpen = false
                onOpenPersonalities()
            },
            onDismiss = { personalitySheetOpen = false },
        )
    }
    if (confirmClear) {
        ClearHistoryDialog(
            onConfirm = {
                confirmClear = false
                actions.clearHistory()
            },
            onDismiss = { confirmClear = false },
        )
    }
}

@Composable
private fun SetupSection(
    state: HomeUiState,
    actions: HomeActions,
    onProviderClick: () -> Unit,
    onPersonalityClick: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val setup = state.setup
    if (state.loading || setup == null) {
        SkeletonRow(contentDescription = stringResource(R.string.home_loading))
        SkeletonRow()
        return
    }
    when {
        !state.hasAnyKey -> NoKeyCallout(onAddKey = onOpenSettings)
        state.needsKey -> ProviderNeedsKeyCallout(
            provider = setup.provider,
            overridingPersonality = setup.personality.name.takeIf { setup.personality.providerOverride != null },
            switchTo = state.keyedAlternative,
            onUse = actions::selectProvider,
            onAddKey = onOpenSettings,
        )
        state.needsModel -> NeedsModelCallout(state, setup.provider, setup.suggestedModel, actions)
    }
    SetupCard(
        provider = setup.provider,
        modelId = setup.model,
        hasKey = setup.hasKey,
        personalityName = setup.personality.name,
        personalityIcon = setup.personality.icon,
        onProviderClick = onProviderClick,
        onPersonalityClick = onPersonalityClick,
        modifier = Modifier.fillMaxWidth(),
    )
}

/**
 * Asks for the missing model of [provider], the provider the next rewrite uses (a personality's override
 * included). Without a cached list it loads one as soon as it shows, so there is something to choose from.
 */
@Composable
private fun NeedsModelCallout(state: HomeUiState, provider: Provider, suggested: String?, actions: HomeActions) {
    val models = state.modelsFor(provider)
    val refreshing = state.refreshingProvider != null
    val failed = state.modelErrorFor(provider) != null
    LaunchedEffect(provider) {
        if (models.isEmpty() && !refreshing && !failed) actions.refreshModels(provider)
    }
    ChooseModelCallout(
        provider = provider,
        models = models,
        suggested = suggested ?: state.suggestedModelFor(provider),
        loading = state.refreshingProvider == provider,
        error = state.modelErrorFor(provider)?.let { errorCopy(it.error).oneLine },
        onSelect = { model -> actions.selectModel(provider, model) },
        onRefresh = { actions.refreshModels(provider) },
    )
}

@Composable
private fun RecentSection(
    state: HomeUiState,
    actions: HomeActions,
    onClear: () -> Unit,
    onTryIt: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    HomeSectionTitle(stringResource(R.string.home_recent)) {
        if (state.history.isNotEmpty()) {
            RewriteButton(text = stringResource(R.string.home_clear), onClick = onClear, variant = RewriteButtonVariant.Text)
        }
    }
    when {
        state.loading -> repeat(SKELETON_ROWS) { SkeletonRow() }
        else -> {
            if (!state.historyEnabled) HistoryOffLine(onOpenSettings = onOpenSettings)
            if (state.history.isEmpty() && state.historyEnabled) {
                EmptyState(
                    title = stringResource(R.string.home_empty_title),
                    body = stringResource(R.string.home_empty_body),
                    actionLabel = stringResource(R.string.home_empty_action),
                    onAction = onTryIt,
                )
            }
            state.history.forEach { entry ->
                HistoryItem(
                    entry = entry,
                    expanded = entry.id == state.expandedHistoryId,
                    onToggle = { actions.toggleHistoryEntry(entry.id) },
                    onCopyOriginal = { actions.copyOriginal(entry.id) },
                    onCopyResult = { actions.copyResult(entry.id) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

/** Scrolls the playground into view, focuses it and opens the keyboard ("Try it here"). */
private class PlaygroundFocus(val modifier: Modifier, val request: () -> Unit)

@Composable
private fun rememberPlaygroundFocus(): PlaygroundFocus {
    val focusRequester = remember { FocusRequester() }
    val bringIntoView = remember { BringIntoViewRequester() }
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    return remember(view, scope) {
        PlaygroundFocus(
            modifier = Modifier
                .bringIntoViewRequester(bringIntoView)
                .focusRequester(focusRequester),
            request = {
                scope.launch {
                    bringIntoView.bringIntoView()
                    focusRequester.requestFocus()
                    // The playground is a platform EditText; once it has focus, ask for the keyboard for it.
                    view.post {
                        val focused = view.findFocus() ?: return@post
                        view.context.getSystemService(InputMethodManager::class.java)?.showSoftInput(focused, 0)
                    }
                }
            },
        )
    }
}

private const val SKELETON_ROWS = 3

@Preview(name = "Home, light", showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun HomeLightPreview() = HomePreview(ThemeMode.LIGHT, HomePreviewData.state)

@Preview(name = "Home, dark", showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun HomeDarkPreview() = HomePreview(ThemeMode.DARK, HomePreviewData.state)

@Preview(name = "Home, no key and no history", showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun HomeEmptyPreview() = HomePreview(ThemeMode.LIGHT, HomePreviewData.empty)

@Preview(name = "Home, choose a model, dark", showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun HomeNeedsModelPreview() = HomePreview(ThemeMode.DARK, HomePreviewData.needsModel)

@Preview(name = "Home, active provider has no key", showBackground = true, widthDp = 360, heightDp = 900)
@Composable
private fun HomeNeedsKeyPreview() = HomePreview(ThemeMode.LIGHT, HomePreviewData.needsKey)

@Composable
private fun HomePreview(themeMode: ThemeMode, state: HomeUiState) {
    RewriteTheme(themeMode = themeMode) {
        Surface(color = MaterialTheme.colorScheme.surface) {
            HomeContent(state, HomePreviewData.actions, onOpenPersonalities = {}, onOpenSettings = {})
        }
    }
}

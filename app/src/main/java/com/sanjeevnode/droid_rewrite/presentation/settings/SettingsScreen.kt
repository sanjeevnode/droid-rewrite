package com.sanjeevnode.droid_rewrite.presentation.settings

import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sanjeevnode.droid_rewrite.BuildConfig
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.domain.model.ThemeMode
import com.sanjeevnode.droid_rewrite.presentation.common.openUrl
import com.sanjeevnode.droid_rewrite.presentation.common.readClipboardText
import com.sanjeevnode.droid_rewrite.presentation.common.rewriteViewModel
import com.sanjeevnode.droid_rewrite.presentation.components.SectionHeader
import com.sanjeevnode.droid_rewrite.presentation.components.SettingsValueRow
import com.sanjeevnode.droid_rewrite.presentation.components.SkeletonRow
import com.sanjeevnode.droid_rewrite.presentation.components.rememberHaptics
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/** The Settings tab: providers, behavior, appearance and a link to About. */
@Composable
fun SettingsScreen(onOpenAbout: () -> Unit, modifier: Modifier = Modifier) {
    val viewModel = rewriteViewModel { container ->
        SettingsViewModel(
            settings = container.settingsRepository,
            apiKeys = container.apiKeyRepository,
            models = container.modelRepository,
            history = container.historyRepository,
            testApiKey = container.testApiKey,
            loadModels = container.refreshModels,
        )
    }
    SettingsScreen(viewModel = viewModel, onOpenAbout = onOpenAbout, modifier = modifier)
}

/** Settings bound to [viewModel]: opens links and reads the clipboard, and answers key tests with haptics. */
@Composable
internal fun SettingsScreen(
    viewModel: SettingsViewModel,
    onOpenAbout: () -> Unit,
    modifier: Modifier = Modifier,
    versionName: String = BuildConfig.VERSION_NAME,
    showWallpaperColors: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val currentOpenAbout by rememberUpdatedState(onOpenAbout)
    val saveFailedText = stringResource(R.string.settings_write_failed)
    LaunchedEffect(viewModel, haptics) {
        viewModel.feedback.collect { feedback ->
            when (feedback) {
                SettingsFeedback.Accepted -> haptics.confirm()
                SettingsFeedback.Rejected -> haptics.reject()
                SettingsFeedback.SaveFailed -> {
                    haptics.reject()
                    Toast.makeText(context, saveFailedText, Toast.LENGTH_LONG).show()
                }
            }
        }
    }
    val actions = remember(viewModel, context) {
        object : SettingsActions {
            override fun toggleExpanded(provider: Provider) = viewModel.toggleExpanded(provider)
            override fun onKeyChange(provider: Provider, value: String) = viewModel.onKeyChange(provider, value)
            override fun pasteKey(provider: Provider) = viewModel.pasteKey(provider, context.readClipboardText())
            override fun testKey(provider: Provider) = viewModel.testKey(provider)
            override fun removeKey(provider: Provider) = viewModel.removeKey(provider)
            override fun refreshModels(provider: Provider) = viewModel.refreshModels(provider)
            override fun selectModel(provider: Provider, model: String) = viewModel.selectModel(provider, model)
            override fun useProvider(provider: Provider) = viewModel.useProvider(provider)
            override fun openUrl(url: String) {
                context.openUrl(url)
            }
            override fun setAskEachTime(enabled: Boolean) = viewModel.setAskEachTime(enabled)
            override fun setAutoReplace(enabled: Boolean) = viewModel.setAutoReplace(enabled)
            override fun setHistoryEnabled(enabled: Boolean) = viewModel.setHistoryEnabled(enabled)
            override fun setTimeout(seconds: Int) = viewModel.setTimeout(seconds)
            override fun clearHistory() = viewModel.clearHistory()
            override fun setThemeMode(mode: ThemeMode) = viewModel.setThemeMode(mode)
            override fun setMatchWallpaperColors(enabled: Boolean) = viewModel.setMatchWallpaperColors(enabled)
            override fun openAbout() = currentOpenAbout()
        }
    }
    SettingsContent(
        state = state,
        actions = actions,
        versionName = versionName,
        showWallpaperColors = showWallpaperColors,
        modifier = modifier,
    )
}

/**
 * The stateless Settings list. It draws edge to edge: the top and bottom system bars are added as scrolling space,
 * so content scrolls under them, and the list shrinks above the keyboard so a focused key field stays visible.
 */
@Composable
fun SettingsContent(
    state: SettingsUiState,
    actions: SettingsActions,
    versionName: String,
    showWallpaperColors: Boolean,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
            .imePadding()
            .verticalScroll(rememberScrollState()),
    ) {
        Spacer(Modifier.windowInsetsTopHeight(WindowInsets.safeDrawing))
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier
                .padding(start = RewriteDimens.gutter, end = RewriteDimens.gutter, top = RewriteDimens.space16)
                .semantics { heading() },
        )
        if (state.loaded) {
            SectionHeader(stringResource(R.string.settings_section_providers))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = RewriteDimens.gutter),
                verticalArrangement = Arrangement.spacedBy(RewriteDimens.space12),
            ) {
                state.providers.forEach { provider ->
                    key(provider.provider) { ProviderCard(provider, actions) }
                }
            }
            SectionHeader(stringResource(R.string.settings_section_behavior))
            BehaviorSection(state, actions)
            SectionHeader(stringResource(R.string.settings_section_appearance))
            AppearanceSection(state, actions, showWallpaperColors)
            SectionHeader(stringResource(R.string.settings_section_about))
            SettingsValueRow(
                title = stringResource(R.string.settings_about_rewrite),
                value = stringResource(R.string.settings_version, versionName),
                onClick = actions::openAbout,
                icon = R.drawable.ic_info,
            )
            Spacer(Modifier.height(RewriteDimens.space16))
        } else {
            // The stores are still being decrypted: placeholders, the first one named for TalkBack.
            Column(Modifier.padding(top = RewriteDimens.space16)) {
                SkeletonRow(contentDescription = stringResource(R.string.settings_loading))
                repeat(SKELETON_ROWS - 1) { SkeletonRow() }
            }
        }
        Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.safeDrawing))
    }
}

private const val SKELETON_ROWS = 4

/** Sample state for previews and tests. */
internal fun sampleSettingsState(): SettingsUiState = SettingsUiState(
    loaded = true,
    providers = sampleProviderStates(),
    historyEmpty = false,
    themeMode = ThemeMode.DARK,
)

@Preview(name = "Settings, light", showBackground = true, widthDp = 360, heightDp = 1600)
@Composable
private fun SettingsLightPreview() = RewriteTheme(themeMode = ThemeMode.LIGHT) {
    SettingsContent(sampleSettingsState(), SettingsActions.None, versionName = "1.0.42", showWallpaperColors = true)
}

@Preview(name = "Settings, dark", showBackground = true, widthDp = 360, heightDp = 1600)
@Composable
private fun SettingsDarkPreview() = RewriteTheme(themeMode = ThemeMode.DARK) {
    SettingsContent(sampleSettingsState(), SettingsActions.None, versionName = "1.0.42", showWallpaperColors = true)
}

@Preview(name = "Settings, loading", showBackground = true, widthDp = 360, heightDp = 640)
@Composable
private fun SettingsLoadingPreview() = RewriteTheme(themeMode = ThemeMode.LIGHT) {
    SettingsContent(SettingsUiState(), SettingsActions.None, versionName = "1.0.42", showWallpaperColors = true)
}

@Preview(name = "Settings, 200% text", showBackground = true, widthDp = 360, heightDp = 2600, fontScale = 2f)
@Composable
private fun SettingsLargeTextPreview() = RewriteTheme(themeMode = ThemeMode.LIGHT) {
    SettingsContent(sampleSettingsState(), SettingsActions.None, versionName = "1.0.42", showWallpaperColors = true)
}

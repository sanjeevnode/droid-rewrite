package com.sanjeevnode.droid_rewrite.presentation.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.presentation.components.ApiKeyField
import com.sanjeevnode.droid_rewrite.presentation.components.ModelDropdown
import com.sanjeevnode.droid_rewrite.presentation.components.PreviewSurface
import com.sanjeevnode.droid_rewrite.presentation.components.ProviderSeal
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButton
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButtonVariant
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteCard
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteTag
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteTagTone
import com.sanjeevnode.droid_rewrite.presentation.components.StateLayerIndication
import com.sanjeevnode.droid_rewrite.presentation.components.ThemePreviews
import com.sanjeevnode.droid_rewrite.presentation.components.effectsSpec
import com.sanjeevnode.droid_rewrite.presentation.components.spatialSpec
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens

/**
 * One provider in Settings: a header (seal, name, status tag, chevron) that expands to the key field, the key
 * test, the model picker and the links. The key is masked until the user shows it. The active provider's card
 * has the 2dp `primary` outline that marks the active item everywhere in the app.
 */
@Composable
internal fun ProviderCard(state: ProviderUiState, actions: SettingsActions, modifier: Modifier = Modifier) {
    RewriteCard(modifier = modifier.fillMaxWidth(), active = state.active, contentPadding = PaddingValues(0.dp)) {
        ProviderHeader(state, onToggle = { actions.toggleExpanded(state.provider) })
        AnimatedVisibility(
            visible = state.expanded,
            enter = expandVertically(spatialSpec()) + fadeIn(effectsSpec()),
            exit = shrinkVertically(spatialSpec()) + fadeOut(effectsSpec()),
        ) {
            ProviderDetails(state, actions)
        }
    }
}

@Composable
private fun ProviderHeader(state: ProviderUiState, onToggle: () -> Unit) {
    val name = state.provider.displayName
    val scheme = MaterialTheme.colorScheme
    val chevronTurn by animateFloatAsState(if (state.expanded) HALF_TURN else 0f, spatialSpec(), label = "providerChevron")
    val stateText = stringResource(if (state.expanded) R.string.components_expanded else R.string.components_collapsed)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                onClickLabel = stringResource(if (state.expanded) R.string.settings_hide_provider else R.string.settings_show_provider, name),
                role = Role.Button,
                interactionSource = null,
                indication = StateLayerIndication(scheme.onSurface),
                onClick = onToggle,
            )
            .semantics { stateDescription = stateText }
            .padding(RewriteDimens.space16),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProviderSeal(state.provider)
        // The tag moves under the name when both do not fit on one line (large font sizes, narrow screens).
        FlowRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
            verticalArrangement = Arrangement.spacedBy(RewriteDimens.space4),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Text(name, style = MaterialTheme.typography.titleMedium)
            state.tags.forEach { ProviderStatusTag(it) }
        }
        Icon(
            painter = painterResource(R.drawable.ic_expand_more),
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.rotate(chevronTurn),
        )
    }
}

@Composable
private fun ProviderStatusTag(tag: ProviderTag) {
    when (tag) {
        ProviderTag.Active -> RewriteTag(stringResource(R.string.settings_tag_active), tone = RewriteTagTone.Active)
        ProviderTag.KeySaved -> RewriteTag(stringResource(R.string.settings_tag_key_saved), tone = RewriteTagTone.Success)
        ProviderTag.NoKey -> RewriteTag(stringResource(R.string.settings_tag_no_key), tone = RewriteTagTone.Quiet)
    }
}

@Composable
private fun ProviderDetails(state: ProviderUiState, actions: SettingsActions) {
    val provider = state.provider
    var revealed by rememberSaveable(provider) { mutableStateOf(false) }
    var confirmRemove by rememberSaveable(provider) { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = RewriteDimens.space16, end = RewriteDimens.space16, bottom = RewriteDimens.space16),
        verticalArrangement = Arrangement.spacedBy(RewriteDimens.space12),
    ) {
        ApiKeyField(
            value = state.keyDraft,
            onValueChange = { actions.onKeyChange(provider, it) },
            label = stringResource(R.string.settings_key_label),
            revealed = revealed,
            onToggleReveal = { revealed = !revealed },
            status = state.keyTest.toApiKeyStatus(provider),
            onPaste = { actions.pasteKey(provider) },
            modifier = Modifier.fillMaxWidth(),
            helperText = stringResource(R.string.settings_key_helper, provider.company),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
            verticalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            RewriteButton(
                text = stringResource(R.string.settings_test_key),
                onClick = { actions.testKey(provider) },
                variant = RewriteButtonVariant.Tonal,
                leadingIcon = R.drawable.ic_key,
                enabled = state.canTestKey,
            )
            if (state.hasKey) {
                RewriteButton(
                    text = stringResource(R.string.settings_remove_key),
                    onClick = { confirmRemove = true },
                    variant = RewriteButtonVariant.Text,
                )
            }
        }
        if (state.keyUnsaved && state.keyTest == KeyTestState.Idle) {
            Text(
                text = stringResource(R.string.settings_key_unsaved),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (state.hasKey) {
            ModelDropdown(
                models = state.models,
                selected = state.selectedModel,
                onSelect = { actions.selectModel(provider, it) },
                loading = state.modelsLoading,
                onRefresh = { actions.refreshModels(provider) },
                modifier = Modifier.fillMaxWidth(),
                error = state.modelsError?.let { ErrorCopies.models(it.cause, provider).text() },
                suggested = state.suggestedModel,
            )
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            ExternalLink(
                text = stringResource(getKeyLabel(provider), provider.displayName),
                onClick = { actions.openUrl(provider.keyPageUrl) },
            )
            // Only a provider with a key can be used; the first key that passes a test is used on its own when the
            // active provider has none.
            if (!state.active && state.hasKey) {
                RewriteButton(
                    text = stringResource(R.string.settings_use_provider, provider.displayName),
                    onClick = { actions.useProvider(provider) },
                    variant = RewriteButtonVariant.Outlined,
                )
            }
        }
    }
    if (confirmRemove) {
        ConfirmDialog(
            title = stringResource(R.string.settings_remove_key_title, provider.displayName),
            body = stringResource(R.string.settings_remove_key_body, provider.displayName),
            confirmLabel = stringResource(R.string.settings_remove),
            onConfirm = { actions.removeKey(provider) },
            onDismiss = { confirmRemove = false },
        )
    }
}

private const val HALF_TURN = 180f

/** Sample cards for previews and tests. */
internal fun sampleProviderStates(): List<ProviderUiState> = listOf(
    ProviderUiState(
        provider = Provider.GEMINI,
        active = true,
        hasKey = true,
        keyDraft = "AIzaSyExampleKey000000000004f2Q",
        keyUnsaved = false,
        keyTest = KeyTestState.Valid(41),
        models = listOf("gemini-3.8-flash", "gemini-3.8-flash-lite", "gemini-3.8-pro", "gemma-4-27b-it"),
        selectedModel = "gemini-3.8-flash",
        modelsLoading = false,
        modelsError = null,
        expanded = true,
        suggestedModel = "gemini-3.8-flash-lite",
    ),
    ProviderUiState(
        provider = Provider.OPENAI,
        active = false,
        hasKey = false,
        keyDraft = "",
        keyUnsaved = false,
        keyTest = KeyTestState.Idle,
        models = emptyList(),
        selectedModel = null,
        modelsLoading = false,
        modelsError = null,
        expanded = false,
    ),
    ProviderUiState(
        provider = Provider.ANTHROPIC,
        active = false,
        hasKey = true,
        keyDraft = "sk-ant-example",
        keyUnsaved = false,
        keyTest = KeyTestState.Idle,
        models = listOf("claude-haiku-5-5", "claude-opus-5-5", "claude-sonnet-5-5"),
        selectedModel = null,
        modelsLoading = false,
        modelsError = null,
        expanded = false,
        suggestedModel = "claude-haiku-5-5",
    ),
)

@ThemePreviews
@Composable
private fun ProviderCardPreview() = PreviewSurface {
    val samples = sampleProviderStates()
    ProviderCard(samples[0], SettingsActions.None)
    ProviderCard(samples[1].copy(expanded = true, keyDraft = "sk-wrong", keyTest = KeyTestState.Invalid(null)), SettingsActions.None)
    ProviderCard(samples[2].copy(expanded = true), SettingsActions.None)
}

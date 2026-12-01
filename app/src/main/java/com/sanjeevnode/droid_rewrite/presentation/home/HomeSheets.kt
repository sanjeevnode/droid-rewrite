package com.sanjeevnode.droid_rewrite.presentation.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.presentation.components.ModelDropdown
import com.sanjeevnode.droid_rewrite.presentation.components.PersonalityIconTile
import com.sanjeevnode.droid_rewrite.presentation.components.ProviderSeal
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButton
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButtonVariant
import com.sanjeevnode.droid_rewrite.presentation.main.RewriteModalSheet
import com.sanjeevnode.droid_rewrite.presentation.main.SuggestedModelRow
import com.sanjeevnode.droid_rewrite.presentation.personalities.errorCopy
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTextStyles

/**
 * Picks the global provider and its model. Providers without a key say "No key" and offer a way to Settings
 * instead of being selectable. When the active personality overrides the provider, a note says so. The app's
 * suggested model is offered under the list; nothing is chosen until the user picks.
 */
@Composable
internal fun ProviderSheet(
    state: HomeUiState,
    actions: HomeActions,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
) {
    val provider = state.activeProvider
    val hasKey = state.hasKey(provider)
    val models = state.modelsFor(provider)
    val refreshing = state.refreshingProvider != null
    val failed = state.modelErrorFor(provider) != null
    // A provider with a key but no list yet loads it as soon as it shows, so there is something to choose from.
    LaunchedEffect(provider, hasKey) {
        if (hasKey && models.isEmpty() && !refreshing && !failed) actions.refreshModels(provider)
    }
    RewriteModalSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = RewriteDimens.space24)
                .padding(bottom = RewriteDimens.space24),
            verticalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
        ) {
            SheetTitle(stringResource(R.string.home_provider_sheet_title))
            val personality = state.setup?.personality
            if (personality?.providerOverride != null) {
                Text(
                    text = stringResource(R.string.home_provider_override_note, personality.name, personality.providerOverride.displayName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(Modifier.selectableGroup()) {
                Provider.entries.forEach { candidate ->
                    ProviderRow(
                        provider = candidate,
                        selected = candidate == provider,
                        hasKey = state.hasKey(candidate),
                        modelId = state.chosenModelFor(candidate),
                        onSelect = { actions.selectProvider(candidate) },
                        onAddKey = {
                            onDismiss()
                            onOpenSettings()
                        },
                    )
                }
            }
            if (hasKey) {
                val chosen = state.chosenModelFor(provider)
                Spacer(Modifier.height(RewriteDimens.space8))
                ModelDropdown(
                    models = models,
                    selected = chosen,
                    onSelect = { actions.selectModel(provider, it) },
                    loading = state.refreshingProvider == provider,
                    onRefresh = { actions.refreshModels(provider) },
                    error = state.modelErrorFor(provider)?.let { errorCopy(it.error).oneLine },
                    label = stringResource(R.string.home_provider_model_label, provider.displayName),
                    modifier = Modifier.fillMaxWidth(),
                )
                val suggested = state.suggestedModelFor(provider)
                if (suggested != null && suggested != chosen) {
                    SuggestedModelRow(suggested = suggested, onUse = { actions.selectModel(provider, suggested) })
                }
            }
        }
    }
}

@Composable
private fun ProviderRow(
    provider: Provider,
    selected: Boolean,
    hasKey: Boolean,
    modelId: String?,
    onSelect: () -> Unit,
    onAddKey: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .selectable(selected = selected, enabled = hasKey, role = Role.RadioButton, onClick = onSelect)
            .padding(vertical = RewriteDimens.space8),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ProviderSeal(provider)
        Column(Modifier.weight(1f)) {
            Text(provider.displayName, style = MaterialTheme.typography.titleMedium)
            when {
                !hasKey -> Text(
                    text = stringResource(R.string.home_provider_no_key),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                modelId != null -> Text(
                    text = modelId,
                    style = RewriteTextStyles.modelId,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                else -> Text(
                    text = stringResource(R.string.home_provider_no_model),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        when {
            !hasKey -> RewriteButton(
                text = stringResource(R.string.home_provider_add_key),
                onClick = onAddKey,
                variant = RewriteButtonVariant.Text,
            )
            selected -> SelectedMark()
        }
    }
}

/** Picks the active personality. */
@Composable
internal fun PersonalitySheet(
    personalities: List<Personality>,
    activeId: String,
    onSelect: (String) -> Unit,
    onManage: () -> Unit,
    onDismiss: () -> Unit,
) {
    RewriteModalSheet(onDismissRequest = onDismiss) {
        SheetTitle(
            text = stringResource(R.string.home_personality_sheet_title),
            modifier = Modifier.padding(horizontal = RewriteDimens.space24),
        )
        LazyColumn(Modifier.selectableGroup()) {
            items(personalities, key = { it.id }) { personality ->
                val active = personality.id == activeId
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = ROW_HEIGHT)
                        .selectable(selected = active, role = Role.RadioButton, onClick = { onSelect(personality.id) })
                        .padding(horizontal = RewriteDimens.space24, vertical = RewriteDimens.space8),
                    horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space16),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PersonalityIconTile(personality.icon, stamped = active)
                    Text(personality.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    if (active) SelectedMark()
                }
            }
            item {
                RewriteButton(
                    text = stringResource(R.string.home_manage_personalities),
                    onClick = onManage,
                    variant = RewriteButtonVariant.Text,
                    leadingIcon = R.drawable.ic_edit,
                    modifier = Modifier.padding(start = RewriteDimens.space12, top = RewriteDimens.space8, bottom = RewriteDimens.space24),
                )
            }
        }
    }
}

@Composable
private fun SheetTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        modifier = modifier
            .padding(bottom = RewriteDimens.space8)
            .semantics { heading() },
    )
}

/** The check that marks the selected row. Decorative: the row's selection semantics announce the state. */
@Composable
private fun SelectedMark() {
    Icon(
        painter = painterResource(R.drawable.ic_check),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(RewriteDimens.icon),
    )
}

private val ROW_HEIGHT = RewriteDimens.buttonLarge + RewriteDimens.space16

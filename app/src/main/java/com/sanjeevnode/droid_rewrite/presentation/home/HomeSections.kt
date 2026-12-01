package com.sanjeevnode.droid_rewrite.presentation.home

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.presentation.common.withArticle
import com.sanjeevnode.droid_rewrite.presentation.components.ModelDropdown
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButton
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButtonVariant
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteCard
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/** Home's app bar: the vermilion seal with the pen nib, and "Rewrite". Pads itself below the status bar. */
@Composable
internal fun HomeTopBar(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .heightIn(min = APP_BAR_HEIGHT)
            .padding(horizontal = RewriteDimens.gutter),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space12),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SealMark()
        Text(
            text = stringResource(R.string.home_title),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.semantics { heading() },
        )
    }
}

/** The app's mark: a square `seal` tile with the paper-white pen nib. Decorative (the title names the app). */
@Composable
private fun SealMark() {
    Box(
        modifier = Modifier
            .size(SEAL_SIZE)
            .clip(RewriteShapes.xs)
            .background(RewriteTheme.colors.seal),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_stat_rewrite),
            contentDescription = null,
            tint = RewriteTheme.colors.onSeal,
            modifier = Modifier.size(RewriteDimens.icon),
        )
    }
}

/** The call to action when no provider has a key yet. */
@Composable
internal fun NoKeyCallout(onAddKey: () -> Unit, modifier: Modifier = Modifier) {
    HomeCallout(
        icon = R.drawable.ic_key,
        title = stringResource(R.string.home_no_key_title),
        body = stringResource(R.string.home_no_key_body),
        modifier = modifier,
    ) {
        RewriteButton(text = stringResource(R.string.home_no_key_action), onClick = onAddKey, leadingIcon = R.drawable.ic_key)
    }
}

/**
 * The call to action when the next rewrite's [provider] has no key but another provider has one. It offers
 * [switchTo] (a provider with a key) and adding the key. [overridingPersonality] names the personality whose
 * override picks [provider]; switching the global provider would not help then, so only "Add key" is offered.
 */
@Composable
internal fun ProviderNeedsKeyCallout(
    provider: Provider,
    overridingPersonality: String?,
    switchTo: Provider?,
    onUse: (Provider) -> Unit,
    onAddKey: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = provider.displayName
    HomeCallout(
        icon = R.drawable.ic_key,
        title = stringResource(R.string.home_provider_needs_key_title, name),
        body = if (overridingPersonality != null) {
            stringResource(R.string.home_provider_needs_key_override_body, overridingPersonality, name)
        } else {
            stringResource(R.string.home_provider_needs_key_body, name)
        },
        modifier = modifier,
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
            verticalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
        ) {
            RewriteButton(text = stringResource(R.string.home_no_key_action), onClick = onAddKey, leadingIcon = R.drawable.ic_key)
            if (overridingPersonality == null && switchTo != null) {
                RewriteButton(
                    text = stringResource(R.string.home_use_provider, switchTo.displayName),
                    onClick = { onUse(switchTo) },
                    variant = RewriteButtonVariant.Outlined,
                )
            }
        }
    }
}

/**
 * The call to action when the next rewrite's provider has a key but no model is chosen. The provider's model
 * list is right here, with the app's [suggested] model tagged and one tap away ("Use suggested"); nothing is
 * chosen until the user picks ([onSelect]). [onRefresh] reloads the list.
 */
@Composable
internal fun ChooseModelCallout(
    provider: Provider,
    models: List<String>,
    suggested: String?,
    loading: Boolean,
    error: String?,
    onSelect: (String) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    HomeCallout(
        icon = R.drawable.ic_tune,
        title = stringResource(withArticle(provider, R.string.home_no_model_title_a, R.string.home_no_model_title_an), provider.displayName),
        body = stringResource(R.string.home_no_model_body),
        modifier = modifier,
        footer = {
            // Full width under the text: model ids need the room.
            ModelDropdown(
                models = models,
                selected = null,
                onSelect = onSelect,
                loading = loading,
                onRefresh = onRefresh,
                error = error,
                label = stringResource(R.string.home_provider_model_label, provider.displayName),
                suggested = suggested,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = RewriteDimens.space8),
            )
        },
    )
}

/**
 * A card that leads Home when something blocks rewriting: an icon, what is missing, and what to do: [actions]
 * under the text, or a [footer] across the whole card.
 */
@Composable
private fun HomeCallout(
    @DrawableRes icon: Int,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    footer: @Composable ColumnScope.() -> Unit = {},
    actions: @Composable ColumnScope.() -> Unit = {},
) {
    RewriteCard(modifier = modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space16)) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(RewriteDimens.icon),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RewriteDimens.space4)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.semantics { heading() },
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(
                    modifier = Modifier.padding(top = RewriteDimens.space8),
                    verticalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
                    content = actions,
                )
            }
        }
        footer()
    }
}

/** A section title on Home ("Try it", "Recent"), with an optional trailing action. */
@Composable
internal fun HomeSectionTitle(title: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(
        modifier = modifier.fillMaxWidth().heightIn(min = RewriteDimens.touch),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
        action?.invoke()
    }
}

/** The quiet line shown when history is turned off, with a way to Settings. */
@Composable
internal fun HistoryOffLine(onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space4),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.home_history_off),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        RewriteButton(
            text = stringResource(R.string.home_history_off_action),
            onClick = onOpenSettings,
            variant = RewriteButtonVariant.Text,
        )
    }
}

/** Asks before clearing every history entry. */
@Composable
internal fun ClearHistoryDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RewriteShapes.lg,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(stringResource(R.string.home_clear_title)) },
        text = { Text(stringResource(R.string.home_clear_body)) },
        confirmButton = {
            RewriteButton(text = stringResource(R.string.home_clear), onClick = onConfirm, variant = RewriteButtonVariant.Danger)
        },
        dismissButton = {
            RewriteButton(text = stringResource(R.string.home_cancel), onClick = onDismiss, variant = RewriteButtonVariant.Text)
        },
    )
}

private val APP_BAR_HEIGHT = 64.dp
private val SEAL_SIZE = 36.dp

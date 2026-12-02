package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTextStyles

/**
 * A failure, explained: an error mark (icon on `errorContainer`, [RewriteShapes.md]), a human [title]
 * ("Gemini is busy right now."), a one-line [message] with the fix, and, when [details] is given, a
 * collapsible "Details" block in monospace (HTTP status and the provider's own message) that can be selected
 * and copied. Actions: Settings (outlined, labelled [settingsLabel] with [settingsIcon]) and Retry (filled), each
 * shown only when its callback is given; without Retry, Settings is the filled main action. The headline is a polite
 * live region.
 */
@Composable
fun ErrorPanel(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    details: String? = null,
    onRetry: (() -> Unit)? = null,
    onOpenSettings: (() -> Unit)? = null,
    buttonSize: RewriteButtonSize = RewriteButtonSize.Standard,
    settingsLabel: String = stringResource(R.string.components_settings),
    @DrawableRes settingsIcon: Int = R.drawable.ic_settings,
) {
    val scheme = MaterialTheme.colorScheme
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(RewriteDimens.space16)) {
        Row(horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space16)) {
            Box(
                modifier = Modifier
                    .size(RewriteDimens.monogram)
                    .clip(RewriteShapes.md)
                    .background(scheme.errorContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(painterResource(R.drawable.ic_error), contentDescription = null, tint = scheme.onErrorContainer)
            }
            Column(
                modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                verticalArrangement = Arrangement.spacedBy(RewriteDimens.space4),
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() })
                Text(message, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
        if (details != null) ErrorDetails(details)
        if (onRetry != null || onOpenSettings != null) {
            ErrorActions(onRetry, onOpenSettings, settingsLabel, settingsIcon, buttonSize)
        }
    }
}

@Composable
private fun ErrorDetails(details: String) {
    val scheme = MaterialTheme.colorScheme
    var expanded by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(RewriteDimens.space8)) {
        val stateText = stringResource(if (expanded) R.string.components_expanded else R.string.components_collapsed)
        Row(
            modifier = Modifier
                .heightIn(min = RewriteDimens.touch)
                .clip(RewriteShapes.sm)
                .clickable(
                    onClickLabel = stringResource(if (expanded) R.string.components_collapse else R.string.components_expand),
                    role = Role.Button,
                    interactionSource = null,
                    indication = StateLayerIndication(scheme.onSurface),
                    onClick = { expanded = !expanded },
                )
                .semantics { stateDescription = stateText }
                .padding(horizontal = RewriteDimens.space8),
            horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.components_details), style = MaterialTheme.typography.labelLarge, color = scheme.primary)
            Icon(
                painter = painterResource(if (expanded) R.drawable.ic_expand_less else R.drawable.ic_expand_more),
                contentDescription = null,
                tint = scheme.primary,
                modifier = Modifier.size(RewriteDimens.iconSmall),
            )
        }
        if (expanded) {
            SelectionContainer {
                Text(
                    text = details,
                    style = RewriteTextStyles.modelId,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RewriteShapes.sm)
                        .background(scheme.surfaceContainerHighest)
                        .padding(RewriteDimens.space12),
                )
            }
        }
    }
}

@Composable
private fun ErrorActions(
    onRetry: (() -> Unit)?,
    onOpenSettings: (() -> Unit)?,
    settingsLabel: String,
    @DrawableRes settingsIcon: Int,
    size: RewriteButtonSize,
) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space8, Alignment.End),
        verticalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
    ) {
        if (onOpenSettings != null) {
            RewriteButton(
                text = settingsLabel,
                onClick = onOpenSettings,
                variant = if (onRetry != null) RewriteButtonVariant.Outlined else RewriteButtonVariant.Filled,
                size = size,
                leadingIcon = settingsIcon,
            )
        }
        if (onRetry != null) {
            RewriteButton(
                text = stringResource(R.string.components_retry),
                onClick = onRetry,
                size = size,
                leadingIcon = R.drawable.ic_refresh,
            )
        }
    }
}

@ThemePreviews
@Composable
private fun ErrorPanelPreview() = PreviewSurface {
    ErrorPanel(
        title = "Gemini is busy right now.",
        message = "Try again in a moment.",
        details = "HTTP 503\nThe model is overloaded. Please try again later.",
        onRetry = {},
        onOpenSettings = {},
    )
}

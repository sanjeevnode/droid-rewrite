package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTextStyles

/**
 * The Home screen's "current setup" card: the active provider (seal, name and model id in monospace) and
 * the active personality (stamped tile and name). Each half is its own 72dp row that opens a picker. Without
 * [hasKey] the provider row says "No key" in place of the model: that is what stops a rewrite first.
 */
@Composable
fun SetupCard(
    provider: Provider,
    modelId: String?,
    personalityName: String,
    personalityIcon: String,
    onProviderClick: () -> Unit,
    onPersonalityClick: () -> Unit,
    modifier: Modifier = Modifier,
    hasKey: Boolean = true,
) {
    RewriteCard(modifier = modifier, contentPadding = PaddingValues(0.dp)) {
        SetupRow(
            overline = stringResource(R.string.components_provider),
            title = provider.displayName,
            subtitle = when {
                !hasKey -> stringResource(R.string.components_no_key)
                else -> modelId ?: stringResource(R.string.components_no_model_chosen)
            },
            subtitleIsModelId = hasKey && modelId != null,
            onClick = onProviderClick,
            onClickLabel = stringResource(R.string.components_change_provider),
            leading = { ProviderSeal(provider) },
        )
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = RewriteDimens.space16),
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        SetupRow(
            overline = stringResource(R.string.components_personality),
            title = personalityName,
            subtitle = null,
            subtitleIsModelId = false,
            onClick = onPersonalityClick,
            onClickLabel = stringResource(R.string.components_change_personality),
            leading = { PersonalityIconTile(personalityIcon, stamped = true) },
        )
    }
}

@Composable
private fun SetupRow(
    overline: String,
    title: String,
    subtitle: String?,
    subtitleIsModelId: Boolean,
    onClick: () -> Unit,
    onClickLabel: String,
    leading: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = ROW_HEIGHT)
            .clickable(
                onClickLabel = onClickLabel,
                role = Role.Button,
                interactionSource = null,
                indication = StateLayerIndication(scheme.onSurface),
                onClick = onClick,
            )
            .padding(RewriteDimens.space16),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space16),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading()
        Column(Modifier.weight(1f)) {
            Text(overline, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = if (subtitleIsModelId) RewriteTextStyles.modelId else MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
        DirectionalIcon(R.drawable.ic_chevron_right, Modifier.size(RewriteDimens.icon), tint = scheme.onSurfaceVariant)
    }
}

private val ROW_HEIGHT = 72.dp

@ThemePreviews
@Composable
private fun SetupCardPreview() = PreviewSurface {
    SetupCard(
        provider = Provider.GEMINI,
        modelId = "gemini-3.8-flash-lite",
        personalityName = DefaultPersonalities.plainEnglish.name,
        personalityIcon = DefaultPersonalities.plainEnglish.icon,
        onProviderClick = {},
        onPersonalityClick = {},
        modifier = Modifier.fillMaxWidth(),
    )
    SetupCard(
        provider = Provider.ANTHROPIC,
        modelId = null,
        personalityName = "Shorter",
        personalityIcon = "content_cut",
        onProviderClick = {},
        onPersonalityClick = {},
        modifier = Modifier.fillMaxWidth(),
    )
}

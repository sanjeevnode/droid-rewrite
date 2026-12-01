package com.sanjeevnode.droid_rewrite.presentation.components

import android.text.format.DateUtils
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.HistoryEntry
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTextStyles

/**
 * One past rewrite. Collapsed it shows the personality, model, how long ago, and the first two lines of the
 * result; tapping it ([onToggle]) expands it to the full original and result, each with a Copy button.
 * [nowMillis] is the reference time for "5 minutes ago".
 */
@Composable
fun HistoryItem(
    entry: HistoryEntry,
    expanded: Boolean,
    onToggle: () -> Unit,
    onCopyOriginal: () -> Unit,
    onCopyResult: () -> Unit,
    modifier: Modifier = Modifier,
    nowMillis: Long = System.currentTimeMillis(),
) {
    val scheme = MaterialTheme.colorScheme
    val stateText = stringResource(if (expanded) R.string.components_expanded else R.string.components_collapsed)
    val whenText = DateUtils.getRelativeTimeSpanString(entry.timestampMillis, nowMillis, DateUtils.MINUTE_IN_MILLIS).toString()
    RewriteCard(
        modifier = modifier.semantics { stateDescription = stateText },
        onClick = onToggle,
        onClickLabel = stringResource(if (expanded) R.string.components_collapse else R.string.components_expand),
    ) {
        Column(
            modifier = Modifier.animateContentSize(spatialSpec()),
            verticalArrangement = Arrangement.spacedBy(RewriteDimens.space12),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space16),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PersonalityIconTile(entry.personalityIcon)
                Column(Modifier.weight(1f)) {
                    Text(entry.personalityName, style = MaterialTheme.typography.titleSmall)
                    Text(entry.model, style = RewriteTextStyles.modelId, color = scheme.onSurfaceVariant)
                    Text(whenText, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
                Icon(
                    painter = painterResource(if (expanded) R.drawable.ic_expand_less else R.drawable.ic_expand_more),
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(RewriteDimens.icon),
                )
            }
            if (expanded) {
                HistoryText(
                    label = stringResource(R.string.components_original),
                    text = entry.original,
                    copyLabel = stringResource(R.string.components_copy_original),
                    onCopy = onCopyOriginal,
                )
                HistoryText(
                    label = stringResource(R.string.components_result),
                    text = entry.result,
                    copyLabel = stringResource(R.string.components_copy_result),
                    onCopy = onCopyResult,
                )
            } else {
                Text(
                    text = entry.result,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun HistoryText(label: String, text: String, copyLabel: String, onCopy: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(RewriteDimens.space4)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, style = MaterialTheme.typography.bodyMedium)
        RewriteButton(
            text = copyLabel,
            onClick = onCopy,
            variant = RewriteButtonVariant.Text,
            leadingIcon = R.drawable.ic_content_copy,
        )
    }
}

@ThemePreviews
@Composable
private fun HistoryItemPreview() = PreviewSurface {
    val entry = HistoryEntry(
        id = "1",
        original = "hey can u send me the report by tmrw, need it for the meeting thx",
        result = "Hi, can you send me the report by tomorrow? I need it for the meeting. Thanks.",
        personalityName = "Professional",
        personalityIcon = "work",
        provider = Provider.GEMINI,
        model = "gemini-3.5-flash",
        timestampMillis = PREVIEW_NOW - 5 * DateUtils.MINUTE_IN_MILLIS,
    )
    HistoryItem(entry, expanded = false, onToggle = {}, onCopyOriginal = {}, onCopyResult = {}, Modifier.fillMaxWidth(), PREVIEW_NOW)
    HistoryItem(entry, expanded = true, onToggle = {}, onCopyOriginal = {}, onCopyResult = {}, Modifier.fillMaxWidth(), PREVIEW_NOW)
}

private const val PREVIEW_NOW = 1_780_000_000_000L

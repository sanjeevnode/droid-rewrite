package com.sanjeevnode.droid_rewrite.presentation.rewrite

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.presentation.components.EmptyState
import com.sanjeevnode.droid_rewrite.presentation.components.EndWrappingRow
import com.sanjeevnode.droid_rewrite.presentation.components.ErrorPanel
import com.sanjeevnode.droid_rewrite.presentation.components.PersonalityChip
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButtonSize
import com.sanjeevnode.droid_rewrite.presentation.components.SwitcherChip
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes
import java.text.NumberFormat

/** Side padding of everything in the sheet. */
internal val SheetSidePadding = RewriteDimens.space24

/** Test tags of the sheet's key nodes. */
internal object RewriteSheetTags {
    /** The main action: Replace for an editable selection, Copy otherwise. */
    const val PRIMARY_ACTION = "rewrite.primaryAction"
    const val STATUS = "rewrite.status"
    const val MODEL_ID = "rewrite.modelId"
    const val SWITCHER = "rewrite.switcher"
}

/**
 * The rewrite sheet's content for [state], without the sheet around it: [RewriteSheet] puts it in the modal
 * bottom sheet, previews and tests use it directly. Loading and Result share one layout (header, text card,
 * action row) so the card grows from the original into the result instead of jumping.
 */
@Composable
fun RewriteSheetContent(
    state: RewriteUiState,
    events: RewriteSheetEvents,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxWidth().padding(bottom = RewriteDimens.space16)) {
        when (state) {
            RewriteUiState.Waiting -> Unit
            is RewriteUiState.Working -> WorkingContent(state, events)
            // These have no text card to shrink: they scroll as a whole when large text makes them taller than the sheet.
            is RewriteUiState.Empty -> ScrollingContent { EmptyContent(state, onClose = events::dismiss) }
            is RewriteUiState.TooLong -> ScrollingContent { TooLongContent(state, onClose = events::dismiss) }
            is RewriteUiState.Picking -> ScrollingContent { PickingContent(state, onPick = events::pick) }
            is RewriteUiState.Error -> ScrollingContent { ErrorContent(state.copy, events) }
            RewriteUiState.StorageUnavailable -> ScrollingContent { StorageUnavailableContent(onOpenApp = events::openApp) }
        }
    }
}

@Composable
private fun ScrollingContent(content: @Composable ColumnScope.() -> Unit) {
    Column(modifier = Modifier.verticalScroll(rememberScrollState()), content = content)
}

@Composable
private fun EmptyContent(state: RewriteUiState.Empty, onClose: () -> Unit) {
    val title = if (state.privateClip) R.string.rewrite_private_clip_title else R.string.rewrite_empty_title
    val body = when {
        state.privateClip -> R.string.rewrite_private_clip_body
        else -> when (state.source) {
            RewriteSource.Selection -> R.string.rewrite_empty_selection
            RewriteSource.Share -> R.string.rewrite_empty_share
            RewriteSource.Clipboard -> R.string.rewrite_empty_clipboard
        }
    }
    EmptyState(
        title = stringResource(title),
        body = stringResource(body),
        actionLabel = stringResource(R.string.rewrite_close),
        onAction = onClose,
    )
}

@Composable
private fun TooLongContent(state: RewriteUiState.TooLong, onClose: () -> Unit) {
    val numbers = NumberFormat.getIntegerInstance()
    EmptyState(
        title = stringResource(R.string.rewrite_too_long_title),
        body = stringResource(R.string.rewrite_too_long_body, numbers.format(state.limit), numbers.format(state.length)),
        actionLabel = stringResource(R.string.rewrite_close),
        onAction = onClose,
    )
}

@Composable
private fun PickingContent(state: RewriteUiState.Picking, onPick: (String) -> Unit) {
    SheetHeader(title = stringResource(R.string.rewrite_title_pick))
    Text(
        text = state.original,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = ORIGINAL_PREVIEW_LINES,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .padding(horizontal = SheetSidePadding)
            .fillMaxWidth()
            .clip(RewriteShapes.md)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .padding(RewriteDimens.space16),
    )
    PersonalityRow(
        personalities = state.personalities,
        selectedId = state.activeId,
        onSelect = onPick,
        modifier = Modifier.padding(top = RewriteDimens.space16),
    )
}

@Composable
private fun ErrorContent(copy: ErrorCopy, events: RewriteSheetEvents) {
    ErrorPanel(
        title = copy.title.resolve(),
        message = copy.message.resolve(),
        details = copy.details,
        onRetry = if (copy.fixInSettings) null else events::retry,
        onOpenSettings = events::openSettings,
        buttonSize = RewriteButtonSize.Large,
        settingsLabel = stringResource(if (copy.fixInSettings) R.string.rewrite_open_settings else R.string.components_settings),
        modifier = Modifier
            .padding(horizontal = SheetSidePadding)
            .padding(top = RewriteDimens.space8),
    )
}

/** Saved data cannot be opened: say so, and lead to the app, where the reset is. Retry would only wait again. */
@Composable
private fun StorageUnavailableContent(onOpenApp: () -> Unit) {
    ErrorPanel(
        title = stringResource(R.string.rewrite_storage_unavailable_title),
        message = stringResource(R.string.rewrite_storage_unavailable_message),
        onOpenSettings = onOpenApp,
        buttonSize = RewriteButtonSize.Large,
        settingsLabel = stringResource(R.string.rewrite_open_app),
        settingsIcon = R.drawable.ic_open_in_new,
        modifier = Modifier
            .padding(horizontal = SheetSidePadding)
            .padding(top = RewriteDimens.space8),
    )
}

/**
 * The sheet's title row: the gold sparkle, [title], and, when [personality] is given, the switcher chip at the
 * end that opens the personality row ([onSwitch]); the chip moves below the title when both do not fit. With
 * [announce], TalkBack reads the title when it changes ("Rewriting" to "Rewritten").
 */
@Composable
internal fun SheetHeader(
    title: String,
    personality: Personality? = null,
    onSwitch: (() -> Unit)? = null,
    announce: Boolean = false,
) {
    EndWrappingRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SheetSidePadding)
            .padding(bottom = RewriteDimens.space8)
            .heightIn(min = RewriteDimens.touch),
        spacing = RewriteDimens.space8,
        start = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_auto_awesome),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(RewriteDimens.icon),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics {
                        heading()
                        if (announce) liveRegion = LiveRegionMode.Polite
                    },
                )
            }
        },
        end = {
            if (personality != null && onSwitch != null) {
                SwitcherChip(
                    iconKey = personality.icon,
                    label = personality.name,
                    onClick = onSwitch,
                    modifier = Modifier.testTag(RewriteSheetTags.SWITCHER),
                )
            }
        },
    )
}

/** Personalities as a horizontally scrolling chip row that runs to the sheet's edges. */
@Composable
internal fun PersonalityRow(
    personalities: List<Personality>,
    selectedId: String?,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = SheetSidePadding),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
    ) {
        personalities.forEach { personality ->
            PersonalityChip(
                iconKey = personality.icon,
                label = personality.name,
                selected = personality.id == selectedId,
                onClick = { onSelect(personality.id) },
            )
        }
    }
}

/** How much of the original the "ask each time" picker shows. */
private const val ORIGINAL_PREVIEW_LINES = 4

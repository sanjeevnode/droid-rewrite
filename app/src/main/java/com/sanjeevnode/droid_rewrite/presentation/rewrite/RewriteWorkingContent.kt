package com.sanjeevnode.droid_rewrite.presentation.rewrite

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.text.WordDiffResult
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButton
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButtonSize
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButtonVariant
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteIconButton
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteLinearProgress
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteSegmentedToggle
import com.sanjeevnode.droid_rewrite.presentation.components.appendStreamingCaret
import com.sanjeevnode.droid_rewrite.presentation.components.effectsSpec
import com.sanjeevnode.droid_rewrite.presentation.components.rememberHaptics
import com.sanjeevnode.droid_rewrite.presentation.components.shimmer
import com.sanjeevnode.droid_rewrite.presentation.components.spatialSpec
import com.sanjeevnode.droid_rewrite.presentation.components.streamingCaretInlineContent
import com.sanjeevnode.droid_rewrite.presentation.components.toAnnotatedString
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteAlpha
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTextStyles
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/**
 * Loading and Result in one layout: the header with the personality switcher, the text card (the faded original
 * with a shimmer while loading, then the streamed result or the comparison), the status or Result/Compare row,
 * the read-only note, and the thumb-zone action row. The card scrolls when the text is long; the header and the
 * actions stay in place unless the sheet is too short for them (see [PinnedColumn]).
 */
@Composable
internal fun WorkingContent(state: RewriteUiState.Working, events: RewriteSheetEvents, modifier: Modifier = Modifier) {
    var switcherOpen by rememberSaveable { mutableStateOf(false) }
    val result = state as? RewriteUiState.Result
    val done = result != null && !result.streaming
    val reducedMotion = RewriteTheme.reducedMotion
    val scroll = rememberScrollState()
    val streaming = result?.streaming == true
    // While the text streams in, keep its newest words in view when it outgrows the card.
    LaunchedEffect(streaming) {
        if (streaming) snapshotFlow { scroll.maxValue }.collect { scroll.scrollTo(it) }
    }
    PinnedColumn(
        modifier = modifier,
        middleMinHeight = CARD_MIN_HEIGHT,
        top = {
            Column {
                SheetHeader(
                    title = stringResource(if (done) R.string.rewrite_title_done else R.string.rewrite_title_working),
                    personality = state.personality,
                    onSwitch = { switcherOpen = !switcherOpen },
                    announce = true,
                )
                AnimatedVisibility(
                    visible = switcherOpen,
                    enter = if (reducedMotion) EnterTransition.None else expandVertically(spatialSpec()) + fadeIn(effectsSpec()),
                    exit = if (reducedMotion) ExitTransition.None else shrinkVertically(spatialSpec()) + fadeOut(effectsSpec()),
                ) {
                    PersonalityRow(
                        personalities = state.personalities,
                        selectedId = state.personality?.id,
                        onSelect = { id ->
                            switcherOpen = false
                            if (id != state.personality?.id) events.switchPersonality(id)
                        },
                        modifier = Modifier.padding(bottom = RewriteDimens.space8),
                    )
                }
            }
        },
        middle = {
            Column(
                modifier = Modifier
                    .verticalScroll(scroll)
                    .padding(horizontal = SheetSidePadding),
            ) {
                TextCard(state)
            }
        },
        bottom = {
            Column {
                when (state) {
                    is RewriteUiState.Loading -> LoadingStatus(state)
                    is RewriteUiState.Result -> ResultMeta(state, onToggleCompare = events::toggleCompare)
                }
                if (state.showReadOnlyNote) ReadOnlyNote()
                ActionRow(state, events)
            }
        },
    )
}

/** The card that grows (on a spatial spring) from the faded original into the result. */
@Composable
private fun TextCard(state: RewriteUiState.Working) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RewriteShapes.lg)
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .animateContentSize(spatialSpec())
            .padding(RewriteDimens.space16),
    ) {
        when (state) {
            is RewriteUiState.Loading -> Text(
                text = state.original,
                style = RewriteTextStyles.rewriteText,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(RewriteAlpha.FADED)
                    .shimmer(enabled = true),
            )
            is RewriteUiState.Result -> if (state.compare) {
                CompareBody(state.diff)
            } else {
                ResultText(state.text, state.streaming)
            }
        }
    }
}

/** The result in the sheet's text style; the gold caret follows it while it streams. Selectable once complete. */
@Composable
private fun ResultText(text: String, streaming: Boolean) {
    val color = MaterialTheme.colorScheme.onSurface
    if (streaming) {
        Text(
            text = buildAnnotatedString {
                append(text)
                appendStreamingCaret()
            },
            inlineContent = streamingCaretInlineContent(),
            style = RewriteTextStyles.rewriteText,
            color = color,
        )
    } else {
        SelectionContainer {
            Text(text = text, style = RewriteTextStyles.rewriteText, color = color)
        }
    }
}

/**
 * The comparison: the original with removed words struck through, then the result with added words marked.
 * [diff] is computed by the ViewModel (off the main thread for long texts); null while it is being computed.
 */
@Composable
private fun CompareBody(diff: WordDiffResult?) {
    val scheme = MaterialTheme.colorScheme
    if (diff == null) {
        Column(verticalArrangement = Arrangement.spacedBy(RewriteDimens.space8)) {
            RewriteLinearProgress(Modifier.fillMaxWidth())
            Text(stringResource(R.string.rewrite_comparing), style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        }
        return
    }
    val colors = RewriteTheme.colors
    val original = remember(diff, colors) { diff.original.toAnnotatedString(colors) }
    val result = remember(diff, colors) { diff.result.toAnnotatedString(colors) }
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(RewriteDimens.space8)) {
            CompareLabel(stringResource(R.string.components_original))
            Text(original, style = RewriteTextStyles.rewriteText, color = scheme.onSurface)
            CompareLabel(stringResource(R.string.components_result))
            Text(result, style = RewriteTextStyles.rewriteText, color = scheme.onSurface)
        }
    }
}

@Composable
private fun CompareLabel(text: String) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** The straight progress bar and the status line ("Rewriting with Gemini 3.5 Flash · Plain English"), read politely. */
@Composable
private fun LoadingStatus(state: RewriteUiState.Loading) {
    val personality = state.personality
    val model = state.modelDisplayName
    val status = if (personality != null && model != null) {
        stringResource(R.string.rewrite_status, model, personality.name)
    } else {
        stringResource(R.string.rewrite_status_starting)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SheetSidePadding, vertical = RewriteDimens.space12),
        verticalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
    ) {
        RewriteLinearProgress(Modifier.fillMaxWidth())
        Text(
            text = status,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .testTag(RewriteSheetTags.STATUS)
                .semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/**
 * Result | Compare (once the text is complete) and the model id, end-aligned; the model id moves to its own line
 * when it does not fit next to the toggle, so it is cut short only when it is wider than the sheet.
 */
@Composable
private fun ResultMeta(state: RewriteUiState.Result, onToggleCompare: () -> Unit) {
    val modelLabel = stringResource(R.string.rewrite_model_description, state.modelId)
    val haptics = rememberHaptics()
    EndWrappingRow(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RewriteDimens.touch)
            .padding(horizontal = SheetSidePadding, vertical = RewriteDimens.space8),
        start = {
            if (!state.streaming) {
                RewriteSegmentedToggle(
                    options = listOf(stringResource(R.string.rewrite_view_result), stringResource(R.string.rewrite_view_compare)),
                    selectedIndex = if (state.compare) 1 else 0,
                    onSelect = { index ->
                        if ((index == 1) != state.compare) {
                            haptics.tick()
                            onToggleCompare()
                        }
                    },
                    modifier = Modifier.width(IntrinsicSize.Max),
                )
            }
        },
        end = {
            Text(
                text = state.modelId,
                style = RewriteTextStyles.modelId,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.End,
                modifier = Modifier
                    .testTag(RewriteSheetTags.MODEL_ID)
                    .semantics { contentDescription = modelLabel },
            )
        },
    )
}

/** Why a read-only selection offers Copy instead of Replace. */
@Composable
private fun ReadOnlyNote() {
    Row(
        modifier = Modifier.padding(horizontal = SheetSidePadding, vertical = RewriteDimens.space8),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_info),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(RewriteDimens.iconSmall),
        )
        Text(
            text = stringResource(R.string.rewrite_read_only_note),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * The thumb-zone actions, 56dp tall. Editable: Retry (outlined icon) · Copy (tonal) · Replace (filled, grows).
 * Read-only: Retry · Share (tonal) · Copy (filled, grows). Copy, Share and Replace wait for the complete text;
 * Retry works at any time. At large font sizes the main action moves to its own full-width line.
 */
@Composable
private fun ActionRow(state: RewriteUiState.Working, events: RewriteSheetEvents) {
    val result = state as? RewriteUiState.Result
    val ready = result != null && !result.streaming
    val copied = result?.copied == true
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SheetSidePadding)
            .padding(top = RewriteDimens.space8),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
        verticalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        RewriteIconButton(
            iconRes = R.drawable.ic_refresh,
            contentDescription = stringResource(R.string.rewrite_retry),
            onClick = events::retry,
            outlined = true,
            modifier = Modifier.size(RewriteDimens.buttonLarge),
        )
        if (state.editable) {
            CopyButton(copied, ready, RewriteButtonVariant.Tonal, onClick = events::copy)
            RewriteButton(
                text = stringResource(R.string.rewrite_replace),
                onClick = events::replace,
                variant = RewriteButtonVariant.Filled,
                size = RewriteButtonSize.Large,
                leadingIcon = R.drawable.ic_check,
                enabled = ready,
                modifier = Modifier
                    .weight(1f)
                    .testTag(RewriteSheetTags.PRIMARY_ACTION),
            )
        } else {
            RewriteButton(
                text = stringResource(R.string.rewrite_share),
                onClick = events::share,
                variant = RewriteButtonVariant.Tonal,
                size = RewriteButtonSize.Large,
                enabled = ready,
            )
            CopyButton(
                copied = copied,
                enabled = ready,
                variant = RewriteButtonVariant.Filled,
                onClick = events::copy,
                icon = R.drawable.ic_content_copy,
                modifier = Modifier
                    .weight(1f)
                    .testTag(RewriteSheetTags.PRIMARY_ACTION),
            )
        }
    }
}

/** The least the text card shrinks to before the whole sheet scrolls instead (large text, small screens). */
private val CARD_MIN_HEIGHT = 160.dp

/** Copy, which reads "Copied" with a check for a moment after copying where the system shows no confirmation. */
@Composable
private fun CopyButton(
    copied: Boolean,
    enabled: Boolean,
    variant: RewriteButtonVariant,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
) {
    RewriteButton(
        text = stringResource(if (copied) R.string.rewrite_copied else R.string.rewrite_copy),
        onClick = onClick,
        variant = variant,
        size = RewriteButtonSize.Large,
        leadingIcon = if (copied) R.drawable.ic_check else icon,
        enabled = enabled,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
    )
}

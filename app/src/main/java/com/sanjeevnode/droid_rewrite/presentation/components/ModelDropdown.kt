package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldLabelPosition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTextStyles

/**
 * Picks a model from the live list: an exposed drop-down showing [selected] in monospace, a search box at
 * the top of the menu, and a refresh icon button beside it ([onRefresh]). While [loading] with no models
 * yet it shows a skeleton; while refreshing a list it already has, a progress bar. [error] (what happened
 * and what to do) shows under it with an error icon. [helperText] is a neutral note in the same place, for a
 * choice still to make rather than something that went wrong; [error] wins when both are given.
 *
 * [suggested] is the model the app suggests (see `ModelSuggester`). It is only ever a suggestion: its row in
 * the menu carries a "Suggested" tag, and while nothing is selected the field says "Choose a model" and a
 * one-tap "Use suggested · <id>" action under it picks the suggestion through [onSelect]. Nothing is selected
 * without the user's tap.
 */
@Composable
fun ModelDropdown(
    models: List<String>,
    selected: String?,
    onSelect: (String) -> Unit,
    loading: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    label: String = stringResource(R.string.components_model_label),
    suggested: String? = null,
    helperText: String? = null,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val scheme = MaterialTheme.colorScheme
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(RewriteDimens.space4)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space4),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loading && models.isEmpty()) {
                val loadingText = stringResource(R.string.components_loading_models)
                Box(
                    Modifier
                        .weight(1f)
                        .heightIn(min = SKELETON_HEIGHT)
                        .clip(RewriteShapes.sm)
                        .background(scheme.surfaceContainerHighest)
                        .shimmer(enabled = true)
                        .clearAndSetSemantics { contentDescription = loadingText },
                )
            } else {
                ExposedDropdownMenuBox(
                    expanded = expanded,
                    onExpandedChange = { expanded = it && models.isNotEmpty() },
                    modifier = Modifier.weight(1f),
                ) {
                    // Read-only, so a new state per selection is all the field needs.
                    val fieldState = remember(selected) { TextFieldState(selected.orEmpty()) }
                    OutlinedTextField(
                        state = fieldState,
                        readOnly = true,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        textStyle = RewriteTextStyles.modelId,
                        // The label stays small above the value, so an empty field can say "Choose a model".
                        labelPosition = TextFieldLabelPosition.Cutout(isAlwaysMinimized = true),
                        label = { Text(label) },
                        placeholder = {
                            Text(stringResource(if (models.isEmpty()) R.string.components_no_models else R.string.components_choose_model))
                        },
                        trailingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_drop_down),
                                contentDescription = null,
                                modifier = Modifier.rotate(if (expanded) HALF_TURN else 0f),
                            )
                        },
                        isError = error != null,
                        shape = RewriteShapes.sm,
                        colors = rewriteTextFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled = models.isNotEmpty()),
                    )
                    // A focusable DropdownMenu, not ExposedDropdownMenu: for a read-only anchor the exposed menu's
                    // window is flagged FLAG_ALT_FOCUSABLE_IM, so the soft keyboard could never reach the search box.
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = {
                            expanded = false
                            query = ""
                        },
                        modifier = Modifier.exposedDropdownSize(matchAnchorWidth = true),
                        properties = PopupProperties(focusable = true),
                        shape = RewriteShapes.sm,
                        containerColor = scheme.surfaceContainer,
                    ) {
                        ModelMenuContent(
                            models = models,
                            selected = selected,
                            suggested = suggested,
                            query = query,
                            onQueryChange = { query = it },
                            onPick = { id ->
                                expanded = false
                                query = ""
                                onSelect(id)
                            },
                        )
                    }
                }
            }
            RewriteIconButton(
                iconRes = R.drawable.ic_refresh,
                contentDescription = stringResource(R.string.components_refresh_models),
                onClick = onRefresh,
                enabled = !loading,
            )
        }
        if (loading && models.isNotEmpty()) RewriteLinearProgress(Modifier.fillMaxWidth())
        if (selected == null && suggested != null) {
            RewriteButton(
                text = stringResource(R.string.components_use_suggested, suggested),
                onClick = { onSelect(suggested) },
                variant = RewriteButtonVariant.Tonal,
            )
        }
        if (error != null) {
            Row(
                modifier = Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(painterResource(R.drawable.ic_error), contentDescription = null, tint = scheme.error, modifier = Modifier.size(RewriteDimens.iconSmall))
                Text(error, style = MaterialTheme.typography.bodySmall, color = scheme.error)
            }
        } else if (helperText != null) {
            Text(helperText, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ModelMenuContent(
    models: List<String>,
    selected: String?,
    suggested: String?,
    query: String,
    onQueryChange: (String) -> Unit,
    onPick: (String) -> Unit,
) {
    val filtered = remember(models, query) { filterModels(models, query) }
    RewriteTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = stringResource(R.string.components_search_models),
        leadingIcon = R.drawable.ic_search,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = RewriteDimens.space8, vertical = RewriteDimens.space4),
    )
    if (filtered.isEmpty()) {
        Text(
            text = stringResource(R.string.components_no_models_match),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(RewriteDimens.space16),
        )
    }
    val suggestedLabel = stringResource(R.string.components_model_suggested)
    filtered.forEach { id ->
        val isSelected = id == selected
        DropdownMenuItem(
            text = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
                    verticalArrangement = Arrangement.spacedBy(RewriteDimens.space4),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(id, style = RewriteTextStyles.modelId)
                    if (id == suggested) RewriteTag(suggestedLabel)
                }
            },
            onClick = { onPick(id) },
            trailingIcon = if (isSelected) {
                { Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
            } else {
                null
            },
            modifier = Modifier.semantics { this.selected = isSelected },
        )
    }
}

/** Models whose id contains every space-separated word of [query], ignoring case. */
internal fun filterModels(models: List<String>, query: String): List<String> {
    val words = query.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (words.isEmpty()) return models
    return models.filter { id -> words.all { id.contains(it, ignoreCase = true) } }
}

private val SKELETON_HEIGHT = 56.dp
private const val HALF_TURN = 180f

@ThemePreviews
@Composable
private fun ModelDropdownPreview() = PreviewSurface {
    val models = listOf("gemini-3.8-flash", "gemini-3.8-flash-lite", "gemini-3.8-pro", "gemma-4-27b-it")
    ModelDropdown(
        models = models,
        selected = "gemini-3.8-flash",
        onSelect = {},
        loading = false,
        onRefresh = {},
        modifier = Modifier.fillMaxWidth(),
        suggested = "gemini-3.8-flash-lite",
    )
    ModelDropdown(
        models = models,
        selected = null,
        onSelect = {},
        loading = false,
        onRefresh = {},
        modifier = Modifier.fillMaxWidth(),
        suggested = "gemini-3.8-flash-lite",
    )
    ModelDropdown(models = emptyList(), selected = null, onSelect = {}, loading = true, onRefresh = {}, modifier = Modifier.fillMaxWidth())
    ModelDropdown(
        models = emptyList(),
        selected = null,
        onSelect = {},
        loading = false,
        onRefresh = {},
        modifier = Modifier.fillMaxWidth(),
        error = "Could not load models. Check your connection and try again.",
    )
}

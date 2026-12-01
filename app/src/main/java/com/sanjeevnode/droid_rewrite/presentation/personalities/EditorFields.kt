package com.sanjeevnode.droid_rewrite.presentation.personalities

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.PersonalityIcons
import com.sanjeevnode.droid_rewrite.domain.model.Provider
import com.sanjeevnode.droid_rewrite.presentation.components.ErrorPanel
import com.sanjeevnode.droid_rewrite.presentation.components.ModelDropdown
import com.sanjeevnode.droid_rewrite.presentation.components.PersonalityIconTile
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButton
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteButtonVariant
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteCard
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteLinearProgress
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteTextField
import com.sanjeevnode.droid_rewrite.presentation.main.RewriteModalSheet
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTextStyles

/** A group title inside the editor, read as a heading. */
@Composable
internal fun EditorLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.semantics { heading() },
    )
}

/**
 * The icon row: the current icon (stamped) among the saved icon and four quick choices, and "More icons".
 * [selectedIconModifier] goes on the current icon's tile.
 */
@Composable
internal fun IconPickerRow(
    icon: String,
    savedIcon: String,
    onIconChange: (String) -> Unit,
    onMoreIcons: () -> Unit,
    modifier: Modifier = Modifier,
    selectedIconModifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(RewriteDimens.space8)) {
        EditorLabel(stringResource(R.string.personalities_editor_icon))
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space4),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            quickIconChoices(current = icon, saved = savedIcon).forEach { key ->
                val selected = key == icon
                IconChoice(
                    iconKey = key,
                    selected = selected,
                    onClick = { onIconChange(key) },
                    tileModifier = if (selected) selectedIconModifier else Modifier,
                )
            }
            RewriteButton(
                text = stringResource(R.string.personalities_editor_more_icons),
                onClick = onMoreIcons,
                variant = RewriteButtonVariant.Text,
            )
        }
    }
}

/** One icon to pick: a 40dp tile (stamped when [selected], with [tileModifier]) inside a 48dp target, announced by name. */
@Composable
internal fun IconChoice(
    iconKey: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tileModifier: Modifier = Modifier,
) {
    val description = stringResource(R.string.personalities_editor_icon_description, iconKey.replace('_', ' '))
    Box(
        modifier = modifier
            .size(RewriteDimens.touch)
            .clip(RewriteShapes.xs)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        PersonalityIconTile(iconKey, modifier = tileModifier, stamped = selected)
    }
}

/** Every personality icon in a grid. Picking one closes the sheet. */
@Composable
internal fun IconSheet(current: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    RewriteModalSheet(onDismissRequest = onDismiss) {
        Text(
            text = stringResource(R.string.personalities_editor_choose_icon),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .padding(horizontal = RewriteDimens.space24)
                .padding(bottom = RewriteDimens.space8)
                .semantics { heading() },
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(ICON_CELL),
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup(),
            contentPadding = PaddingValues(
                start = RewriteDimens.space16,
                end = RewriteDimens.space16,
                bottom = RewriteDimens.space24,
            ),
            horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space4),
            verticalArrangement = Arrangement.spacedBy(RewriteDimens.space4),
        ) {
            items(PersonalityIcons.ALL, key = { it }) { key ->
                Box(contentAlignment = Alignment.Center) {
                    IconChoice(iconKey = key, selected = key == current, onClick = { onPick(key) })
                }
            }
        }
    }
}

/**
 * The model override: a provider menu ("Use global" or a provider) and, once a provider is chosen, the model
 * list of that provider, which tags the app's suggested model and offers it in one tap. Choosing "Use global"
 * clears both.
 */
@Composable
internal fun ModelOverrideFields(
    state: PersonalityEditorUiState,
    actions: PersonalityEditorActions,
    modifier: Modifier = Modifier,
) {
    val provider = state.draft.providerOverride
    Column(modifier, verticalArrangement = Arrangement.spacedBy(RewriteDimens.space8)) {
        EditorLabel(stringResource(R.string.personalities_editor_override))
        Text(
            text = stringResource(R.string.personalities_editor_override_help),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ProviderMenu(selected = provider, onSelect = actions::setProvider)
        if (provider == null) {
            RewriteTextField(
                value = "",
                onValueChange = {},
                label = stringResource(R.string.personalities_editor_model),
                supportingText = stringResource(R.string.personalities_editor_model_global),
                enabled = false,
                readOnly = true,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            // A model still to choose is a step, not a mistake: it is a neutral note (Save says the rest by being
            // disabled), and only once the list is there to choose from.
            val missingModel = stringResource(R.string.personalities_editor_model_required)
                .takeIf { !state.draft.overrideValid && !state.modelsLoading }
            ModelDropdown(
                models = state.models,
                selected = state.draft.modelOverride,
                onSelect = actions::setModel,
                loading = state.modelsLoading,
                onRefresh = actions::refreshModels,
                error = state.modelLoadError?.let { errorCopy(it.error).withDetails },
                helperText = missingModel,
                label = stringResource(R.string.personalities_editor_model),
                suggested = state.suggestedModel,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ProviderMenu(selected: Provider?, onSelect: (Provider?) -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val useGlobal = stringResource(R.string.personalities_editor_use_global)
    val options: List<Provider?> = listOf(null) + Provider.entries
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        RewriteTextField(
            value = selected?.displayName ?: useGlobal,
            onValueChange = {},
            readOnly = true,
            label = stringResource(R.string.personalities_editor_provider),
            trailingIcon = {
                Icon(
                    painter = painterResource(R.drawable.ic_arrow_drop_down),
                    contentDescription = null,
                    modifier = Modifier.rotate(if (expanded) HALF_TURN else 0f),
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RewriteShapes.sm,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                DropdownMenuItem(
                    text = { Text(option?.displayName ?: useGlobal) },
                    onClick = {
                        expanded = false
                        onSelect(option)
                    },
                    trailingIcon = if (isSelected) {
                        { Icon(painterResource(R.drawable.ic_check), contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                    } else {
                        null
                    },
                    modifier = Modifier.semantics { this.selected = isSelected },
                )
            }
        }
    }
}

/** "Test on sample": the fixed sample, a Test button and the result, the progress or the explained error. */
@Composable
internal fun SampleTestSection(
    sample: String,
    test: SampleTest,
    canTest: Boolean,
    onTest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(RewriteDimens.space8)) {
        EditorLabel(stringResource(R.string.personalities_editor_test))
        Text(
            text = sample,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RewriteShapes.md)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                .padding(RewriteDimens.space12),
        )
        RewriteButton(
            text = stringResource(if (test is SampleTest.Idle) R.string.personalities_editor_test else R.string.personalities_editor_test_again),
            onClick = onTest,
            variant = RewriteButtonVariant.Tonal,
            leadingIcon = R.drawable.ic_play_arrow,
            enabled = canTest,
        )
        when (test) {
            SampleTest.Idle -> Unit
            is SampleTest.Running -> RewriteCard(Modifier.fillMaxWidth()) {
                RewriteLinearProgress(Modifier.fillMaxWidth())
                Text(
                    text = test.modelName?.let { stringResource(R.string.personalities_editor_testing_with, it) }
                        ?: stringResource(R.string.personalities_editor_testing),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .padding(top = RewriteDimens.space8)
                        .semantics { liveRegion = LiveRegionMode.Polite },
                )
                if (test.text.isNotEmpty()) {
                    Text(test.text, style = RewriteTextStyles.rewriteText, modifier = Modifier.padding(top = RewriteDimens.space8))
                }
            }
            is SampleTest.Done -> RewriteCard(Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.personalities_editor_result),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
                Text(test.text, style = RewriteTextStyles.rewriteText, modifier = Modifier.padding(top = RewriteDimens.space4))
                test.modelName?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = RewriteDimens.space8),
                    )
                }
            }
            is SampleTest.Failed -> RewriteCard(Modifier.fillMaxWidth()) {
                val copy = errorCopy(test.error)
                ErrorPanel(title = copy.title, message = copy.message, details = copy.details, onRetry = onTest.takeIf { canTest })
            }
        }
    }
}

/** A field's helper line under it; as an error it carries the error icon as well as the words. */
@Composable
internal fun FieldHelp(text: String, modifier: Modifier = Modifier, isError: Boolean = false) {
    val color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier.padding(horizontal = RewriteDimens.space16),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isError) {
            Icon(painterResource(R.drawable.ic_error), contentDescription = null, tint = color, modifier = Modifier.size(RewriteDimens.iconSmall))
        }
        Text(text = text, style = MaterialTheme.typography.bodySmall, color = color)
    }
}

private val ICON_CELL = 56.dp
private const val HALF_TURN = 180f

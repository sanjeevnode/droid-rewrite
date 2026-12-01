package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes

/**
 * A personality in the Personalities list: icon tile (stamped when [active]), name, Active and Built-in
 * tags, a two-line preview of the prompt and a ⋮ menu with Edit, Duplicate and Delete. The built-in
 * personality cannot be deleted, so its menu shows Reset instead of Delete.
 *
 * Tapping the card makes it active ([onClick]). [lifted] raises it while it is dragged; [dragHandle] is an
 * optional trailing slot for the reorder handle. [iconModifier] goes on the icon tile, for example to share it
 * with the editor as its own element.
 */
@Composable
fun PersonalityCard(
    personality: Personality,
    active: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    lifted: Boolean = false,
    dragHandle: (@Composable () -> Unit)? = null,
    iconModifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val preview = remember(personality.prompt) { personality.prompt.lines().joinToString(" ") { it.trim() }.trim() }
    RewriteCard(
        modifier = modifier,
        active = active,
        lifted = lifted,
        onClick = onClick,
        onClickLabel = stringResource(R.string.components_use_personality),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space16)) {
            PersonalityIconTile(personality.icon, modifier = iconModifier, stamped = active)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RewriteDimens.space4)) {
                Text(personality.name, style = MaterialTheme.typography.titleMedium)
                if (active || personality.builtIn) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
                        verticalArrangement = Arrangement.spacedBy(RewriteDimens.space4),
                    ) {
                        if (active) {
                            RewriteTag(stringResource(R.string.components_tag_active), tone = RewriteTagTone.Active, icon = R.drawable.ic_check)
                        }
                        if (personality.builtIn) RewriteTag(stringResource(R.string.components_tag_built_in))
                    }
                }
                Text(
                    text = preview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                PersonalityMenu(
                    personalityName = personality.name,
                    builtIn = personality.builtIn,
                    onEdit = onEdit,
                    onDuplicate = onDuplicate,
                    onDelete = onDelete,
                    onReset = onReset,
                )
                dragHandle?.invoke()
            }
        }
    }
}

@Composable
private fun PersonalityMenu(
    personalityName: String,
    builtIn: Boolean,
    onEdit: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
    onReset: () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        RewriteIconButton(
            iconRes = R.drawable.ic_more_vert,
            contentDescription = stringResource(R.string.components_more_options, personalityName),
            onClick = { expanded = true },
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = RewriteShapes.sm,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            val close = { action: () -> Unit ->
                expanded = false
                action()
            }
            MenuItem(R.string.components_edit, R.drawable.ic_edit) { close(onEdit) }
            MenuItem(R.string.components_duplicate, R.drawable.ic_content_copy) { close(onDuplicate) }
            if (builtIn) {
                MenuItem(R.string.components_reset, R.drawable.ic_restart_alt) { close(onReset) }
            } else {
                MenuItem(R.string.components_delete, R.drawable.ic_delete, color = MaterialTheme.colorScheme.error) { close(onDelete) }
            }
        }
    }
}

@Composable
private fun MenuItem(
    @StringRes textRes: Int,
    @DrawableRes iconRes: Int,
    color: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(stringResource(textRes)) },
        onClick = onClick,
        leadingIcon = { Icon(painterResource(iconRes), contentDescription = null) },
        colors = MenuDefaults.itemColors(textColor = color, leadingIconColor = color),
    )
}

@ThemePreviews
@Composable
private fun PersonalityCardPreview() = PreviewSurface {
    PersonalityCard(
        personality = DefaultPersonalities.plainEnglish,
        active = true,
        onClick = {},
        onEdit = {},
        onDuplicate = {},
        onDelete = {},
        onReset = {},
        modifier = Modifier.fillMaxWidth(),
    )
    PersonalityCard(
        personality = DefaultPersonalities.starters.first(),
        active = false,
        onClick = {},
        onEdit = {},
        onDuplicate = {},
        onDelete = {},
        onReset = {},
        modifier = Modifier.fillMaxWidth(),
        lifted = true,
    )
}

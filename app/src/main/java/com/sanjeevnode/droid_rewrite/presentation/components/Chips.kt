package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.DefaultPersonalities
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes

/**
 * A personality as a 40dp chip ([RewriteShapes.sm]) with its icon, for the sheet's "ask each time" picker
 * row. [selected] (the active personality) fills it with `primaryContainer`; the others are outlined.
 */
@Composable
fun PersonalityChip(
    iconKey: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val container by animateColorAsState(
        if (selected) scheme.primaryContainer else Color.Transparent,
        effectsSpec(),
        label = "chipContainer",
    )
    val content = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant
    Row(
        modifier = modifier
            .chipContainer(container, border = if (selected) null else scheme.outlineVariant)
            .selectable(
                selected = selected,
                role = Role.Button,
                interactionSource = null,
                indication = StateLayerIndication(content),
                onClick = onClick,
            )
            .padding(start = RewriteDimens.space8, end = RewriteDimens.space16, top = RewriteDimens.space4, bottom = RewriteDimens.space4),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChipLabel(iconKey, label, content)
    }
}

/**
 * The current personality as a tonal chip with a drop-down arrow; tapping it opens the personality switcher.
 * 40dp tall, [RewriteShapes.sm], quiet `secondaryContainer` fill.
 */
@Composable
fun SwitcherChip(
    iconKey: String,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val content = scheme.onSecondaryContainer
    Row(
        modifier = modifier
            .chipContainer(scheme.secondaryContainer, border = null)
            .clickable(
                onClickLabel = stringResource(R.string.components_switch_personality),
                role = Role.Button,
                interactionSource = null,
                indication = StateLayerIndication(scheme.scrim),
                onClick = onClick,
            )
            .padding(horizontal = RewriteDimens.space8, vertical = RewriteDimens.space4),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ChipLabel(iconKey, label, content)
        Icon(
            painter = painterResource(R.drawable.ic_arrow_drop_down),
            contentDescription = null,
            tint = content,
            modifier = Modifier.size(RewriteDimens.iconSmall),
        )
    }
}

/** The square chip container: 40dp tall inside a 48dp touch target, [RewriteShapes.sm]. */
private fun Modifier.chipContainer(container: Color, border: Color?): Modifier = this
    .minimumInteractiveComponentSize()
    .heightIn(min = RewriteDimens.chip)
    .clip(RewriteShapes.sm)
    .background(container)
    .then(if (border != null) Modifier.border(1.dp, border, RewriteShapes.sm) else Modifier)

/** The personality icon and label shared by both chips. */
@Composable
private fun ChipLabel(iconKey: String, label: String, content: Color) {
    Icon(
        painter = painterResource(personalityIconRes(iconKey)),
        contentDescription = null,
        tint = content,
        modifier = Modifier.size(RewriteDimens.iconSmall),
    )
    Text(text = label, color = content, style = MaterialTheme.typography.labelLarge)
}

@ThemePreviews
@Composable
private fun ChipsPreview() = PreviewSurface {
    Row(
        modifier = Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space8),
    ) {
        DefaultPersonalities.initial.forEachIndexed { index, personality ->
            PersonalityChip(personality.icon, personality.name, selected = index == 0, onClick = {})
        }
    }
    SwitcherChip(DefaultPersonalities.plainEnglish.icon, DefaultPersonalities.plainEnglish.name, onClick = {})
}

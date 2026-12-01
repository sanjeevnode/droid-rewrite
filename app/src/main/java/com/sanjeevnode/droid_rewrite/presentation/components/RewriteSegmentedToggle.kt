package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens

/**
 * A single-choice toggle drawn as connected square segments (for example Result | Compare). The outer
 * corners are 4dp, the inner corners 2dp, with 2dp gaps. The selected segment fills with `primary` and
 * shows a check; the others use the quiet `secondaryContainer`. Segments share the width equally and
 * keep equal heights when a label wraps at large font scales.
 *
 * [icons], when given, holds one decorative icon per option (the label names it). As in Material's segmented
 * buttons, the check takes the selected segment's icon place.
 */
@Composable
fun RewriteSegmentedToggle(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    icons: List<Int>? = null,
) {
    require(icons == null || icons.size == options.size) { "Give one icon per option" }
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(IntrinsicSize.Min)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(SEGMENT_GAP),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val scheme = MaterialTheme.colorScheme
            val container by animateColorAsState(
                targetValue = if (selected) scheme.primary else scheme.secondaryContainer,
                animationSpec = effectsSpec(),
                label = "segmentContainer",
            )
            val content by animateColorAsState(
                targetValue = if (selected) scheme.onPrimary else scheme.onSecondaryContainer,
                animationSpec = effectsSpec(),
                label = "segmentContent",
            )
            val shape = segmentShape(index, options.size)
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = RewriteDimens.button)
                    .clip(shape)
                    .background(container)
                    .selectable(
                        selected = selected,
                        role = Role.RadioButton,
                        interactionSource = null,
                        indication = StateLayerIndication(if (selected) scheme.scrim else content),
                        onClick = { onSelect(index) },
                    )
                    .padding(horizontal = RewriteDimens.space12, vertical = RewriteDimens.space8),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val icon = segmentIcon(selected, icons?.get(index))
                if (icon != null) {
                    Icon(
                        painter = painterResource(icon),
                        contentDescription = null,
                        tint = content,
                        modifier = Modifier.size(RewriteDimens.iconSmall),
                    )
                    Spacer(Modifier.width(RewriteDimens.space8))
                }
                Text(text = label, color = content, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
            }
        }
    }
}

/** The icon a segment shows: the check when [selected], else its own [icon] (none without one). */
@DrawableRes
internal fun segmentIcon(selected: Boolean, @DrawableRes icon: Int?): Int? = if (selected) R.drawable.ic_check else icon

/** Outer corners 4dp, inner corners 2dp; a lone segment is 4dp all round. */
internal fun segmentShape(index: Int, count: Int): RoundedCornerShape {
    val first = index == 0
    val last = index == count - 1
    return RoundedCornerShape(
        topStart = if (first) OUTER_RADIUS else INNER_RADIUS,
        bottomStart = if (first) OUTER_RADIUS else INNER_RADIUS,
        topEnd = if (last) OUTER_RADIUS else INNER_RADIUS,
        bottomEnd = if (last) OUTER_RADIUS else INNER_RADIUS,
    )
}

private val OUTER_RADIUS = 4.dp
private val INNER_RADIUS = 2.dp
private val SEGMENT_GAP = 2.dp

@ThemePreviews
@Composable
private fun RewriteSegmentedTogglePreview() = PreviewSurface {
    var selected by remember { mutableIntStateOf(0) }
    RewriteSegmentedToggle(listOf("Result", "Compare"), selected, { selected = it })
    RewriteSegmentedToggle(
        options = listOf("System", "Light", "Dark"),
        selectedIndex = 2,
        onSelect = {},
        modifier = Modifier.fillMaxWidth(),
        icons = listOf(R.drawable.ic_brightness_auto, R.drawable.ic_light_mode, R.drawable.ic_dark_mode),
    )
}

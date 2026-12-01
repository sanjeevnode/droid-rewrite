package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes

/** One destination of [RewriteNavigationBar]: an outlined [icon], a filled [selectedIcon] and a [label]. */
@Immutable
data class RewriteNavItem(
    val label: String,
    @param:DrawableRes val icon: Int,
    @param:DrawableRes val selectedIcon: Int,
)

/**
 * The app's bottom navigation (three destinations: Home, Personalities, Settings). A `surfaceContainer` bar
 * with a square 56 x 32dp `primaryContainer` indicator behind the selected item's filled icon. Labels are
 * always visible. It pads itself for the bottom and side system bars.
 */
@Composable
fun RewriteNavigationBar(
    items: List<RewriteNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .heightIn(min = BAR_HEIGHT)
                .selectableGroup(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                key(index) {
                    NavigationItem(
                        item = item,
                        selected = index == selectedIndex,
                        onClick = { onSelect(index) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun NavigationItem(item: RewriteNavItem, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val scheme = MaterialTheme.colorScheme
    val interactionSource = remember { MutableInteractionSource() }
    val indicator by animateColorAsState(
        if (selected) scheme.primaryContainer else scheme.surfaceContainer,
        effectsSpec(),
        label = "navIndicator",
    )
    val iconTint = if (selected) scheme.onPrimaryContainer else scheme.onSurfaceVariant
    Column(
        modifier = modifier
            .selectable(
                selected = selected,
                role = Role.Tab,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(vertical = RewriteDimens.space12),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(RewriteDimens.space4),
    ) {
        Box(
            modifier = Modifier
                .size(INDICATOR_WIDTH, INDICATOR_HEIGHT)
                .clip(RewriteShapes.sm)
                .background(indicator)
                .indication(interactionSource, StateLayerIndication(scheme.onSurface)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(if (selected) item.selectedIcon else item.icon),
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(RewriteDimens.icon),
            )
        }
        Text(
            text = item.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) scheme.onSurface else scheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

private val BAR_HEIGHT = 80.dp
private val INDICATOR_WIDTH = 56.dp
private val INDICATOR_HEIGHT = 32.dp

@ThemePreviews
@Composable
private fun RewriteNavigationBarPreview() = PreviewSurface {
    RewriteNavigationBar(
        items = listOf(
            RewriteNavItem("Home", R.drawable.ic_home, R.drawable.ic_home_filled),
            RewriteNavItem("Personalities", R.drawable.ic_theater_comedy, R.drawable.ic_theater_comedy_filled),
            RewriteNavItem("Settings", R.drawable.ic_settings, R.drawable.ic_settings_filled),
        ),
        selectedIndex = 1,
        onSelect = {},
    )
}

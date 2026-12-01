package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteAlpha
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes

/**
 * Rewrite's square switch (52 x 32dp). Off: a `surfaceContainerHighest` track ([RewriteShapes.sm]) with an
 * `outline` edge and a small `outline` thumb ([RewriteShapes.xs]). On: a `primary` track with a larger
 * `onPrimary` thumb. The thumb springs across, or snaps under reduced motion.
 *
 * It exposes [Role.Switch] and its on/off state. Pass a null [onCheckedChange] when a parent row handles
 * the toggle (see [SettingsSwitchRow]); the switch is then drawn only and has no semantics of its own.
 */
@Composable
fun RewriteSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    val thumbSize by animateDpAsState(if (checked) THUMB_ON else THUMB_OFF, spatialSpec(), label = "thumbSize")
    val thumbStart by animateDpAsState(if (checked) THUMB_ON_START else THUMB_OFF_START, spatialSpec(), label = "thumbStart")
    val trackColor by animateColorAsState(
        if (checked) scheme.primary else scheme.surfaceContainerHighest,
        effectsSpec(),
        label = "trackColor",
    )
    val edgeColor by animateColorAsState(if (checked) scheme.primary else scheme.outline, effectsSpec(), label = "edgeColor")
    val thumbColor by animateColorAsState(if (checked) scheme.onPrimary else scheme.outline, effectsSpec(), label = "thumbColor")
    val toggle = if (onCheckedChange != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                interactionSource = null,
                indication = null,
                onValueChange = onCheckedChange,
            )
    } else {
        Modifier
    }
    Box(
        modifier = modifier
            .then(toggle)
            .alpha(if (enabled) 1f else RewriteAlpha.DISABLED)
            .size(TRACK_WIDTH, TRACK_HEIGHT)
            .clip(RewriteShapes.sm)
            .background(trackColor)
            .border(EDGE_WIDTH, edgeColor, RewriteShapes.sm),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset { IntOffset(thumbStart.roundToPx(), 0) }
                .size(thumbSize)
                .clip(RewriteShapes.xs)
                .background(thumbColor),
        )
    }
}

private val TRACK_WIDTH = 52.dp
private val TRACK_HEIGHT = 32.dp
private val EDGE_WIDTH = 2.dp
private val THUMB_OFF = 16.dp
private val THUMB_ON = 24.dp

/** Thumb centres sit 16dp from either end of the track. */
private val THUMB_OFF_START = 8.dp
private val THUMB_ON_START = 24.dp

@ThemePreviews
@Composable
private fun RewriteSwitchPreview() = PreviewSurface {
    var checked by remember { mutableStateOf(true) }
    Row {
        RewriteSwitch(checked = checked, onCheckedChange = { checked = it })
        RewriteSwitch(checked = false, onCheckedChange = {})
        RewriteSwitch(checked = true, onCheckedChange = {}, enabled = false)
    }
}

package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.annotation.DrawableRes
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.LayoutDirection

/** A decorative directional icon (chevron, arrow) mirrored in right-to-left layouts; the bundled vectors do not auto-mirror. */
@Composable
internal fun DirectionalIcon(
    @DrawableRes iconRes: Int,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Icon(
        painter = painterResource(iconRes),
        contentDescription = null,
        tint = tint,
        modifier = modifier.graphicsLayer { scaleX = if (rtl) -1f else 1f },
    )
}

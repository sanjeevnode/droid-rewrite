package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteAlpha
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes

/**
 * A square icon button: a 40dp visual ([RewriteShapes.sm]) inside a 48dp touch target. [contentDescription]
 * is required because TalkBack reads it as the button's name. [outlined] adds a 1dp outline for the
 * sheet's secondary actions (for example Retry). [tint] defaults to `onSurfaceVariant`.
 */
@Composable
fun RewriteIconButton(
    @DrawableRes iconRes: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    outlined: Boolean = false,
    enabled: Boolean = true,
    tint: Color = Color.Unspecified,
) {
    val scheme = MaterialTheme.colorScheme
    val baseTint = if (tint.isSpecified) tint else scheme.onSurfaceVariant
    val iconTint = if (enabled) baseTint else scheme.onSurface.copy(alpha = RewriteAlpha.DISABLED)
    val outline = if (enabled) scheme.outline else scheme.onSurface.copy(alpha = RewriteAlpha.DISABLED)
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(RewriteDimens.button)
            .clip(RewriteShapes.sm)
            .then(if (outlined) Modifier.border(1.dp, outline, RewriteShapes.sm) else Modifier)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = null,
                indication = StateLayerIndication(baseTint),
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(RewriteDimens.icon),
        )
    }
}

@ThemePreviews
@Composable
private fun RewriteIconButtonPreview() = PreviewSurface {
    Row {
        RewriteIconButton(R.drawable.ic_refresh, contentDescription = "Retry", onClick = {}, outlined = true)
        RewriteIconButton(R.drawable.ic_content_copy, contentDescription = "Copy", onClick = {})
        RewriteIconButton(R.drawable.ic_more_vert, contentDescription = "More options", onClick = {}, enabled = false)
    }
}

package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteAlpha
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes

/** The emphasis of a [RewriteButton]. One [Filled] button per screen or sheet: the main action. */
enum class RewriteButtonVariant {
    /** The main action: `primary` fill. */
    Filled,

    /** A secondary action: the quiet `secondaryContainer` fill. */
    Tonal,

    /** A lower-emphasis action with an outline. */
    Outlined,

    /** The lowest emphasis: text only. */
    Text,

    /** A destructive action: outlined in `error`. Never a red fill. */
    Danger,
}

/** The minimum height of a [RewriteButton]. Text can still grow it at large font scales. */
enum class RewriteButtonSize(val minHeight: Dp) {
    /** 40dp: buttons in screens and dialogs. */
    Standard(RewriteDimens.button),

    /** 56dp: the sheet's and onboarding's thumb-zone actions. */
    Large(RewriteDimens.buttonLarge),
}

/**
 * Rewrite's button: square corners ([RewriteShapes.sm]), sentence-case verb label, optional [leadingIcon].
 * Pressing darkens it with a flat state layer; the shape never morphs. The touch target is at least 48dp.
 */
@Composable
fun RewriteButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    variant: RewriteButtonVariant = RewriteButtonVariant.Filled,
    size: RewriteButtonSize = RewriteButtonSize.Standard,
    @DrawableRes leadingIcon: Int? = null,
    enabled: Boolean = true,
) {
    val colors = buttonColors(variant)
    val disabledInk = MaterialTheme.colorScheme.onSurface
    val container = when {
        enabled -> colors.container
        colors.container == Color.Transparent -> Color.Transparent
        else -> disabledInk.copy(alpha = DISABLED_CONTAINER_ALPHA)
    }
    val content = if (enabled) colors.content else disabledInk.copy(alpha = RewriteAlpha.DISABLED)
    val border = colors.border?.let { if (enabled) it else disabledInk.copy(alpha = DISABLED_CONTAINER_ALPHA) }
    val horizontalPadding = when {
        variant == RewriteButtonVariant.Text -> RewriteDimens.space12
        size == RewriteButtonSize.Large -> RewriteDimens.space24
        leadingIcon != null -> RewriteDimens.space16
        else -> RewriteDimens.space24
    }
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = size.minHeight)
            .clip(RewriteShapes.sm)
            .background(container)
            .then(if (border != null) Modifier.border(BORDER_WIDTH, border, RewriteShapes.sm) else Modifier)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = null,
                indication = StateLayerIndication(colors.stateLayer),
                onClick = onClick,
            )
            .padding(PaddingValues(horizontal = horizontalPadding, vertical = RewriteDimens.space8)),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides content) {
            if (leadingIcon != null) {
                Icon(
                    painter = painterResource(leadingIcon),
                    contentDescription = null,
                    modifier = Modifier.size(if (size == RewriteButtonSize.Large) RewriteDimens.icon else RewriteDimens.iconSmall),
                )
                Spacer(Modifier.width(RewriteDimens.space8))
            }
            Text(
                text = text,
                style = if (size == RewriteButtonSize.Large) MaterialTheme.typography.titleMedium else MaterialTheme.typography.labelLarge,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private class ButtonColors(val container: Color, val content: Color, val stateLayer: Color, val border: Color?)

@Composable
private fun buttonColors(variant: RewriteButtonVariant): ButtonColors {
    val scheme = MaterialTheme.colorScheme
    return when (variant) {
        RewriteButtonVariant.Filled -> ButtonColors(scheme.primary, scheme.onPrimary, scheme.scrim, null)
        RewriteButtonVariant.Tonal -> ButtonColors(scheme.secondaryContainer, scheme.onSecondaryContainer, scheme.scrim, null)
        RewriteButtonVariant.Outlined -> ButtonColors(Color.Transparent, scheme.primary, scheme.primary, scheme.outline)
        RewriteButtonVariant.Text -> ButtonColors(Color.Transparent, scheme.primary, scheme.primary, null)
        RewriteButtonVariant.Danger -> ButtonColors(Color.Transparent, scheme.error, scheme.error, scheme.error)
    }
}

private val BORDER_WIDTH = 1.dp
private const val DISABLED_CONTAINER_ALPHA = 0.12f

@ThemePreviews
@Composable
private fun RewriteButtonPreview() = PreviewSurface {
    RewriteButton("Replace", onClick = {}, size = RewriteButtonSize.Large, leadingIcon = R.drawable.ic_check)
    RewriteButton("Copy", onClick = {}, variant = RewriteButtonVariant.Tonal, leadingIcon = R.drawable.ic_content_copy)
    RewriteButton("Retry", onClick = {}, variant = RewriteButtonVariant.Outlined, leadingIcon = R.drawable.ic_refresh)
    RewriteButton("Open settings", onClick = {}, variant = RewriteButtonVariant.Text)
    RewriteButton("Clear history", onClick = {}, variant = RewriteButtonVariant.Danger, leadingIcon = R.drawable.ic_delete_sweep)
    RewriteButton("Test key", onClick = {}, enabled = false)
}

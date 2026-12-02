package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/** The colour of a [RewriteTag]. */
enum class RewriteTagTone {
    /** The filled `primary` tag that marks the active personality. */
    Active,

    /** Neutral information (`secondaryContainer`), for example "Built-in". */
    Quiet,

    /** A passed check (`successContainer`). */
    Success,

    /** A failed check (`errorContainer`). Pair it with an icon: errors never rely on colour alone. */
    Error,
}

/** A small square label ([RewriteShapes.xs]) with an optional leading [icon]. Not interactive. */
@Composable
fun RewriteTag(
    text: String,
    modifier: Modifier = Modifier,
    tone: RewriteTagTone = RewriteTagTone.Quiet,
    @DrawableRes icon: Int? = null,
) {
    val (container, content) = tagColors(tone)
    Row(
        modifier = modifier
            .clip(RewriteShapes.xs)
            .background(container)
            .heightIn(min = TAG_HEIGHT)
            .padding(horizontal = RewriteDimens.space8, vertical = RewriteDimens.space2),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(painterResource(icon), contentDescription = null, tint = content, modifier = Modifier.size(TAG_ICON))
        }
        Text(text = text, color = content, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun tagColors(tone: RewriteTagTone): Pair<Color, Color> {
    val scheme = MaterialTheme.colorScheme
    val brand = RewriteTheme.colors
    return when (tone) {
        RewriteTagTone.Active -> scheme.primary to scheme.onPrimary
        RewriteTagTone.Quiet -> scheme.secondaryContainer to scheme.onSecondaryContainer
        RewriteTagTone.Success -> brand.successContainer to brand.onSuccessContainer
        RewriteTagTone.Error -> scheme.errorContainer to scheme.onErrorContainer
    }
}

private val TAG_HEIGHT = 24.dp
private val TAG_ICON = 14.dp

@ThemePreviews
@Composable
private fun RewriteTagPreview() = PreviewSurface {
    Row(horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space8)) {
        RewriteTag("Active", tone = RewriteTagTone.Active, icon = R.drawable.ic_check)
        RewriteTag("Built-in")
        RewriteTag("Key works", tone = RewriteTagTone.Success, icon = R.drawable.ic_check_circle)
        RewriteTag("Invalid", tone = RewriteTagTone.Error, icon = R.drawable.ic_error)
    }
}

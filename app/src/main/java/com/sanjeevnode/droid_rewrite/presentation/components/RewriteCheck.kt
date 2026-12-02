package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes

/**
 * A square checkbox indicator ([RewriteShapes.xs]): a `primary` box with an `onPrimary` check when [checked],
 * an empty `onSurfaceVariant` outline otherwise. It draws only: the row that contains it owns the click and
 * the semantics (for example `Modifier.toggleable(role = Role.Checkbox)`).
 */
@Composable
fun RewriteCheck(checked: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .size(BOX_SIZE)
            .clip(RewriteShapes.xs)
            .then(
                if (checked) {
                    Modifier.background(scheme.primary)
                } else {
                    Modifier.border(EDGE_WIDTH, scheme.onSurfaceVariant, RewriteShapes.xs)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                tint = scheme.onPrimary,
                modifier = Modifier.size(RewriteDimens.iconSmall),
            )
        }
    }
}

private val BOX_SIZE = 20.dp
private val EDGE_WIDTH = 2.dp

@ThemePreviews
@Composable
private fun RewriteCheckPreview() = PreviewSurface {
    Row {
        RewriteCheck(checked = true)
        Spacer(Modifier.width(RewriteDimens.space16))
        RewriteCheck(checked = false)
    }
}

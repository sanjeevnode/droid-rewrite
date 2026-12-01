package com.sanjeevnode.droid_rewrite.presentation.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.components.RewriteIconButton
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens

/**
 * The top bar of a detail screen: a back arrow (mirrored in right-to-left layouts) and the [title] as a heading.
 * It pads itself below the status bar and display cutouts.
 */
@Composable
internal fun DetailTopBar(title: String, onBack: () -> Unit, modifier: Modifier = Modifier) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
            .heightIn(min = BAR_HEIGHT)
            .padding(horizontal = RewriteDimens.space4),
        horizontalArrangement = Arrangement.spacedBy(RewriteDimens.space4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RewriteIconButton(
            iconRes = R.drawable.ic_arrow_back,
            contentDescription = stringResource(R.string.about_back),
            onClick = onBack,
            modifier = Modifier.graphicsLayer { scaleX = if (rtl) -1f else 1f },
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() },
        )
    }
}

private val BAR_HEIGHT = 64.dp

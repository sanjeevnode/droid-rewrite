package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteDimens
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes

/**
 * Rewrite's card: `surfaceContainerLow` with [RewriteShapes.lg] corners. [active] adds the 2dp `primary`
 * outline that marks the active item; [lifted] raises it (shadow and 1.02 scale) while it is dragged.
 * Clickable when [onClick] is set, with [onClickLabel] read by TalkBack ("double-tap to …").
 */
@Composable
fun RewriteCard(
    modifier: Modifier = Modifier,
    active: Boolean = false,
    lifted: Boolean = false,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    contentPadding: PaddingValues = PaddingValues(RewriteDimens.space16),
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val elevation by animateDpAsState(if (lifted) LIFTED_ELEVATION else 0.dp, effectsSpec(), label = "cardElevation")
    val scale by animateFloatAsState(if (lifted) LIFTED_SCALE else 1f, spatialSpec(), label = "cardScale")
    Column(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                shadowElevation = elevation.toPx()
                shape = RewriteShapes.lg
                clip = true
            }
            .background(scheme.surfaceContainerLow)
            .then(if (active) Modifier.border(ACTIVE_OUTLINE, scheme.primary, RewriteShapes.lg) else Modifier)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        onClickLabel = onClickLabel,
                        role = Role.Button,
                        interactionSource = null,
                        indication = StateLayerIndication(scheme.onSurface),
                        onClick = onClick,
                    )
                } else {
                    Modifier
                },
            )
            .padding(contentPadding),
    ) {
        CompositionLocalProvider(LocalContentColor provides scheme.onSurface) {
            content()
        }
    }
}

private val ACTIVE_OUTLINE = 2.dp
private val LIFTED_ELEVATION = 8.dp
private const val LIFTED_SCALE = 1.02f

@ThemePreviews
@Composable
private fun RewriteCardPreview() = PreviewSurface {
    RewriteCard(Modifier.fillMaxWidth()) { Text("A plain card") }
    RewriteCard(Modifier.fillMaxWidth(), active = true, onClick = {}) { Text("The active card") }
    RewriteCard(Modifier.fillMaxWidth(), lifted = true) { Text("A card being dragged") }
}

package com.sanjeevnode.droid_rewrite.presentation.navigation

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteShapes
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteTheme

/** The [SharedTransitionScope] around the app's NavHost, or null outside it (previews and tests). */
val LocalSharedTransitionScope = compositionLocalOf<SharedTransitionScope?> { null }

/** The animation scope of the current navigation destination, or null outside the NavHost. */
val LocalNavAnimatedVisibilityScope = compositionLocalOf<AnimatedVisibilityScope?> { null }

/**
 * The shared-element key of a personality's container: its card in the list and the editor that opens from it.
 * A null [personalityId] is the "New personality" button and the empty editor.
 */
data class EditorSharedKey(val personalityId: String?)

/**
 * The shared-element key of a personality's icon tile: the tile in its card and the chosen icon in the editor,
 * which fly between the two on their own, above the container transform.
 */
data class EditorIconKey(val personalityId: String)

/** Everything [editorSharedBounds] or [editorSharedIcon] needs for one side of a card-to-editor transition. */
class EditorSharedTransition internal constructor(
    internal val sharedScope: SharedTransitionScope,
    internal val visibilityScope: AnimatedVisibilityScope,
    internal val state: SharedTransitionScope.SharedContentState,
)

/**
 * The shared-transition state for [key], or null outside the NavHost and when the user turned animations off
 * (the screens then use their plain transitions).
 */
@Composable
fun rememberEditorSharedTransition(key: EditorSharedKey): EditorSharedTransition? = rememberSharedTransition(key)

/**
 * The shared-element state of [personalityId]'s icon tile, or null for a new personality (nothing to share),
 * outside the NavHost and when the user turned animations off.
 */
@Composable
fun rememberEditorIconTransition(personalityId: String?): EditorSharedTransition? =
    personalityId?.let { rememberSharedTransition(EditorIconKey(it)) }

@Composable
private fun rememberSharedTransition(key: Any): EditorSharedTransition? {
    val sharedScope = LocalSharedTransitionScope.current
    val visibilityScope = LocalNavAnimatedVisibilityScope.current
    if (sharedScope == null || visibilityScope == null || RewriteTheme.reducedMotion) return null
    return EditorSharedTransition(sharedScope, visibilityScope, sharedScope.rememberSharedContentState(key))
}

/**
 * The container transform between a personality card (or the "New personality" button) and the editor: both
 * sides share bounds under the same key and morph with the card's 8dp corners. Does nothing when [transition]
 * is null.
 */
fun Modifier.editorSharedBounds(transition: EditorSharedTransition?): Modifier {
    if (transition == null) return this
    return with(transition.sharedScope) {
        this@editorSharedBounds.sharedBounds(
            sharedContentState = transition.state,
            animatedVisibilityScope = transition.visibilityScope,
            clipInOverlayDuringTransition = OverlayClip(RewriteShapes.lg),
        )
    }
}

/**
 * The icon tile's own flight between a personality card and the editor's icon row, drawn above the container
 * transform so it stays visible while the card grows into the editor. Does nothing when [transition] is null.
 */
fun Modifier.editorSharedIcon(transition: EditorSharedTransition?): Modifier {
    if (transition == null) return this
    return with(transition.sharedScope) {
        this@editorSharedIcon.sharedElement(
            sharedContentState = transition.state,
            animatedVisibilityScope = transition.visibilityScope,
            zIndexInOverlay = ICON_OVERLAY_Z,
        )
    }
}

/** Above the container transform (z 0) in the shared-transition overlay. */
private const val ICON_OVERLAY_Z = 1f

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

/** Everything [editorSharedBounds] needs for one side of the card-to-editor container transform. */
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
fun rememberEditorSharedTransition(key: EditorSharedKey): EditorSharedTransition? {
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

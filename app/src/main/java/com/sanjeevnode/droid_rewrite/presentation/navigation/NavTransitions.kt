package com.sanjeevnode.droid_rewrite.presentation.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.navigation.NavBackStackEntry
import com.sanjeevnode.droid_rewrite.presentation.theme.RewriteMotion

private typealias NavScope = AnimatedContentTransitionScope<NavBackStackEntry>

/**
 * Short, emphasized screen transitions: a fade with a slight slide. Tabs fade through with a small rise;
 * forward screens slide in a little from the end; the editor only fades because its container morphs from
 * the card. With [reducedMotion] nothing animates.
 */
internal class NavTransitions(private val reducedMotion: Boolean) {
    val enter: NavScope.() -> EnterTransition = { enterFor(initialState.route, targetState.route, pop = false) }
    val exit: NavScope.() -> ExitTransition = { exitFor(initialState.route, targetState.route, pop = false) }
    val popEnter: NavScope.() -> EnterTransition = { enterFor(initialState.route, targetState.route, pop = true) }
    val popExit: NavScope.() -> ExitTransition = { exitFor(initialState.route, targetState.route, pop = true) }

    private fun enterFor(from: String?, to: String?, pop: Boolean): EnterTransition = when {
        reducedMotion -> EnterTransition.None
        NavigationRules.involvesEditor(from, to) -> fadeIn(tween(RewriteMotion.MEDIUM, easing = RewriteMotion.Standard))
        NavigationRules.isTabSwitch(from, to) ->
            fadeIn(tween(RewriteMotion.MEDIUM, delayMillis = RewriteMotion.SHORT / 2, easing = RewriteMotion.EmphasizedDecelerate)) +
                slideInVertically(tween(RewriteMotion.MEDIUM, easing = RewriteMotion.EmphasizedDecelerate)) { it / TAB_RISE_FRACTION }
        else ->
            fadeIn(tween(RewriteMotion.LONG, easing = RewriteMotion.EmphasizedDecelerate)) +
                slideInHorizontally(tween(RewriteMotion.LONG, easing = RewriteMotion.EmphasizedDecelerate)) { width ->
                    if (pop) -width / SLIDE_FRACTION else width / SLIDE_FRACTION
                }
    }

    private fun exitFor(from: String?, to: String?, pop: Boolean): ExitTransition = when {
        reducedMotion -> ExitTransition.None
        NavigationRules.involvesEditor(from, to) -> fadeOut(tween(RewriteMotion.SHORT, easing = RewriteMotion.Standard))
        NavigationRules.isTabSwitch(from, to) -> fadeOut(tween(RewriteMotion.SHORT, easing = RewriteMotion.EmphasizedAccelerate))
        else ->
            fadeOut(tween(RewriteMotion.SHORT, easing = RewriteMotion.EmphasizedAccelerate)) +
                slideOutHorizontally(tween(RewriteMotion.LONG, easing = RewriteMotion.EmphasizedAccelerate)) { width ->
                    if (pop) width / SLIDE_FRACTION else -width / SLIDE_FRACTION
                }
    }

    private val NavBackStackEntry.route: String? get() = destination.route

    private companion object {
        /** Forward screens travel a tenth of the width. */
        const val SLIDE_FRACTION = 10

        /** Tabs rise by a fortieth of the height. */
        const val TAB_RISE_FRACTION = 40
    }
}

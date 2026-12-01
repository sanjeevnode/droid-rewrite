package com.sanjeevnode.droid_rewrite.presentation.components

import android.annotation.SuppressLint
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView

/**
 * Haptic feedback for outcomes, through the system's own patterns (so the user's touch-feedback setting
 * applies). Use [confirm] on success (copied, replaced, key works), [reject] on errors and failed key tests,
 * and [tick] when a segmented choice or picker moves.
 */
@Stable
interface Haptics {
    fun confirm()

    fun reject()

    fun tick()
}

/** [Haptics] backed by the current view. */
@Composable
fun rememberHaptics(): Haptics {
    val view = LocalView.current
    return remember(view) { ViewHaptics(view) }
}

private class ViewHaptics(private val view: View) : Haptics {
    override fun confirm() = perform(HapticKind.Confirm)

    override fun reject() = perform(HapticKind.Reject)

    override fun tick() = perform(HapticKind.Tick)

    private fun perform(kind: HapticKind) {
        view.performHapticFeedback(kind.constantFor(Build.VERSION.SDK_INT))
    }
}

/** The feedback kinds Rewrite uses and the closest system constant on each API level. */
internal enum class HapticKind {
    Confirm,
    Reject,
    Tick,
    ;

    /** Newer constants are returned only when [sdkInt] has them, which lint cannot see through the parameter. */
    @SuppressLint("InlinedApi")
    fun constantFor(sdkInt: Int): Int = when (this) {
        Confirm -> if (sdkInt >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.CONTEXT_CLICK
        Reject -> if (sdkInt >= Build.VERSION_CODES.R) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
        Tick -> if (sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) HapticFeedbackConstants.SEGMENT_TICK else HapticFeedbackConstants.CLOCK_TICK
    }
}

package com.sanjeevnode.droid_rewrite.presentation.settings

import androidx.compose.runtime.Immutable
import com.sanjeevnode.droid_rewrite.domain.model.RewriteError

/** Where testing an API key stands. Shared by Settings and onboarding. */
@Immutable
sealed interface KeyTestState {
    /** Not tested since the key was last edited. */
    data object Idle : KeyTestState

    /** The test call is running. */
    data object Testing : KeyTestState

    /** The key works and the provider listed [modelCount] models. The key is saved. */
    data class Valid(val modelCount: Int) : KeyTestState

    /** The key failed. [cause] is null when the failure was not a [RewriteError]. Nothing was saved. */
    data class Invalid(val cause: RewriteError?) : KeyTestState
}

/** A failure to show inline (for example loading models). [cause] is null when it was not a [RewriteError]. */
@Immutable
data class Failure(val cause: RewriteError?)

/** One-off outcomes the screen answers with haptics. */
enum class KeyFeedback {
    /** A key test passed: CONFIRM haptic. */
    Accepted,

    /** A key test failed: REJECT haptic. */
    Rejected,
}

package com.sanjeevnode.droid_rewrite.presentation.rewrite

import androidx.compose.runtime.Immutable
import com.sanjeevnode.droid_rewrite.domain.model.Personality
import com.sanjeevnode.droid_rewrite.domain.text.WordDiffResult

/**
 * What the rewrite sheet shows. The flow is [Picking] (only with "ask each time") → [Loading] → [Result] or
 * [Error]; [Empty] when there is nothing to rewrite, [TooLong] when there is too much. [Waiting] draws nothing
 * while the clipboard is read. [StorageUnavailable] covers [Waiting] and [Loading] while saved data cannot be opened.
 */
@Immutable
sealed interface RewriteUiState {
    /** Before the text is known (the clipboard is read once the window has focus). Nothing is drawn. */
    data object Waiting : RewriteUiState

    /**
     * There is no text to rewrite. [source] picks the explanation; [privateClip] says the clipboard held
     * something marked private (a password), which the sheet neither read nor sent.
     */
    data class Empty(val source: RewriteSource, val privateClip: Boolean = false) : RewriteUiState

    /**
     * The text has [length] characters, more than one rewrite takes ([limit]). Nothing was sent or saved.
     */
    data class TooLong(val length: Int, val limit: Int) : RewriteUiState

    /** "Ask each time": the user picks the personality first. [activeId] is the one marked as active. */
    data class Picking(
        val original: String,
        val personalities: List<Personality>,
        val activeId: String,
    ) : RewriteUiState

    /** A rewrite is running or done: the states that share the header, the text card and the action row. */
    sealed interface Working : RewriteUiState {
        val original: String

        /** The personality in use; null only until the request has started. */
        val personality: Personality?

        /** Everything the personality switcher offers. */
        val personalities: List<Personality>

        /** True when the source app takes the result back (Replace); false for read-only text, shares and the clipboard. */
        val editable: Boolean

        /** True for a read-only selection: the sheet says why there is no Replace. */
        val showReadOnlyNote: Boolean
    }

    /** Waiting for the first words. [modelDisplayName] ("Gemini 3.8 Flash") is known once the request starts. */
    data class Loading(
        override val original: String,
        override val personality: Personality?,
        val modelDisplayName: String?,
        override val personalities: List<Personality>,
        override val editable: Boolean,
        override val showReadOnlyNote: Boolean,
    ) : Working

    /**
     * The rewrite, streaming in while [streaming] is true. [compare] shows the word diff ([diff] is null while it
     * is being computed). [copied] shows the sheet's own "Copied" confirmation (below Android 13).
     */
    data class Result(
        override val original: String,
        val text: String,
        val streaming: Boolean,
        override val personality: Personality,
        val modelId: String,
        override val personalities: List<Personality>,
        override val editable: Boolean,
        override val showReadOnlyNote: Boolean,
        val compare: Boolean = false,
        val diff: WordDiffResult? = null,
        val copied: Boolean = false,
    ) : Working

    /** The rewrite failed: what happened and what to do, with Retry and Settings. */
    data class Error(val copy: ErrorCopy) : RewriteUiState

    /**
     * Saved data (keys, settings) cannot be decrypted because the device's key store does not answer, so the
     * rewrite cannot start. Nothing was deleted; "Open Rewrite" leads to the app, where the reset is.
     */
    data object StorageUnavailable : RewriteUiState
}

/** One-off things the screen does for the ViewModel. */
sealed interface RewriteEffect {
    /** The effects that end the sheet. The ViewModel sends at most one, and keeps it in [RewriteViewModel.closing]. */
    sealed interface Close : RewriteEffect

    /** Close the sheet. A non-null [result] replaces the selection in the source app; null cancels. */
    data class Finish(val result: String?) : Close

    /** Open the app's settings and close the sheet. */
    data object OpenSettings : Close

    /** Open the app (where saved data that cannot be opened can be reset) and close the sheet. */
    data object OpenApp : Close

    /** Put [text] on the clipboard, then call [RewriteViewModel.showCopied] if the system shows no confirmation. */
    data class Copy(val text: String) : RewriteEffect

    /** Open the share sheet for [text]. */
    data class Share(val text: String) : RewriteEffect

    /** A rewrite finished: confirm with a haptic. */
    data object Succeeded : RewriteEffect

    /** A rewrite failed: reject with a haptic. */
    data object Failed : RewriteEffect
}

/** Everything the user can do in the sheet. The ViewModel implements it; previews and tests use fakes. */
interface RewriteSheetEvents {
    /** "Ask each time": rewrite with [personalityId]. */
    fun pick(personalityId: String)

    /** Rewrite again with the same personality, cancelling a running request. */
    fun retry()

    /** Rewrite again with [personalityId], cancelling a running request. */
    fun switchPersonality(personalityId: String)

    /** Switch between the result and the word-by-word comparison. */
    fun toggleCompare()

    /** Send the result back to the source app in place of the selection. */
    fun replace()

    fun copy()

    fun share()

    fun openSettings()

    /** Open the app, when saved data cannot be opened. */
    fun openApp()

    /** Close without a result; cancels a running request. */
    fun dismiss()
}

package com.sanjeevnode.droid_rewrite.presentation.rewrite

/** Where the text to rewrite came from. It decides what the sheet can do with the result. */
enum class RewriteSource {
    /** Android's text-selection menu (`ACTION_PROCESS_TEXT`). */
    Selection,

    /** The share sheet (`ACTION_SEND` with `text/plain`). */
    Share,

    /** The "Rewrite clipboard" app shortcut or Quick Settings tile. */
    Clipboard,
}

/**
 * One request to the rewrite sheet: the [text] to rewrite and where it came from. [text] is null only for a
 * clipboard request whose clipboard has not been read yet (Android 10+ allows that only once a window has focus).
 * [privateClip] is true when the clipboard held something marked private (a password): it was not read.
 * [callerPackage] is the app that takes the result back (the one that started the sheet for a result), if any.
 */
data class RewriteRequest(
    val source: RewriteSource,
    val text: String?,
    val readOnly: Boolean,
    val privateClip: Boolean = false,
    val callerPackage: String? = null,
) {
    /** True when the calling app takes the result back in place of the selection, so Replace is offered. */
    val canReplace: Boolean get() = source == RewriteSource.Selection && !readOnly

    /** True when the sheet explains that the source app does not accept changes (a read-only selection). */
    val showsReadOnlyNote: Boolean get() = source == RewriteSource.Selection && readOnly

    /** True while the text still has to be read from the clipboard. */
    val needsClipboard: Boolean get() = source == RewriteSource.Clipboard && text == null

    /**
     * This request for [callerPackage], the app that started the sheet for a result (the activity's calling
     * package), or null when none did. A selection without one (a plain `startActivity`, or
     * `startActivityForResult` with a new task, whose result Android cancels at once) never receives a
     * replacement: it is treated as read-only, so the sheet offers Copy and never auto-replaces into nowhere.
     */
    fun forCaller(callerPackage: String?): RewriteRequest = when {
        callerPackage != null -> copy(callerPackage = callerPackage)
        source == RewriteSource.Selection -> copy(readOnly = true)
        else -> this
    }

    /** This request with [text] filled in; null (an empty clipboard) becomes empty text. */
    fun withText(text: String?): RewriteRequest = copy(text = text.orEmpty())

    /** This request for a clipboard marked private (a password manager's copy): nothing is read, nothing is sent. */
    fun withPrivateClip(): RewriteRequest = copy(text = "", privateClip = true)

    companion object {
        /** The action of the "Rewrite clipboard" shortcut and tile. Declared on RewriteActivity in the manifest. */
        const val ACTION_REWRITE_CLIPBOARD = "com.sanjeevnode.droid_rewrite.action.REWRITE_CLIPBOARD"
    }
}

package com.sanjeevnode.droid_rewrite.domain.text

/** Limits on what one rewrite takes. */
object RewriteLimits {
    /**
     * The longest text one rewrite takes, in characters (about 3,000 words). Longer text is neither sent nor saved:
     * any app can hand the sheet text, every request costs the user, a rewrite of more would not fit the models'
     * output limits, and history keeps each entry whole (encrypting the whole file on every save).
     */
    const val MAX_INPUT_CHARS = 20_000
}

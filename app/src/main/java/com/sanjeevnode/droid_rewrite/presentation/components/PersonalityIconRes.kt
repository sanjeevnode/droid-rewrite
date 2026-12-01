package com.sanjeevnode.droid_rewrite.presentation.components

import androidx.annotation.DrawableRes
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.domain.model.PersonalityIcons

/**
 * The drawable for a personality icon key from [PersonalityIcons.ALL] (Material Symbols Sharp,
 * `R.drawable.ic_<key>`). Unknown keys, for example from a newer version's backup, fall back to
 * [PersonalityIcons.DEFAULT] (`ic_article`).
 */
@DrawableRes
fun personalityIconRes(key: String): Int = when (key) {
    "article" -> R.drawable.ic_article
    "work" -> R.drawable.ic_work
    "waving_hand" -> R.drawable.ic_waving_hand
    "content_cut" -> R.drawable.ic_content_cut
    "spellcheck" -> R.drawable.ic_spellcheck
    "edit_note" -> R.drawable.ic_edit_note
    "translate" -> R.drawable.ic_translate
    "school" -> R.drawable.ic_school
    "gavel" -> R.drawable.ic_gavel
    "campaign" -> R.drawable.ic_campaign
    "mail" -> R.drawable.ic_mail
    "forum" -> R.drawable.ic_forum
    "lightbulb" -> R.drawable.ic_lightbulb
    "psychology" -> R.drawable.ic_psychology
    "summarize" -> R.drawable.ic_summarize
    "format_list_bulleted" -> R.drawable.ic_format_list_bulleted
    "short_text" -> R.drawable.ic_short_text
    "format_quote" -> R.drawable.ic_format_quote
    "record_voice_over" -> R.drawable.ic_record_voice_over
    "bolt" -> R.drawable.ic_bolt
    "rocket_launch" -> R.drawable.ic_rocket_launch
    "history_edu" -> R.drawable.ic_history_edu
    "ink_pen" -> R.drawable.ic_ink_pen
    "handshake" -> R.drawable.ic_handshake
    "verified" -> R.drawable.ic_verified
    "public" -> R.drawable.ic_public
    "payments" -> R.drawable.ic_payments
    "science" -> R.drawable.ic_science
    "code" -> R.drawable.ic_code
    "terminal" -> R.drawable.ic_terminal
    "description" -> R.drawable.ic_description
    "support_agent" -> R.drawable.ic_support_agent
    else -> R.drawable.ic_article
}

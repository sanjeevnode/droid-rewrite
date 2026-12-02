package com.sanjeevnode.droid_rewrite.presentation.common

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import androidx.core.view.forEach
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.rewrite.RewriteActivity

/**
 * The selection menu of [PlaygroundTextField]: "Rewrite" comes first, before Cut and Copy, instead of under ⋮
 * where Android lists every app's PROCESS_TEXT item. The app's own fields are where people learn to use it.
 *
 * How it fits Android's selection menu (`android.widget.Editor`):
 * - [onCreateActionMode] runs before Editor adds the PROCESS_TEXT items of installed apps. It adds our item with
 *   an explicit PROCESS_TEXT intent for [RewriteActivity]. Editor handles a tap on any item with a PROCESS_TEXT
 *   intent itself, before this callback hears of it: it puts in the selected text, starts the sheet for a result
 *   and replaces the selection with what comes back, exactly as it does for the items it adds.
 * - [onPrepareActionMode] runs after Editor added them, and again each time the menu is refreshed. It hides
 *   Editor's own item for this app, so Rewrite is not listed twice; other apps' items stay. It hides, never
 *   removes: Editor gives all of those items the id 0.
 *
 * Order 1 puts the item after a smart action (Call, Open map: order 0) and before Cut (4). It is an action
 * button (SHOW_AS_ACTION_ALWAYS), not IF_ROOM: the floating toolbar puts action buttons first, in menu order,
 * and always shows its first item; an IF_ROOM item would come after Cut, Copy and Paste and could end up under ⋮
 * on a narrow screen. It has no icon: the floating toolbar shows menu items as text. TalkBack reads it by its title,
 * the same "Rewrite" label Android shows for the app elsewhere.
 *
 * On Android 8.0 and 8.1, Editor adds PROCESS_TEXT items as IF_ROOM and sometimes skips some of them; our item
 * does not depend on them, and the one for this app is hidden the same way when it is there.
 */
internal class PlaygroundRewriteCallback(context: Context) : ActionMode.Callback {
    private val rewriteActivity = ComponentName(context, RewriteActivity::class.java)

    /**
     * Lint prefers IF_ROOM for app bars. This is the text-selection toolbar, where Editor makes Cut, Copy and
     * Paste action buttons too, and Rewrite must stay out of the overflow (see the class description).
     */
    @SuppressLint("AlwaysShowAction")
    override fun onCreateActionMode(mode: ActionMode?, menu: Menu): Boolean {
        if (menu.findItem(R.id.playground_rewrite) == null) {
            menu.add(Menu.NONE, R.id.playground_rewrite, ORDER, R.string.process_text_label)
                .setIntent(rewriteIntent())
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
        }
        return true
    }

    override fun onPrepareActionMode(mode: ActionMode?, menu: Menu): Boolean {
        menu.forEach { item ->
            if (item.itemId != R.id.playground_rewrite && item.opensRewrite()) item.isVisible = false
        }
        return true
    }

    /** Never handles a tap: Editor fires our item's intent itself and handles Cut, Copy and the rest. */
    override fun onActionItemClicked(mode: ActionMode?, item: MenuItem): Boolean = false

    override fun onDestroyActionMode(mode: ActionMode?) = Unit

    private fun MenuItem.opensRewrite(): Boolean {
        val intent = intent ?: return false
        return intent.action == Intent.ACTION_PROCESS_TEXT && intent.component == rewriteActivity
    }

    /**
     * The intent Editor fires for our item, as it builds one for each app it lists: Editor adds the selected text
     * (EXTRA_PROCESS_TEXT) when it starts it. The field is editable, so the sheet offers Replace.
     */
    private fun rewriteIntent(): Intent = Intent(Intent.ACTION_PROCESS_TEXT)
        .setType("text/plain")
        .setComponent(rewriteActivity)
        .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, false)

    private companion object {
        /** After a smart action (order 0), before Cut (order 4). */
        const val ORDER = 1
    }
}

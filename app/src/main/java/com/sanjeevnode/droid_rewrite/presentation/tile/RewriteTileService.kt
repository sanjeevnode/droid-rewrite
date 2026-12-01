package com.sanjeevnode.droid_rewrite.presentation.tile

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.sanjeevnode.droid_rewrite.R
import com.sanjeevnode.droid_rewrite.presentation.rewrite.RewriteActivity
import com.sanjeevnode.droid_rewrite.presentation.rewrite.RewriteRequest

/**
 * Quick Settings tile "Rewrite clipboard": opens the rewrite sheet for the clipboard's text and collapses the
 * shade. It is an action, not a toggle, so it always shows as inactive. On a locked device it asks the user to
 * unlock first (the sheet sends text to the provider).
 */
class RewriteTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        qsTile?.let { tile ->
            tile.label = getString(R.string.tile_label)
            tile.icon = Icon.createWithResource(this, R.drawable.ic_stat_rewrite)
            tile.state = Tile.STATE_INACTIVE
            tile.updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) unlockAndRun(::openRewriteSheet) else openRewriteSheet()
    }

    private fun openRewriteSheet() {
        val intent = rewriteClipboardIntent(this)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(rewriteClipboardPendingIntent(this, intent))
        } else {
            startActivityAndCollapseBeforeU(intent)
        }
    }

    /**
     * Before Android 14 only the Intent overload exists. Lint flags it because Android 14+ rejects it, but it is
     * called only below Android 14 (see [openRewriteSheet]); newer versions take the PendingIntent overload.
     */
    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun startActivityAndCollapseBeforeU(intent: Intent) = startActivityAndCollapse(intent)

    companion object {
        /**
         * Opens [RewriteActivity] for the clipboard, in a new task because a service has no task of its own.
         * The task is cleared first: a sheet left in the background (the user pressed Home) would otherwise be
         * brought back with its old result instead of rewriting what is on the clipboard now. The app shortcut
         * gets the same flags from the system.
         */
        fun rewriteClipboardIntent(context: Context): Intent = Intent(context, RewriteActivity::class.java)
            .setAction(RewriteRequest.ACTION_REWRITE_CLIPBOARD)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)

        /** [intent] as the immutable PendingIntent Android 14+ requires for `startActivityAndCollapse`. */
        fun rewriteClipboardPendingIntent(context: Context, intent: Intent = rewriteClipboardIntent(context)): PendingIntent =
            PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}
